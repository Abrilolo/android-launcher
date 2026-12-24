package com.adrian.minimallauncher.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adrian.minimallauncher.data.AppCategory
import com.adrian.minimallauncher.feature.CardFill
import com.adrian.minimallauncher.feature.CardLine
import com.adrian.minimallauncher.ui.components.StrokeIcon
import com.adrian.minimallauncher.ui.components.StrokeState

private const val COLUMNS = 4
private val TileShape = RoundedCornerShape(20.dp)

/** The drawer's first view: one square per section, four across like a phone's app grid. */
@Composable
fun SectionGrid(
    sections: List<AppCategory>,
    /** Sections with nothing to open right now are drawn in gray. */
    hasApps: (String) -> Boolean,
    onOpen: (String) -> Unit,
    onLongPress: (String) -> Unit,
    /** Adds a section; only offered while editing. */
    onAdd: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    LazyVerticalGrid(
        GridCells.Fixed(COLUMNS),
        modifier,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        items(sections, key = { it.id }) { section ->
            SectionTile(
                icon = section.icon,
                name = section.name,
                lit = hasApps(section.id),
                onClick = { onOpen(section.id) },
                onLongClick = { onLongPress(section.id) },
                modifier = Modifier.alpha(if (section.visible) 1f else 0.45f),
            )
        }
        if (onAdd != null) item(key = "add") { SectionTile("nueva", "Nueva", lit = false, onClick = onAdd, onLongClick = null) }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SectionTile(
    icon: String,
    name: String,
    lit: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier.fillMaxWidth().combinedClickable(role = Role.Button, onClick = onClick, onLongClick = onLongClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f).background(CardFill, TileShape).border(1.dp, CardLine, TileShape),
            contentAlignment = Alignment.Center,
        ) { StrokeIcon(icon, if (lit) StrokeState.DONE else StrokeState.OFF, 32.dp) }
        Text(
            name,
            // The longest names do not fit in 12 sp.
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp, letterSpacing = 0.sp, fontWeight = FontWeight.Medium),
            color = if (lit) MaterialTheme.colorScheme.onSurface else Color(0xFF8A8A8A),
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The sections as a row of small icons, to see where the swipe is and to jump further. */
@Composable
fun SectionStrip(sections: List<AppCategory>, current: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    val index = sections.indexOfFirst { it.id == current }.coerceAtLeast(0)
    val state = rememberLazyListState((index - STRIP_LEAD).coerceAtLeast(0))
    // Keeps the current one away from the edge, so the next ones can be seen.
    LaunchedEffect(index) { state.animateScrollToItem((index - STRIP_LEAD).coerceAtLeast(0)) }
    LazyRow(modifier.fillMaxWidth(), state) {
        items(sections, key = { it.id }) { section ->
            val selected = section.id == current
            var plays by remember { mutableIntStateOf(0) }
            LaunchedEffect(selected) { if (selected) plays++ }
            Box(
                Modifier
                    .size(48.dp)
                    .alpha(if (section.visible) 1f else 0.45f)
                    .clickable(role = Role.Tab) { onSelect(section.id) }
                    .semantics { contentDescription = section.name },
                contentAlignment = Alignment.Center,
            ) { StrokeIcon(section.icon, if (selected) StrokeState.NOW else StrokeState.OFF, 24.dp, playKey = plays) }
        }
    }
}

private const val STRIP_LEAD = 3

/** Icons to choose from; the one in use has a white frame. [options] pairs each icon's key with its spoken name. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun IconChoices(options: List<IconChoice>, isSelected: (String) -> Boolean, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(14.dp)
    FlowRow(modifier.fillMaxWidth()) {
        options.forEach { option ->
            val selected = isSelected(option.key)
            Box(
                Modifier
                    .size(48.dp)
                    .clip(shape)
                    .border(1.dp, if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent, shape)
                    .clickable(role = Role.RadioButton) { onSelect(option.key) }
                    .semantics { contentDescription = option.name },
                contentAlignment = Alignment.Center,
            ) { StrokeIcon(option.icon, if (selected) StrokeState.DONE else StrokeState.OFF, 24.dp) }
        }
    }
}

class IconChoice(val key: String, val icon: String, val name: String)

/** The icons a section can use, from the shared stroke set. */
val SECTION_ICONS = listOf(
    "estrella", "trabajo", "escuela", "pendientes", "chispa", "redes", "pantalla", "musica", "cruz", "salud", "bolsa", "avion",
    "ciudad", "camara", "balon", "control", "dado", "escudo", "gear", "apps",
    "casa", "compartido", "mascota", "ropa", "cena", "plato", "gimnasio", "caminar", "auto", "corazon", "banco", "pago", "grafica",
    "mensaje", "correo", "telefono", "globo", "noticias", "biblioteca", "podcast", "idea", "herramienta", "hoja", "semana",
    "reloj", "campana", "regalo", "candado", "carpeta", "etiqueta",
).map { IconChoice(it, it, it.replace('_', ' ')) }
