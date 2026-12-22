package com.adrian.minimallauncher.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.Base64
import java.time.DayOfWeek
import java.time.LocalTime

private val Context.settings by preferencesDataStore(name = "settings")

/** The launcher's own preferences, edited from Configuración and the world clock widget. */
data class LauncherSettings(
    /** Cities shown on the world clock, in order; the first two go on the widget. */
    val worldZones: List<String> = DEFAULT_WORLD_ZONES,
    /** Short vibrations when marking, saving or finishing something. */
    val haptics: Boolean = true,
    /** How long Bancos stays open before it locks itself. */
    val vaultLockSeconds: Int = 45,
)

val DEFAULT_WORLD_ZONES = listOf("America/Mexico_City", "America/New_York", "Europe/Madrid", "Europe/London", "Asia/Tokyo")

/**
 * A widget, or a stack of widgets swiped through, on a widget page. It sits at [col],[row] of the
 * 4-column grid and covers [w]×[h] cells; -1/0 mean "not placed yet" (layouts saved before the grid).
 * [span] (1 = half width, 2 = full width) is only read to place those old layouts.
 */
data class WidgetStackConfig(
    val id: String,
    val widgetIds: List<String>,
    val span: Int = 1,
    val col: Int = -1,
    val row: Int = -1,
    val w: Int = 0,
    val h: Int = 0,
    /** Opacity of the card behind the widgets: 0 = only the content shows, 1 = solid card. */
    val bgAlpha: Float = defaultBgAlpha(widgetIds),
)

/** The clock sits bare on the page; every other widget starts on a solid card. */
fun defaultBgAlpha(widgetIds: List<String>): Float = if (widgetIds == listOf("clock")) 0f else 1f

val DEFAULT_WIDGET_LAYOUT = listOf(
    WidgetStackConfig("stack_alarms", listOf("alarms"), span = 1),
    WidgetStackConfig("stack_world", listOf("world"), span = 1),
    WidgetStackConfig("stack_vault", listOf("vault"), span = 1),
)

/** What a home page shows: the main page (widgets and the essential apps) or an extra grid of widgets. */
enum class PageKind { APPS, WIDGETS }

data class HomePage(val id: String, val kind: PageKind)

/** The home pages from left to right, and [mainId], the one the home button goes back to. */
data class HomePages(val pages: List<HomePage>, val mainId: String) {
    val mainIndex: Int get() = pages.indexOfFirst { it.id == mainId }.coerceAtLeast(0)
}

const val FIRST_WIDGET_PAGE = "widgets_1"
const val APPS_PAGE = "apps"
val DEFAULT_HOME_PAGES = HomePages(
    listOf(HomePage(APPS_PAGE, PageKind.APPS), HomePage(FIRST_WIDGET_PAGE, PageKind.WIDGETS)),
    mainId = APPS_PAGE,
)

class SettingsRepository(context: Context) {
    private val context: Context = context.applicationContext ?: context
    // Schedules from before the blocks existed; read once as the first focus windows.
    private val spacesKey = stringPreferencesKey("spaces")
    private val hiddenSectionsKey = stringSetPreferencesKey("hidden_sections")
    private val vaultLockKey = intPreferencesKey("vault_lock_seconds")
    private val blockRulesKey = stringPreferencesKey("block_rules")
    private val focusWindowsKey = stringPreferencesKey("focus_windows")
    private val passUntilKey = longPreferencesKey("block_pass_until")
    private val looseChangesKey = stringPreferencesKey("block_changes")
    private val limitDailyKey = intPreferencesKey("limit_daily_minutes")
    private val limitSessionKey = intPreferencesKey("limit_session_minutes")
    private val limitRestKey = intPreferencesKey("limit_rest_minutes")
    private val sectionOrderKey = stringPreferencesKey("section_order")
    private val appCategoriesKey = stringPreferencesKey("app_categories")
    private val appCategoryMapKey = stringPreferencesKey("app_category_map")
    private val appDistractionMapKey = stringPreferencesKey("app_distraction_map")
    private val worldZonesKey = stringPreferencesKey("world_zones")
    private val hapticsKey = booleanPreferencesKey("haptics")
    // Single-page layout from before home pages existed; read once as the first widget page.
    private val widgetLayoutKey = stringPreferencesKey("widget_layout")
    private val widgetLayoutsKey = stringPreferencesKey("widget_layouts")
    private val homePagesKey = stringPreferencesKey("home_pages")
    private val homeMainKey = stringPreferencesKey("home_main")

    /** Which apps are kept away, when, and for how long. */
    val blockConfig = context.settings.data.map { prefs -> readBlockConfig(prefs) }

    private fun readBlockConfig(prefs: Preferences): BlockConfig {
        val limit = UsageLimit()
        return BlockConfig(
            rules = decodeStringMap(prefs[blockRulesKey]).mapNotNull { (pkg, type) ->
                runCatching { pkg to BlockType.valueOf(type) }.getOrNull()
            }.toMap(),
            windows = prefs[focusWindowsKey]?.let(::decodeWindows) ?: prefs[spacesKey]?.let(::windowsFromSpaces) ?: DEFAULT_WINDOWS,
            limit = UsageLimit(
                dailyMinutes = (prefs[limitDailyKey] ?: limit.dailyMinutes).coerceAtMost(MAX_DAILY_MINUTES),
                sessionMinutes = prefs[limitSessionKey] ?: limit.sessionMinutes,
                restMinutes = prefs[limitRestKey] ?: limit.restMinutes,
            ),
        )
    }

    private fun decodeWindows(text: String): List<FocusWindow> = text.split(';').mapNotNull { row ->
        runCatching {
            val p = row.split('~')
            FocusWindow(decode(p[0]), LocalTime.parse(p[1]), LocalTime.parse(p[2]), p[3].map { DayOfWeek.of(it.digitToInt()) }.toSet(), p[4] == "1")
        }.getOrNull()
    }

    /** The old spaces that kept entertainment out are the hours to focus. */
    private fun windowsFromSpaces(text: String): List<FocusWindow>? = text.split(';').mapNotNull { row ->
        runCatching {
            val p = row.split('~')
            if ("ENTERTAINMENT" in p[3].split(',')) null else FocusWindow(decode(p[0]), LocalTime.parse(p[1]), LocalTime.parse(p[2]))
        }.getOrNull()
    }.takeIf { it.isNotEmpty() }

    /** When the blocks were loosened, in epoch milliseconds. */
    val blockChanges = context.settings.data.map { prefs -> readChanges(prefs) }
    private fun readChanges(prefs: Preferences) = prefs[looseChangesKey].orEmpty().split(',').mapNotNull(String::toLongOrNull)

    /** Counts one more change, or returns false when the week's are used up. */
    private fun spendChange(prefs: MutablePreferences): Boolean {
        val now = TrustedClock.millis()
        val recent = recentChanges(readChanges(prefs), now)
        if (recent.size >= CHANGES_PER_WEEK) return false
        prefs[looseChangesKey] = (recent + now).joinToString(",")
        return true
    }

    /** Until when the phone screen that turns the block off may be used, in epoch milliseconds. */
    val passUntil = context.settings.data.map { it[passUntilKey] ?: 0L }

    /** Spends a change to open that screen for a while; false when none are left. */
    suspend fun openPass(): Boolean {
        var opened = false
        context.settings.edit { prefs ->
            opened = spendChange(prefs)
            if (opened) prefs[passUntilKey] = TrustedClock.millis() + PASS_MS
        }
        return opened
    }

    /** Saves the blocks. Loosening them spends one of the week's changes; with none left, nothing is saved. */
    suspend fun updateBlockConfig(change: (BlockConfig) -> BlockConfig) {
        context.settings.edit { prefs ->
            val current = readBlockConfig(prefs)
            val value = change(current)
            if (current.loosenedBy(value) && !spendChange(prefs)) return@edit
            prefs[blockRulesKey] = encodeStringMap(value.rules.mapValues { it.value.name })
            prefs[focusWindowsKey] = value.windows.joinToString(";") { w ->
                "${encode(w.name)}~${w.start}~${w.end}~${w.days.joinToString("") { it.value.toString() }}~${if (w.enabled) "1" else "0"}"
            }
            prefs[limitDailyKey] = value.limit.dailyMinutes
            prefs[limitSessionKey] = value.limit.sessionMinutes
            prefs[limitRestKey] = value.limit.restMinutes
        }
    }

    /** User-defined app categories in display order; always includes "all" ("Todas"). */
    val appCategories = context.settings.data.map { prefs -> readAppCategories(prefs) }

    /** Per-app category assignment (`packageName -> categoryId`). */
    val appCategoryMap = context.settings.data.map { prefs -> decodeStringMap(prefs[appCategoryMapKey]) }

    /** Per-app distraction override (`packageName -> isDistraction`) saved before the block types; only read. */
    val appDistractionMap = context.settings.data.map { prefs ->
        decodeStringMap(prefs[appDistractionMapKey]).mapValues { (_, v) -> v == "1" || v.equals("true", ignoreCase = true) }
    }


    val homePages = context.settings.data.map { prefs ->
        val pages = prefs[homePagesKey]?.split(',')?.mapNotNull { entry ->
            val (id, kind) = entry.split(':').takeIf { it.size == 2 } ?: return@mapNotNull null
            runCatching { HomePage(id, PageKind.valueOf(kind)) }.getOrNull()
        }?.takeIf { pages -> pages.any { it.kind == PageKind.APPS } } ?: DEFAULT_HOME_PAGES.pages
        val main = prefs[homeMainKey]?.takeIf { id -> pages.any { it.id == id } } ?: DEFAULT_HOME_PAGES.mainId
        HomePages(pages, main)
    }

    /** Widget stacks of every page that has widgets, by page id. A page with no entry is empty, except Apps, which starts with the clock. */
    val widgetLayouts = context.settings.data.map { prefs ->
        val saved = prefs[widgetLayoutsKey]
        val layouts = if (saved == null) {
            mapOf(FIRST_WIDGET_PAGE to decodeWidgetLayout(prefs[widgetLayoutKey]))
        } else {
            saved.split('|').filter(String::isNotBlank).associate { line ->
                val pageId = decode(line.substringBefore('='))
                pageId to decodeStacks(line.substringAfter('=', ""))
            }
        }
        if (APPS_PAGE in layouts) layouts else layouts + (APPS_PAGE to APPS_DEFAULT_LAYOUT)
    }

    val launcherSettings = context.settings.data.map { prefs ->
        val default = LauncherSettings()
        LauncherSettings(
            worldZones = prefs[worldZonesKey]?.split(',')?.filter(String::isNotBlank) ?: default.worldZones,
            haptics = prefs[hapticsKey] ?: default.haptics,
            vaultLockSeconds = prefs[vaultLockKey] ?: default.vaultLockSeconds,
        )
    }

    private fun readAppCategories(prefs: Preferences): List<AppCategory> {
        val raw = prefs[appCategoriesKey]
        if (!raw.isNullOrBlank()) {
            val decoded = raw.split('|').mapNotNull { row ->
                val p = row.split('~')
                if (p.size < 4) null
                else runCatching {
                    AppCategory(
                        id = decode(p[0]),
                        name = decode(p[1]),
                        isDistraction = p[2] == "1" || p[2].equals("true", ignoreCase = true),
                        visible = p[3] == "1" || p[3].equals("true", ignoreCase = true),
                    )
                }.getOrNull()
            }.distinctBy { it.id }
            if (decoded.isNotEmpty()) {
                return if (decoded.any { it.id == "all" }) decoded else decoded + AppCategory("all", "Todas", isDistraction = false, visible = true)
            }
        }
        // Migrate from legacy hiddenSections / sectionOrder if present
        val legacyHidden = prefs[hiddenSectionsKey].orEmpty()
        val legacyOrder = prefs[sectionOrderKey]?.split(',')?.filter(String::isNotBlank).orEmpty()
        val byId = DEFAULT_APP_CATEGORIES.associateBy { it.id }
        val orderedIds = if (legacyOrder.isEmpty()) {
            DEFAULT_APP_CATEGORIES.map { it.id }
        } else {
            val base = legacyOrder.filter { it in byId }.distinct().toMutableList()
            // Insert "school" right after "apps" (or at start) when migrating from legacy 4-tab order
            if ("school" !in base) {
                val appsIdx = base.indexOf("apps")
                base.add(if (appsIdx >= 0) appsIdx + 1 else 0, "school")
            }
            DEFAULT_APP_CATEGORIES.map { it.id }.forEach { if (it !in base) base.add(it) }
            base
        }
        return orderedIds.mapNotNull { id ->
            byId[id]?.copy(visible = id !in legacyHidden)
        }
    }

    private fun encodeAppCategories(categories: List<AppCategory>): String {
        val normalized = if (categories.any { it.id == "all" }) categories else categories + AppCategory("all", "Todas", isDistraction = false, visible = true)
        return normalized.joinToString("|") { cat ->
            "${encode(cat.id)}~${encode(cat.name)}~${if (cat.isDistraction) "1" else "0"}~${if (cat.visible) "1" else "0"}"
        }
    }

    private fun decodeStringMap(text: String?): Map<String, String> = text.orEmpty().split('|').mapNotNull { pair ->
        val (k, v) = pair.split('=').takeIf { it.size == 2 }?.let { runCatching { decode(it[0]) to decode(it[1]) }.getOrNull() } ?: return@mapNotNull null
        if (k.isBlank()) null else k to v
    }.toMap()

    private fun encodeStringMap(map: Map<String, String>): String =
        map.entries.joinToString("|") { "${encode(it.key)}=${encode(it.value)}" }

    private fun encode(value: String) = Base64.getUrlEncoder().withoutPadding().encodeToString(value.toByteArray(Charsets.UTF_8))
    private fun decode(value: String) = String(Base64.getUrlDecoder().decode(value), Charsets.UTF_8)

    suspend fun setAppCategories(categories: List<AppCategory>) {
        context.settings.edit { prefs ->
            prefs[appCategoriesKey] = encodeAppCategories(categories)
        }
    }

    suspend fun setAppCategory(packageName: String, categoryId: String) {
        context.settings.edit { prefs ->
            val map = decodeStringMap(prefs[appCategoryMapKey]).toMutableMap()
            map[packageName] = categoryId
            prefs[appCategoryMapKey] = encodeStringMap(map)
            // Moving an app to a category clears any per-app override so it inherits the category's distraction rule.
            val dist = decodeStringMap(prefs[appDistractionMapKey]).toMutableMap()
            if (dist.remove(packageName) != null) {
                prefs[appDistractionMapKey] = encodeStringMap(dist)
            }
        }
    }

    suspend fun setCategoryApps(categoryId: String, selectedPackages: Set<String>, currentCategoryByPackage: Map<String, String>) {
        context.settings.edit { prefs ->
            val map = decodeStringMap(prefs[appCategoryMapKey]).toMutableMap()
            val dist = decodeStringMap(prefs[appDistractionMapKey]).toMutableMap()
            currentCategoryByPackage.forEach { (pkg, currentCat) ->
                when {
                    pkg in selectedPackages && currentCat != categoryId -> {
                        map[pkg] = categoryId
                        dist.remove(pkg)
                    }
                    pkg !in selectedPackages && currentCat == categoryId -> {
                        map[pkg] = "all"
                        dist.remove(pkg)
                    }
                }
            }
            selectedPackages.forEach { pkg ->
                if (map[pkg] != categoryId) {
                    map[pkg] = categoryId
                    dist.remove(pkg)
                }
            }
            prefs[appCategoryMapKey] = encodeStringMap(map)
            prefs[appDistractionMapKey] = encodeStringMap(dist)
        }
    }

    suspend fun deleteAppCategory(categoryId: String) {
        if (categoryId == "all") return
        context.settings.edit { prefs ->
            val current = readAppCategories(prefs).filterNot { it.id == categoryId }
            prefs[appCategoriesKey] = encodeAppCategories(current)
            val map = decodeStringMap(prefs[appCategoryMapKey]).filterValues { it != categoryId }
            prefs[appCategoryMapKey] = encodeStringMap(map)
        }
    }

    private fun encodeWidgetLayout(layout: List<WidgetStackConfig>): String {
        return layout.joinToString(";") { stack ->
            "${encode(stack.id)}~${stack.span}~${stack.widgetIds.joinToString(",") { encode(it) }}~${stack.col}~${stack.row}~${stack.w}~${stack.h}~${stack.bgAlpha}"
        }
    }

    private fun decodeWidgetLayout(encoded: String?): List<WidgetStackConfig> =
        decodeStacks(encoded.orEmpty()).takeIf { it.isNotEmpty() } ?: DEFAULT_WIDGET_LAYOUT.placed()

    private fun decodeStacks(encoded: String): List<WidgetStackConfig> {
        if (encoded.isBlank()) return emptyList()
        return runCatching {
            encoded.split(';').mapNotNull { row ->
                val p = row.split('~')
                if (p.size < 3) null
                else {
                    val id = decode(p[0])
                    val span = p[1].toIntOrNull() ?: 1
                    val widgets = p[2].split(',').filter(String::isNotBlank).map { decode(it) }.filter { it in WIDGET_IDS }
                    // Widgets this version does not have are left out; a stack with none left disappears.
                    // Grid position, size and opacity; missing in layouts saved before.
                    val grid = p.drop(3).map { it.toIntOrNull() }
                    val alpha = p.getOrNull(7)?.toFloatOrNull() ?: defaultBgAlpha(widgets)
                    if (widgets.isEmpty()) null
                    else {
                        val stack = WidgetStackConfig(id, widgets, span, grid.getOrNull(0) ?: -1, grid.getOrNull(1) ?: -1, grid.getOrNull(2) ?: 0, grid.getOrNull(3) ?: 0, alpha)
                        // What is left of an old stack may not fit its size: it gets placed again.
                        if (stack.isPlaced && stack.size !in stack.allowedSizes()) stack.copy(col = -1, row = -1, w = 0, h = 0) else stack
                    }
                }
            }.placed()
        }.getOrNull().orEmpty()
    }

    suspend fun setWidgetLayouts(layouts: Map<String, List<WidgetStackConfig>>) {
        context.settings.edit { prefs ->
            // One "<pageId>=<stacks>" entry per page; '|' never appears in Base64url ids or stack encoding.
            prefs[widgetLayoutsKey] = layouts.entries.joinToString("|") { (pageId, stacks) -> "${encode(pageId)}=${encodeWidgetLayout(stacks)}" }
        }
    }

    suspend fun setHomePages(value: HomePages) {
        context.settings.edit { prefs ->
            prefs[homePagesKey] = value.pages.joinToString(",") { "${it.id}:${it.kind.name}" }
            prefs[homeMainKey] = value.mainId
        }
    }

    suspend fun setSectionVisible(section: String, visible: Boolean) {
        context.settings.edit { prefs ->
            val updated = readAppCategories(prefs).map { if (it.id == section) it.copy(visible = visible) else it }
            prefs[appCategoriesKey] = encodeAppCategories(updated)
        }
    }

    suspend fun moveSection(section: String, delta: Int) {
        context.settings.edit { prefs ->
            val list = readAppCategories(prefs).toMutableList()
            val from = list.indexOfFirst { it.id == section }
            val to = from + delta
            if (from < 0 || to !in list.indices) return@edit
            list.add(to, list.removeAt(from))
            prefs[appCategoriesKey] = encodeAppCategories(list)
        }
    }

    suspend fun setLauncherSettings(value: LauncherSettings) {
        context.settings.edit {
            it[worldZonesKey] = value.worldZones.joinToString(",")
            it[hapticsKey] = value.haptics
            it[vaultLockKey] = value.vaultLockSeconds
        }
    }
}
