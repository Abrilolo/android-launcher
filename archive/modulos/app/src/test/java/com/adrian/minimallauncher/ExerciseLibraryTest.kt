package com.adrian.minimallauncher

import com.adrian.minimallauncher.feature.exercise.*
import org.junit.Assert.*
import org.junit.Test

class ExerciseLibraryTest {
    private val sample = CatalogExercise("custom_test", "Remo con banda", "espalda", mapOf("dorsales" to PRIMARY), equipment = "Banda")

    @Test fun muscleCyclePreservesOtherRegionsAndRemovesThirdTap() {
        val start = mapOf("biceps" to HELPS)
        val primary = cycleTarget(start, "dorsales")
        assertEquals(PRIMARY, primary["dorsales"])
        val assist = cycleTarget(primary, "dorsales")
        assertEquals(HELPS, assist["dorsales"])
        assertEquals(start, cycleTarget(assist, "dorsales"))
    }
    @Test fun invalidDraftCannotBeSaved() {
        assertTrue(validLibraryExercise(sample))
        assertFalse(validLibraryExercise(sample.copy(name = "  ")))
        assertFalse(validLibraryExercise(sample.copy(muscles = mapOf("dorsales" to HELPS))))
        assertFalse(validLibraryExercise(sample.copy(muscles = mapOf("unknown" to PRIMARY))))
        assertFalse(validLibraryExercise(sample.copy(sets = 0)))
        assertFalse(validLibraryExercise(sample.copy(equipment = "unknown")))
    }
    @Test fun customExerciseIsAvailableAlongsideDefaultsAndOverridesById() {
        val library = mergeLibrary(listOf(sample))
        assertEquals(sample, library.single { it.id == sample.id })
        val replacement = sample.copy(id = "db_row")
        val merged = mergeLibrary(listOf(replacement))
        assertEquals(replacement, merged.single { it.id == "db_row" })
        assertEquals(defaultLibrary().size, merged.size)
    }
    @Test fun routineSnapshotKeepsSpecificMusclesInsteadOfGroupFallback() {
        val item = sample.routineItem()
        assertEquals(sample.muscles, item.muscles())
        assertEquals(sample.muscles, item.copy(group = "core").muscles())
        val session = Session("T", "Test", "", SessionKind.STRENGTH, listOf(PlanExercise(sample.id, sample.name, 3, "3 × 10-10", "", "", muscle = "espalda", muscleTargets = sample.muscles)))
        assertEquals(sample.muscles, RoutinePlans.draftOf(session) { null }.items.single().muscles())
    }
}
