package com.adrian.minimallauncher.ui

import android.app.TimePickerDialog
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.adrian.minimallauncher.AppBlockService
import com.adrian.minimallauncher.data.BlockConfig
import com.adrian.minimallauncher.data.BlockType
import com.adrian.minimallauncher.data.FocusWindow
import com.adrian.minimallauncher.data.LauncherApp
import com.adrian.minimallauncher.data.MAX_DAILY_MINUTES
import com.adrian.minimallauncher.data.NEVER_BLOCKED
import com.adrian.minimallauncher.data.OpenHours
import com.adrian.minimallauncher.feature.rememberEditorExit
import com.adrian.minimallauncher.data.TrustedClock
import com.adrian.minimallauncher.feature.AppIconAction
import com.adrian.minimallauncher.feature.ModuleCard
import com.adrian.minimallauncher.feature.ModuleHeader
import com.adrian.minimallauncher.feature.ModuleSwitch
import com.adrian.minimallauncher.feature.ModuleTextField
import com.adrian.minimallauncher.feature.SearchField
import com.adrian.minimallauncher.feature.SmallLabel
import com.adrian.minimallauncher.feature.StatusDot
import java.time.DayOfWeek
import java.time.LocalTime

val BLOCK_LABELS = mapOf(
    BlockType.NONE to "Libre",
    BlockType.HIDE to "Ocultar",
    BlockType.SCHEDULE to "Bloquear",
    BlockType.LIMIT to "Limitar",
)

private val BLOCK_HINTS = mapOf(
    BlockType.HIDE to "En tus horarios solo aparece si la buscas",
    BlockType.SCHEDULE to "En tus horarios no aparece ni abre",
    BlockType.LIMIT to "Abre por ratos, hasta su tiempo del día",
)

private val DAY_LETTERS = listOf("L", "M", "X", "J", "V", "S", "D")
private val DAY_NAMES = listOf("Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo")

/** The launcher's own settings, opened from edit mode. The blocks are edited as a draft and saved together, so one save spends one change. */
@Composable
fun SettingsScreen(
    allApps: List<LauncherApp>,
    saved: BlockConfig,
    changes: List<Long>,
    onSave: (BlockConfig) -> Unit,
    passUntil: Long,
    onOpenPass: (onOpened: () -> Unit) -> Unit,
    haptics: Boolean,
    onHaptics: (Boolean) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var config by remember(saved) { mutableStateOf(saved) }
    val onConfig: ((BlockConfig) -> BlockConfig) -> Unit = { change -> config = change(config) }
    val apps = allApps.map { app -> config.rules[app.packageName]?.let { app.copy(block = it) } ?: app }
    val save = rememberBlockSave(saved, changes, onSave)
    var choosing by remember { mutableStateOf<BlockType?>(null) }
    var openWindow by remember { mutableIntStateOf(-1) }
    val context = LocalContext.current
    var serviceOn by remember { mutableStateOf(AppBlockService.isEnabled(context)) }
    // Back from the phone's settings: show whether it was turned on.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { serviceOn = AppBlockService.isEnabled(context) }

    val openPhoneSettings: () -> Unit = {
        runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
    // Turning it off is protected while some app is blocked or limited: it spends a change.
    var askPass by remember { mutableStateOf(false) }
    if (askPass) SpendChangeDialog("¿Permitir apagarlo 10 minutos?", changes, onSpend = { askPass = false; onOpenPass(openPhoneSettings) }, onDismiss = { askPass = false })

    choosing?.let { type ->
        BlockAppsScreen(type, apps, onSet = { pkg, on -> onConfig { it.copy(rules = it.rules + (pkg to if (on) type else BlockType.NONE)) } }, { choosing = null }, modifier)
        return
    }

    val leave = rememberEditorExit(config != saved, onBack)
    Column(modifier.fillMaxSize().imePadding().padding(horizontal = 24.dp)) {
        ModuleHeader("Ajustes", leave, Modifier.padding(top = 8.dp))
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ModuleCard {
                SettingRow("Bloqueo en todo el teléfono", if (serviceOn) "Activo" else "Actívalo en Accesibilidad para bloquear y contar el tiempo") {
                    ModuleSwitch(serviceOn, {
                        if (serviceOn && saved.strict.isNotEmpty() && TrustedClock.millis() >= passUntil) askPass = true else openPhoneSettings()
                    }, "Bloqueo en todo el teléfono")
                }
            }

            SectionTitle("APPS")
            listOf(BlockType.HIDE, BlockType.SCHEDULE, BlockType.LIMIT).forEach { type ->
                val names = apps.filter { it.block == type && !it.isVault }.map { it.label }.sortedBy { it.lowercase() }
                ModuleCard(Modifier.clickable(role = Role.Button) { choosing = type }) {
                    Text(BLOCK_LABELS.getValue(type), style = MaterialTheme.typography.titleMedium)
                    SmallLabel(BLOCK_HINTS.getValue(type))
                    if (names.isNotEmpty()) Text(names.joinToString(", "), style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("HORARIOS", Modifier.weight(1f))
                AppIconAction("nueva", "Agregar horario", {
                    openWindow = config.windows.size
                    onConfig { it.copy(windows = it.windows + FocusWindow("Horario", LocalTime.of(9, 0), LocalTime.of(14, 0))) }
                })
            }
            config.windows.forEachIndexed { index, window ->
                WindowCard(
                    window,
                    open = openWindow == index,
                    onToggleOpen = { openWindow = if (openWindow == index) -1 else index },
                    onChange = { change -> onConfig { c -> c.copy(windows = c.windows.mapIndexed { i, w -> if (i == index) change(w) else w }) } },
                    onDelete = {
                        openWindow = -1
                        onConfig { c -> c.copy(windows = c.windows.filterIndexed { i, _ -> i != index }) }
                    },
                )
            }

            SectionTitle("TIEMPO DE LAS LIMITADAS")
            ModuleCard {
                val limit = config.limit
                MinutesRow("Al día", limit.dailyMinutes, 5, 5..MAX_DAILY_MINUTES) { step -> onConfig { it.copy(limit = it.limit.copy(dailyMinutes = step(it.limit.dailyMinutes))) } }
                MinutesRow("Cada rato", limit.sessionMinutes, 5, 5..60) { step -> onConfig { it.copy(limit = it.limit.copy(sessionMinutes = step(it.limit.sessionMinutes))) } }
                MinutesRow("Descanso", limit.restMinutes, 15, 15..240) { step -> onConfig { it.copy(limit = it.limit.copy(restMinutes = step(it.limit.restMinutes))) } }
                SmallLabel("Cada app tiene su propia cuenta, de una hora al día como máximo")
            }

            val limited = apps.filter { it.block == BlockType.LIMIT && !it.isVault }.sortedBy { it.label.lowercase() }
            if (limited.isNotEmpty()) SectionTitle("SOLO ABREN EN ESTAS HORAS")
            limited.forEach { app ->
                val hours = config.hours[app.packageName]
                val setHours: (OpenHours?) -> Unit = { value ->
                    onConfig { it.copy(hours = if (value == null) it.hours - app.packageName else it.hours + (app.packageName to value)) }
                }
                ModuleCard {
                    SettingRow(app.label, if (hours == null) "Todo el día" else null) {
                        ModuleSwitch(hours != null, { on -> setHours(if (on) OpenHours() else null) }, "Horas de ${app.label}")
                    }
                    if (hours != null) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TimeButton("Desde", hours.start, Modifier.weight(1f)) { setHours(hours.copy(start = it)) }
                        TimeButton("Hasta", hours.end, Modifier.weight(1f)) { setHours(hours.copy(end = it)) }
                    }
                }
            }

            SectionTitle("GENERAL")
            ModuleCard {
                SettingRow("Vibración") { ModuleSwitch(haptics, onHaptics, "Vibración") }
            }
        }
        if (config != saved) {
            Button(onClick = { save(config) }, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp).heightIn(min = 52.dp)) { Text("Guardar") }
        }
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier.padding(top = 12.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun SettingRow(title: String, note: String? = null, trailing: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (note != null) SmallLabel(note)
        }
        trailing()
    }
}

/** A schedule: its hours and a switch; tapping it unfolds name, hours, days and delete. */
@Composable
private fun WindowCard(window: FocusWindow, open: Boolean, onToggleOpen: () -> Unit, onChange: ((FocusWindow) -> FocusWindow) -> Unit, onDelete: () -> Unit) {
    ModuleCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).clickable(role = Role.Button, onClick = onToggleOpen), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(window.name.ifBlank { "Horario" }, style = MaterialTheme.typography.titleMedium)
                SmallLabel("${window.start} – ${window.end}")
            }
            ModuleSwitch(window.enabled, { on -> onChange { it.copy(enabled = on) } }, "Usar ${window.name}")
        }
        if (open) {
            // Typed locally so the cursor does not wait for the save.
            var name by remember { mutableStateOf(window.name) }
            ModuleTextField(name, { text -> name = text.take(24); onChange { it.copy(name = name) } }, "Nombre", Modifier.fillMaxWidth())
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TimeButton("Desde", window.start, Modifier.weight(1f)) { time -> onChange { it.copy(start = time) } }
                TimeButton("Hasta", window.end, Modifier.weight(1f)) { time -> onChange { it.copy(end = time) } }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                DayOfWeek.entries.forEachIndexed { i, day ->
                    val on = day in window.days
                    Box(
                        Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (on) MaterialTheme.colorScheme.onSurface else Color.Transparent)
                            .toggleable(on, role = Role.Checkbox) { add -> onChange { it.copy(days = if (add) it.days + day else it.days - day) } }
                            .semantics { contentDescription = DAY_NAMES[i] },
                        contentAlignment = Alignment.Center,
                    ) { SmallLabel(DAY_LETTERS[i], color = if (on) Color.Black else MaterialTheme.colorScheme.onSurfaceVariant) }
                }
            }
            AppIconAction("papelera", "Eliminar horario", onDelete, Modifier.align(Alignment.End))
        }
    }
}

@Composable
private fun TimeButton(label: String, time: LocalTime, modifier: Modifier, onPick: (LocalTime) -> Unit) {
    val context = LocalContext.current
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .border(1.dp, Color(0xFF333333), RoundedCornerShape(16.dp))
            .clickable(role = Role.Button) {
                TimePickerDialog(context, { _, hour, minute -> onPick(LocalTime.of(hour, minute)) }, time.hour, time.minute, true).show()
            }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        SmallLabel(label)
        Text(time.toString(), style = MaterialTheme.typography.titleLarge)
    }
}

@Composable
private fun MinutesRow(title: String, minutes: Int, step: Int, range: IntRange, onChange: ((Int) -> Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
        StepButton("−", "Menos: $title") { onChange { (it - step).coerceIn(range) } }
        Text("$minutes min", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 8.dp))
        StepButton("+", "Más: $title") { onChange { (it + step).coerceIn(range) } }
    }
}

@Composable
private fun StepButton(sign: String, description: String, onClick: () -> Unit) {
    Box(
        Modifier.clip(CircleShape).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = description }
            .heightIn(min = 48.dp).padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) { Text(sign, style = MaterialTheme.typography.titleLarge) }
}

/** Which apps get one kind of block. An app has only one: choosing it here takes it out of the other two. */
@Composable
private fun BlockAppsScreen(type: BlockType, apps: List<LauncherApp>, onSet: (String, Boolean) -> Unit, onBack: () -> Unit, modifier: Modifier) {
    BackHandler(onBack = onBack)
    var query by remember { mutableStateOf("") }
    // The chosen ones first, as they were on opening, so rows do not jump while tapping.
    val first = remember { apps.filter { it.block == type }.map { it.packageName }.toSet() }
    val shown = apps
        .filter { !it.isVault && it.packageName !in NEVER_BLOCKED && it.label.contains(query.trim(), ignoreCase = true) }
        .sortedWith(compareByDescending<LauncherApp> { it.packageName in first }.thenBy { it.label.lowercase() })
    Column(modifier.fillMaxSize().imePadding().padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ModuleHeader(BLOCK_LABELS.getValue(type), onBack, Modifier.padding(top = 8.dp))
        SmallLabel(BLOCK_HINTS.getValue(type))
        SearchField(query, { query = it }, hint = "Buscar apps")
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            items(shown, key = { it.packageName }) { app ->
                val on = app.block == type
                Row(
                    Modifier.fillMaxWidth().toggleable(on, role = Role.Checkbox) { onSet(app.packageName, it) }.heightIn(min = 52.dp).padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    StatusDot(filled = on, next = false, size = 14.dp)
                    Text(app.label, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (!on && app.block != BlockType.NONE) SmallLabel(BLOCK_LABELS.getValue(app.block))
                }
            }
        }
    }
}
