package com.adrian.minimallauncher.data

/*
 * Widgets of other apps live in the same layouts as the launcher's own. Placed, their id is "app:<Android's widget id>";
 * in the catalog, before Android gives them one, "new:<provider>".
 */
private const val PLACED = "app:"
private const val OFFERED = "new:"

fun placedSystemWidget(androidId: Int): String = "$PLACED$androidId"
fun offeredSystemWidget(provider: String): String = "$OFFERED$provider"

/** Android's id of a placed widget, or null when [widgetId] is not one. */
fun androidWidgetId(widgetId: String): Int? = widgetId.takeIf { it.startsWith(PLACED) }?.removePrefix(PLACED)?.toIntOrNull()
/** The provider of a widget offered in the catalog, or null when [widgetId] is not one. */
fun offeredProvider(widgetId: String): String? = widgetId.takeIf { it.startsWith(OFFERED) }?.removePrefix(OFFERED)

fun isSystemWidget(widgetId: String): Boolean = androidWidgetId(widgetId) != null || offeredProvider(widgetId) != null

/** Whether a widget of another app is in the stack, alone or with others. */
val WidgetStackConfig.hasSystemWidget: Boolean get() = widgetIds.any(::isSystemWidget)

/** Taller than the launcher's own, since some of them are lists. */
const val SYSTEM_WIDGET_MAX_ROWS = 6
val SYSTEM_WIDGET_SIZES: List<GridSize> = (1..SYSTEM_WIDGET_MAX_ROWS).flatMap { h -> (1..GRID_COLUMNS).map { w -> GridSize(w, h) } }
