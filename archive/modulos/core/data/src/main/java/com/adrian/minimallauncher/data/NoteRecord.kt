package com.adrian.minimallauncher.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * At most one note is [pinned]; it is the one the home tile and the top of the notes page show.
 * A note is pending until it is [done]; the pending ones per aspect feed the notes widget.
 */
@Entity(tableName = "notes")
data class NoteRecord(
    @PrimaryKey val id: String,
    val category: NoteCategory,
    val text: String,
    val createdAt: Long,
    val pinned: Boolean = false,
    @ColumnInfo(defaultValue = "0") val done: Boolean = false,
)

/** Stored by name, so the order here is only the order of the filter chips. */
enum class NoteCategory(val label: String) {
    GENERAL("General"), WORK("Trabajo"), IDEAS("Ideas"), FINANCES("Finanzas"), DIET("Dieta"),
    SCHOOL("Escuela"), EXERCISE("Ejercicio"), FOOD("Comida");

    companion object {
        /** The aspects the quick notes and their widget count pending items for. */
        val ASPECTS = listOf(WORK, SCHOOL, EXERCISE, FOOD, DIET)
    }
}
