package com.adrian.minimallauncher

import com.adrian.minimallauncher.data.AppUsage
import com.adrian.minimallauncher.data.BlockConfig
import com.adrian.minimallauncher.data.BlockState
import com.adrian.minimallauncher.data.BlockType
import com.adrian.minimallauncher.data.FocusWindow
import com.adrian.minimallauncher.data.MINUTE_MS
import com.adrian.minimallauncher.data.OpenHours
import com.adrian.minimallauncher.data.UsageLimit
import com.adrian.minimallauncher.data.WEEK_MS
import com.adrian.minimallauncher.data.recentChanges
import com.adrian.minimallauncher.data.decodeUsage
import com.adrian.minimallauncher.data.encodeUsage
import com.adrian.minimallauncher.data.epochMs
import java.time.DayOfWeek
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppBlocksTest {
    // 2026-12-22 is a Tuesday.
    private fun at(hour: Int, minute: Int = 0, day: Int = 22) = LocalDateTime.of(2026, 12, day, hour, minute)
    private val config = BlockConfig()
    private val limit = UsageLimit(dailyMinutes = 30, sessionMinutes = 10, restMinutes = 60)

    /** Uses the app second by second, as the service counts it. */
    private fun AppUsage.use(from: LocalDateTime, minutes: Int): AppUsage =
        (1..minutes * 60).fold(this) { u, s -> from.plusSeconds(s.toLong()).let { u.plus(1_000, it.epochMs(), it.toLocalDate().toEpochDay(), limit) } }

    private fun AppUsage.at(time: LocalDateTime) = state(time.epochMs(), time.toLocalDate().toEpochDay(), limit)

    @Test fun hiddenAppsLeaveTheListsButStillOpen() {
        val state = config.stateOf("a", BlockType.HIDE, null, at(10))
        assertEquals(BlockState.Hidden, state)
        assertTrue(state.unlisted)
        assertFalse(state.blocks)
        assertEquals(BlockState.Open, config.stateOf("a", BlockType.HIDE, null, at(20)))
    }

    @Test fun scheduledAppsAreRefusedUntilTheLastLinkedScheduleEnds() {
        val state = config.stateOf("a", BlockType.SCHEDULE, null, at(10))
        assertEquals(BlockState.OutOfSchedule(at(18)), state)
        assertTrue(state.blocks)
        assertEquals(BlockState.Open, config.stateOf("a", BlockType.SCHEDULE, null, at(18)))
    }

    @Test fun aScheduleCrossingMidnightBelongsToTheDayItStarts() {
        val night = FocusWindow("Noche", LocalTime.of(22, 0), LocalTime.of(6, 0), setOf(DayOfWeek.TUESDAY))
        assertEquals(at(6, day = 23), night.endFrom(at(23)))
        assertEquals(at(6, day = 23), night.endFrom(at(3, day = 23)))
        assertNull(night.endFrom(at(3)))
        assertNull(night.copy(enabled = false).endFrom(at(23)))
    }

    @Test fun schedulesCoveringEverythingDoNotLoopForever() {
        val always = config.copy(windows = listOf(FocusWindow("Siempre", LocalTime.MIDNIGHT, LocalTime.MIDNIGHT)))
        assertTrue(always.stateOf("a", BlockType.SCHEDULE, null, at(10)).blocks)
    }

    @Test fun limitedAppsRestBetweenStretchesAndEndAtTheDailyTotal() {
        var usage = AppUsage().use(at(9), 9)
        assertEquals(BlockState.Open, usage.at(at(9, 9)))
        usage = usage.use(at(9, 9), 1)
        assertEquals(BlockState.Resting(at(10, 10)), usage.at(at(9, 30)))
        assertEquals(BlockState.Open, usage.at(at(10, 10)))
        usage = usage.use(at(10, 10), 10).use(at(12), 10)
        assertEquals(30 * MINUTE_MS, usage.usedMs)
        assertEquals(BlockState.Spent, usage.at(at(23)))
        assertEquals(BlockState.Open, usage.at(at(8, day = 23)))
    }

    @Test fun leavingForAWholeRestStartsANewStretch() {
        val usage = AppUsage().use(at(9), 8).use(at(11), 8)
        assertEquals(BlockState.Open, usage.at(at(11, 8)))
        // Leaving for a moment does not.
        assertTrue(usage.use(at(11, 12), 2).at(at(11, 14)).blocks)
    }

    @Test fun aLimitedAppWithHoursOnlyOpensInsideThem() {
        val instagram = config.copy(rules = mapOf("ig" to BlockType.LIMIT), hours = mapOf("ig" to OpenHours()), limit = limit)
        fun state(usage: AppUsage?, time: LocalDateTime) = instagram.stateOf("ig", BlockType.LIMIT, usage, time)

        assertEquals(BlockState.OutOfSchedule(at(14, 30)), state(null, at(9)))
        assertEquals(BlockState.OutOfSchedule(at(14, 30)), state(null, at(14, 29)))
        assertEquals(BlockState.Open, state(null, at(14, 30)))
        assertEquals(BlockState.Open, state(null, at(21, 59)))
        assertEquals(BlockState.OutOfSchedule(at(14, 30, day = 23)), state(null, at(22)))

        // The rest would end at 22:40, when it is closed.
        assertEquals(BlockState.Resting(at(14, 30, day = 23)), state(AppUsage().use(at(21, 30), 10), at(21, 45)))
        val spent = AppUsage().use(at(15), 10).use(at(17), 10).use(at(19), 10)
        assertEquals(BlockState.Spent, state(spent, at(21)))
        assertEquals(BlockState.Open, state(spent, at(14, 30, day = 23)))
        // Another limited app keeps the whole day.
        assertEquals(BlockState.Open, instagram.stateOf("other", BlockType.LIMIT, null, at(9)))
    }

    @Test fun hoursCrossingMidnightStayOpen() {
        val night = OpenHours(LocalTime.of(22, 0), LocalTime.of(1, 0))
        assertEquals(at(0, 30), night.nextOpen(at(0, 30)))
        assertEquals(at(22), night.nextOpen(at(1)))
    }

    @Test fun onlyMoreHoursCountAsAChange() {
        val allDay = config.copy(rules = mapOf("ig" to BlockType.LIMIT))
        fun hours(from: Int, to: Int) = allDay.copy(hours = mapOf("ig" to OpenHours(LocalTime.of(from, 0), LocalTime.of(to, 0))))
        assertFalse(allDay.loosenedBy(hours(14, 22)))
        assertFalse(hours(14, 22).loosenedBy(hours(15, 21)))
        assertFalse(hours(14, 22).loosenedBy(hours(14, 22)))
        assertTrue(hours(14, 22).loosenedBy(allDay))
        assertTrue(hours(14, 22).loosenedBy(hours(13, 22)))
        assertTrue(hours(14, 22).loosenedBy(hours(14, 23)))
        assertTrue(hours(14, 22).loosenedBy(hours(16, 16)))
    }

    @Test fun callsAndPhoneSettingsAlwaysOpen() {
        assertEquals(BlockState.Open, config.stateOf("com.android.settings", BlockType.SCHEDULE, null, at(10)))
    }

    @Test fun movingTheDateBackKeepsTheCount() {
        val usage = AppUsage().use(at(9), 10).use(at(11), 10).use(at(13), 10)
        assertEquals(BlockState.Spent, usage.at(at(9, day = 21)))
    }

    @Test fun onlyLooseningCountsAsAChange() {
        val base = config.copy(rules = mapOf("b" to BlockType.SCHEDULE, "l" to BlockType.LIMIT, "h" to BlockType.HIDE))
        fun rule(pkg: String, type: BlockType) = base.copy(rules = base.rules + (pkg to type))
        fun limit(l: UsageLimit) = base.copy(limit = l)
        fun windows(vararg w: FocusWindow) = base.copy(windows = w.toList())
        val (morning, work) = base.windows

        listOf(
            base, rule("new", BlockType.SCHEDULE), rule("h", BlockType.LIMIT), rule("h", BlockType.NONE),
            limit(UsageLimit(20, 5, 90)),
            windows(morning, work.copy(name = "Otro", end = LocalTime.of(20, 0))),
            // The same hours in one piece.
            windows(morning.copy(end = work.end)),
        ).forEach { assertFalse(base.loosenedBy(it)) }

        listOf(
            rule("b", BlockType.NONE), rule("b", BlockType.LIMIT), rule("l", BlockType.SCHEDULE), rule("l", BlockType.HIDE),
            limit(UsageLimit(35, 10, 60)), limit(UsageLimit(30, 15, 60)), limit(UsageLimit(30, 10, 45)),
            windows(morning), windows(morning.copy(enabled = false), work),
            windows(morning, work.copy(days = work.days - DayOfWeek.MONDAY)), windows(morning.copy(start = LocalTime.of(6, 1)), work),
        ).forEach { assertTrue(base.loosenedBy(it)) }
    }

    @Test fun changesComeBackAfterSevenDays() {
        val now = at(10).epochMs()
        assertEquals(listOf(now - WEEK_MS + 1, now), recentChanges(listOf(now - WEEK_MS, now - WEEK_MS + 1, now), now))
    }

    @Test fun usageSurvivesSaving() {
        val usage = mapOf("com.a" to AppUsage(1, 2, 3, 4, 5), "com.b" to AppUsage(6))
        assertEquals(usage, decodeUsage(encodeUsage(usage)))
        assertTrue(decodeUsage("").isEmpty())
    }
}
