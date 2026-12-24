package com.adrian.minimallauncher.data

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/** The three ways an app is kept away, from soft to strict; [NONE] leaves it alone. */
enum class BlockType {
    NONE,
    /** Out of the lists during a schedule, but searching finds it and it opens. */
    HIDE,
    /** Not even in the search during a schedule, and it does not open from anywhere. */
    SCHEDULE,
    /** Opens in short stretches with a rest between them, up to a daily total. */
    LIMIT,
}

/** A stretch of the day in which hidden and blocked apps are kept away. [days] are the days it starts on. */
data class FocusWindow(
    val name: String,
    val start: LocalTime,
    val end: LocalTime,
    val days: Set<DayOfWeek> = DayOfWeek.entries.toSet(),
    val enabled: Boolean = true,
) {
    /** When the stretch that includes [now] ends, or null outside it. Same start and end is a whole day. */
    fun endFrom(now: LocalDateTime): LocalDateTime? {
        if (!enabled) return null
        // Today's, or yesterday's when it crosses midnight.
        for (date in listOf(now.toLocalDate(), now.toLocalDate().minusDays(1))) {
            if (date.dayOfWeek !in days) continue
            val from = date.atTime(start)
            val to = if (end > start) date.atTime(end) else date.plusDays(1).atTime(end)
            if (now >= from && now < to) return to
        }
        return null
    }
}

/** The hours of the day a limited app may be opened in, every day. Same start and end is the whole day. */
data class OpenHours(val start: LocalTime = LocalTime.of(14, 30), val end: LocalTime = LocalTime.of(22, 0)) {
    private fun has(time: LocalTime) = when {
        end > start -> time >= start && time < end
        end < start -> time >= start || time < end
        else -> true
    }

    /** [at] itself when it is inside these hours, or the next time they start. */
    fun nextOpen(at: LocalDateTime): LocalDateTime = when {
        has(at.toLocalTime()) -> at
        at.toLocalTime() < start -> at.toLocalDate().atTime(start)
        else -> at.toLocalDate().plusDays(1).atTime(start)
    }

    /** Whether every moment of [other] is also in these hours. */
    fun contains(other: OpenHours) = (0 until DAY_MINUTES).all { LocalTime.ofSecondOfDay(it * 60L).let { t -> !other.has(t) || has(t) } }
}

/** Shared by every limited app; each app has its own count. */
data class UsageLimit(val dailyMinutes: Int = 30, val sessionMinutes: Int = 10, val restMinutes: Int = 60)

/** What a limited app has used on [day] (epoch day). Times are epoch milliseconds. */
data class AppUsage(val day: Long = 0, val usedMs: Long = 0, val sessionMs: Long = 0, val lastAt: Long = 0, val restUntil: Long = 0) {
    // An earlier day only happens when the date is moved back: the count goes on.
    private fun on(day: Long) = if (day <= this.day) this else AppUsage(day)

    /** Adds [ms] in front of the user. Filling a stretch starts the rest; a pause as long as the rest starts a new stretch. */
    fun plus(ms: Long, now: Long, day: Long, limit: UsageLimit): AppUsage {
        val current = on(day)
        val rested = now - current.lastAt >= limit.restMinutes * MINUTE_MS
        val session = (if (rested) 0 else current.sessionMs) + ms
        val full = session >= limit.sessionMinutes * MINUTE_MS
        return current.copy(
            usedMs = current.usedMs + ms,
            sessionMs = if (full) 0 else session,
            lastAt = now,
            restUntil = if (full) now + limit.restMinutes * MINUTE_MS else current.restUntil,
        )
    }

    fun state(now: Long, day: Long, limit: UsageLimit): BlockState {
        val current = on(day)
        return when {
            current.usedMs >= limit.dailyMinutes * MINUTE_MS -> BlockState.Spent
            now < current.restUntil -> BlockState.Resting(LocalDateTime.ofInstant(Instant.ofEpochMilli(current.restUntil), ZoneId.systemDefault()))
            else -> BlockState.Open
        }
    }
}

const val MINUTE_MS = 60_000L
private const val DAY_MINUTES = 24 * 60
const val WEEK_MS = 7 * DAY_MINUTES * MINUTE_MS

/** The most a limited app can be given in a day. */
const val MAX_DAILY_MINUTES = 60

/** How many times the blocks can be loosened in any seven days in a row. */
const val CHANGES_PER_WEEK = 3

/** How long the phone screen that turns the block off stays open after spending a change on it. */
const val PASS_MS = 10 * MINUTE_MS

/** The changes that still count at [now]. */
fun recentChanges(changes: List<Long>, now: Long): List<Long> = changes.filter { now - it < WEEK_MS }

/** What happens with an app right now. */
sealed interface BlockState {
    data object Open : BlockState
    /** Only out of the lists. */
    data object Hidden : BlockState
    data class OutOfSchedule(val until: LocalDateTime) : BlockState
    data class Resting(val until: LocalDateTime) : BlockState
    /** The day's time is used up. */
    data object Spent : BlockState
    /** A limited app whose time can't be counted because the phone-wide block is off. */
    data object ServiceOff : BlockState
    /** The phone screen that turns the block off. */
    data object Guarded : BlockState

    /** Whether opening it is refused. */
    val blocks: Boolean get() = this is OutOfSchedule || this is Resting || this is Spent || this is ServiceOff || this is Guarded
    /** Whether the app lists leave it out. */
    val unlisted: Boolean get() = this is Hidden || this is OutOfSchedule
}

data class BlockConfig(
    val rules: Map<String, BlockType> = emptyMap(),
    val windows: List<FocusWindow> = DEFAULT_WINDOWS,
    val limit: UsageLimit = UsageLimit(),
    /** Limited apps that only open in some hours; the others can use their time all day. */
    val hours: Map<String, OpenHours> = emptyMap(),
) {
    /** The apps that are really refused; hiding only tidies the lists. */
    val strict: Map<String, BlockType> get() = rules.filterValues { it == BlockType.SCHEDULE || it == BlockType.LIMIT }

    /** The end of the current schedule, following the ones that start right when another ends; null outside all of them. */
    fun focusUntil(now: LocalDateTime): LocalDateTime? {
        var until = windows.mapNotNull { it.endFrom(now) }.maxOrNull() ?: return null
        // A week of steps at most: schedules that cover everything have no end.
        val horizon = now.plusDays(7)
        while (until < horizon) until = windows.mapNotNull { it.endFrom(until) }.maxOrNull() ?: break
        return until
    }

    /**
     * Whether [next] gives more room than this: a blocked or limited app changes its rule, more time is allowed, or
     * the schedules leave free some moment they covered, or a limited app opens in more hours. Hiding is not counted, since a hidden app opens anyway.
     */
    fun loosenedBy(next: BlockConfig): Boolean {
        if (strict.any { (pkg, type) -> next.rules[pkg] != type }) return true
        val moreHours = strict.any { (pkg, type) ->
            val now = hours[pkg]
            type == BlockType.LIMIT && now != null && !now.contains(next.hours[pkg] ?: ALL_DAY)
        }
        if (moreHours) return true
        if (BlockType.LIMIT in strict.values) {
            if (next.limit.dailyMinutes > limit.dailyMinutes || next.limit.sessionMinutes > limit.sessionMinutes || next.limit.restMinutes < limit.restMinutes) return true
        }
        return BlockType.SCHEDULE in strict.values && !next.coveredMinutes().containsAll(coveredMinutes())
    }

    /** Minutes of the week inside some schedule. */
    private fun coveredMinutes(): Set<Int> = buildSet {
        windows.filter { it.enabled }.forEach { w ->
            val from = w.start.toSecondOfDay() / 60
            val length = Math.floorMod(w.end.toSecondOfDay() / 60 - from, DAY_MINUTES).let { if (it == 0) DAY_MINUTES else it }
            w.days.forEach { day -> repeat(length) { add((day.ordinal * DAY_MINUTES + from + it) % (7 * DAY_MINUTES)) } }
        }
    }

    fun stateOf(packageName: String, type: BlockType, usage: AppUsage?, now: LocalDateTime): BlockState {
        if (packageName in NEVER_BLOCKED) return BlockState.Open
        return when (type) {
            BlockType.NONE -> BlockState.Open
            BlockType.HIDE -> if (focusUntil(now) != null) BlockState.Hidden else BlockState.Open
            BlockType.SCHEDULE -> focusUntil(now)?.let(BlockState::OutOfSchedule) ?: BlockState.Open
            BlockType.LIMIT -> {
                val open = hours[packageName] ?: ALL_DAY
                val next = open.nextOpen(now)
                if (next != now) return BlockState.OutOfSchedule(next)
                val state = (usage ?: AppUsage()).state(now.epochMs(), now.toLocalDate().toEpochDay(), limit)
                // A rest that ends after closing time lasts until the next opening.
                if (state is BlockState.Resting) BlockState.Resting(open.nextOpen(state.until)) else state
            }
        }
    }
}

fun LocalDateTime.epochMs(): Long = atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

private val ALL_DAY = OpenHours(LocalTime.MIDNIGHT, LocalTime.MIDNIGHT)

val DEFAULT_WINDOWS = listOf(
    FocusWindow("Mañana", LocalTime.of(6, 0), LocalTime.NOON),
    FocusWindow("Trabajo", LocalTime.NOON, LocalTime.of(18, 0)),
)

/** Calls and the phone's settings always open: they are the way out if something goes wrong. */
val NEVER_BLOCKED = setOf(
    "com.android.settings", "com.android.phone", "com.android.server.telecom", "com.android.emergency",
    "com.samsung.android.dialer", "com.google.android.dialer", "com.samsung.android.incallui",
)
