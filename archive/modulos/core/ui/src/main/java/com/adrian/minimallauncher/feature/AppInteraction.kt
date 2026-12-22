package com.adrian.minimallauncher.feature

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.customActions
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.adrian.minimallauncher.ui.components.StrokeIcon
import com.adrian.minimallauncher.ui.components.StrokeState

/** Shared hit target and accessible label for secondary actions, independent of module color. */
@Composable
fun AppIconAction(icon: String, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, color: androidx.compose.ui.graphics.Color = ActionPalette.icon(icon), state: StrokeState = StrokeState.DONE) {
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(if (pressed) .94f else 1f, label = "icon-press")
    IconButton(onClick = onClick, enabled = enabled, interactionSource = source, modifier = modifier.graphicsLayer { scaleX = scale; scaleY = scale }.sizeIn(minWidth = 48.dp, minHeight = 48.dp).semantics { contentDescription = label }) {
        StrokeIcon(icon, state, 22.dp, color = if (enabled) color else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

enum class EditorExitDecision { STAY, CONFIRM, EXIT }
fun editorExitDecision(dirty: Boolean, saving: Boolean): EditorExitDecision = when {
    saving -> EditorExitDecision.STAY
    dirty -> EditorExitDecision.CONFIRM
    else -> EditorExitDecision.EXIT
}

val LocalEditorExitHandler = compositionLocalOf<(((() -> Unit)?) -> Unit)?> { null }

/** Back, close and scrim use the same request; successful saves call their completion directly. */
@Composable
fun rememberEditorExit(dirty: Boolean, onExit: () -> Unit, saving: Boolean = false): () -> Unit {
    var confirm by rememberSaveable { mutableStateOf(false) }
    val currentExit by rememberUpdatedState(onExit)
    val currentDirty by rememberUpdatedState(dirty)
    val currentSaving by rememberUpdatedState(saving)
    val request: () -> Unit = remember { {
        when (editorExitDecision(currentDirty, currentSaving)) {
            EditorExitDecision.STAY -> Unit
            EditorExitDecision.CONFIRM -> confirm = true
            EditorExitDecision.EXIT -> currentExit()
        }
    } }
    val sheetHandler = LocalEditorExitHandler.current
    SideEffect { sheetHandler?.invoke(request) }
    DisposableEffect(sheetHandler) { onDispose { sheetHandler?.invoke(null) } }
    BackHandler(onBack = request)
    if (confirm) AppConfirmation(
        title = "¿Descartar los cambios?",
        message = "Hay cambios sin guardar.",
        action = "Descartar",
        cancel = "Seguir editando",
        onConfirm = { confirm = false; currentExit() },
        onDismiss = { confirm = false },
    )
    return request
}

@Composable
fun AppConfirmation(title: String, message: String, action: String, onConfirm: () -> Unit, onDismiss: () -> Unit, cancel: String = "Cancelar") {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) }, text = { Text(message) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(action, color = LauncherDanger) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(cancel) } },
    )
}

/** Swipes are shortcuts, never the only way to reach an action. Right asks to delete; left edits. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppRowActions(onEdit: (() -> Unit)? = null, onDelete: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val edit by rememberUpdatedState(onEdit)
    val delete by rememberUpdatedState(onDelete)
    val state = rememberSwipeToDismissBoxState(confirmValueChange = { value ->
        when (value) {
            SwipeToDismissBoxValue.StartToEnd -> delete?.invoke()
            SwipeToDismissBoxValue.EndToStart -> edit?.invoke()
            else -> Unit
        }
        false
    })
    SwipeToDismissBox(state = state,
        enableDismissFromStartToEnd = onDelete != null, enableDismissFromEndToStart = onEdit != null,
        modifier = Modifier.semantics {
            customActions = listOfNotNull(
                onEdit?.let { androidx.compose.ui.semantics.CustomAccessibilityAction("Editar") { it(); true } },
                onDelete?.let { androidx.compose.ui.semantics.CustomAccessibilityAction("Eliminar") { it(); true } },
            )
        },
        backgroundContent = {
            val deleting = state.dismissDirection == SwipeToDismissBoxValue.StartToEnd
            if (state.dismissDirection != SwipeToDismissBoxValue.Settled) Box(
                Modifier.fillMaxSize().background((if (deleting) LauncherDanger else LauncherAccent).copy(alpha = .15f)).padding(16.dp),
                contentAlignment = if (deleting) androidx.compose.ui.Alignment.CenterStart else androidx.compose.ui.Alignment.CenterEnd,
            ) { Text(if (deleting) "Eliminar" else "Editar", color = if (deleting) LauncherDanger else LauncherAccent) }
        },
    ) { Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background)) { content() } }
}
