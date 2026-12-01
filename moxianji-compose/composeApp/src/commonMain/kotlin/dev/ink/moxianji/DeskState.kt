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
        val saved = decodeLayout(store.get("desktop"))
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

    /**
     * 屏幕尺寸变了只换网格大小，不动已保存的摆位：
     * 在手机上摆好的桌面，横竖屏来回转也不会被重排丢掉。
     */
    fun configure(cols: Int, rows: Int) {
        if (cols == this.cols && rows == this.rows) return
        this.cols = cols
        this.rows = rows
    }

    /** 拖拽/编辑开始时调用：把临时视图落成正式布局并保存。 */
    fun commitView() {
        val view = viewFor()
        if (view.size == items.size && view != items) {
            items.clear()
            items.addAll(view)
            persist()
        }
    }

    /**
     * 真正动手改布局之前，先把「临时重排视图」变成正式布局。
     * 否则拖动时算的是临时视图、写的是原布局，两边不一致，图标会自己跳回去。
     */
    private fun syncView() {
        val view = viewFor()
        if (view.size == items.size && view != items) {
            items.clear()
            items.addAll(view)
        }
    }

    /** 当前屏幕实际显示的样子：都在界内就按原样；有越界的才临时重排（不落盘）。 */
    fun viewFor(): List<DeskItem> {
        val allInside = items.all {
            it.col + it.spanX <= cols && it.row + it.spanY <= rows
        }
        return if (allInside) items.toList() else reflowItems(items.toList(), cols, rows).items
    }

    private fun seed() {
        items.add(DeskItem("w0", "widget.clock", page = 0, col = 0, row = 0, spanX = 2, spanY = 1))
        items.add(DeskItem("w1", "widget.quote", page = 0, col = 2, row = 0, spanX = 2, spanY = 1))
        listOf("chat", "characters", "gallery", "diary", "settings").forEachIndexed { i, appId ->
            items.add(DeskItem("i$i", appId, page = 0, col = i, row = 1))
        }
    }

    /** 从组件库加一个组件到第一个空位。 */
    fun addWidget(appId: String): Boolean {
        syncView()
        val spanX = 2
        val spanY = 1
        for (page in 0 until PAGES) {
            val cell = findFreeCell(items, page, spanX, spanY, cols, rows) ?: continue
            items.add(DeskItem("i${seq++}", appId, page, cell.col, cell.row, spanX, spanY))
            persist()
            return true
        }
        return false
    }

    /** 编辑模式里点叉：应用回 dock，组件/文件夹直接撤掉。 */
    fun removeItem(id: String) {
        syncView()
        val item = items.firstOrNull { it.id == id } ?: return
        items.removeAll { it.id == id }
        if (item.appId == FOLDER) {
            item.children.forEach { if (!dock.contains(it)) dock.add(it) }
        } else if (appInfo(item.appId)?.isWidget != true && !dock.contains(item.appId)) {
            dock.add(item.appId)
        }
        persist()
    }

    private fun persist() {
        store.put("desktop", encodeLayout(items, dock, cols, rows))
    }

    fun canPlace(page: Int, col: Int, row: Int, spanX: Int, spanY: Int, exceptId: String?): Boolean {
        if (page < 0 || page >= PAGES) return false
        if (col < 0 || row < 0 || col + spanX > cols || row + spanY > rows) return false
        return viewFor().none { it.id != exceptId && overlaps(it, page, col, row, spanX, spanY) }
    }

    fun moveItem(id: String, page: Int, col: Int, row: Int): Boolean {
        syncView()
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
        if (appId == FOLDER) return
        syncView() // 文件夹不进 dock，避免拖下去就没了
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
        syncView()
        if (!canPlace(page, col, row, 1, 1, exceptId = null)) return false
        dock.remove(appId)
        items.add(DeskItem("i${seq++}", appId, page, col, row))
        persist()
        return true
    }

    /**
     * 把应用压到另一个应用上：合成文件夹；压到文件夹上：放进去。
     * draggedItemId 为空表示这个应用是从 dock 里拖出来的。
     */
    fun combine(targetId: String, appId: String, draggedItemId: String?): Boolean {
        syncView()
        val targetIndex = items.indexOfFirst { it.id == targetId }
        if (targetIndex < 0) return false
        val target = items[targetIndex]
        if (target.spanX != 1 || target.spanY != 1) return false
        if (appInfo(appId)?.isWidget == true) return false
        val fallen = if (target.appId == FOLDER) {
            (target.children + appId).distinct()
        } else {
            listOf(target.appId, appId).distinct()
        }
        items[targetIndex] = target.copy(appId = FOLDER, children = fallen)
        if (draggedItemId != null) items.removeAll { it.id == draggedItemId } else dock.remove(appId)
        persist()
        return true
    }

    /** 把文件夹里的应用拿出来放回桌面；空了就把文件夹删掉。 */
    fun removeFromFolder(folderId: String, appId: String) {
        syncView()
        val index = items.indexOfFirst { it.id == folderId }
        if (index < 0) return
        val folder = items[index]
        val rest = folder.children - appId
        // 文件夹还在的话，它自己那格也要占着，不然拿出来的应用会堆在文件夹身上
        if (rest.isEmpty()) items.removeAt(index) else items[index] = folder.copy(children = rest)
        val cell = findFreeCell(items, folder.page, 1, 1, cols, rows)
        when {
            cell != null -> items.add(DeskItem("i${seq++}", appId, folder.page, cell.col, cell.row))
            !dock.contains(appId) -> dock.add(appId)
        }
        persist()
    }

    fun renameItem(id: String, name: String) {
        val index = items.indexOfFirst { it.id == id }
        if (index < 0) return
        items[index] = items[index].copy(title = name.trim())
        persist()
    }

    /** 文件夹/组件拉角改大小。 */
    fun resizeItem(id: String, spanX: Int, spanY: Int): Boolean {
        syncView()
        val index = items.indexOfFirst { it.id == id }
        if (index < 0) return false
        val item = items[index]
        val sx = spanX.coerceIn(1, cols - item.col)
        val sy = spanY.coerceIn(1, rows - item.row)
        if (!canPlace(item.page, item.col, item.row, sx, sy, exceptId = id)) return false
        items[index] = item.copy(spanX = sx, spanY = sy)
        persist()
        return true
    }

    /** 组件/文件夹落到放不下的位置时，退而求其次放到这一页的第一个空位。 */
    fun placeAnywhere(id: String, page: Int): Boolean {
        syncView()
        val index = items.indexOfFirst { it.id == id }
        if (index < 0) return false
        val item = items[index]
        val cell = findFreeCell(
            items.filter { it.id != id },
            page,
            item.spanX,
            item.spanY,
            cols,
            rows,
        ) ?: return false
        items[index] = item.copy(page = page, col = cell.col, row = cell.row)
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
