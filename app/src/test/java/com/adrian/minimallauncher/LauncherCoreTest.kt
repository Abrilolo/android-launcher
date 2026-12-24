package com.adrian.minimallauncher

import com.adrian.minimallauncher.data.ALL_APPS
import com.adrian.minimallauncher.data.DEFAULT_APP_CATEGORIES
import com.adrian.minimallauncher.data.GridSize
import com.adrian.minimallauncher.data.defaultGroupOf
import com.adrian.minimallauncher.data.homeAppsFrom
import com.adrian.minimallauncher.data.NEW_GROUP_ICON
import com.adrian.minimallauncher.data.WIDGET_IDS
import com.adrian.minimallauncher.data.WidgetStackConfig
import com.adrian.minimallauncher.data.APPS_DEFAULT_LAYOUT
import com.adrian.minimallauncher.data.firstFreeSpot
import com.adrian.minimallauncher.data.fits
import com.adrian.minimallauncher.data.homeAppsRow
import com.adrian.minimallauncher.data.withHomeApps
import com.adrian.minimallauncher.data.placed
import com.adrian.minimallauncher.data.allowedSizes
import com.adrian.minimallauncher.data.androidWidgetId
import com.adrian.minimallauncher.data.hasSystemWidget
import com.adrian.minimallauncher.data.offeredProvider
import com.adrian.minimallauncher.data.offeredSystemWidget
import com.adrian.minimallauncher.data.placedSystemWidget
import com.adrian.minimallauncher.data.size
import com.adrian.minimallauncher.data.sizesFor
import com.adrian.minimallauncher.data.withWidgets
import com.adrian.minimallauncher.ui.SECTION_ICONS
import com.adrian.minimallauncher.ui.components.StrokeIcons
import com.adrian.minimallauncher.ui.components.WIDGET_LABELS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherCoreTest {
    @Test fun everyWidgetHasNameAndSizes() {
        assertEquals(WIDGET_IDS, WIDGET_LABELS.keys)
        WIDGET_IDS.forEach { assertTrue(sizesFor(it).isNotEmpty()) }
    }

    @Test fun widgetsOfOtherAppsKeepTheirPlace() {
        val placed = placedSystemWidget(12)
        assertEquals(12, androidWidgetId(placed))
        assertNull(androidWidgetId("clock"))
        val offered = offeredSystemWidget("com.a/com.a.Widget")
        assertEquals("com.a/com.a.Widget", offeredProvider(offered))
        assertNull(androidWidgetId(offered))
        val stack = WidgetStackConfig("s", listOf(placed), col = 0, row = 0, w = 4, h = 5)
        assertTrue(stack.hasSystemWidget)
        assertTrue(stack.size in stack.allowedSizes())
        assertEquals(0f, stack.bgAlpha)
        assertFalse(WidgetStackConfig("c", listOf("alarms")).hasSystemWidget)
    }

    @Test fun widgetsOfOtherAppsJoinStacks() {
        val a = placedSystemWidget(1)
        val b = placedSystemWidget(2)
        val phone = WidgetStackConfig("s", listOf(a), col = 0, row = 0, w = 4, h = 2)
        // Among themselves they keep their own background and any size.
        val both = phone.withWidgets(listOf(b))
        assertEquals(listOf(a, b), both.widgetIds)
        assertEquals(0f, both.bgAlpha)
        assertTrue(GridSize(4, 5) in both.allowedSizes())
        // With one of the launcher's own there is a card, and only the sizes both accept.
        val mixed = phone.withWidgets(listOf("alarms"))
        assertEquals(1f, mixed.bgAlpha)
        assertEquals(sizesFor("alarms").toSet(), mixed.allowedSizes().toSet())
        assertEquals(1f, WidgetStackConfig("c", listOf("clock")).withWidgets(listOf("alarms")).bgAlpha)
    }

    @Test fun unplacedStacksGetTheirOwnCells() {
        val stacks = listOf(
            WidgetStackConfig("a", listOf("alarms")),
            WidgetStackConfig("b", listOf("world")),
            WidgetStackConfig("c", listOf("clock"), span = 2),
        ).placed()
        assertEquals(listOf(0 to 0, 2 to 0, 0 to 2), stacks.map { it.col to it.row })
        assertEquals(GridSize(4, 2), stacks.last().size)
        assertFalse(stacks.fits(1, 1, 2, 2))
    }

    @Test fun smallWidgetsGoBesideTheHomeApps() {
        val clock = APPS_DEFAULT_LAYOUT
        assertEquals(2, clock.homeAppsRow(5))
        assertEquals(2 to 2, clock.withHomeApps(5).firstFreeSpot(2, 2))
        // A wide one goes below, and neither moves the apps.
        assertEquals(0 to 7, clock.withHomeApps(5).firstFreeSpot(4, 2))
        val beside = clock + WidgetStackConfig("a", listOf("alarms"), col = 2, row = 2, w = 2, h = 2)
        assertEquals(2, beside.homeAppsRow(5))
        // One dropped over the apps pushes them below it.
        assertEquals(4, (clock + WidgetStackConfig("a", listOf("alarms"), col = 0, row = 2, w = 2, h = 2)).homeAppsRow(5))
    }

    @Test fun appsStartInTheirGroup() {
        val ids = DEFAULT_APP_CATEGORIES.map { it.id }
        assertEquals(ids.distinct(), ids)
        assertEquals("work", defaultGroupOf("com.google.android.gm", isGame = false))
        assertEquals("social", defaultGroupOf("com.instagram.android", isGame = false))
        assertEquals("entertainment", defaultGroupOf("com.netflix.mediaclient", isGame = false))
        assertEquals("games", defaultGroupOf("some.new.game", isGame = true))
        assertEquals(ALL_APPS, defaultGroupOf("some.new.app", isGame = false))
    }

    @Test fun everySectionHasItsOwnIcon() {
        val icons = DEFAULT_APP_CATEGORIES.map { it.icon }
        assertEquals(icons.distinct(), icons)
        val choices = SECTION_ICONS.map { it.key }
        assertEquals(choices.distinct(), choices)
        assertTrue(choices.containsAll(icons + NEW_GROUP_ICON))
        choices.forEach { assertTrue(it, it in StrokeIcons.all) }
    }

    @Test fun homeKeepsTheAppsItHadBeforeTheGroups() {
        val home = homeAppsFrom(mapOf("com.google.android.gm" to "apps", "com.android.settings" to "all"))
        assertTrue("com.google.android.gm" in home)
        assertTrue("com.whatsapp" in home)
        assertFalse("com.android.settings" in home)
    }
}
