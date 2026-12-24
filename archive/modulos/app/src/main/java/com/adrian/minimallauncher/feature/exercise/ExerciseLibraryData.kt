package com.adrian.minimallauncher.feature.exercise

import org.json.JSONObject
import java.time.LocalDate

internal val EquipmentOptions = listOf("Peso corporal", "Mancuernas", "Barra", "Máquina", "Banda", "Cardio")
internal fun decodeTargets(json: JSONObject?): Map<String, Int> = buildMap {
    json?.keys()?.forEach { key ->
        val level = json.optInt(key)
        if (key in MuscleNames && level in HELPS..PRIMARY) put(key, level)
    }
}

internal fun defaultLibrary(): List<CatalogExercise> {
    val guides = (0L..6L).flatMap { TokyoGuide.sessionFor(LocalDate.of(2026, 11, 9).plusDays(it)).exercises }.associateBy { it.id }
    val dumbbells = setOf("floor_press", "db_fly", "db_row", "shrug", "shoulder_press", "lateral_raise", "biceps_curl", "hammer_curl", "triceps_ext", "goblet_squat", "romanian_deadlift")
    return ExerciseCatalog.map { ex -> ex.copy(
        muscles = musclesOf(ex.id, ex.group),
        how = guides[ex.id]?.how ?: ex.how,
        equipment = when { ex.id in dumbbells -> "Mancuernas"; ex.id == "pull_up" -> "Barra"; ex.id == "bike" -> "Cardio"; else -> "Peso corporal" },
    ) }
}
internal fun mergeLibrary(custom: List<CatalogExercise>): List<CatalogExercise> =
    (defaultLibrary().associateBy { it.id } + custom.associateBy { it.id }).values.sortedBy { it.name.lowercase() }

internal fun validLibraryExercise(ex: CatalogExercise): Boolean = ex.id.isNotBlank() && ex.name.trim().length in 1..100 &&
    ex.group in MuscleGroups && ex.equipment in EquipmentOptions && ex.sets in 1..20 && ex.reps in 1..3600 &&
    ex.muscles.any { it.value == PRIMARY } && ex.muscles.all { it.key in MuscleNames && it.value in HELPS..PRIMARY } && ex.how.length <= 4000

internal fun encodeLibraryExercise(ex: CatalogExercise): String = JSONObject()
    .put("version", 1).put("id", ex.id).put("name", ex.name.trim()).put("group", ex.group)
    .put("muscles", JSONObject(ex.muscles)).put("equipment", ex.equipment).put("timed", ex.timed)
    .put("sets", ex.sets).put("reps", ex.reps).put("how", ex.how).toString()

internal fun decodeLibraryExercise(text: String): CatalogExercise? = runCatching {
    val j = JSONObject(text)
    require(j.getInt("version") == 1)
    CatalogExercise(j.getString("id"), j.getString("name"), j.getString("group"), decodeTargets(j.getJSONObject("muscles")),
        j.getBoolean("timed"), j.getInt("sets"), j.getInt("reps"), j.optString("how"), j.getString("equipment"))
        .also { require(validLibraryExercise(it)) }
}.getOrNull()

internal fun cycleTarget(targets: Map<String, Int>, key: String): Map<String, Int> = targets.toMutableMap().apply {
    when (get(key)) { PRIMARY -> put(key, HELPS); HELPS -> remove(key); else -> put(key, PRIMARY) }
}

internal fun CatalogExercise.routineItem() = RoutineItem(id, name, group, sets, reps, 0f, timed, how, muscleTargets = muscles)

/** Bring existing custom routine items into the library without rewriting any saved plan. */
internal fun exercisesFromPlans(plans: List<GuidedExerciseRecord>): List<CatalogExercise> = plans.flatMap { record ->
    runCatching {
        val root = JSONObject(record.payload)
        val days = root.optJSONArray("days")
        val objects = if (days == null) listOf(root) else (0 until days.length()).map { days.getJSONObject(it) }
        objects.flatMap { plan ->
            val items = plan.optJSONArray("items")
            if (items == null) emptyList() else (0 until items.length()).mapNotNull { index ->
                runCatching {
                    val item = items.getJSONObject(index)
                    val id = item.getString("id")
                    val group = item.getString("group")
                    CatalogExercise(id, item.getString("name"), group,
                        decodeTargets(item.optJSONObject("muscleTargets")).ifEmpty { musclesOf(id, group) },
                        item.optBoolean("timed"), item.getInt("sets"), item.getInt("reps"), item.optString("how"))
                }.getOrNull()
            }
        }
    }.getOrDefault(emptyList())
}.filter { ex -> ExerciseCatalog.none { it.id == ex.id } }.distinctBy { it.id }
