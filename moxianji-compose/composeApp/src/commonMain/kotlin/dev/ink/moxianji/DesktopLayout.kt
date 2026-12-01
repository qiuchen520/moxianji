package dev.ink.moxianji

/** 桌面网格尺寸：5 列 × 4 行，2 页。 */
const val COLS = 5
const val ROWS = 4
const val PAGES = 2

/** 桌面上的一个占位。dock 里的应用不在这里，避免同一个应用同时出现在两处。 */
data class DeskItem(
    val id: String,
    val appId: String,
    val page: Int,
    val col: Int,
    val row: Int,
    val spanX: Int = 1,
    val spanY: Int = 1,
)

data class Cell(val col: Int, val row: Int)

fun overlaps(item: DeskItem, page: Int, col: Int, row: Int, spanX: Int, spanY: Int): Boolean =
    item.page == page &&
        col < item.col + item.spanX && item.col < col + spanX &&
        row < item.row + item.spanY && item.row < row + spanY

/** 找这一页第一个放得下的空格。 */
fun findFreeCell(
    items: List<DeskItem>,
    page: Int,
    spanX: Int,
    spanY: Int,
    cols: Int = COLS,
    rows: Int = ROWS,
): Cell? {
    if (spanX > cols || spanY > rows) return null
    for (row in 0..(rows - spanY)) {
        for (col in 0..(cols - spanX)) {
            if (items.none { overlaps(it, page, col, row, spanX, spanY) }) return Cell(col, row)
        }
    }
    return null
}

/** 一行一个占位：id|appId|page|col|row|spanX|spanY，最后一行 dock|appId,appId */
fun encodeLayout(items: List<DeskItem>, dock: List<String>): String = buildString {
    append("v2\n")
    for (item in items) {
        append("${item.id}|${item.appId}|${item.page}|${item.col}|${item.row}|${item.spanX}|${item.spanY}\n")
    }
    append("dock|${dock.joinToString(",")}\n")
}

data class SavedLayout(val items: List<DeskItem>, val dock: List<String>)

fun decodeLayout(raw: String?): SavedLayout? {
    if (raw.isNullOrBlank() || !raw.startsWith("v2\n")) return null
    val items = mutableListOf<DeskItem>()
    var dock = emptyList<String>()
    for (line in raw.lineSequence().drop(1)) {
        if (line.isBlank()) continue
        if (line.startsWith("dock|")) {
            dock = line.removePrefix("dock|").split(",").filter { it.isNotBlank() }
            continue
        }
        val f = line.split("|")
        if (f.size != 7) continue
        val page = f[2].toIntOrNull() ?: continue
        val col = f[3].toIntOrNull() ?: continue
        val row = f[4].toIntOrNull() ?: continue
        val spanX = f[5].toIntOrNull() ?: continue
        val spanY = f[6].toIntOrNull() ?: continue
        items.add(DeskItem(f[0], f[1], page, col, row, spanX, spanY))
    }
    return SavedLayout(items, dock)
}
