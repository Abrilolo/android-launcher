package com.adrian.minimallauncher

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetHostView
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import com.adrian.minimallauncher.data.GRID_COLUMNS
import com.adrian.minimallauncher.data.GridSize
import com.adrian.minimallauncher.data.SYSTEM_WIDGET_MAX_ROWS
import com.adrian.minimallauncher.data.androidWidgetId
import com.adrian.minimallauncher.data.offeredProvider
import com.adrian.minimallauncher.data.offeredSystemWidget
import com.adrian.minimallauncher.data.placedSystemWidget
import kotlin.math.ceil

/** A widget another app offers, for the catalog. */
data class OfferedWidget(val widgetId: String, val label: String, val packageName: String, val appLabel: String, val size: GridSize)

/** The launcher as host of the widgets of other apps (calendar, weather, notes…). */
object SystemWidgets {
    private const val HOST_ID = 4201
    private const val BIND = 4202
    private const val CONFIGURE = 4203

    private lateinit var context: Context
    private val host by lazy { AppWidgetHost(context, HOST_ID) }
    private val manager by lazy { AppWidgetManager.getInstance(context) }
    private val labels = mutableMapOf<String, String>()

    /** The widget waiting for Android's permission or for its own setup screen. */
    private class Pending(val androidId: Int, val onReady: (widgetId: String) -> Unit)
    private var pending: Pending? = null

    fun init(context: Context) { this.context = context.applicationContext }

    /** Widgets only update while the launcher is on screen. */
    fun start() { runCatching { host.startListening() } }
    fun stop() { runCatching { host.stopListening() } }

    /** Everything the phone offers for a home screen. What a vendor keeps for its own launcher is simply not here. */
    fun offered(): List<OfferedWidget> {
        val pm = context.packageManager
        return manager.installedProviders.filter { info ->
            info.widgetCategory and AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN != 0 &&
                (Build.VERSION.SDK_INT < 28 || info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_HIDE_FROM_PICKER == 0)
        }.map { info ->
            val pkg = info.provider.packageName
            OfferedWidget(
                widgetId = offeredSystemWidget(info.provider.flattenToString()),
                label = info.loadLabel(pm).orEmpty().ifBlank { info.provider.shortClassName },
                packageName = pkg,
                appLabel = runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg),
                size = sizeOf(info),
            )
        }
    }

    private fun sizeOf(info: AppWidgetProviderInfo): GridSize {
        val density = context.resources.displayMetrics.density
        // The page's cells are about this big, gap included.
        fun cells(px: Int) = ceil((px / density + 10) / 82).toInt()
        val target = Build.VERSION.SDK_INT >= 31 && info.targetCellWidth > 0 && info.targetCellHeight > 0
        val w = if (target) info.targetCellWidth else cells(info.minWidth)
        val h = if (target) info.targetCellHeight else cells(info.minHeight)
        return GridSize(w.coerceIn(1, GRID_COLUMNS), h.coerceIn(1, SYSTEM_WIDGET_MAX_ROWS))
    }

    /** What Android knows of a widget, placed or offered; null when its app is gone. */
    fun info(widgetId: String): AppWidgetProviderInfo? {
        androidWidgetId(widgetId)?.let { return manager.getAppWidgetInfo(it) }
        val provider = offeredProvider(widgetId)?.let(ComponentName::unflattenFromString) ?: return null
        return manager.installedProviders.firstOrNull { it.provider == provider }
    }

    fun label(widgetId: String): String =
        labels[widgetId] ?: info(widgetId)?.loadLabel(context.packageManager)?.also { labels[widgetId] = it } ?: "Widget"

    fun createView(activity: Context, widgetId: String): AppWidgetHostView? {
        val id = androidWidgetId(widgetId) ?: return null
        val info = manager.getAppWidgetInfo(id) ?: return null
        // The grid already leaves the space between widgets.
        return runCatching { host.createView(activity, id, info).apply { setPadding(0, 0, 0, 0) } }.getOrNull()
    }

    /**
     * The widget's own sample, in the same kind of view as the placed one so it gets the same style;
     * null when it brings none or it cannot be drawn. A sample with the user's own content comes before the generic one.
     */
    fun createSample(activity: Context, widgetId: String): AppWidgetHostView? {
        val info = info(widgetId) ?: return null
        val generated = if (Build.VERSION.SDK_INT < 35) null else runCatching {
            manager.getWidgetPreview(info.provider, info.profile, AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN)
        }.getOrNull()
        val generic = if (Build.VERSION.SDK_INT < 31 || info.previewLayout == 0) null
        else RemoteViews(info.provider.packageName, info.previewLayout)
        return listOfNotNull(generated, generic).firstNotNullOfOrNull { content ->
            runCatching {
                SampleView(activity).apply {
                    setAppWidget(-1, info)
                    setPadding(0, 0, 0, 0)
                    updateAppWidget(content)
                }
            }.getOrNull()?.takeIf { !it.failed }
        }
    }

    /** Notices when Android would show its "can't load widget" message instead of the sample. */
    private class SampleView(context: Context) : AppWidgetHostView(context) {
        var failed = false
            private set

        override fun getErrorView(): View {
            failed = true
            return View(context)
        }
    }

    /** Gets an offered widget ready to place: Android's permission first, then the widget's own setup if it needs one. */
    fun add(activity: Activity, widgetId: String, onReady: (widgetId: String) -> Unit) {
        val info = info(widgetId) ?: return
        discardPending()
        val id = host.allocateAppWidgetId()
        pending = Pending(id, onReady)
        if (manager.bindAppWidgetIdIfAllowed(id, info.profile, info.provider, null)) {
            configure(activity)
            return
        }
        val ask = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER_PROFILE, info.profile)
        @Suppress("DEPRECATION")
        runCatching { activity.startActivityForResult(ask, BIND) }.onFailure { discardPending() }
    }

    private fun configure(activity: Activity) {
        val id = pending?.androidId ?: return
        val info = manager.getAppWidgetInfo(id) ?: return discardPending()
        val optional = AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL or AppWidgetProviderInfo.WIDGET_FEATURE_RECONFIGURABLE
        val needed = info.configure != null && !(Build.VERSION.SDK_INT >= 31 && info.widgetFeatures and optional == optional)
        if (!needed) return finish()
        runCatching { host.startAppWidgetConfigureActivityForResult(activity, id, 0, CONFIGURE, null) }.onFailure { discardPending() }
    }

    /** The answer of the permission dialog or the setup screen; anything but OK leaves no trace of the widget. */
    fun onResult(activity: Activity, requestCode: Int, resultCode: Int) {
        when (requestCode) {
            BIND -> if (resultCode == Activity.RESULT_OK) configure(activity) else discardPending()
            CONFIGURE -> if (resultCode == Activity.RESULT_OK) finish() else discardPending()
        }
    }

    private fun finish() {
        val done = pending ?: return
        pending = null
        done.onReady(placedSystemWidget(done.androidId))
    }

    private fun discardPending() {
        pending?.let { host.deleteAppWidgetId(it.androidId) }
        pending = null
    }

    /** Tells Android a widget is no longer on any page. */
    fun forget(widgetIds: Collection<String>) = widgetIds.mapNotNull(::androidWidgetId).forEach { host.deleteAppWidgetId(it) }

    /** Drops the ids left behind when the launcher was closed halfway through adding one. */
    fun keepOnly(widgetIds: Collection<String>) {
        val used = widgetIds.mapNotNull(::androidWidgetId).toSet()
        host.appWidgetIds.filter { it !in used && it != pending?.androidId }.forEach { host.deleteAppWidgetId(it) }
    }
}
