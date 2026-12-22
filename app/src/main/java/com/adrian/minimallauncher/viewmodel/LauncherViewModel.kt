package com.adrian.minimallauncher.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.adrian.minimallauncher.data.APPS_DEFAULT_LAYOUT
import com.adrian.minimallauncher.data.AppCategory
import com.adrian.minimallauncher.data.APPS_PAGE
import com.adrian.minimallauncher.data.AppRepository
import com.adrian.minimallauncher.data.AppSection
import com.adrian.minimallauncher.data.DEFAULT_APP_CATEGORIES
import com.adrian.minimallauncher.data.DEFAULT_HOME_PAGES
import com.adrian.minimallauncher.data.DEFAULT_WIDGET_LAYOUT
import com.adrian.minimallauncher.data.FIRST_WIDGET_PAGE
import com.adrian.minimallauncher.data.HomePage
import com.adrian.minimallauncher.data.HomePages
import com.adrian.minimallauncher.data.PageKind
import com.adrian.minimallauncher.data.LauncherApp
import com.adrian.minimallauncher.data.LauncherSettings
import com.adrian.minimallauncher.data.SettingsRepository
import com.adrian.minimallauncher.data.fits
import com.adrian.minimallauncher.data.firstFreeSpot
import com.adrian.minimallauncher.data.placed
import com.adrian.minimallauncher.data.WidgetStackConfig
import com.adrian.minimallauncher.data.BlockConfig
import com.adrian.minimallauncher.data.BlockState
import com.adrian.minimallauncher.data.BlockType
import com.adrian.minimallauncher.data.UsageRepository
import com.adrian.minimallauncher.AppBlockService
import com.adrian.minimallauncher.BlockedActivity
import com.adrian.minimallauncher.data.TrustedClock
import java.time.LocalDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class LauncherViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = AppRepository(application)
    private val settings = SettingsRepository(application)
    private val usageStore = UsageRepository(application)
    private val _rawApps = MutableStateFlow<List<LauncherApp>>(emptyList())

    val appCategories: StateFlow<List<AppCategory>> = settings.appCategories
        .stateIn(viewModelScope, SharingStarted.Eagerly, DEFAULT_APP_CATEGORIES)

    val blockConfig: StateFlow<BlockConfig> = settings.blockConfig.stateIn(viewModelScope, SharingStarted.Eagerly, BlockConfig())

    val blockChanges: StateFlow<List<Long>> = settings.blockChanges.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val apps: StateFlow<List<LauncherApp>> = combine(
        _rawApps,
        appCategories,
        settings.appCategoryMap,
        settings.appDistractionMap,
        blockConfig,
    ) { raw, categories, catMap, distMap, blocks ->
        val validIds = categories.map { it.id }.toSet()
        val distractionById = categories.associate { it.id to it.isDistraction }
        raw.map { app ->
            // Bank apps keep their own place.
            if (app.isVault) return@map app
            val catId = catMap[app.packageName]?.takeIf { it in validIds }
                ?: app.categoryId.takeIf { it in validIds }
                ?: "all"
            val isDistraction = distMap[app.packageName]
                ?: distractionById[catId]
                ?: false
            val section = when (catId) {
                "apps" -> AppSection.ESSENTIAL
                "entertainment" -> AppSection.ENTERTAINMENT
                "games" -> AppSection.GAMES
                else -> AppSection.OTHER
            }
            app.copy(categoryId = catId, section = section, isEntertainment = isDistraction, block = blocks.rules[app.packageName] ?: if (isDistraction) BlockType.HIDE else BlockType.NONE)
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val currentTime: StateFlow<LocalDateTime> = flow {
        while (true) {
            val now = LocalDateTime.now()
            emit(now)
            delay(60_000L - now.second * 1_000L - now.nano / 1_000_000L)
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, LocalDateTime.now())

    /** What is hidden or locked right now, by package; an app that is not here opens normally. */
    val blockStates: StateFlow<Map<String, BlockState>> = combine(apps, blockConfig, usageStore.usage, currentTime) { apps, config, usage, _ ->
        val now = TrustedClock.now()
        apps.associate { it.packageName to config.stateOf(it.packageName, it.block, usage[it.packageName], now) }.filterValues { it != BlockState.Open }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())
    val homePages: StateFlow<HomePages> = settings.homePages.stateIn(viewModelScope, SharingStarted.Eagerly, DEFAULT_HOME_PAGES)
    val widgetLayouts: StateFlow<Map<String, List<WidgetStackConfig>>> =
        settings.widgetLayouts.stateIn(viewModelScope, SharingStarted.Eagerly, mapOf(FIRST_WIDGET_PAGE to DEFAULT_WIDGET_LAYOUT.placed(), APPS_PAGE to APPS_DEFAULT_LAYOUT))
    val launcherSettings: StateFlow<LauncherSettings> = settings.launcherSettings.stateIn(viewModelScope, SharingStarted.Eagerly, LauncherSettings())

    init {
        refreshApps()
    }

    fun refreshApps() {
        viewModelScope.launch(Dispatchers.IO) {
            _rawApps.value = repository.loadApps()
        }
    }

    /** Opens an app, or shows why it can't be opened now. */
    fun openApp(packageName: String) {
        viewModelScope.launch {
            val type = apps.value.firstOrNull { it.packageName == packageName }?.block ?: BlockType.NONE
            val now = TrustedClock.now()
            var state = settings.blockConfig.first().stateOf(packageName, type, usageStore.usage.first()[packageName], now)
            // Without the service nobody counts the time, so a limited app stays closed.
            if (type == BlockType.LIMIT && !state.blocks && !AppBlockService.isEnabled(getApplication())) state = BlockState.ServiceOff
            if (state.blocks) BlockedActivity.show(getApplication(), packageName, state) else repository.openApp(packageName)
        }
    }

    val passUntil: StateFlow<Long> = settings.passUntil.stateIn(viewModelScope, SharingStarted.Eagerly, 0L)
    /** Spends a change to allow turning the block off in the phone's settings, then runs [onOpened]. */
    fun openPass(onOpened: () -> Unit) { viewModelScope.launch { if (settings.openPass()) onOpened() } }
    fun saveBlocks(value: BlockConfig) { viewModelScope.launch { settings.updateBlockConfig { value } } }

    // ---- App Categories & Assignments ----

    fun addAppCategory(name: String, isDistraction: Boolean = false): String {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return "all"
        val id = "cat_${System.currentTimeMillis()}"
        val newCat = AppCategory(id = id, name = trimmed, isDistraction = isDistraction, visible = true)
        val current = appCategories.value.toMutableList()
        val allIndex = current.indexOfFirst { it.id == "all" }
        if (allIndex >= 0) current.add(allIndex, newCat) else current.add(newCat)
        viewModelScope.launch { settings.setAppCategories(current) }
        return id
    }

    fun renameAppCategory(id: String, name: String) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return
        val updated = appCategories.value.map { if (it.id == id) it.copy(name = trimmed) else it }
        viewModelScope.launch { settings.setAppCategories(updated) }
    }

    fun setAppCategoryDistraction(id: String, isDistraction: Boolean) {
        if (id == "all") return
        val updated = appCategories.value.map { if (it.id == id) it.copy(isDistraction = isDistraction) else it }
        viewModelScope.launch { settings.setAppCategories(updated) }
    }

    fun setSectionVisible(section: String, visible: Boolean) { viewModelScope.launch { settings.setSectionVisible(section, visible) } }
    fun moveSection(section: String, delta: Int) { viewModelScope.launch { settings.moveSection(section, delta) } }
    fun deleteAppCategory(id: String) { viewModelScope.launch { settings.deleteAppCategory(id) } }
    fun setAppCategory(packageName: String, categoryId: String) { viewModelScope.launch { settings.setAppCategory(packageName, categoryId) } }
    fun setCategoryApps(categoryId: String, selectedPackages: Set<String>) {
        val currentByPkg = apps.value.filterNot { it.isVault }.associate { it.packageName to it.categoryId }
        viewModelScope.launch { settings.setCategoryApps(categoryId, selectedPackages, currentByPkg) }
    }

    // One change at a time, each on top of what was last written.
    private val settingsLock = Mutex()
    fun updateLauncherSettings(change: (LauncherSettings) -> LauncherSettings) {
        viewModelScope.launch { settingsLock.withLock { settings.setLauncherSettings(change(settings.launcherSettings.first())) } }
    }

    // Widget stacks are kept per page; every change rewrites that page's list.
    private fun updatePageLayout(pageId: String, change: (MutableList<WidgetStackConfig>) -> Unit) {
        val all = widgetLayouts.value.toMutableMap()
        val stacks = all[pageId].orEmpty().toMutableList()
        change(stacks)
        all[pageId] = stacks
        viewModelScope.launch { settings.setWidgetLayouts(all) }
    }

    /** Moves a stack to another top-left cell; ignored if it would overlap another widget. */
    fun moveStackTo(pageId: String, stackId: String, col: Int, row: Int) = updatePageLayout(pageId) { stacks ->
        val index = stacks.indexOfFirst { it.id == stackId }
        if (index < 0) return@updatePageLayout
        val stack = stacks[index]
        if (stacks.fits(col, row, stack.w, stack.h, ignoreId = stackId)) stacks[index] = stack.copy(col = col, row = row)
    }

    /** Resizes a stack in place; ignored if the new size would overlap another widget or leave the grid. */
    fun resizeStack(pageId: String, stackId: String, w: Int, h: Int) = updatePageLayout(pageId) { stacks ->
        val index = stacks.indexOfFirst { it.id == stackId }
        if (index < 0) return@updatePageLayout
        val stack = stacks[index]
        if (stacks.fits(stack.col, stack.row, w, h, ignoreId = stackId)) stacks[index] = stack.copy(w = w, h = h)
    }

    /** Drops [draggedId] onto [targetId]: their widgets become one stack at the target's place. */
    fun mergeStacks(pageId: String, draggedId: String, targetId: String) = updatePageLayout(pageId) { stacks ->
        val dragged = stacks.firstOrNull { it.id == draggedId } ?: return@updatePageLayout
        val targetIndex = stacks.indexOfFirst { it.id == targetId }
        if (targetIndex < 0 || draggedId == targetId) return@updatePageLayout
        val target = stacks[targetIndex]
        val merged = (target.widgetIds + dragged.widgetIds).distinct()
        val alpha = if (target.widgetIds == listOf("clock") && target.bgAlpha == 0f && merged.size > 1) 1f else target.bgAlpha
        stacks[targetIndex] = target.copy(widgetIds = merged, bgAlpha = alpha)
        stacks.remove(dragged)
    }

    fun removeStack(pageId: String, stackId: String) = updatePageLayout(pageId) { stacks ->
        stacks.removeAll { it.id == stackId }
    }

    fun removeWidgetFromStack(pageId: String, stackId: String, widgetId: String) = updatePageLayout(pageId) { stacks ->
        val index = stacks.indexOfFirst { it.id == stackId }
        if (index >= 0) {
            val remaining = stacks[index].widgetIds - widgetId
            if (remaining.isEmpty()) stacks.removeAt(index) else stacks[index] = stacks[index].copy(widgetIds = remaining)
        }
    }

    /** Sets how solid the card behind a stack is, from the widget's settings (0 = invisible, 1 = solid). */
    fun setWidgetAlpha(pageId: String, stackId: String, alpha: Float) = updatePageLayout(pageId) { stacks ->
        val index = stacks.indexOfFirst { it.id == stackId }
        if (index >= 0) stacks[index] = stacks[index].copy(bgAlpha = alpha.coerceIn(0f, 1f))
    }

    fun addWidgetToStack(pageId: String, stackId: String, widgetId: String) = updatePageLayout(pageId) { stacks ->
        val index = stacks.indexOfFirst { it.id == stackId }
        if (index >= 0 && widgetId !in stacks[index].widgetIds) {
            val s = stacks[index]
            val alpha = if (s.widgetIds == listOf("clock") && s.bgAlpha == 0f) 1f else s.bgAlpha
            stacks[index] = s.copy(widgetIds = s.widgetIds + widgetId, bgAlpha = alpha)
        }
    }

    /** Places a widget at [at] when it fits there (dragged from the catalog), else in the first free spot, like One UI's "Añadir". */
    fun addWidgetAsNewStack(pageId: String, widgetId: String, w: Int, h: Int, at: Pair<Int, Int>? = null): String {
        val id = "stack_" + System.currentTimeMillis()
        updatePageLayout(pageId) { stacks ->
            val (col, row) = at?.takeIf { (c, r) -> stacks.fits(c, r, w, h) } ?: stacks.firstFreeSpot(w, h)
            stacks.add(WidgetStackConfig(id, listOf(widgetId), span = if (w >= 4) 2 else 1, col = col, row = row, w = w, h = h))
        }
        return id
    }

    private fun savePages(value: HomePages) { viewModelScope.launch { settings.setHomePages(value) } }

    /** Adds an empty widget page at the left or right end and returns its id. */
    fun addPage(atStart: Boolean): String {
        val page = HomePage("widgets_" + System.currentTimeMillis(), PageKind.WIDGETS)
        val current = homePages.value
        savePages(current.copy(pages = if (atStart) listOf(page) + current.pages else current.pages + page))
        return page.id
    }

    /** Removes a page and its widgets. The main page can never be removed. */
    fun deletePage(pageId: String) {
        val current = homePages.value
        val page = current.pages.firstOrNull { it.id == pageId } ?: return
        if (page.kind == PageKind.APPS) return
        val remaining = current.pages - page
        val main = if (current.mainId == pageId) remaining.first { it.kind == PageKind.APPS }.id else current.mainId
        savePages(HomePages(remaining, main))
        if (page.kind == PageKind.WIDGETS) {
            viewModelScope.launch { settings.setWidgetLayouts(widgetLayouts.value - pageId) }
        }
    }

    fun setMainPage(pageId: String) = savePages(homePages.value.copy(mainId = pageId))

    private val _homePressed = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    /** Emits when the home button or gesture is used while the launcher is already open. */
    val homePressed: SharedFlow<Unit> = _homePressed
    fun onHomePressed() { _homePressed.tryEmit(Unit) }
}
