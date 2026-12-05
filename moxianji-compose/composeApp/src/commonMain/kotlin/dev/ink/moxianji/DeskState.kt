package dev.ink.moxianji

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 桌面状态：网格占位 + dock。改动立刻落盘，重启后还在原处。
 * 同一个应用同一时间只会在一个地方（网格或 dock），所以不存在复制。
 * 列数/行数随屏幕（手机 / 平板）变，换尺寸时按顺序重新铺一遍。
 */
class DeskState(private val store: LayoutStore) {
    val items = mutableStateListOf<DeskItem>()
    val dock = mutableStateListOf<String>()
    /** 应用商场里「删除」的内置应用：不显示在桌面，但随时能装回来。 */
    val hidden = mutableStateListOf<String>()
    var cols = 5
        private set
    var rows = 4
        private set
    /** 页数：初始 2 页，拖到边缘可以继续加。 */
    var pageCount by mutableStateOf(DEFAULT_PAGES)
        private set
    private var seq = 0

    init {
        store.get("hidden")?.split(",")?.filter { it.isNotBlank() }?.let { hidden.addAll(it) }
        val saved = decodeLayout(store.get("desktop"))
        if (saved != null) {
            cols = saved.cols
            rows = saved.rows
            pageCount = saved.pages.coerceAtLeast(1)
            items.addAll(saved.items)
            dock.addAll(saved.dock)
        } else {
            seed()
        }
        seq = items.size + dock.size + 1
        // 老版本存过的脏数据：id 可能重复（拖一个另一个跟着动）、应用可能在桌面和 dock 各有一份
        val seen = mutableSetOf<String>()
        for (i in items.indices) {
            if (!seen.add(items[i].id)) items[i] = items[i].copy(id = nextId())
        }
        val dockSeen = mutableSetOf<String>()
        val cleanedDock = dock.toList().filter { dockSeen.add(it) }
        dock.clear()
        dock.addAll(cleanedDock)
        if (items.isNotEmpty() || dock.isNotEmpty()) persist()
        trimEmptyPages()
    }

    /**
     * 清洗掉「应用已经不存在」的残留：模块被删、占位应用下线之后，
     * 桌面上会留下看不见却占格子的幽灵图标，一拖就莫名合成文件夹。
     * 文件夹里只剩 1 个成员时直接摊平，不再留一个空壳。
     */
    fun sanitize() {
        val known = { id: String -> id == FOLDER || appInfo(id) != null }
        val kept = mutableListOf<DeskItem>()
        for (item in items) {
            when {
                item.appId == FOLDER -> {
                    val kids = item.children.filter { known(it) }.distinct()
                    when {
                        kids.isEmpty() -> Unit
                        kids.size == 1 -> kept.add(item.copy(appId = kids.first(), children = emptyList()))
                        else -> kept.add(item.copy(children = kids))
                    }
                }
                known(item.appId) -> kept.add(item)
                else -> Unit
            }
        }
        val changed = kept.size != items.size || kept != items
        if (changed) {
            items.clear()
            items.addAll(kept)
        }
        val dockClean = dock.mapNotNull { entry ->
            if (isDockFolder(entry)) {
                val kids = dockFolderChildren(entry).filter { known(it) }.distinct()
                when {
                    kids.isEmpty() -> null
                    kids.size == 1 -> kids.first()
                    else -> dockFolderEntry(kids)
                }
            } else if (known(entry)) entry else null
        }.distinct()
        if (dockClean != dock) {
            dock.clear()
            dock.addAll(dockClean)
        }
        if (changed || dockClean !== dock) persist()
        trimEmptyPages()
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
        var id = 0
        for (info in AppCatalog.filter { !it.isWidget && !hidden.contains(it.appId) }) {
            var placed = false
            for (page in 0 until pageCount) {
                val cell = findFreeCell(items, page, 1, 1, cols, rows) ?: continue
                items.add(DeskItem(nextId(), info.appId, page, cell.col, cell.row))
                placed = true
                break
            }
            if (!placed) break
        }
    }

    fun persistHidden() {
        store.put("hidden", hidden.joinToString(","))
    }

    /** 应用商场「安装」：从隐藏里拿出来，放到第一个空位。 */
    fun install(appId: String) {
        syncView()
        hidden.remove(appId)
        persistHidden()
        if (items.any { it.appId == appId } || dock.contains(appId)) {
            persist()
            return
        }
        for (page in 0 until pageCount) {
            val cell = findFreeCell(items, page, 1, 1, cols, rows) ?: continue
            items.add(DeskItem(nextId(), appId, page, cell.col, cell.row))
            break
        }
        persist()
    }

    /** 应用商场「删除」：从桌面和 dock 撤掉，但不丢，随时能装回来。 */
    fun uninstall(appId: String) {
        syncView()
        items.removeAll { it.appId == appId }
        dock.remove(appId)
        if (!hidden.contains(appId)) hidden.add(appId)
        persistHidden()
        persist()
    }

    /** 从组件库加一个组件到第一个空位。 */
    fun addWidget(appId: String, preferPage: Int = 0): Boolean {
        syncView()
        val spanX = 2
        val spanY = 1
        val order = listOf(preferPage) + (0 until pageCount).filter { it != preferPage }
        for (page in order) {
            val cell = findFreeCell(items, page, spanX, spanY, cols, rows) ?: continue
            items.add(DeskItem(nextId(), appId, page, cell.col, cell.row, spanX, spanY))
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
            // 文件夹拆开：成员回到桌面空位，放不下就进 dock
            for (child in item.children) {
                var placed = false
                for (page in 0 until pageCount) {
                    val cell = findFreeCell(items, page, 1, 1, cols, rows) ?: continue
                    items.add(DeskItem(nextId(), child, page, cell.col, cell.row))
                    placed = true
                    break
                }
                if (!placed && !dock.contains(child)) dock.add(child)
            }
        } else if (appInfo(item.appId)?.isWidget == true) {
            // 组件直接撤掉，可以从组件库再加
        } else {
            uninstall(item.appId)
            return
        }
        persist()
    }

    /** 拖到边缘时加一页。 */
    fun addPage() {
        pageCount += 1
        persist()
    }

    /** 空页自动消失：末尾没有应用的页收掉，至少留一页。 */
    fun trimEmptyPages() {
        var changed = false
        while (pageCount > 1 && !pageHasItems(pageCount - 1)) {
            pageCount -= 1
            changed = true
        }
        if (changed) persist()
    }

    /** 一页上有没有东西。 */
    fun pageHasItems(page: Int): Boolean = items.any { it.page == page }

    /**
     * 保证同一时间每个应用只出现一次：网格、dock、文件夹里加起来只能有一份。
     * 以前拖拽留下的脏数据（重复 id / 重复应用）靠这个兜底清掉。
     */
    private fun normalize() {
        // 1) 桌面和 dock 上是「正主」
        val topLevel = mutableSetOf<String>()
        for (item in items) {
            if (item.appId != FOLDER && !item.appId.startsWith("widget")) topLevel.add(item.appId)
        }
        for (entry in dock) if (!isDockFolder(entry)) topLevel.add(entry)

        // 2) 桌面本身去重，文件夹里只留不在桌面上的（顺手去重）
        val seenTop = mutableSetOf<String>()
        val kept = mutableListOf<DeskItem>()
        for (item in items) {
            when {
                item.appId == FOLDER -> {
                    val kids = item.children.distinct().filter { it !in topLevel }
                    if (kids.isNotEmpty()) kept.add(item.copy(children = kids))
                }

                item.appId.startsWith("widget") -> kept.add(item)
                seenTop.add(item.appId) -> kept.add(item)
            }
        }
        val newDock = mutableListOf<String>()
        val kidsSeen = mutableSetOf<String>()
        for (entry in dock) {
            if (isDockFolder(entry)) {
                val kids = dockFolderChildren(entry)
                    .distinct()
                    .filter { it !in topLevel && kidsSeen.add(it) }
                if (kids.isNotEmpty()) newDock.add(dockFolderEntry(kids, dockFolderTitle(entry)))
            } else if (seenTop.add(entry)) {
                newDock.add(entry)
            }
        }
        if (kept.size != items.size || newDock != dock.toList()) {
            items.clear()
            items.addAll(kept)
            dock.clear()
            dock.addAll(newDock)
        }
    }

    /** 保证 id 不重复：以前用 size 起算，删过东西之后会撞上已有 id。 */
    private fun nextId(): String {
        while (true) {
            val id = "i${seq++}"
            if (items.none { it.id == id }) return id
        }
    }

    private fun persist() {
        normalize()
        val seen = mutableSetOf<String>()
        val fixed = items.map { item ->
            if (seen.add(item.id)) item else item.copy(id = nextId())
        }
        if (fixed != items.toList()) {
            items.clear()
            items.addAll(fixed)
        }
        store.put("desktop", encodeLayout(items, dock, cols, rows, pageCount))
    }

    fun canPlace(page: Int, col: Int, row: Int, spanX: Int, spanY: Int, exceptId: String?): Boolean {
        if (page < 0 || page >= pageCount) return false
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
    /** 网格 → dock（文件夹会打包成 folder:a;b 存进 dock）。 */
    fun moveToDock(appId: String, index: Int, itemId: String) {
        syncView()
        val item = items.firstOrNull { it.id == itemId } ?: return
        val entry = if (item.appId == FOLDER) dockFolderEntry(item.children, item.title) else item.appId
        if (!dock.contains(entry)) dock.add(index.coerceIn(0, dock.size), entry)
        items.removeAll { it.id == itemId }
        persist()
    }

    fun reorderDock(entry: String, index: Int) {
        val from = dock.indexOf(entry)
        if (from < 0) return
        var to = index.coerceIn(0, dock.size)
        if (to > from) to -= 1
        dock.removeAt(from)
        dock.add(to.coerceIn(0, dock.size), entry)
        persist()
    }

    /** dock → 网格。entry 可能是普通 appId，也可能是 folder:a;b。 */
    fun moveFromDock(entry: String, page: Int, col: Int, row: Int): Boolean {
        syncView()
        if (!canPlace(page, col, row, 1, 1, exceptId = null)) return false
        dock.remove(entry)
        items.add(newItemFromEntry(entry, page, col, row))
        persist()
        return true
    }

    /** dock → 网格的第一个空位（跨页拖拽松手时用）。 */
    fun moveFromDockAnywhere(entry: String, page: Int): Boolean {
        syncView()
        val cell = findFreeCell(items, page, 1, 1, cols, rows) ?: return false
        dock.remove(entry)
        items.add(newItemFromEntry(entry, page, cell.col, cell.row))
        persist()
        return true
    }

    private fun newItemFromEntry(entry: String, page: Int, col: Int, row: Int): DeskItem =
        if (isDockFolder(entry)) {
            DeskItem(
                id = nextId(),
                appId = FOLDER,
                page = page,
                col = col,
                row = row,
                children = dockFolderChildren(entry),
                title = dockFolderTitle(entry),
            )
        } else {
            DeskItem(nextId(), entry, page, col, row)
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

    /** 把应用压到另一个应用上：合成文件夹；压到文件夹上：放进去。 */
    fun combine(targetId: String, appId: String, draggedItemId: String?): Boolean {
        syncView()
        val targetIndex = items.indexOfFirst { it.id == targetId }
        if (targetIndex < 0) return false
        val target = items[targetIndex]
        if (target.spanX != 1 || target.spanY != 1) return false
        if (target.appId != FOLDER && appInfo(target.appId) == null) return false
        if (appInfo(appId)?.isWidget == true) return false
        val merged = if (target.appId == FOLDER) {
            (target.children + appId).distinct()
        } else {
            listOf(target.appId, appId).distinct()
        }
        items[targetIndex] = target.copy(appId = FOLDER, children = merged)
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
        val rest = folder.children.filter { it != appId }
        when {
            rest.isEmpty() -> items.removeAt(index)
            rest.size == 1 -> items[index] = folder.copy(appId = rest.first(), children = emptyList())
            else -> items[index] = folder.copy(children = rest)
        }
        // 桌面上已经有这个应用的话就只从文件夹里拿掉，绝不再复制一份
        val exists = items.any { it.appId == appId && it.appId != FOLDER } || dock.contains(appId)
        if (!exists) {
            val cell = findFreeCell(items, folder.page, 1, 1, cols, rows)
            when {
                cell != null -> items.add(DeskItem(nextId(), appId, folder.page, cell.col, cell.row))
                else -> dock.add(appId)
            }
        }
        persist()
    }

    /** 从 dock 里的文件夹拿一个应用出来放桌面。 */
    fun removeFromDockFolder(entry: String, appId: String) {
        syncView()
        val children = dockFolderChildren(entry).filter { it != appId }
        val index = dock.indexOf(entry)
        if (index >= 0) {
            when {
                children.isEmpty() -> dock.removeAt(index)
                children.size == 1 -> dock[index] = children.first()
                else -> dock[index] = dockFolderEntry(children, dockFolderTitle(entry))
            }
        }
        val exists = items.any { it.appId == appId && it.appId != FOLDER } || dock.contains(appId)
        if (!exists) {
            var placed = false
            for (page in 0 until pageCount) {
                val cell = findFreeCell(items, page, 1, 1, cols, rows) ?: continue
                items.add(DeskItem(nextId(), appId, page, cell.col, cell.row))
                placed = true
                break
            }
            if (!placed) dock.add(appId)
        }
        persist()
    }

    /** 放进 dock 文件夹（把桌面应用丢到 dock 文件夹上）。 */
    fun addToDockFolder(entry: String, appId: String, itemId: String?) {
        syncView()
        val children = (dockFolderChildren(entry) + appId).distinct()
        val index = dock.indexOf(entry)
        if (index >= 0) dock[index] = dockFolderEntry(children, dockFolderTitle(entry))
        if (itemId != null) items.removeAll { it.id == itemId } else dock.remove(appId)
        persist()
    }

    /** 放到这一页第一个空位（跨页拖拽 / 组件放不下时用）。 */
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
