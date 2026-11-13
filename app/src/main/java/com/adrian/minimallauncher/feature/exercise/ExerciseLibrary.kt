package com.adrian.minimallauncher.feature.exercise

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.adrian.minimallauncher.feature.DockItem
import com.adrian.minimallauncher.feature.finance.*
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.UUID

private val EquipmentTint = Color(0xFF8CCDD5)
private val InstructionTint = Color(0xFF91CBA9)
private val ProgressTint = Color(0xFF61CEC0)
private val MeasureTint = Color(0xFFAFBEEB)
private val GroupTint = Color(0xFFC0A8DE)

@Composable
internal fun ExerciseLibrary(
    library: List<CatalogExercise>, history: List<SetLog>, day: ExerciseDay,
    onSave: suspend (CatalogExercise) -> Boolean, onTab: (String) -> Unit, onBack: () -> Unit, modifier: Modifier,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf<String?>(null) }
    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    val current = library.firstOrNull { it.id == opened }
    editing?.let { id ->
        LibraryEditor(library.firstOrNull { it.id == id }, onSave, { saved -> editing = null; opened = saved.id }, { editing = null }, modifier)
        return
    }
    if (current != null) {
        LibraryDetail(current, history.filter { it.exerciseId == current.id }, day, { editing = current.id }, { opened = null }, modifier)
        return
    }
    BackHandler(onBack = onBack)
    val shown = library.filter { it.name.contains(query.trim(), ignoreCase = true) && (filter == null || (it.muscles[filter] ?: 0) > 0) }
    Column(modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Biblioteca", Modifier.weight(1f), style = MaterialTheme.typography.headlineLarge, color = FinanceWhite)
        }
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            item { OutlinedTextField(query, { query = it.take(100) }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Buscar ejercicios") }) }
            item {
                SectionLabel("POR MÚSCULO", color = MusclePrimary)
                Column(Modifier.padding(top = 12.dp).fillMaxWidth().tinted(MusclePrimary, radius = 20.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        MuscleMap(heatOf(library.map { it.muscles }).mapValues { PRIMARY }, 200.dp, selected = filter, labels = false) { key -> filter = if (filter == key) null else key }
                    }
                    Text(filter?.let { MuscleNames[it] } ?: "Toca un músculo para filtrar", style = MaterialTheme.typography.titleMedium, color = FinanceWhite)
                    Text("Azul: tienes ejercicios · Gris: sin ejercicios", style = MaterialTheme.typography.bodySmall, color = EquipmentTint)
                    if (filter != null || query.isNotBlank()) TextButton(onClick = { filter = null; query = "" }) { Text("Limpiar filtros", color = MusclePrimary) }
                }
            }
            item { SectionLabel("${shown.size} EJERCICIOS", color = FinanceWhite) }
            if (shown.isEmpty()) item { Text("No hay coincidencias. Cambia los filtros o crea un ejercicio.", color = FinanceMuted) }
            items(shown, key = { it.id }) { ex ->
                Column(Modifier.fillMaxWidth().clickable(role = Role.Button) { opened = ex.id }.padding(vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        MuscleMap(ex.muscles, 68.dp, labels = false)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(ex.name, style = MaterialTheme.typography.titleMedium, color = FinanceWhite)
                            Text("Principal: ${namesAt(ex.muscles, PRIMARY)}", style = MaterialTheme.typography.bodySmall, color = MusclePrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            val helpers = namesAt(ex.muscles, HELPS)
                            Text(if (helpers.isEmpty()) "Sin músculos de apoyo" else "Ayuda: $helpers", style = MaterialTheme.typography.bodySmall, color = FinanceMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    LibraryTag(ex.equipment, EquipmentTint)
                    HorizontalDivider(color = Color.White.copy(alpha = .12f))
                }
            }
        }
        LibraryButton("+ Nuevo ejercicio", { editing = "new" }, Modifier.padding(horizontal = 24.dp, vertical = 10.dp).fillMaxWidth())
        FinanceDock(listOf(DockItem("hoy", "Hoy", "gimnasio"), DockItem("plan", "Plan", "semana"), DockItem("biblioteca", "Biblioteca", "biblioteca"), DockItem("cuerpo", "Cuerpo", "bascula")), "biblioteca", onTab, activeColor = MusclePrimary)
    }
}

@Composable
private fun LibraryTag(text: String, color: Color) {
    Text(text, Modifier.border(1.dp, color.copy(alpha = .6f), RoundedCornerShape(20.dp)).padding(horizontal = 12.dp, vertical = 7.dp), color = color, style = MaterialTheme.typography.labelMedium)
}

@Composable
private fun LibraryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(onClick, modifier.heightIn(min = 52.dp), enabled = enabled, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF176FA1), contentColor = Color.White)) { Text(text) }
}

@Composable
private fun LibraryDetail(ex: CatalogExercise, logs: List<SetLog>, day: ExerciseDay, onEdit: () -> Unit, onBack: () -> Unit, modifier: Modifier) {
    BackHandler(onBack = onBack)
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        FinanceBackHeader("Ejercicio", onBack)
        Text(ex.name, style = MaterialTheme.typography.headlineLarge, color = FinanceWhite)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LibraryTag(MuscleGroups[ex.group] ?: ex.group, GroupTint)
            LibraryTag(ex.equipment, EquipmentTint)
            LibraryTag(if (ex.timed) "Tiempo" else "Repeticiones", MeasureTint)
        }
        SectionLabel("QUÉ TRABAJA", color = MusclePrimary)
        Column(Modifier.fillMaxWidth().tinted(MusclePrimary, radius = 20.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            var selected by remember { mutableStateOf<String?>(null) }
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { MuscleMap(ex.muscles, 300.dp, selected) { selected = it } }
            ex.muscles.entries.sortedByDescending { it.value }.forEach { (key, level) ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(MuscleNames[key] ?: key, Modifier.weight(1f), color = if (selected == key) MusclePrimary else FinanceWhite)
                    Text(if (level == PRIMARY) "Principal" else "Ayuda", color = if (level == PRIMARY) MusclePrimary else EquipmentTint)
                }
            }
        }
        SectionLabel("CÓMO SE HACE", color = InstructionTint)
        val steps = ex.how.lines().filter { it.isNotBlank() }
        if (steps.isEmpty()) Text("Todavía no hay instrucciones. Puedes añadirlas al editar.", color = FinanceMuted)
        steps.forEachIndexed { i, step ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("${i + 1}", color = InstructionTint)
                Text(step, Modifier.weight(1f), color = FinanceWhite)
            }
        }
        SectionLabel("TU PROGRESO", color = ProgressTint)
        Column(Modifier.fillMaxWidth().tinted(ProgressTint, radius = 20.dp).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (logs.isEmpty()) Text("Aún no hay series registradas. Aparecerán aquí cuando entrenes este ejercicio.", color = FinanceMuted)
            else {
                val points = logs.groupBy { it.date }.toSortedMap().entries.toList().takeLast(8)
                val useWeight = !ex.timed && logs.any { it.weightKg > 0f }
                fun value(log: SetLog): Float = if (useWeight) log.weightKg else log.reps.toFloat()
                val best = logs.maxBy { value(it) }
                val unit = if (useWeight) "kg" else if (ex.timed) "s" else "reps"
                Text("${value(best).toString().removeSuffix(".0")} $unit", style = MaterialTheme.typography.headlineLarge, color = FinanceWhite)
                Text("Máximo registrado · ${best.date}", color = ProgressTint)
                val maximum = points.maxOf { (_, rows) -> rows.maxOf { value(it) } }.coerceAtLeast(1f)
                Row(Modifier.fillMaxWidth().height(90.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                    points.forEach { (_, rows) -> Box(Modifier.weight(1f).height((rows.maxOf { value(it) } / maximum * 90).coerceAtLeast(4f).dp).background(ProgressTint.copy(alpha = .65f), RoundedCornerShape(5.dp))) }
                }
                Text("${points.first().key} → ${points.last().key} · máximo por sesión ($unit)", style = MaterialTheme.typography.bodySmall, color = FinanceMuted)
            }
        }
        SectionLabel("EN TUS RUTINAS · ESTA SEMANA", color = FinanceWhite)
        val days = day.week.filter { (_, session) -> session.exercises.any { it.id == ex.id } }
        if (days.isEmpty()) Text("No está en las rutinas de esta semana. Agrégalo desde Plan → Agregar.", color = FinanceMuted)
        days.forEach { (date, _) -> Text(RoutinePlans.dateLabel(date), color = MusclePrimary) }
        LibraryButton("Editar ejercicio", onEdit, Modifier.fillMaxWidth())
    }
}

@Composable
internal fun LibraryEditor(initial: CatalogExercise?, onSave: suspend (CatalogExercise) -> Boolean, onSaved: (CatalogExercise) -> Unit, onBack: () -> Unit, modifier: Modifier) {
    val id = rememberSaveable { initial?.id ?: "custom_${UUID.randomUUID()}" }
    var name by rememberSaveable { mutableStateOf(initial?.name ?: "") }
    var group by rememberSaveable { mutableStateOf(initial?.group ?: "core") }
    var equipment by rememberSaveable { mutableStateOf(initial?.equipment ?: "Peso corporal") }
    var timed by rememberSaveable { mutableStateOf(initial?.timed ?: false) }
    var sets by rememberSaveable { mutableIntStateOf(initial?.sets ?: 3) }
    var reps by rememberSaveable { mutableIntStateOf(initial?.reps ?: 12) }
    var how by rememberSaveable { mutableStateOf(initial?.how ?: "") }
    var targetsJson by rememberSaveable { mutableStateOf(JSONObject(initial?.muscles ?: emptyMap<String, Int>()).toString()) }
    val targets = remember(targetsJson) { decodeTargets(JSONObject(targetsJson)) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var discard by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val draft = CatalogExercise(id, name.trim(), group, targets, timed, sets, reps, how, equipment)
    val dirty = if (initial == null) name.isNotBlank() || targets.isNotEmpty() || how.isNotBlank() || group != "core" || equipment != "Peso corporal" || timed || sets != 3 || reps != 12 else draft != initial
    val leave = { if (dirty) discard = true else onBack() }
    BackHandler { if (!saving) leave() }
    if (discard) AlertDialog(onDismissRequest = { discard = false }, title = { Text("¿Descartar los cambios?") }, text = { Text("El ejercicio todavía no se ha guardado.") }, confirmButton = { TextButton(onClick = onBack) { Text("Descartar") } }, dismissButton = { TextButton(onClick = { discard = false }) { Text("Seguir editando") } })
    Column(modifier.fillMaxSize().imePadding()) {
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            FinanceBackHeader(if (initial == null) "Nuevo ejercicio" else "Editar ejercicio") { if (!saving) leave() }
            OutlinedTextField(name, { name = it.take(100); error = null }, Modifier.fillMaxWidth(), label = { Text("Nombre") }, singleLine = true)
            SectionLabel("QUÉ TRABAJA", color = MusclePrimary)
            Text("Toca: principal → ayuda → quitar. Amplía para elegir zonas pequeñas.", style = MaterialTheme.typography.bodySmall, color = EquipmentTint)
            Box(Modifier.fillMaxWidth().tinted(MusclePrimary, radius = 20.dp).padding(12.dp), contentAlignment = Alignment.Center) {
                MuscleMap(targets, 280.dp) { key -> targetsJson = JSONObject(cycleTarget(targets, key)).toString(); error = null }
            }
            // A text alternative makes small regions selectable without precision gestures.
            var showRegions by rememberSaveable { mutableStateOf(false) }
            TextButton(onClick = { showRegions = !showRegions }) { Text(if (showRegions) "Ocultar lista de músculos" else "Elegir músculos por nombre", color = MusclePrimary) }
            val drawn = remember { (BodyShapes.front + BodyShapes.back).mapNotNull { it.muscle }.distinct() }
            val keys = if (showRegions) drawn else targets.keys.toList()
            keys.forEach { key ->
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) { targetsJson = JSONObject(cycleTarget(targets, key)).toString(); error = null }.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(MuscleNames[key] ?: key, Modifier.weight(1f), color = FinanceWhite)
                    Text(when (targets[key]) { PRIMARY -> "Principal"; HELPS -> "Ayuda"; else -> "+ Elegir" }, color = MusclePrimary)
                }
            }
            SectionLabel("GRUPO", color = GroupTint)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { MuscleGroups.forEach { (key, label) -> FilterChip(group == key, { group = key }, label = { Text(label, color = GroupTint) }) } }
            SectionLabel("EQUIPO", color = EquipmentTint)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { EquipmentOptions.forEach { value -> FilterChip(equipment == value, { equipment = value }, label = { Text(value, color = EquipmentTint) }) } }
            SectionLabel("SE MIDE POR", color = MeasureTint)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FilterChip(!timed, { timed = false; reps = 12 }, label = { Text("Repeticiones", color = MeasureTint) }, enabled = group != "cardio")
                FilterChip(timed || group == "cardio", { timed = true; reps = 30 }, label = { Text("Tiempo", color = MeasureTint) })
            }
            Text(if (group == "cardio") "Duración en minutos" else if (timed) "Duración en segundos" else "Repeticiones por serie", color = MeasureTint)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LibraryStepper("Series", sets, { sets = it.coerceIn(1, 20) }, Modifier.weight(1f))
                LibraryStepper(if (group == "cardio") "Minutos" else if (timed) "Segundos" else "Reps", reps, { reps = it.coerceIn(1, 3600) }, Modifier.weight(1f))
            }
            SectionLabel("CÓMO SE HACE · OPCIONAL", color = InstructionTint)
            OutlinedTextField(how, { how = it.take(4000) }, Modifier.fillMaxWidth(), label = { Text("Un paso por línea") }, minLines = 3)
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
        LibraryButton(if (saving) "Guardando…" else "Guardar ejercicio", {
            val value = draft.copy(timed = timed || group == "cardio")
            if (!validLibraryExercise(value)) error = "Escribe un nombre y elige al menos un músculo principal."
            else { saving = true; scope.launch {
                val success = runCatching { onSave(value) }.getOrDefault(false)
                saving = false
                if (success) onSaved(value) else error = "No se pudo guardar. Tus cambios siguen aquí; vuelve a intentarlo."
            } }
        }, Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp), enabled = !saving)
    }
}

@Composable
private fun LibraryStepper(label: String, value: Int, onChange: (Int) -> Unit, modifier: Modifier) {
    Column(modifier.border(1.dp, Color.White.copy(alpha = .18f), RoundedCornerShape(16.dp)).padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, color = MeasureTint)
        Text("$value", color = FinanceWhite, style = MaterialTheme.typography.headlineMedium)
        Row(Modifier.fillMaxWidth()) { TextButton(onClick = { onChange(value - 1) }, modifier = Modifier.weight(1f)) { Text("−") }; TextButton(onClick = { onChange(value + 1) }, modifier = Modifier.weight(1f)) { Text("+") } }
    }
}
