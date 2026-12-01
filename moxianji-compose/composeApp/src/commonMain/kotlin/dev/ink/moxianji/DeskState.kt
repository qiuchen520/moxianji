package dev.ink.moxianji

import androidx.compose.runtime.mutableStateListOf

/**
 * 桌面状态：网格占位 + dock。改动立刻落盘，重启后还在原处。
 * 同一个应用同一时间只会在一个地方（网格或 dock），所以不存在复制。
 * 列数/行数随屏幕（手机 / 平板）变，换尺寸时按顺序重新铺一遍。
 */
class DeskState(private val store: LayoutStore) {
    val items = mutableStateListOf<DeskItem>()
    val dock = mutableStateListOf<String>()
    var cols = 5
        private set
    var rows = 4
        private set
    private var seq = 0

    init {
        val saved = decodeLayout(store.load())
        if (saved != null) {
            cols = saved.cols
            rows = saved.rows
            items.addAll(saved.items)
            dock.addAll(saved.dock)
        } else {
            seed()
        }
        seq = items.size + dock.size + 1
    }

    /** 屏幕尺寸变了：换成新网格，放不下的按顺序往后铺。 */
    fun configure(cols: Int, rows: Int) {
        if (cols == this.cols && rows == this.rows) return
        this.cols = cols
        this.rows = rows
        val reflowed = reflowItems(items.toList(), cols, rows)
        items.clear()
        items.addAll(reflowed.items)
        for (appId in reflowed.spilled.distinct()) {
            if (appInfo(appId)?.isWidget != true && !dock.contains(appId)) dock.add(appId)
        }
        persist()
    }

    private fun seed() {
        listOf("chat", "characters", "gallery", "diary", "settings").forEachIndexed { i, appId ->
            items.add(DeskItem("i$i", appId, page = 0, col = i, row = 0))
        }
        items.add(DeskItem("w0", "widget.quote", page = 0, col = 0, row = 1, spanX = 2, spanY = 1))
    }

    private fun persist() {
        store.save(encodeLayout(items, dock, cols, rows))
    }

    fun canPlace(page: Int, col: Int, row: Int, spanX: Int, spanY: Int, exceptId: String?): Boolean {
        if (page < 0 || page >= PAGES) return false
        if (col < 0 || row < 0 || col + spanX > cols || row + spanY > rows) return false
        return items.none { it.id != exceptId && overlaps(it, page, col, row, spanX, spanY) }
    }

    fun moveItem(id: String, page: Int, col: Int, row: Int): Boolean {
        val index = items.indexOfFirst { it.id == id }
        if (index < 0) return false
        val item = items[index]
        if (!canPlace(page, col, row, item.spanX, item.spanY, exceptId = id)) return false
        items[index] = item.copy(page = page, col = col, row = row)
        persist()
        return true
    }

    /** 网格 → dock：原位置直接删掉，不是复制。 */
    fun moveToDock(appId: String, index: Int, itemId: String) {
        if (!dock.contains(appId)) dock.add(index.coerceIn(0, dock.size), appId)
        val page = items.firstOrNull { it.id == itemId }?.page ?: 0
        items.removeAll { it.id == itemId }
        compact(page)
        persist()
    }

    fun reorderDock(appId: String, index: Int) {
        val from = dock.indexOf(appId)
        if (from < 0) return
        var to = index.coerceIn(0, dock.size)
        if (to > from) to -= 1
        dock.removeAt(from)
        dock.add(to.coerceIn(0, dock.size), appId)
        persist()
    }

    fun moveFromDock(appId: String, page: Int, col: Int, row: Int): Boolean {
        if (!canPlace(page, col, row, 1, 1, exceptId = null)) return false
        dock.remove(appId)
        items.add(DeskItem("i${seq++}", appId, page, col, row))
        persist()
        return true
    }

    /** 有东西被移走后把这一页压实，桌面上不会留下空档。 */
    private fun compact(page: Int) {
        val pageItems = items.filter { it.page == page }.sortedWith(compareBy({ it.row }, { it.col }))
        if (pageItems.isEmpty()) return
        val placed = mutableListOf<DeskItem>()
        for (item in pageItems) {
            val cell = findFreeCell(placed, page, item.spanX, item.spanY, cols, rows) ?: continue
            placed.add(item.copy(col = cell.col, row = cell.row))
        }
        items.removeAll { it.page == page }
        items.addAll(placed)
    }
}
