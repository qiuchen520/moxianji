package dev.ink.moxianji

/** 初始页数；之后拖到边缘可以继续加页。 */
const val DEFAULT_PAGES = 2

/** 文件夹在 appId 上就是这个名字，里面装的是 children。 */
const val FOLDER = "folder"

/** dock 里存文件夹时用的前缀：folder:app1;app2 */
const val FOLDER_PREFIX = "folder:"

/** 桌面上的一个占位。dock 里的应用不在这里，避免同一个应用同时出现在两处。 */
data class DeskItem(
    val id: String,
    val appId: String,
    val page: Int,
    val col: Int,
    val row: Int,
    val spanX: Int = 1,
    val spanY: Int = 1,
    /** 只有文件夹才有：里面装的 appId。 */
    val children: List<String> = emptyList(),
    /** 文件夹名字，空着就用默认名。 */
    val title: String = "",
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
    cols: Int,
    rows: Int,
): Cell? {
    if (spanX > cols || spanY > rows) return null
    for (row in 0..(rows - spanY)) {
        for (col in 0..(cols - spanX)) {
            if (items.none { overlaps(it, page, col, row, spanX, spanY) }) return Cell(col, row)
        }
    }
    return null
}

data class Reflowed(val items: List<DeskItem>, val spilled: List<String>)

/** 换尺寸（手机 ↔ 平板）后把占位按顺序重新铺进新网格，放不下的挪到后一页。 */
fun reflowItems(items: List<DeskItem>, cols: Int, rows: Int, pages: Int = DEFAULT_PAGES): Reflowed {
    val placed = mutableListOf<DeskItem>()
    val spilled = mutableListOf<String>()
    var page = 0
    for (item in items.sortedWith(compareBy({ it.page }, { it.row }, { it.col }))) {
        var cell = findFreeCell(placed, page, item.spanX, item.spanY, cols, rows)
        while (cell == null && page < pages - 1) {
            page += 1
            cell = findFreeCell(placed, page, item.spanX, item.spanY, cols, rows)
        }
        if (cell == null) {
            spilled.add(item.appId)
            continue
        }
        placed.add(item.copy(page = page, col = cell.col, row = cell.row))
    }
    return Reflowed(placed, spilled)
}

/** 头行 v4|列数|行数，之后一行一个占位：id|appId|page|col|row|spanX|spanY|children，最后一行 dock|a,b */
fun encodeLayout(
    items: List<DeskItem>,
    dock: List<String>,
    cols: Int,
    rows: Int,
    pages: Int,
): String = buildString {
    append("v7|$cols|$rows|$pages\n")
    for (item in items) {
        append(
            "${item.id}|${item.appId}|${item.page}|${item.col}|${item.row}|" +
                "${item.spanX}|${item.spanY}|${item.children.joinToString(",")}|${item.title}\n",
        )
    }
    append("dock|${dock.joinToString(",")}\n")
}

data class SavedLayout(
    val items: List<DeskItem>,
    val dock: List<String>,
    val cols: Int,
    val rows: Int,
    val pages: Int,
)

fun decodeLayout(raw: String?): SavedLayout? {
    if (raw.isNullOrBlank()) return null
    val lines = raw.lineSequence().toList()
    val head = lines.firstOrNull()?.split("|") ?: return null
    // v3~v7 都能读（老存档不丢）；只有 v7 带页数
    if ((head.size != 3 && head.size != 4) || head[0] !in listOf("v3", "v4", "v5", "v6", "v7")) return null
    val cols = head[1].toIntOrNull() ?: return null
    val rows = head[2].toIntOrNull() ?: return null
    val pages = if (head.size == 4) head[3].toIntOrNull() ?: DEFAULT_PAGES else DEFAULT_PAGES
    val items = mutableListOf<DeskItem>()
    var dock = emptyList<String>()
    for (line in lines.drop(1)) {
        if (line.isBlank()) continue
        if (line.startsWith("dock|")) {
            dock = line.removePrefix("dock|").split(",").filter { it.isNotBlank() }
            continue
        }
        val f = line.split("|")
        if (f.size !in 7..9) continue
        val page = f[2].toIntOrNull() ?: continue
        val col = f[3].toIntOrNull() ?: continue
        val row = f[4].toIntOrNull() ?: continue
        val spanX = f[5].toIntOrNull() ?: continue
        val spanY = f[6].toIntOrNull() ?: continue
        val children = if (f.size >= 8) f[7].split(",").filter { it.isNotBlank() } else emptyList()
        val title = if (f.size == 9) f[8] else ""
        items.add(DeskItem(f[0], f[1], page, col, row, spanX, spanY, children, title))
    }
    return SavedLayout(items, dock, cols, rows, pages)
}

fun isDockFolder(entry: String): Boolean = entry.startsWith(FOLDER_PREFIX)

// dock 里的文件夹编码：folder:<标题>|<id1>;<id2>…  （老数据 folder:<id1>;<id2> 仍然能读，标题为空）
private fun dockFolderBody(entry: String): String = entry.removePrefix(FOLDER_PREFIX)

fun dockFolderChildren(entry: String): List<String> {
    val body = dockFolderBody(entry)
    val ids = if (body.contains("|")) body.substringAfter("|") else body
    return ids.split(";").filter { it.isNotBlank() }
}

fun dockFolderTitle(entry: String): String {
    val body = dockFolderBody(entry)
    return if (body.contains("|")) body.substringBefore("|") else ""
}

fun dockFolderEntry(children: List<String>, title: String = ""): String =
    FOLDER_PREFIX + title.replace("|", "／").replace(";", "，") + "|" + children.joinToString(";")
