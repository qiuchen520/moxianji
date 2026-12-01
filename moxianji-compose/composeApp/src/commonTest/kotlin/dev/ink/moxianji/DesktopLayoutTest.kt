package dev.ink.moxianji

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DesktopLayoutTest {
    @Test
    fun occupiedCellsAreSkipped() {
        val items = listOf(
            DeskItem("a", "chat", 0, 0, 0),
            DeskItem("b", "diary", 0, 2, 0),
        )
        assertEquals(Cell(1, 0), findFreeCell(items, 0, 1, 1))
        // 2×1 要连续两列，只能从第 3 列起
        assertEquals(Cell(3, 0), findFreeCell(items, 0, 2, 1))
    }

    @Test
    fun fullPageHasNoSpace() {
        val items = (0 until COLS * ROWS).map {
            DeskItem("i$it", "chat", 0, it % COLS, it / COLS)
        }
        assertNull(findFreeCell(items, 0, 1, 1))
    }

    @Test
    fun layoutRoundTrip() {
        val items = listOf(
            DeskItem("i0", "chat", 0, 0, 0),
            DeskItem("w0", "widget.quote", 0, 0, 1, spanX = 2, spanY = 1),
        )
        val dock = listOf("chat", "settings")
        val saved = decodeLayout(encodeLayout(items, dock))!!
        assertEquals(items, saved.items)
        assertEquals(dock, saved.dock)
    }

    @Test
    fun brokenLayoutIsIgnored() {
        assertNull(decodeLayout(null))
        assertNull(decodeLayout(""))
        assertNull(decodeLayout("garbage"))
    }
}
