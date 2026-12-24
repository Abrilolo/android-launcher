package com.adrian.minimallauncher.ui

import android.app.AlarmManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adrian.minimallauncher.data.BlockState
import com.adrian.minimallauncher.data.LauncherApp
import com.adrian.minimallauncher.data.LauncherSettings
import com.adrian.minimallauncher.data.WidgetStackConfig
import com.adrian.minimallauncher.feature.LauncherAccent
import com.adrian.minimallauncher.feature.SmallLabel
import com.adrian.minimallauncher.ui.components.AppTextItem
import com.adrian.minimallauncher.ui.components.DotIcon
import com.adrian.minimallauncher.ui.components.DotIcons
import com.adrian.minimallauncher.ui.components.DotMatrixText
import com.adrian.minimallauncher.ui.components.appItemHeight
import java.time.Duration
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

private val spanish = Locale.forLanguageTag("es")
private val hhmm = DateTimeFormatter.ofPattern("HH:mm")
private val TileShape = RoundedCornerShape(26.dp)

/**
 * Big dot-matrix clock and date, drawn bare (no card) like a native clock widget.
 * The dots shrink to fit when the widget is half width.
 */
@Composable
fun ClockTile(now: LocalDateTime, modifier: Modifier, onClick: () -> Unit, onLongClick: (() -> Unit)? = null, padded: Boolean = false) {
    Column(
        modifier
            .combinedClickable(role = Role.Button, onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = if (padded) 16.dp else 0.dp, vertical = if (padded) 14.dp else 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
    ) {
        DotMatrixText(now.format(hhmm), cell = 9.dp)
        SmallLabel(now.format(DateTimeFormatter.ofPattern("EEEE d MMM", spanish)).uppercase(spanish).replace(".", ""))
    }
}

/** What the widgets read besides the time. A widget that needs more data gets it from here. */
data class HomeData(
    val settings: LauncherSettings = LauncherSettings(),
    /** What is hidden or locked now, so widgets of those apps are covered. */
    val blockStates: Map<String, BlockState> = emptyMap(),
    /** Bank apps; their widgets are not offered, since they would show balances without the fingerprint. */
    val bankPackages: Set<String> = emptySet(),
    val onOpenApp: (String) -> Unit = {},
)

/**
 * A widget page: the page's widget stacks, and on the main page the [essentialApps] on the left half, in the
 * [homeAppsRows] rows kept for them, with room for small widgets beside them.
 * Long press (anywhere on empty space, handled by the pages host) turns on edit mode, where each stack shows its own controls.
 */
@Composable
fun HomeGrid(
    now: LocalDateTime,
    data: HomeData,
    widgetLayout: List<WidgetStackConfig>,
    editMode: Boolean,
    onOpenModule: (String) -> Unit,
    onMove: (stackId: String, col: Int, row: Int) -> Unit,
    onResize: (stackId: String, w: Int, h: Int) -> Unit,
    onMerge: (draggedId: String, targetId: String) -> Unit,
    onRemoveWidget: (stackId: String, widgetId: String) -> Unit,
    onAddToStack: (stackId: String) -> Unit,
    modifier: Modifier = Modifier,
    onRemoveStack: (stackId: String) -> Unit = {},
    onSetAlpha: (stackId: String, alpha: Float) -> Unit = { _, _ -> },
    essentialApps: List<LauncherApp> = emptyList(),
    homeAppsRows: Int = 0,
    isLocked: (LauncherApp) -> Boolean = { false },
    onOpenApp: (String) -> Unit = {},
) {
    val scroll = rememberScrollState()
    val scroller = rememberEdgeScroller(scroll)
    val normal = MaterialTheme.colorScheme.onSurface
    val dimmed = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier
            .fillMaxSize()
            .onGloballyPositioned { scroller.viewport = it }
            .verticalScroll(scroll)
            .padding(horizontal = PAGE_SIDE)
            .padding(top = 8.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        WidgetGridView(
            stacks = widgetLayout,
            editMode = editMode,
            data = data,
            now = now,
            onOpenModule = onOpenModule,
            onMove = onMove,
            onResize = onResize,
            onMerge = onMerge,
            onRemoveWidget = onRemoveWidget,
            onAddToStack = onAddToStack,
            onRemoveStack = onRemoveStack,
            onSetAlpha = onSetAlpha,
            scroller = scroller,
            homeAppsRows = homeAppsRows,
        ) { minWidth, maxWidth ->
            Column(
                Modifier
                    .padding(vertical = HOME_APPS_PADDING)
                    .graphicsLayer { alpha = if (editMode) 0.35f else 1f },
            ) {
                essentialApps.forEach { app ->
                    val locked = isLocked(app)
                    AppTextItem(
                        label = app.label,
                        onClick = { if (!editMode) onOpenApp(app.packageName) },
                        color = if (!locked) normal else dimmed,
                        locked = locked,
                        modifier = Modifier.widthIn(minWidth, maxWidth).padding(horizontal = 4.dp),
                    )
                }
            }
        }
    }
}

private val HOME_APPS_PADDING = 6.dp

/** Grid rows that a list of [count] home apps takes. */
@Composable
fun homeAppsRows(count: Int): Int =
    if (count == 0) 0 else ceil((appItemHeight() * count + HOME_APPS_PADDING * 2 + GRID_GAP) / (GRID_CELL_HEIGHT + GRID_GAP)).toInt()

@Composable
fun Tile(
    modifier: Modifier,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier
            .fillMaxHeight()
            // The card is drawn by the stack; clip so the press highlight keeps its rounded shape.
            .clip(TileShape)
            .combinedClickable(
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick,
            )
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        content = content,
    )
}

/** A widget's header as a dot icon instead of its name, with an optional note on the right. */
@Composable
private fun IconHeader(icon: List<String>, name: String, trailing: String? = null, trailingColor: Color = MaterialTheme.colorScheme.onSurfaceVariant) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        DotIcon(icon, done = true, contentDescription = name, size = 26.dp)
        Spacer(Modifier.weight(1f))
        if (trailing != null) SmallLabel(trailing, color = trailingColor, maxLines = 1)
    }
}

@Composable
fun AlarmTile(now: LocalDateTime, modifier: Modifier, onClick: () -> Unit, onLongClick: (() -> Unit)? = null) {
    val next = nextSystemAlarm()
    val left = next?.let { Duration.between(now, it) }
    val lastHour = left != null && !left.isNegative && left.toMinutes() < 60
    Tile(modifier, onClick, onLongClick) {
        IconHeader(DotIcons.campana, "Alarma", trailing = next?.let { untilText(now, it) } ?: "SIN ALARMA", trailingColor = if (lastHour) LauncherAccent else MaterialTheme.colorScheme.onSurfaceVariant)
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
            val d = minOf(maxWidth, maxHeight)
            AlarmRing(left, Modifier.size(d))
            DotMatrixText(next?.format(hhmm) ?: "--:--", cell = d * 0.55f / 30, color = if (lastHour) LauncherAccent else MaterialTheme.colorScheme.onSurface)
        }
    }
}

/**
 * What is left until the alarm, as a ring of dots: one per hour for the next day, or in the last hour one per five
 * minutes, in red. Lit dots are what is left; it stays still and changes as time passes.
 */
@Composable
private fun AlarmRing(left: Duration?, modifier: Modifier) {
    val lastHour = left != null && !left.isNegative && left.toMinutes() < 60
    val count = if (lastHour) 12 else 24
    val lit = when {
        left == null || left.isNegative -> 0
        lastHour -> ((left.toMinutes() + 4) / 5).toInt().coerceIn(1, 12)
        else -> ((left.toMinutes() + 59) / 60).toInt().coerceAtMost(24)
    }
    val on = if (lastHour) LauncherAccent else MaterialTheme.colorScheme.onSurface
    Canvas(modifier) {
        val dot = size.minDimension * 0.028f
        val radius = size.minDimension / 2 - dot
        for (i in 0 until count) {
            // From the top, clockwise.
            val angle = Math.toRadians(i * 360.0 / count - 90)
            drawCircle(
                if (i < lit) on else Color(0xFF3A3A3A), dot,
                Offset(center.x + (radius * cos(angle)).toFloat(), center.y + (radius * sin(angle)).toFloat()),
            )
        }
    }
}

@Composable
fun WorldTile(zones: List<String>, modifier: Modifier, onClick: () -> Unit, onLongClick: (() -> Unit)? = null) {
    Tile(modifier, onClick, onLongClick) {
        IconHeader(DotIcons.globo, "Mundo")
        val cities = remoteCities(zones).take(2)
        if (cities.isEmpty()) SmallLabel("ELIGE CIUDADES")
        val here = ZonedDateTime.now().offset.totalSeconds
        cities.forEach { city ->
            val time = ZonedDateTime.now(city.zone)
            // Sun or moon: whether it is day or night there; then how many hours ahead or behind.
            val diff = (time.offset.totalSeconds - here) / 3600
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                DotIcon(if (time.hour in 6..17) DotIcons.sol else DotIcons.luna, done = true, contentDescription = null, size = 24.dp)
                Column(Modifier.weight(1f)) {
                    SmallLabel(city.code, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                    SmallLabel(if (diff >= 0) "+$diff H" else "−${-diff} H", maxLines = 1)
                }
                DotMatrixText(time.format(hhmm), cell = 3.dp)
            }
        }
    }
}

data class WorldCity(val code: String, val name: String, val zone: ZoneId)

val WORLD_CITIES = listOf(
    WorldCity("CDMX", "Ciudad de México", ZoneId.of("America/Mexico_City")),
    WorldCity("NYC", "Nueva York", ZoneId.of("America/New_York")),
    WorldCity("LAX", "Los Ángeles", ZoneId.of("America/Los_Angeles")),
    WorldCity("BOG", "Bogotá", ZoneId.of("America/Bogota")),
    WorldCity("BUE", "Buenos Aires", ZoneId.of("America/Argentina/Buenos_Aires")),
    WorldCity("MAD", "Madrid", ZoneId.of("Europe/Madrid")),
    WorldCity("LON", "Londres", ZoneId.of("Europe/London")),
    WorldCity("PAR", "París", ZoneId.of("Europe/Paris")),
    WorldCity("TYO", "Tokio", ZoneId.of("Asia/Tokyo")),
    WorldCity("SEL", "Seúl", ZoneId.of("Asia/Seoul")),
)

fun remoteCities(zones: List<String>): List<WorldCity> {
    val here = ZonedDateTime.now().offset
    return zones.mapNotNull { id -> WORLD_CITIES.firstOrNull { it.zone.id == id } }
        .filter { ZonedDateTime.now(it.zone).offset != here }
}

@Composable
fun nextSystemAlarm(): LocalDateTime? {
    val alarmManager = LocalContext.current.getSystemService(AlarmManager::class.java)
    return alarmManager?.nextAlarmClock?.triggerTime?.let { LocalDateTime.ofInstant(Instant.ofEpochMilli(it), ZoneId.systemDefault()) }
}

fun untilText(now: LocalDateTime, target: LocalDateTime): String {
    val left = Duration.between(now, target)
    return when {
        left.isNegative -> "AHORA"
        left.toHours() >= 24 -> target.format(DateTimeFormatter.ofPattern("EEE HH:mm", spanish)).uppercase(spanish)
        left.toHours() > 0 -> "EN ${left.toHours()} H ${left.toMinutes() % 60} MIN"
        else -> "EN ${left.toMinutes()} MIN"
    }
}
