package com.adrian.minimallauncher

import com.adrian.minimallauncher.data.GridSize
import com.adrian.minimallauncher.data.WIDGET_IDS
import com.adrian.minimallauncher.data.WidgetStackConfig
import com.adrian.minimallauncher.data.fits
import com.adrian.minimallauncher.data.placed
import com.adrian.minimallauncher.data.size
import com.adrian.minimallauncher.data.sizesFor
import com.adrian.minimallauncher.ui.components.WIDGET_LABELS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LauncherCoreTest {
    @Test fun everyWidgetHasNameAndSizes() {
        assertEquals(WIDGET_IDS, WIDGET_LABELS.keys)
        WIDGET_IDS.forEach { assertTrue(sizesFor(it).isNotEmpty()) }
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
}
