package com.adrian.minimallauncher.feature

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adrian.minimallauncher.ui.components.StrokeIcon
import com.adrian.minimallauncher.ui.components.StrokeState

/** The single accent: only for "active", "next" or "attention". */
val LauncherAccent = Color(0xFF1A77B5)

/** Diseño 2026-11-09: rosa peligro para pasado, error y fuera de rango. */
val LauncherDanger = Color(0xFFFF2962)
val CardFill = Color(0xFF0B0B0B)
val CardLine = Color(0xFF222222)
val ModuleCardShape = RoundedCornerShape(22.dp)

/** Shared subpage title; navigation uses the system Back gesture throughout the app. */
@Composable
fun ModuleHeader(title: String, onBack: () -> Unit, modifier: Modifier = Modifier, trailing: @Composable RowScope.() -> Unit = {}) {
    BackHandler(onBack = onBack)
    Row(modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.onSurface)
        Row(horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically, content = trailing)
    }
}

/** A text tab: white when selected, gray otherwise. */
@Composable
fun ModuleTab(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        Modifier.selectable(selected, role = Role.Tab, onClick = onClick).heightIn(min = 48.dp).padding(horizontal = 8.dp, vertical = 12.dp),
        style = MaterialTheme.typography.labelSmall,
        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
fun ModuleCard(modifier: Modifier = Modifier, border: Color = CardLine, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().background(CardFill, ModuleCardShape).border(1.dp, border, ModuleCardShape).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

@Composable
fun SmallLabel(text: String, modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines: Int = Int.MAX_VALUE) {
    Text(text, modifier, style = MaterialTheme.typography.labelSmall, color = color, maxLines = maxLines)
}

/** Filled = done, red ring = next, gray ring = pending. */
@Composable
fun StatusDot(filled: Boolean, next: Boolean, modifier: Modifier = Modifier, size: Dp = 12.dp) {
    val ring = when {
        filled -> MaterialTheme.colorScheme.onSurface
        next -> LauncherAccent
        else -> Color(0xFF555555)
    }
    Box(
        modifier
            .size(size)
            .clip(CircleShape)
            .background(if (filled) MaterialTheme.colorScheme.onSurface else Color.Transparent)
            .border(1.5.dp, ring, CircleShape),
    )
}

/** One search interaction: live filtering, clear without losing focus, Search dismisses the keyboard. */
@Composable
fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
    keyboardActions: KeyboardActions? = null,
    hint: String = "Buscar",
) {
    val focus = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    BasicTextField(
        value = value, onValueChange = onValueChange,
        modifier = modifier.onFocusChanged { focused = it.isFocused }.semantics { contentDescription = hint },
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(LauncherAccent), singleLine = true,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions ?: KeyboardActions(onSearch = { focus.clearFocus() }),
        decorationBox = { inner ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).background(CardFill, shape)
                    .border(if (focused) 2.dp else 1.dp, if (focused) LauncherAccent else CardLine, shape)
                    .padding(start = 16.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StrokeIcon("lupa", StrokeState.DONE, 20.dp)
                Box(Modifier.weight(1f).padding(vertical = 12.dp)) {
                    if (value.isEmpty()) Text(hint, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                    inner()
                }
                if (value.isNotEmpty()) AppIconAction("no", "Limpiar búsqueda", { onValueChange("") })
                else Box(Modifier.size(8.dp))
            }
        },
    )
}

/** Shared editor field: its label remains visible after typing; multiline inputs retain Return. */
@Composable
fun ModuleTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    minLines: Int = 1,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    enabled: Boolean = true,
) {
    val focus = LocalFocusManager.current
    OutlinedTextField(
        value = value, onValueChange = onValueChange, modifier = modifier, enabled = enabled,
        label = if (placeholder.isNotEmpty()) ({ Text(placeholder) }) else null,
        shape = RoundedCornerShape(16.dp),
        singleLine = minLines == 1, minLines = minLines, maxLines = if (minLines == 1) 1 else 6,
        keyboardOptions = keyboardOptions,
        keyboardActions = if (keyboardActions == KeyboardActions.Default) KeyboardActions(onDone = { focus.clearFocus() }) else keyboardActions,
        visualTransformation = visualTransformation,
        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = LauncherAccent, cursorColor = LauncherAccent,
            focusedLabelColor = ActionPalette.Edit, unfocusedBorderColor = CardLine,
            focusedContainerColor = Color(0xFF09141C), unfocusedContainerColor = CardFill),
    )
}

/** White track when on, gray outline when off, like the concept's toggles. */
@Composable
fun ModuleSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, contentDescription: String) {
    Box(Modifier.size(width = 52.dp, height = 48.dp)
        .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
        .semantics { this.contentDescription = contentDescription }, contentAlignment = Alignment.Center) {
        val track = RoundedCornerShape(16.dp)
        Box(Modifier.size(width = 52.dp, height = 30.dp)
            .background(if (checked) MaterialTheme.colorScheme.onSurface else Color.Transparent, track)
            .border(1.dp, if (checked) MaterialTheme.colorScheme.onSurface else Color(0xFF444444), track).padding(3.dp),
            contentAlignment = if (checked) Alignment.CenterEnd else Alignment.CenterStart) {
            Box(Modifier.size(22.dp).background(if (checked) Color.Black else Color(0xFF5A5A5A), CircleShape))
        }
    }
}

/** One option of a small set (rest seconds, lock time…): filled white when selected. */
@Composable
fun ModuleChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Box(
        Modifier
            .background(if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent, shape)
            .border(1.dp, if (selected) MaterialTheme.colorScheme.onSurface else Color(0xFF333333), shape)
            .selectable(selected, role = Role.RadioButton, onClick = onClick).heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        SmallLabel(label, color = if (selected) Color.Black else MaterialTheme.colorScheme.onSurface)
    }
}

/**
 * The gear at the top of every module view: it opens that module's settings. Same glyph as the home and apps gear.
 */
@Composable
fun SettingsGear(onClick: () -> Unit, modifier: Modifier = Modifier) {
    AppIconAction("gear", "Ajustes", onClick, modifier, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
