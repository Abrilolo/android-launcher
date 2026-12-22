package com.adrian.minimallauncher.feature.food

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adrian.minimallauncher.data.MealRecord
import com.adrian.minimallauncher.data.MealSlot
import com.adrian.minimallauncher.data.ModuleSettings
import com.adrian.minimallauncher.feature.LauncherAccent
import com.adrian.minimallauncher.feature.LauncherDanger
import com.adrian.minimallauncher.feature.finance.FinanceMuted
import com.adrian.minimallauncher.feature.finance.FinanceWhite
import com.adrian.minimallauncher.feature.finance.LabelCream
import com.adrian.minimallauncher.feature.finance.MoneyLow
import com.adrian.minimallauncher.feature.finance.MoneyPlenty
import com.adrian.minimallauncher.feature.finance.TextBlue
import com.adrian.minimallauncher.feature.finance.usageColor
import com.adrian.minimallauncher.ui.Tile
import com.adrian.minimallauncher.ui.components.LocalReactions
import com.adrian.minimallauncher.ui.formatMl
import com.adrian.minimallauncher.ui.mealKey
import com.adrian.minimallauncher.ui.waterKey
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Comida widgets (concept: the "Widgets de Comida" canvas, 2026-11-13). Hoy (kcal left, protein and fiber), Comidas
 * (the day's meals and ✓ for the next) and Agua (the glasses to tap), each in 4×2, 2×2 and 4×1 with a one-word tag. The
 * frame says the state; the background stays transparent. ✓ and glasses act in place, the rest opens Comida.
 */
object FoodWidgets {
    const val TODAY = "diet_today"
    /** Kept as "diet" and "water" so widgets already on a page pick up the new look. */
    const val MEALS = "diet"
    const val WATER = "water"
    val ids = listOf(TODAY, MEALS, WATER)
    val labels = mapOf(TODAY to "Comida · Hoy", MEALS to "Comida · Comidas", WATER to "Comida · Agua")
    private val tags = mapOf(TODAY to "HOY", MEALS to "COMIDAS", WATER to "AGUA")
    fun tag(id: String) = tags[id] ?: "COMIDAS"
}

private enum class Shape { SQUARE, WIDE, STRIP }

private val hhmm = DateTimeFormatter.ofPattern("HH:mm")
private val WidgetShape = RoundedCornerShape(26.dp) // the stack card's corners, so the colored frame lies on its edge
private val Neutral = Color.White.copy(alpha = 0.16f)
private val Protein = Color(0xFF8AC6A3)
private val Fiber = Color(0xFF97CFE0)
private val Track = Color.White.copy(alpha = 0.08f)

@Composable
fun FoodWidget(
    id: String,
    meals: List<MealRecord>,
    habits: Set<String>,
    settings: ModuleSettings,
    now: LocalDateTime,
    onSetHabit: (String, Boolean) -> Unit,
    modifier: Modifier,
    onOpen: (String) -> Unit,
    onLongClick: () -> Unit,
) {
    val date = now.toLocalDate()
    val zone = ZoneId.systemDefault()
    val today = meals.filter { Instant.ofEpochMilli(it.createdAt).atZone(zone).toLocalDate() == date }
    val kcal = today.sumOf { it.kcal.toDouble() }.toFloat()
    val goal = settings.kcalGoal
    val glasses = (1..settings.waterGoal).count { waterKey(date, it) in habits }
    val mealsDone = settings.meals.map { mealKey(date, it.id) in habits }
    val frame = when (id) {
        FoodWidgets.TODAY -> if (goal > 0) usageColor(kcal.toLong(), goal.toLong()).copy(alpha = 0.6f) else Neutral
        FoodWidgets.WATER -> if (glasses >= settings.waterGoal) MoneyPlenty.copy(alpha = 0.65f) else Water.copy(alpha = 0.55f)
        else -> if (mealsDone.isNotEmpty() && mealsDone.all { it }) MoneyPlenty.copy(alpha = 0.65f) else Neutral
    }
    Tile(modifier.border(1.dp, frame, WidgetShape), { onOpen("diet") }, onLongClick) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val shape = when {
                maxHeight < 96.dp -> Shape.STRIP
                maxWidth > maxHeight * 1.6f -> Shape.WIDE
                else -> Shape.SQUARE
            }
            val content: @Composable () -> Unit = {
                when (id) {
                    FoodWidgets.TODAY -> TodayWidget(today, kcal, settings, shape)
                    FoodWidgets.WATER -> WaterWidget(glasses, settings, shape) { target ->
                        for (n in 1..settings.waterGoal) {
                            val key = waterKey(date, n)
                            if ((key in habits) != (n <= target)) onSetHabit(key, n <= target)
                        }
                    }
                    else -> MealsWidget(settings.meals, mealsDone, now.toLocalTime(), shape) { slot -> onSetHabit(mealKey(date, slot.id), true) }
                }
            }
            if (shape == Shape.STRIP) {
                Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Tag(FoodWidgets.tag(id))
                    Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.CenterStart) { content() }
                }
            } else {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Tag(FoodWidgets.tag(id))
                    Box(Modifier.weight(1f).fillMaxWidth()) { content() }
                }
            }
        }
    }
}

@Composable
private fun Tag(text: String) {
    Text(text, style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.4.sp), color = LabelCream, maxLines = 1)
}

private fun grouped(n: Int): String = "%,d".format(n)

// ---------- Hoy ----------

@Composable
private fun TodayWidget(today: List<MealRecord>, kcal: Float, settings: ModuleSettings, shape: Shape) {
    val goal = settings.kcalGoal
    val over = goal > 0 && kcal > goal
    val left = if (goal > 0) kotlin.math.abs(goal - kcal.toInt()) else kcal.toInt()
    val color = if (goal > 0) usageColor(kcal.toLong(), goal.toLong()) else FinanceWhite
    val word = when {
        goal <= 0 -> "Comiste"
        over -> "Te pasaste"
        else -> "Te quedan"
    }
    val fraction = if (goal > 0) (kcal / goal).coerceIn(0f, 1f) else 0f
    val protein = today.sumOf { it.proteinG.toDouble() }.toFloat()
    val fiber = today.sumOf { it.fiberG.toDouble() }.toFloat()
    when (shape) {
        Shape.STRIP -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(grouped(left), style = MaterialTheme.typography.titleLarge, color = color)
                Text("kcal", Modifier.padding(bottom = 3.dp), style = MaterialTheme.typography.labelSmall, color = FinanceWhite)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Bar(protein, settings.proteinGoalG, Protein)
                Bar(fiber, settings.fiberGoalG, Fiber)
            }
        }
        Shape.SQUARE -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Ring(fraction, color, 96.dp, 9.dp) {
                Text(grouped(left), style = MaterialTheme.typography.titleLarge, color = color)
                Text(if (over) "de más" else if (goal > 0) "quedan" else "kcal", style = MaterialTheme.typography.labelSmall, color = FinanceWhite)
            }
        }
        Shape.WIDE -> Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.SpaceBetween) {
                Column {
                    Text(word, style = MaterialTheme.typography.bodySmall, color = color)
                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(grouped(left), style = MaterialTheme.typography.headlineMedium, color = color)
                        Text("kcal", Modifier.padding(bottom = 5.dp), style = MaterialTheme.typography.bodySmall, color = FinanceWhite)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Nutrient("Proteína", protein, settings.proteinGoalG, Protein, Modifier.weight(1f))
                    Nutrient("Fibra", fiber, settings.fiberGoalG, Fiber, Modifier.weight(1f))
                }
            }
            Ring(fraction, color, 92.dp, 8.dp) {
                Text(grouped(kcal.toInt()), style = MaterialTheme.typography.titleMedium, color = FinanceWhite)
                Text("comiste", style = MaterialTheme.typography.labelSmall, color = FinanceMuted)
            }
        }
    }
}

@Composable
private fun Nutrient(name: String, grams: Float, goal: Int, color: Color, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row(Modifier.fillMaxWidth()) {
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1)
            Text("${grams.toInt()} g", style = MaterialTheme.typography.labelSmall, color = FinanceWhite)
        }
        Bar(grams, goal, color)
    }
}

@Composable
private fun Bar(value: Float, goal: Int, color: Color) {
    val fraction = if (goal > 0) (value / goal).coerceIn(0f, 1f) else 0f
    Box(Modifier.fillMaxWidth().height(5.dp).background(Track, RoundedCornerShape(3.dp))) {
        Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(color, RoundedCornerShape(3.dp)))
    }
}

/** A ring that fills by [fraction] in [color], with [inside] centered. */
@Composable
private fun Ring(fraction: Float, color: Color, size: Dp, thickness: Dp, inside: @Composable () -> Unit) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val w = thickness.toPx()
            val box = Size(this.size.width - w, this.size.height - w)
            drawArc(Track, 0f, 360f, false, Offset(w / 2, w / 2), box, style = Stroke(w))
            drawArc(color, -90f, 360f * fraction, false, Offset(w / 2, w / 2), box, style = Stroke(w, cap = StrokeCap.Round))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) { inside() }
    }
}

// ---------- Comidas ----------

/** Food line icons in a 48 box, one per meal icon key: bowl with chopsticks, drumstick, wrap, soup with spoon. */
private val MealPaths = mapOf(
    "comida" to "M5 24H43A19 15 0 0 1 5 24Z M18 39.5H30 M12 24C13.5 20 17 20 18.5 24 M18.5 24C20 20 23.5 20 25 24 M27 21L41 6 M31 22L44 9.5 M14 16C12 14 16 12 14 9 M20.5 15C18.5 13 22.5 11 20.5 8",
    "snack" to "M32 5C40 5 45 12 42 20C39 28 28 30 23.5 25.5C19 21 22 8 32 5Z M23.5 25.5L14 35 M14 35C11 32 6.5 33.5 7.5 37C4.5 38 5.5 43 9.5 42C10.5 45 15.5 44 14.5 40.5C17.5 40.5 17 37 14 35Z M31 11C35 11 37.5 14 36.5 17.5",
    "colacion" to "M15 43L5 33L28 8C31 5 36 5 39 8L40 9C43 12 43 17 40 20Z M28 8C30 14 34 18 40 20 M17 19C20 20 21 23 24 23C27 23 28 26 31 27 M12 25C15 26 16 29 19 29C22 29 23 32 26 33",
    "cena" to "M5 25H43A19 14 0 0 1 5 25Z M18 39.5H30 M29 25L39 10 M39 10C40.5 7 44 7.5 43.5 10.5C43 13 40.5 13.5 39 10 M15 18C13 16 17 14 15 11 M22 17C20 15 24 13 22 10",
)

@Composable
internal fun MealLineIcon(icon: String, color: Color, size: Dp) {
    val path = remember(icon) { PathParser().parsePathString(MealPaths[icon] ?: MealPaths.getValue("comida")).toPath() }
    Canvas(Modifier.size(size)) {
        val k = this.size.minDimension / 48f
        scale(k, k, pivot = Offset.Zero) {
            drawPath(path, color, style = Stroke(2.8f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

private enum class MealState { DONE, NEXT, LATE, PLANNED }

@Composable
private fun MealMark(state: MealState, size: Dp = 10.dp) {
    Canvas(Modifier.size(size)) {
        val s = 1.8.dp.toPx()
        val r = this.size.minDimension / 2
        when (state) {
            MealState.DONE -> drawCircle(MoneyPlenty, r)
            MealState.NEXT -> drawCircle(LauncherAccent, r - s / 2, style = Stroke(s * 1.2f))
            MealState.LATE -> drawCircle(LauncherDanger, r - s / 2, style = Stroke(s))
            MealState.PLANNED -> drawCircle(MoneyLow, r - s / 2, style = Stroke(s, pathEffect = PathEffect.dashPathEffect(floatArrayOf(2.5.dp.toPx(), 2.dp.toPx()))))
        }
    }
}

@Composable
private fun MealsWidget(meals: List<MealSlot>, done: List<Boolean>, now: LocalTime, shape: Shape, onMark: (MealSlot) -> Unit) {
    val reactions = LocalReactions.current
    if (meals.isEmpty()) {
        Text("Sin comidas", style = MaterialTheme.typography.bodyMedium, color = FinanceMuted)
        return
    }
    val nextIndex = done.indexOf(false)
    val next = meals.getOrNull(nextIndex)
    fun state(i: Int) = when {
        done[i] -> MealState.DONE
        now.isAfter(meals[i].time.plusMinutes(45)) -> MealState.LATE
        i == nextIndex -> MealState.NEXT
        else -> MealState.PLANNED
    }
    val mark: () -> Unit = {
        next?.let {
            onMark(it)
            if (done.count { d -> d } + 1 == meals.size) reactions.done() else reactions.tick()
        }
    }
    val shown = meals.take(4)
    when (shape) {
        Shape.STRIP -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.SpaceAround) {
                shown.forEachIndexed { i, slot ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(slot.time.format(hhmm), style = MaterialTheme.typography.labelSmall, color = timeColor(state(i)))
                        MealMark(state(i))
                    }
                }
            }
            if (next != null) Check(40.dp, "Marcar ${next.name}", mark)
        }
        Shape.SQUARE -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            if (next == null) {
                Text("Día completo", style = MaterialTheme.typography.titleMedium, color = MoneyPlenty)
            } else Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(next.time.format(hhmm), style = MaterialTheme.typography.titleLarge, color = if (state(nextIndex) == MealState.LATE) LauncherDanger else TextBlue)
                Text(next.name, style = MaterialTheme.typography.bodySmall, color = FinanceWhite, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    meals.indices.forEach { MealMark(state(it)) }
                }
                if (next != null) Check(44.dp, "Marcar ${next.name}", mark)
            }
        }
        Shape.WIDE -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                shown.forEachIndexed { i, slot ->
                    val st = state(i)
                    Column(
                        Modifier.weight(1f)
                            .then(if (i == nextIndex) Modifier.border(1.dp, LauncherAccent, RoundedCornerShape(14.dp)) else Modifier)
                            .semantics(mergeDescendants = true) { contentDescription = "${slot.name} ${slot.time.format(hhmm)}" }
                            .padding(vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        MealLineIcon(slot.icon, when (st) { MealState.DONE -> FinanceWhite; MealState.NEXT -> TextBlue; MealState.LATE -> LauncherDanger; else -> FinanceMuted }, 28.dp)
                        Text(slot.time.format(hhmm), style = MaterialTheme.typography.labelMedium, color = timeColor(st))
                        MealMark(st)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (next == null) Text("Día completo", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MoneyPlenty)
                else {
                    Text(next.name, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = FinanceWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Check(36.dp, "Marcar ${next.name}", mark)
                }
            }
        }
    }
}

private fun timeColor(state: MealState) = when (state) {
    MealState.NEXT -> TextBlue
    MealState.LATE -> LauncherDanger
    MealState.DONE -> FinanceWhite
    MealState.PLANNED -> FinanceMuted
}

/** ✓ in the action blue: marks the next meal as eaten without opening Comida. */
@Composable
private fun Check(size: Dp, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(size).background(LauncherAccent, CircleShape).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(size * 0.42f)) {
            val w = this.size.width
            val h = this.size.height
            val s = 2.4.dp.toPx()
            drawLine(Color.White, Offset(w * 0.1f, h * 0.55f), Offset(w * 0.4f, h * 0.84f), s, StrokeCap.Round)
            drawLine(Color.White, Offset(w * 0.4f, h * 0.84f), Offset(w * 0.92f, h * 0.18f), s, StrokeCap.Round)
        }
    }
}

// ---------- Agua ----------

@Composable
private fun WaterWidget(count: Int, settings: ModuleSettings, shape: Shape, onSetCount: (Int) -> Unit) {
    val reactions = LocalReactions.current
    val goal = settings.waterGoal
    val ml = settings.waterGlassMl
    val full = count >= goal
    val numColor = if (full) MoneyPlenty else TextBlue
    fun fillTo(target: Int) {
        val value = target.coerceIn(0, goal)
        onSetCount(value)
        if (value > count) {
            if (value == goal) reactions.done() else reactions.tick()
        }
    }
    val drunk = formatMl(count * ml).lowercase()
    val left = if (full) "Meta cumplida" else "Faltan " + formatMl((goal - count) * ml).lowercase()
    @Composable
    fun Glasses(width: Dp, gap: Dp, max: Int) {
        Row(horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.Bottom) {
            // Keep the next empty glass reachable even when the goal exceeds the visible row.
            val first = (count - max + 2).coerceIn(0, (goal - max).coerceAtLeast(0))
            (first until minOf(goal, first + max)).forEach { i ->
                val on = i < count
                Box(Modifier.clickable(role = Role.Button, onClickLabel = "Llenar hasta el vaso ${i + 1}") {
                    fillTo(if (i + 1 == count) count - 1 else i + 1)
                }.semantics { contentDescription = "Vaso ${i + 1}, ${if (on) "lleno" else "vacío"}" }) {
                    Glass(if (on) 1f else 0f, if (on) Water else if (i == count) LauncherAccent else Color.White.copy(alpha = 0.3f), width, dashed = !on && i != count, strokeWidth = if (width < 22.dp) 3.4f else 3f)
                }
            }
        }
    }
    when (shape) {
        Shape.STRIP -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(Modifier.weight(1f)) { Glasses(16.dp, 5.dp, 8) }
            Text(drunk, style = MaterialTheme.typography.titleSmall, color = numColor)
        }
        Shape.SQUARE -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.clickable(role = Role.Button, onClickLabel = if (full) "Vaciar un vaso" else "Registrar un vaso") {
                    fillTo(if (full) count - 1 else count + 1)
                }.semantics { contentDescription = "Agua: $count de $goal vasos" }) {
                    Glass(if (goal > 0) count.toFloat() / goal else 0f, Water, 48.dp, strokeWidth = 2.4f)
                }
                Column {
                    Text(drunk, style = MaterialTheme.typography.titleMedium, color = numColor)
                    Text(left.replaceFirstChar { it.lowercase() }, style = MaterialTheme.typography.labelSmall, color = FinanceWhite, maxLines = 1)
                }
            }
        }
        Shape.WIDE -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val shownCount = minOf(goal, 10)
                val width = ((maxWidth - 6.dp * (shownCount - 1)) / shownCount).coerceAtMost(28.dp)
                Glasses(width, 6.dp, 10)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(drunk, style = MaterialTheme.typography.titleLarge, color = numColor)
                Text(left, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = FinanceWhite, maxLines = 1)
            }
        }
    }
}
