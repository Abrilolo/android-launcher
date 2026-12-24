package com.adrian.minimallauncher.feature

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.adrian.minimallauncher.ui.components.StrokeIcon
import com.adrian.minimallauncher.ui.components.StrokeState

/** Roles describe actions, not modules: a save never changes color between screens. */
object ActionPalette {
    val Create = Color(0xFF1A77B5)
    val Confirm = Color(0xFF176F65)
    val ConfirmText = Color(0xFF70D9C5)
    val Edit = Color(0xFF80BFEF)
    val Secondary = Color(0xFFA7B5C5)
    fun icon(key: String): Color = when (key) {
        "listo" -> ConfirmText
        "lapiz" -> Edit
        "papelera", "aviso" -> LauncherDanger
        "nueva" -> Edit
        else -> Color(0xFFE1E7ED)
    }
}

/** The same registration entry point in Finance and Food; a single plus, not a nested-circle glyph. */
@Composable
fun RegisterButton(description: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .97f else 1f, label = "register-press")
    Box(modifier.size(56.dp).graphicsLayer { scaleX = scale; scaleY = scale }
        .clip(CircleShape).background(ActionPalette.Create)
        .clickable(source, null, role = Role.Button, onClick = onClick)
        .semantics { contentDescription = description }, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(24.dp)) {
            val stroke = 2.4.dp.toPx()
            drawLine(Color.White, Offset(size.width / 2, 0f), Offset(size.width / 2, size.height), stroke, StrokeCap.Round)
            drawLine(Color.White, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), stroke, StrokeCap.Round)
        }
    }
}

/** A labeled confirmation with clear disabled feedback and the same touch/press behavior in every module. */
@Composable
fun CommitButton(label: String, modifier: Modifier = Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) .985f else 1f, label = "commit-press")
    Button(onClick, modifier.heightIn(min = 56.dp).graphicsLayer { scaleX = scale; scaleY = scale },
        enabled = enabled, interactionSource = source, shape = RoundedCornerShape(18.dp),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = ActionPalette.Confirm, contentColor = Color.White,
            disabledContainerColor = Color(0xFF132824), disabledContentColor = Color(0xFF819A95))) {
        StrokeIcon("listo", StrokeState.DONE, 20.dp, color = if (enabled) Color.White else Color(0xFF819A95))
        Spacer(Modifier.width(10.dp))
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}
