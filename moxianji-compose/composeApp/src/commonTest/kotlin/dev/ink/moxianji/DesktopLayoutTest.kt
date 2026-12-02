package dev.ink.moxianji

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DesktopLayoutTest {
    @Test
    fun occupiedCellsAreSkipped() {
        val items = listOf(
            DeskItem("a", "chat", 0, 0, 0),
            DeskItem("b", "diary", 0, 2, 0),
        )
        assertEquals(Cell(1, 0), findFreeCell(items, 0, 1, 1, 5, 4))
        // 2×1 要连续两列，只能从第 3 列起
        assertEquals(Cell(3, 0), findFreeCell(items, 0, 2, 1, 5, 4))
    }

    @Test
    fun fullPageHasNoSpace() {
        val items = (0 until 5 * 4).map {
            DeskItem("i$it", "chat", 0, it % 5, it / 5)
        }
        assertNull(findFreeCell(items, 0, 1, 1, 5, 4))
    }

    @Test
    fun layoutRoundTrip() {
        val items = listOf(
            DeskItem("i0", "chat", 0, 0, 0),
            DeskItem("w0", "widget.quote", 0, 0, 1, spanX = 2, spanY = 1),
            DeskItem("f0", FOLDER, 0, 3, 0, children = listOf("diary", "settings")),
        )
        val dock = listOf("chat", "settings")
        val saved = decodeLayout(encodeLayout(items, dock, 7, 5, 2))!!
        assertEquals(items, saved.items)
        assertEquals(dock, saved.dock)
        assertEquals(7, saved.cols)
        assertEquals(5, saved.rows)
    }

    @Test
    fun oldOrBrokenLayoutIsIgnored() {
        assertNull(decodeLayout(null))
        assertNull(decodeLayout(""))
        // v2 时代的老存档：不认，重新播种
        assertNull(decodeLayout("v2\n"))
    }

    @Test
    fun reflowFitsPhoneLayoutIntoTabletGrid() {
        // 手机 5 列时排在第 4 列的图标，换成 7 列网格后应还在界内
        val items = (0 until 5).map { DeskItem("i$it", "app$it", 0, it, 0) }
        val reflowed = reflowItems(items, 7, 5)
        assertTrue(reflowed.spilled.isEmpty())
        assertEquals(5, reflowed.items.size)
        reflowed.items.forEach {
            assertTrue(it.col in 0 until 7 && it.row in 0 until 5, "越界: $it")
        }
        // 顺序保持
        assertEquals(listOf("app0", "app1", "app2", "app3", "app4"), reflowed.items.map { it.appId })
    }
}
