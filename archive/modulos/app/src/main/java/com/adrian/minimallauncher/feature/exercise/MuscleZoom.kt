package com.adrian.minimallauncher.feature.exercise

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** Only the figure transforms. Compose maps pointer coordinates back through the graphics layer. */
@Composable
internal fun MuscleZoom(heat: Map<String, Int>, selected: String?, onPick: ((String) -> Unit)?, onClose: () -> Unit) {
    var front by rememberSaveable { mutableStateOf(true) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var picked by remember { mutableStateOf(selected) }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Color.Black).safeDrawingPadding().padding(16.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Explorar músculos", Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, color = Color.White)
                TextButton(onClick = onClose) { Text("Listo", color = MusclePrimary) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf(true to "Frente", false to "Espalda").forEach { (side, name) ->
                    FilterChip(selected = front == side, onClick = { front = side; zoom = 1f; offset = Offset.Zero }, label = { Text(name) })
                }
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().clipToBounds(), contentAlignment = Alignment.Center) {
                val bodyHeight = minOf(maxHeight, maxWidth * 2)
                val widthPx = constraints.maxWidth.toFloat()
                val heightPx = constraints.maxHeight.toFloat()
                fun bound(value: Offset, scale: Float) = Offset(
                    value.x.coerceIn(-widthPx * (scale - 1) / 2, widthPx * (scale - 1) / 2),
                    value.y.coerceIn(-heightPx * (scale - 1) / 2, heightPx * (scale - 1) / 2),
                )
                val state = rememberTransformableState { change, pan, _ ->
                    zoom = (zoom * change).coerceIn(1f, 4f)
                    offset = bound(offset + pan, zoom)
                }
                Box(Modifier.fillMaxSize().transformable(state), contentAlignment = Alignment.Center) {
                    Box(Modifier.graphicsLayer { scaleX = zoom; scaleY = zoom; translationX = offset.x; translationY = offset.y }) {
                        MuscleBody(front, heat, bodyHeight, picked) { key -> picked = key; onPick?.invoke(key) }
                    }
                }
            }
            Text(picked?.let { MuscleNames[it] } ?: "Pellizca para ampliar · arrastra para moverte", color = Color.White, style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { zoom = (zoom - .5f).coerceAtLeast(1f); offset = Offset.Zero }, enabled = zoom > 1f) { Text("− Alejar") }
                TextButton(onClick = { zoom = 1f; offset = Offset.Zero }) { Text("Restablecer") }
                TextButton(onClick = { zoom = (zoom + .5f).coerceAtMost(4f) }, enabled = zoom < 4f) { Text("+ Ampliar") }
            }
        }
    }
}
