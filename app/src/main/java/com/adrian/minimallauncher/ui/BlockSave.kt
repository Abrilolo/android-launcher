package com.adrian.minimallauncher.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.adrian.minimallauncher.data.BlockConfig
import com.adrian.minimallauncher.data.CHANGES_PER_WEEK
import com.adrian.minimallauncher.data.TrustedClock
import com.adrian.minimallauncher.data.WEEK_MS
import com.adrian.minimallauncher.data.recentChanges
import com.adrian.minimallauncher.feature.AppConfirmation
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dayAndHour = DateTimeFormatter.ofPattern("EEEE d 'a las' HH:mm", Locale.forLanguageTag("es"))

/**
 * Saves a new [BlockConfig]. Making blocks stricter saves at once; loosening them asks first, because it spends one
 * of the week's changes, and is refused when none are left.
 */
@Composable
fun rememberBlockSave(saved: BlockConfig, changes: List<Long>, onSave: (BlockConfig) -> Unit): (BlockConfig) -> Unit {
    var pending by remember { mutableStateOf<BlockConfig?>(null) }
    pending?.let { next ->
        SpendChangeDialog("¿Aflojar el bloqueo?", changes, onSpend = { pending = null; onSave(next) }, onDismiss = { pending = null })
    }
    return { next -> if (saved.loosenedBy(next)) pending = next else onSave(next) }
}

/** Asks before spending one of the week's changes, or says when the next one comes back. */
@Composable
fun SpendChangeDialog(title: String, changes: List<Long>, onSpend: () -> Unit, onDismiss: () -> Unit) {
    val recent = recentChanges(changes, TrustedClock.millis())
    val left = CHANGES_PER_WEEK - recent.size
    if (left > 0) {
        AppConfirmation(
            title = title,
            message = if (left == 1) "Es tu último cambio de la semana." else "Usa 1 cambio. Te quedan $left esta semana.",
            action = "Usar cambio",
            onConfirm = onSpend,
            onDismiss = onDismiss,
        )
    } else {
        val again = Instant.ofEpochMilli(recent.min() + WEEK_MS).atZone(ZoneId.systemDefault()).format(dayAndHour)
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Sin cambios esta semana") },
            text = { Text("Tendrás otro el $again.") },
            confirmButton = { TextButton(onClick = onDismiss) { Text("Entendido") } },
        )
    }
}
