package com.adrian.minimallauncher.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adrian.minimallauncher.data.ALL_APPS
import com.adrian.minimallauncher.data.AppCategory
import com.adrian.minimallauncher.data.BlockState
import com.adrian.minimallauncher.data.BlockType
import com.adrian.minimallauncher.data.HOME_APPS
import com.adrian.minimallauncher.data.LauncherApp
import com.adrian.minimallauncher.data.NEVER_BLOCKED
import com.adrian.minimallauncher.feature.CardFill
import com.adrian.minimallauncher.feature.CardLine
import com.adrian.minimallauncher.feature.LauncherAccent
import com.adrian.minimallauncher.feature.ModuleChip
import com.adrian.minimallauncher.feature.SearchField
import com.adrian.minimallauncher.feature.SmallLabel
import com.adrian.minimallauncher.feature.StatusDot
import com.adrian.minimallauncher.ui.components.AppList
import com.adrian.minimallauncher.ui.components.StrokeState
import com.adrian.minimallauncher.ui.components.appItemHeight
import java.util.Locale
import kotlinx.coroutines.launch

private val spanish = Locale.forLanguageTag("es")

@Composable
fun AppsPage(
    /** Every app; the bank ones are left out, they live in Bancos. */
    allApps: List<LauncherApp>,
    categories: List<AppCategory>,
    blockStates: Map<String, BlockState>,
    onOpenApp: (String) -> Unit,
    onSetAppCategory: (packageName: String, categoryId: String) -> Unit,
    onSetOnHome: (packageName: String, onHome: Boolean) -> Unit,
    onSetAppBlock: (packageName: String, BlockType) -> Unit,
    onAddCategory: (name: String, isDistraction: Boolean) -> String,
    onRenameCategory: (id: String, name: String) -> Unit,
    onSetCategoryIcon: (id: String, icon: String) -> Unit,
    onSetCategoryDistraction: (id: String, isDistraction: Boolean) -> Unit,
    onSetCategoryVisible: (id: String, visible: Boolean) -> Unit,
    onMoveCategory: (id: String, delta: Int) -> Unit,
    onDeleteCategory: (id: String) -> Unit,
    onClose: () -> Unit,
    drawer: AppsDrawerState,
    modifier: Modifier = Modifier,
) {
    val apps = remember(allApps) { allApps.filterNot { it.isVault } }
    // The section being looked at; null is the grid with all of them.
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    var query by rememberSaveable { mutableStateOf("") }
    var editing by rememberSaveable { mutableStateOf(false) }
    var editingAppPkg by rememberSaveable { mutableStateOf<String?>(null) }

    val haptics = LocalHapticFeedback.current
    val categoryById = remember(categories) { categories.associateBy { it.id } }
    // Groups with no apps only show up while editing.
    val shownCategories = remember(categories, editing, apps) {
        val used = apps.mapTo(mutableSetOf(HOME_APPS, ALL_APPS)) { it.categoryId }
        if (editing) categories else categories.filter { it.visible && it.id in used }.ifEmpty { categories }
    }
    val currentCategory = shownCategories.firstOrNull { it.id == open }
    val current = currentCategory?.id

    val searching = query.isNotBlank()
    val appsIn: (String) -> List<LauncherApp> = { id ->
        apps.filter { it.isIn(id) && blockStates[it.packageName]?.unlisted != true }.sortedBy { it.label.lowercase() }
    }
    // Searching also finds the hidden apps, but not the ones blocked by the schedule.
    val found = remember(apps, blockStates, query) {
        apps.filter { it.label.contains(query.trim(), ignoreCase = true) && blockStates[it.packageName] !is BlockState.OutOfSchedule }
            .sortedBy { it.label.lowercase() }
    }
    val isLocked: (LauncherApp) -> Boolean = { blockStates[it.packageName]?.blocks == true }

    val editListState = rememberLazyListState()
    // Pulling down from the top of the list takes the drawer down with the finger.
    val latestEditing by rememberUpdatedState(editing || editingAppPkg != null)
    val pullClose = remember(drawer) { DrawerPull(drawer, upward = false) { !latestEditing } }

    BackHandler {
        when {
            editingAppPkg != null -> editingAppPkg = null
            editing -> editing = false
            query.isNotEmpty() -> query = ""
            current != null -> open = null
            else -> onClose()
        }
    }

    val normal = MaterialTheme.colorScheme.onSurface
    val dimmed = MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier
            .fillMaxSize()
            .nestedScroll(pullClose)
            .imePadding(),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top bar: magnifying glass search + standard pencil/done icon
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SearchField(
                    hint = "Buscar apps",
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.weight(1f),
                )
                RoundActionIcon(
                    icon = if (editing) "listo" else "lapiz",
                    description = if (editing) "Listo" else "Editar",
                    color = if (editing) LauncherAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                    onClick = {
                        // Editing what was searched: the results are any app, not one section's.
                        if (!editing && searching && open == null) open = ALL_APPS
                        editing = !editing
                    },
                )
            }

            // What a list of apps looks like, in a section or in the search results.
            val appList: @Composable (List<LauncherApp>, Boolean) -> Unit = { listed, alphabet ->
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    AppList(
                        apps = listed,
                        visibleRows = (maxHeight / appItemHeight()).toInt().coerceAtLeast(3),
                        onClick = { onOpenApp(it.packageName) },
                        colorFor = { app -> if (isLocked(app)) dimmed else normal },
                        lockedFor = isLocked,
                        onLongClick = { app ->
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            editingAppPkg = app.packageName
                        },
                        alphabetIndex = alphabet,
                    )
                }
            }

            if (!editing && searching) {
                Box(Modifier.weight(1f).fillMaxWidth()) { appList(found, false) }
            } else if (currentCategory == null) {
                SectionGrid(
                    sections = shownCategories,
                    hasApps = { id -> apps.any { it.isIn(id) && blockStates[it.packageName]?.unlisted != true } },
                    onOpen = { open = it },
                    onLongPress = { id ->
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        open = id
                        editing = true
                    },
                    onAdd = if (editing) ({ open = onAddCategory("Grupo", false) }) else null,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            } else if (!editing) {
                SectionPages(
                    sections = shownCategories,
                    current = currentCategory.id,
                    onCurrent = { open = it },
                    modifier = Modifier.weight(1f),
                ) { id -> appList(remember(apps, blockStates, id) { appsIn(id) }, id == ALL_APPS) }
            } else {
                SectionStrip(shownCategories, currentCategory.id, { open = it })
                // In-place editor for the selected category and apps
                if (currentCategory.id != ALL_APPS) {
                    val catIndex = categories.indexOfFirst { it.id == currentCategory.id }
                    var draftName by remember(currentCategory.id, currentCategory.name) { mutableStateOf(currentCategory.name) }
                    var choosingIcon by remember(currentCategory.id) { mutableStateOf(false) }
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(CardFill)
                            .border(1.dp, CardLine, RoundedCornerShape(16.dp))
                            .padding(horizontal = 6.dp, vertical = 6.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            RoundActionIcon(
                                icon = currentCategory.icon,
                                description = "Cambiar icono",
                                color = MaterialTheme.colorScheme.onSurface,
                                onClick = { choosingIcon = !choosingIcon },
                            )
                            BasicTextField(
                                value = draftName,
                                onValueChange = {
                                    draftName = it.take(24)
                                    if (draftName.isNotBlank()) onRenameCategory(currentCategory.id, draftName)
                                },
                                modifier = Modifier.weight(1f),
                                singleLine = true,
                                textStyle = MaterialTheme.typography.titleMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                                cursorBrush = SolidColor(LauncherAccent),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        if (draftName.isNotBlank()) onRenameCategory(currentCategory.id, draftName)
                                    },
                                ),
                            )
                        }
                        Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly, Alignment.CenterVertically) {
                            if (catIndex > 0) {
                                Text(
                                    "←",
                                    Modifier
                                        .clip(CircleShape)
                                        .clickable(role = Role.Button) { onMoveCategory(currentCategory.id, -1) }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (catIndex in 0 until categories.lastIndex) {
                                Text(
                                    "→",
                                    Modifier
                                        .clip(CircleShape)
                                        .clickable(role = Role.Button) { onMoveCategory(currentCategory.id, 1) }
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            RoundActionIcon(
                                icon = if (currentCategory.visible) "ojo" else "ojo_off",
                                description = "Mostrar u ocultar",
                                state = if (currentCategory.visible) StrokeState.DONE else StrokeState.OFF,
                                onClick = { onSetCategoryVisible(currentCategory.id, !currentCategory.visible) },
                            )
                            if (currentCategory.id != HOME_APPS) {
                                RoundActionIcon(
                                    icon = if (currentCategory.isDistraction) "candado" else "candado_abierto",
                                    description = "Ocultar en horario",
                                    state = if (currentCategory.isDistraction) StrokeState.NOW else StrokeState.OFF,
                                    onClick = { onSetCategoryDistraction(currentCategory.id, !currentCategory.isDistraction) },
                                )
                                RoundActionIcon(
                                    icon = "papelera",
                                    description = "Eliminar categoría",
                                    onClick = {
                                        onDeleteCategory(currentCategory.id)
                                        open = null
                                    },
                                )
                            }
                        }
                    }
                    if (choosingIcon) {
                        IconChoices(SECTION_ICONS, { it == currentCategory.icon }, { onSetCategoryIcon(currentCategory.id, it) }, Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState()))
                    }
                }

                val section = currentCategory.id
                val editableApps = remember(apps, query, section) {
                    val filtered = if (query.isBlank()) apps else apps.filter {
                        it.label.contains(query.trim(), ignoreCase = true)
                    }
                    if (section == ALL_APPS) {
                        filtered.sortedBy { it.label.lowercase() }
                    } else {
                        filtered.sortedWith(
                            compareByDescending<LauncherApp> { it.isIn(section) }
                                .thenBy { it.label.lowercase() },
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    state = editListState,
                ) {
                    items(editableApps, key = { it.packageName }) { app ->
                        val inCurrent = section != ALL_APPS && app.isIn(section)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable {
                                    if (section == ALL_APPS) {
                                        editingAppPkg = app.packageName
                                    } else if (section == HOME_APPS) {
                                        onSetOnHome(app.packageName, !app.onHome)
                                    } else {
                                        val targetCat = if (inCurrent) ALL_APPS else section
                                        onSetAppCategory(app.packageName, targetCat)
                                    }
                                }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            if (section != ALL_APPS) {
                                StatusDot(filled = inCurrent, next = false, size = 14.dp)
                            }
                            Text(
                                app.label,
                                Modifier.weight(1f),
                                color = if (section == ALL_APPS || inCurrent) normal else dimmed,
                                style = MaterialTheme.typography.headlineSmall.copy(fontSize = 20.sp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (section == ALL_APPS) {
                                val catName = categoryById[app.categoryId]?.name?.uppercase(spanish) ?: "TODAS"
                                SmallLabel(
                                    catName,
                                    Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .border(1.dp, CardLine, RoundedCornerShape(10.dp))
                                        .clickable { editingAppPkg = app.packageName }
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                            RoundActionIcon(
                                icon = if (app.block != BlockType.NONE) "candado" else "candado_abierto",
                                description = "Bloqueo de ${app.label}",
                                state = if (app.block != BlockType.NONE) StrokeState.NOW else StrokeState.OFF,
                                onClick = { editingAppPkg = app.packageName },
                            )
                        }
                    }
                }
            }
        }

        // Minimal single-app category & lock sheet on long-press (zero explanatory grey text)
        val editingApp = editingAppPkg?.let { pkg -> apps.firstOrNull { it.packageName == pkg } }
        if (editingApp != null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.72f))
                    .clickable { editingAppPkg = null },
                contentAlignment = Alignment.BottomCenter,
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clickable(enabled = false, onClick = {}),
                ) {
                    AppCategorySheet(
                        app = editingApp,
                        categories = categories,
                        onSelectCategory = { catId ->
                            if (catId == HOME_APPS) {
                                onSetOnHome(editingApp.packageName, !editingApp.onHome)
                            } else {
                                onSetAppCategory(editingApp.packageName, catId)
                            }
                        },
                        onSelectBlock = { type -> onSetAppBlock(editingApp.packageName, type) },
                        onClose = { editingAppPkg = null },
                    )
                }
            }
        }
    }
}

private fun LauncherApp.isIn(tab: String) = when (tab) {
    ALL_APPS -> true
    HOME_APPS -> onHome
    else -> categoryId == tab
}

@Composable
private fun RoundActionIcon(
    icon: String,
    description: String,
    state: StrokeState = StrokeState.DONE,
    color: Color? = null,
    onClick: () -> Unit,
) {
    com.adrian.minimallauncher.feature.AppIconAction(icon, description, onClick, color = color ?: MaterialTheme.colorScheme.onSurfaceVariant, state = state)
}

/** The apps of each section, a swipe apart, under the row of section icons. */
@Composable
private fun SectionPages(
    sections: List<AppCategory>,
    current: String,
    onCurrent: (String) -> Unit,
    modifier: Modifier = Modifier,
    apps: @Composable (String) -> Unit,
) {
    val pager = rememberPagerState(sections.indexOfFirst { it.id == current }.coerceAtLeast(0)) { sections.size }
    val scope = rememberCoroutineScope()
    val latestSections by rememberUpdatedState(sections)
    val latestOnCurrent by rememberUpdatedState(onCurrent)
    LaunchedEffect(pager) {
        snapshotFlow { pager.currentPage }.collect { page -> latestSections.getOrNull(page)?.let { latestOnCurrent(it.id) } }
    }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionStrip(sections, current, { id -> scope.launch { pager.animateScrollToPage(sections.indexOfFirst { it.id == id }) } })
        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), pageSpacing = 24.dp, key = { sections[it].id }) { page ->
            val section = sections[page]
            Column(
                // Short lists leave room below: pulling down there closes the drawer too.
                Modifier.fillMaxSize().scrollable(rememberScrollableState { 0f }, Orientation.Vertical),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(section.name, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurface)
                Box(Modifier.weight(1f).fillMaxWidth()) { apps(section.id) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppCategorySheet(
    app: LauncherApp,
    categories: List<AppCategory>,
    onSelectCategory: (String) -> Unit,
    onSelectBlock: (BlockType) -> Unit,
    onClose: () -> Unit,
) {
    val shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(CardFill)
            .border(1.dp, CardLine, shape)
            .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                app.label,
                Modifier.weight(1f),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            RoundActionIcon(
                icon = "listo",
                description = "Listo",
                color = LauncherAccent,
                onClick = onClose,
            )
        }

        // The name says which group is chosen; the icons alone could be mistaken.
        SmallLabel((categories.firstOrNull { it.id == app.categoryId }?.name ?: "Sin grupo").uppercase(spanish))
        IconChoices(
            options = categories.map { IconChoice(it.id, it.icon, it.name) },
            isSelected = { id -> if (id == HOME_APPS) app.onHome else app.categoryId == id },
            onSelect = onSelectCategory,
        )
        if (app.packageName !in NEVER_BLOCKED) {
            SmallLabel("BLOQUEO")
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                BLOCK_LABELS.forEach { (type, label) ->
                    ModuleChip(label.uppercase(spanish), selected = app.block == type, onClick = { onSelectBlock(type) })
                }
            }
        }
    }
}
