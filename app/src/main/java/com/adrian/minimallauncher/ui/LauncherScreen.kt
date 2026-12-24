package com.adrian.minimallauncher.ui

import android.content.Intent
import android.provider.AlarmClock
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.FragmentActivity
import com.adrian.minimallauncher.SystemWidgets
import com.adrian.minimallauncher.data.PageKind
import com.adrian.minimallauncher.data.firstFreeSpot
import com.adrian.minimallauncher.data.offeredProvider
import com.adrian.minimallauncher.data.withHomeApps
import com.adrian.minimallauncher.feature.vault.VaultScreen
import com.adrian.minimallauncher.feature.vault.unlockVault
import com.adrian.minimallauncher.ui.components.LocalReactions
import com.adrian.minimallauncher.ui.components.rememberReactions
import com.adrian.minimallauncher.ui.theme.LauncherTheme
import com.adrian.minimallauncher.viewmodel.LauncherViewModel

@Composable
fun LauncherScreen(viewModel: LauncherViewModel) {
    val apps by viewModel.apps.collectAsState()
    val appCategories by viewModel.appCategories.collectAsState()
    val now by viewModel.currentTime.collectAsState()
    val blockConfig by viewModel.blockConfig.collectAsState()
    val blockChanges by viewModel.blockChanges.collectAsState()
    val passUntil by viewModel.passUntil.collectAsState()
    val blockStates by viewModel.blockStates.collectAsState()
    val homePages by viewModel.homePages.collectAsState()
    val widgetLayouts by viewModel.widgetLayouts.collectAsState()
    val settings by viewModel.launcherSettings.collectAsState()
    var showSettings by remember { mutableStateOf(false) }
    // The world clock's cities: asked right after placing the widget, and opened by tapping it.
    var showCities by remember { mutableStateOf(false) }
    val drawer = rememberAppsDrawerState()
    // Bancos, once the fingerprint or PIN is confirmed.
    var showVault by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val homeData = HomeData(settings, blockStates, remember(apps) { apps.filter { it.isVault }.map { it.packageName }.toSet() }, viewModel::openApp)
    // Counts the apps hidden right now too, so the widgets around them stay put when they come back.
    val homeAppsRows = homeAppsRows(apps.count { it.onHome })
    // What tapping a widget opens. Alarms belong to the phone's clock app.
    val openWidget: (String) -> Unit = { id ->
        when (id) {
            "alarms" -> runCatching { context.startActivity(Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            "world" -> showCities = true
            "vault" -> (context as? FragmentActivity)?.let { activity -> unlockVault(activity) { showVault = true } }
        }
    }

    LauncherTheme {
        // Vibration and other feedback for actions, on unless turned off in Configuración.
        CompositionLocalProvider(LocalReactions provides rememberReactions(settings.haptics)) {
            val saveBlocks = rememberBlockSave(blockConfig, blockChanges, viewModel::saveBlocks)
            val screenModifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .safeDrawingPadding()

            LaunchedEffect(Unit) {
                viewModel.homePressed.collect {
                    drawer.snapClosed()
                    showSettings = false
                    showCities = false
                    showVault = false
                }
            }

            Box(Modifier.fillMaxSize().onSizeChanged { drawer.heightPx = (it.height * DRAWER_TRAVEL).coerceAtLeast(1f) }.drawerBackdrop(drawer)) {
            HomePagesHost(
                pages = homePages,
                layouts = widgetLayouts,
                homePressed = viewModel.homePressed,
                data = homeData,
                now = now,
                onAddPage = viewModel::addPage,
                onDeletePage = viewModel::deletePage,
                onSetMain = viewModel::setMainPage,
                onAddWidget = { pageId, widgetId, stackId, size, dropped ->
                    val appsRows = if (homePages.pages.any { it.id == pageId && it.kind == PageKind.APPS }) homeAppsRows else 0
                    val at = dropped ?: widgetLayouts[pageId].orEmpty().withHomeApps(appsRows).firstFreeSpot(size.w, size.h)
                    if (offeredProvider(widgetId) != null) {
                        // Android asks for permission first; it is placed once it says yes.
                        (context as? FragmentActivity)?.let { activity ->
                            SystemWidgets.add(activity, widgetId) { id ->
                                if (stackId != null) viewModel.addWidgetToStack(pageId, stackId, id)
                                else viewModel.addWidgetAsNewStack(pageId, id, size.w, size.h, at)
                            }
                        }
                    } else if (stackId != null) viewModel.addWidgetToStack(pageId, stackId, widgetId)
                    else viewModel.addWidgetAsNewStack(pageId, widgetId, size.w, size.h, at)
                    if (widgetId == "world") showCities = true
                },
                onSettings = { showSettings = true },
                drawer = drawer,
                overlayOpen = drawer.visible || showCities || showSettings || showVault,
            ) { page, pageScope ->
                HomeGrid(
                    now = now,
                    data = homeData,
                    widgetLayout = widgetLayouts[page.id].orEmpty(),
                    editMode = pageScope.editMode,
                    onOpenModule = openWidget,
                    onMove = { stackId, col, row -> viewModel.moveStackTo(page.id, stackId, col, row) },
                    onResize = { stackId, w, h -> viewModel.resizeStack(page.id, stackId, w, h) },
                    onMerge = { draggedId, targetId -> viewModel.mergeStacks(page.id, draggedId, targetId) },
                    onRemoveWidget = { stackId, widgetId -> viewModel.removeWidgetFromStack(page.id, stackId, widgetId) },
                    onRemoveStack = { stackId -> viewModel.removeStack(page.id, stackId) },
                    onAddToStack = { stackId -> pageScope.openCatalog(stackId) },
                    onSetAlpha = { stackId, alpha -> viewModel.setWidgetAlpha(page.id, stackId, alpha) },
                    modifier = screenModifier,
                    essentialApps = if (page.kind == PageKind.APPS) {
                        apps.filter { it.onHome && blockStates[it.packageName]?.unlisted != true }.sortedBy { it.label.lowercase() }
                    } else {
                        emptyList()
                    },
                    homeAppsRows = if (page.kind == PageKind.APPS) homeAppsRows else 0,
                    isLocked = { blockStates[it.packageName]?.blocks == true },
                    onOpenApp = viewModel::openApp,
                )
            }
            }

            // Swallows touches so nothing reaches the home pages under an open screen.
            val overlay = Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { } }

            // Swipe-up App Drawer: follows the finger, over the home blurred and dimmed as the exercise sheets.
            if (drawer.visible) {
                Box(
                    overlay
                        .graphicsLayer { alpha = drawer.value }
                        .background(Color.Black.copy(alpha = DRAWER_DIM)),
                ) {
                    AppsPage(
                        allApps = apps,
                        categories = appCategories,
                        blockStates = blockStates,
                        onOpenApp = viewModel::openApp,
                        onSetAppCategory = viewModel::setAppCategory,
                        onSetOnHome = viewModel::setOnHome,
                        onSetAppBlock = { pkg, type -> saveBlocks(blockConfig.copy(rules = blockConfig.rules + (pkg to type))) },
                        onAddCategory = viewModel::addAppCategory,
                        onRenameCategory = viewModel::renameAppCategory,
                        onSetCategoryIcon = viewModel::setAppCategoryIcon,
                        onSetCategoryDistraction = viewModel::setAppCategoryDistraction,
                        onSetCategoryVisible = viewModel::setSectionVisible,
                        onMoveCategory = viewModel::moveSection,
                        onDeleteCategory = viewModel::deleteAppCategory,
                        onClose = drawer::close,
                        drawer = drawer,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { translationY = (1f - drawer.value) * size.height * DRAWER_TRAVEL }
                            .safeDrawingPadding(),
                    )
                }
            }

            if (showCities) Box(overlay) {
                WorldClockSettings(settings, viewModel::updateLauncherSettings, { showCities = false }, screenModifier)
            } else if (showSettings) Box(overlay) {
                SettingsScreen(
                    allApps = apps,
                    saved = blockConfig,
                    changes = blockChanges,
                    onSave = viewModel::saveBlocks,
                    passUntil = passUntil,
                    onOpenPass = viewModel::openPass,
                    haptics = settings.haptics,
                    onHaptics = { on -> viewModel.updateLauncherSettings { it.copy(haptics = on) } },
                    onBack = { showSettings = false },
                    modifier = screenModifier,
                )
            } else if (showVault) Box(overlay) {
                VaultScreen(
                    apps = apps.filter { it.isVault },
                    lockSeconds = settings.vaultLockSeconds,
                    onOpenApp = viewModel::openApp,
                    onLockSecondsChange = { seconds -> viewModel.updateLauncherSettings { it.copy(vaultLockSeconds = seconds) } },
                    onLock = { showVault = false },
                    modifier = screenModifier,
                )
            }
        }
    }
}
