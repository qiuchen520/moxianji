package dev.ink.moxianji

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.floor
import kotlin.math.roundToInt

private val GapX = 10.dp
private val GapY = 14.dp

/** 一次拖拽的状态。坐标全部是窗口坐标。 */
private data class DragInfo(
    val appId: String,
    val itemId: String?, // null = 从 dock 拖出来
    val spanX: Int,
    val spanY: Int,
    val pos: Offset,
    val target: Cell?,
    val targetPage: Int,
    val overDock: Boolean,
    val flip: Int, // 0 没翻页，-1 翻到上一页，1 翻到下一页
    val startPos: Offset,
    val moved: Boolean = false,
    val resizing: Boolean = false,
)

@Composable
fun DesktopContent(clockText: String, store: LayoutStore, onOpenApp: (String) -> Unit) {
    val desk = remember { DeskState(store) }
    val pager = rememberPagerState(initialPage = 0) { PAGES }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val drag = remember { mutableStateOf<DragInfo?>(null) }
    val editing = remember { mutableStateOf(false) }
    val openFolderId = remember { mutableStateOf<String?>(null) }
    val renameId = remember { mutableStateOf<String?>(null) }
    val renameText = remember { mutableStateOf("") }
    val gridFrame = remember { mutableStateOf(Rect.Zero) }
    val dockFrame = remember { mutableStateOf(Rect.Zero) }
    val origin = remember { mutableStateOf(Offset.Zero) }
    val rootFrame = remember { mutableStateOf(Rect.Zero) }
    val pagerFrame = remember { mutableStateOf(Rect.Zero) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned {
                origin.value = it.positionInWindow()
                rootFrame.value = it.boundsInWindow()
            }
            .pointerInput(Unit) { detectTapGestures { editing.value = false } },
        contentAlignment = Alignment.TopCenter,
    ) {
        // 手机 5 列，平板 7 列：平板上就是平板该有的密度，不是被拉宽的手机
        val wide = maxWidth > 720.dp
        val contentMax = if (wide) 1000.dp else 560.dp
        val cols = if (wide) 7 else 5
        val cellHdp = if (wide) 112.dp else 92.dp
        val iconSize = if (wide) 64.dp else 56.dp
        // 行数按剩下的高度算，保证最后一排不会压到 dock 上
        val topPad = if (wide) 34.dp else 22.dp
        val afterClock = if (wide) 20.dp else 8.dp
        // 留一点余量，宁可少一排也不让最后一排被裁
        val reserved = topPad + 96.dp + afterClock + 20.dp + 80.dp + 16.dp
        val gridAvail = maxHeight - reserved
        val rows = (((gridAvail + GapY) / (cellHdp + GapY)).toInt())
            .coerceIn(2, if (wide) 7 else 5)

        LaunchedEffect(cols, rows) { desk.configure(cols, rows) }

        val gapX = with(density) { GapX.toPx() }
        val gapY = with(density) { GapY.toPx() }
        val cellH = with(density) { cellHdp.toPx() }
        val edge = with(density) { 34.dp.toPx() }
        val dockPad = with(density) { 14.dp.toPx() }
        val dockIconPx = with(density) { 52.dp.toPx() }
        val dockSpace = with(density) { 16.dp.toPx() }

        /** 网格的固定位置：以 pager 为参照，翻页动画中也不会漂。 */
        fun gridRect(): Rect {
            val page = pagerFrame.value
            val base = if (page.width > 0f) page else gridFrame.value
            val h = cellH * rows + gapY * (rows - 1)
            return Rect(base.left, base.top, base.right, base.top + h)
        }

        fun cellWidthPx(): Float =
            ((gridRect().width - gapX * (cols - 1)) / cols).coerceAtLeast(1f)

        fun itemAt(local: Offset, page: Int): DeskItem? {
            val stepX = cellWidthPx() + gapX
            val stepY = cellH + gapY
            val col = floor(local.x / stepX).toInt()
            val row = floor(local.y / stepY).toInt()
            return desk.viewFor().firstOrNull {
                it.page == page && col >= it.col && col < it.col + it.spanX &&
                    row >= it.row && row < it.row + it.spanY
            }
        }

        fun itemAtWindow(pos: Offset, page: Int): DeskItem? {
            val frame = gridRect()
            if (frame.width <= 0f) return null
            return itemAt(pos - frame.topLeft, page)
        }

        fun cellAt(pos: Offset, page: Int, spanX: Int, spanY: Int, exceptId: String?): Cell? {
            val frame = gridRect()
            if (frame.width <= 0f || !frame.contains(pos)) return null
            val rel = pos - frame.topLeft
            val col = floor(rel.x / (cellWidthPx() + gapX)).toInt().coerceIn(0, cols - spanX)
            val row = floor(rel.y / (cellH + gapY)).toInt().coerceIn(0, rows - spanY)
            return if (desk.canPlace(page, col, row, spanX, spanY, exceptId)) Cell(col, row) else null
        }

        fun dockIndexAt(x: Float): Int {
            val frame = dockFrame.value
            if (frame.width <= 0f) return desk.dock.size
            val step = dockIconPx + dockSpace
            return floor((x - frame.left - dockPad + dockSpace / 2) / step).toInt()
                .coerceIn(0, desk.dock.size)
        }

        fun startDrag(info: DragInfo) {
            editing.value = true
            drag.value = info
        }

        fun updateDrag(pos: Offset) {
            val cur = drag.value ?: return
            val moved = cur.moved || (pos - cur.startPos).getDistance() > with(density) { 8.dp.toPx() }
            if (cur.resizing) {
                val item = cur.itemId?.let { id -> desk.items.firstOrNull { it.id == id } }
                if (item != null) {
                    val frame = gridRect()
                    val col = floor((pos.x - frame.left) / (cellWidthPx() + gapX)).toInt()
                    val row = floor((pos.y - frame.top) / (cellH + gapY)).toInt()
                    drag.value = cur.copy(
                        pos = pos,
                        moved = true,
                        spanX = (col - item.col + 1).coerceIn(1, cols - item.col),
                        spanY = (row - item.row + 1).coerceIn(1, rows - item.row),
                        target = Cell(item.col, item.row),
                        overDock = false,
                    )
                }
                return
            }
            var page = if (cur.flip != 0) cur.targetPage else pager.currentPage
            var flip = cur.flip
            // 以页面区域的左右边缘为准：平板上桌面是居中的，屏幕边缘够不着
            val bounds = pagerFrame.value
            val root = if (bounds.width > 0f) bounds else rootFrame.value
            when {
                pos.x < root.left + edge && page > 0 -> if (flip >= 0) {
                    flip = -1
                    page -= 1
                    scope.launch { pager.animateScrollToPage(page) }
                }

                pos.x > root.right - edge && page < PAGES - 1 -> if (flip <= 0) {
                    flip = 1
                    page += 1
                    scope.launch { pager.animateScrollToPage(page) }
                }

                else -> flip = 0
            }
            val overDock = dockFrame.value.contains(pos)
            val target = if (overDock) null else cellAt(pos, page, cur.spanX, cur.spanY, cur.itemId)
            drag.value = cur.copy(
                pos = pos,
                moved = moved,
                target = target,
                targetPage = page,
                overDock = overDock,
                flip = flip,
            )
        }

        fun finishDrag() {
            val info = drag.value ?: return
            drag.value = null
            if (info.resizing) {
                info.itemId?.let { desk.resizeItem(it, info.spanX, info.spanY) }
                return
            }
            if (info.itemId != null && !info.moved) {
                // 长按不动：文件夹改名字
                val item = desk.items.firstOrNull { it.id == info.itemId }
                if (item != null && item.appId == FOLDER) {
                    renameId.value = item.id
                    renameText.value = item.title.ifBlank { "文件夹" }
                    return
                }
            }
            if (info.overDock && info.spanX == 1 && info.spanY == 1) {
                if (info.appId == FOLDER) return // 文件夹不进 dock，留在原处
                val index = dockIndexAt(info.pos.x)
                if (info.itemId == null) desk.reorderDock(info.appId, index)
                else desk.moveToDock(info.appId, index, info.itemId)
                return
            }
            if (info.target == null) {
                // 压到别的图标上：合成文件夹（从 dock 拖过来也行）
                val under = itemAtWindow(info.pos, info.targetPage)
                if (under != null && under.id != info.itemId && under.appId != FOLDER) {
                    desk.combine(under.id, info.appId, info.itemId)
                } else if (under != null && under.id != info.itemId && under.appId == FOLDER) {
                    desk.combine(under.id, info.appId, info.itemId)
                }
                return
            }
            val target = info.target
            if (info.itemId == null) desk.moveFromDock(info.appId, info.targetPage, target.col, target.row)
            else desk.moveItem(info.itemId, info.targetPage, target.col, target.row)
        }

        Column(
            modifier = Modifier
                .widthIn(max = contentMax)
                .fillMaxSize()
                .padding(horizontal = 18.dp),
        ) {
            Spacer(Modifier.height(if (wide) 34.dp else 22.dp))
            ClockWidget(clockText)
            Spacer(Modifier.height(if (wide) 20.dp else 8.dp))

            HorizontalPager(
                state = pager,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clipToBounds()
                    .onGloballyPositioned { pagerFrame.value = it.boundsInWindow() },
            ) { page ->
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val cellW = (maxWidth - GapX * (cols - 1)) / cols
                    val gridH = cellHdp * rows + GapY * (rows - 1)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(gridH)
                            .align(Alignment.TopCenter)
                            .onGloballyPositioned {
                                if (page == pager.currentPage) gridFrame.value = it.boundsInWindow()
                            }
                            .pointerInput(page) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { local ->
                                        val item = itemAt(local, page)
                                        if (item != null) {
                                            val origin = gridRect().topLeft
                                            val start = origin + local
                                            val stepX = cellWidthPx() + gapX
                                            val stepY = cellH + gapY
                                            val right = local.x
                                            val bottom = local.y
                                            val itemRight = item.col * stepX + item.spanX * cellWidthPx() +
                                                (item.spanX - 1) * gapX
                                            val itemBottom = item.row * stepY + item.spanY * cellH +
                                                (item.spanY - 1) * gapY
                                            val nearCorner = with(density) { 30.dp.toPx() }
                                            val resizing = editing.value && item.appId == FOLDER &&
                                                right > itemRight - nearCorner && right < itemRight + nearCorner &&
                                                bottom > itemBottom - nearCorner && bottom < itemBottom + nearCorner
                                            startDrag(
                                                DragInfo(
                                                    appId = item.appId,
                                                    itemId = item.id,
                                                    spanX = item.spanX,
                                                    spanY = item.spanY,
                                                    pos = start,
                                                    target = Cell(item.col, item.row),
                                                    targetPage = page,
                                                    overDock = false,
                                                    flip = 0,
                                                    startPos = start,
                                                    resizing = resizing,
                                                ),
                                            )
                                        }
                                    },
                                    onDrag = { change, amount ->
                                        val current = drag.value
                                        if (current != null) {
                                            change.consume()
                                            updateDrag(current.pos + amount)
                                        }
                                    },
                                    onDragEnd = { finishDrag() },
                                    onDragCancel = { drag.value = null },
                                )
                            },
                    ) {
                        for (item in desk.viewFor()) {
                            if (item.page != page) continue
                            if (drag.value?.itemId == item.id) continue
                            DeskItemView(item, cellW, cellHdp, iconSize, editing.value) {
                                if (item.appId == FOLDER) openFolderId.value = item.id
                                else if (appInfo(item.appId) != null) onOpenApp(item.appId)
                            }
                        }

                        // 落点预告：能放下的位置画一块淡色影子
                        val preview = drag.value
                        if (preview != null && !preview.overDock && preview.targetPage == page) {
                            val cell = preview.target
                            if (cell != null) {
                                Box(
                                    Modifier
                                        .offset(
                                            x = cellW * cell.col + GapX * cell.col,
                                            y = cellHdp * cell.row + GapY * cell.row,
                                        )
                                        .size(
                                            width = cellW * preview.spanX + GapX * (preview.spanX - 1),
                                            height = cellHdp * preview.spanY + GapY * (preview.spanY - 1),
                                        )
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(Color.White.copy(alpha = 0.5f))
                                        .border(
                                            1.dp,
                                            Color.White.copy(alpha = 0.9f),
                                            RoundedCornerShape(18.dp),
                                        ),
                                )
                            }
                        }
                    }
                }
            }

            PageDots(
                current = pager.currentPage,
                onSelect = { index -> scope.launch { pager.animateScrollToPage(index) } },
            )
            Spacer(Modifier.height(10.dp))

            // Dock：常驻应用栏。桌面应用拖下来就住这儿，拖出去就回到桌面。
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                val drop = drag.value
                val hovering = drop != null && drop.overDock && drop.spanX == 1
                val insertAt = if (drop != null && hovering) dockIndexAt(drop.pos.x) else -1
                val fromDock = drop != null && drop.itemId == null
                Row(
                    modifier = Modifier
                        .onGloballyPositioned { dockFrame.value = it.boundsInWindow() }
                        .pointerInput(desk.dock.size) {
                            detectDragGesturesAfterLongPress(
                                onDragStart = { local ->
                                    if (desk.dock.isNotEmpty()) {
                                        val step = dockIconPx + dockSpace
                                        val index = ((local.x - dockPad + dockSpace / 2) / step)
                                            .toInt()
                                            .coerceIn(0, desk.dock.lastIndex)
                                        val appId = desk.dock.getOrNull(index)
                                        if (appId != null) {
                                            startDrag(
                                                DragInfo(
                                                    appId = appId,
                                                    itemId = null,
                                                    spanX = 1,
                                                    spanY = 1,
                                                    pos = dockFrame.value.topLeft + Offset(
                                                        dockPad + index * step + dockIconPx / 2,
                                                        local.y,
                                                    ),
                                                    target = null,
                                                    targetPage = pager.currentPage,
                                                    overDock = true,
                                                    flip = 0,
                                                    startPos = dockFrame.value.topLeft + Offset(
                                                        dockPad + index * step + dockIconPx / 2,
                                                        local.y,
                                                    ),
                                                ),
                                            )
                                        }
                                    }
                                },
                                onDrag = { change, amount ->
                                    val current = drag.value
                                    if (current != null) {
                                        change.consume()
                                        updateDrag(current.pos + amount)
                                    }
                                },
                                onDragEnd = { finishDrag() },
                                onDragCancel = { drag.value = null },
                            )
                        }
                        .clip(RoundedCornerShape(26.dp))
                        .background(Color.White.copy(alpha = if (hovering) 0.72f else 0.55f))
                        .border(
                            if (hovering) 1.5.dp else 1.dp,
                            Color.White.copy(alpha = if (hovering) 0.95f else 0.8f),
                            RoundedCornerShape(26.dp),
                        )
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (desk.dock.isEmpty() && !hovering) {
                        Text(
                            "长按应用，拖到这儿常驻",
                            color = Muted.copy(alpha = 0.85f),
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    } else {
                        for (slot in 0..desk.dock.size) {
                            if (hovering && slot == insertAt) DockPlaceholder()
                            if (slot == desk.dock.size) break
                            val appId = desk.dock[slot]
                            val info = appInfo(appId) ?: continue
                            DockIcon(info, dimmed = fromDock && drop?.appId == appId)
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }

        // 编辑中给一个「完成」，点空白也能退出
        if (editing.value) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 18.dp, end = 18.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.7f))
                    .border(1.dp, Color.White.copy(alpha = 0.9f), CircleShape)
                    .clickable { editing.value = false }
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
                Text("完成", color = Ink, fontSize = 12.sp)
            }
        }

        // 跟着手指走的那一份（从窗口左上角算坐标，别被居中摆放带偏）
        val floating = drag.value
        if (floating != null) {
            val wPx = cellWidthPx() * floating.spanX + gapX * (floating.spanX - 1)
            val hPx = cellH * floating.spanY + gapY * (floating.spanY - 1)
            val info = appInfo(floating.appId)
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset {
                        IntOffset(
                            (floating.pos.x - origin.value.x - wPx / 2).roundToInt(),
                            (floating.pos.y - origin.value.y - hPx / 2).roundToInt(),
                        )
                    }
                    .size(
                        width = with(density) { wPx.toDp() },
                        height = with(density) { hPx.toDp() },
                    ),
            ) {
                if (floating.appId == FOLDER) {
                    FolderIcon(
                        desk.viewFor().firstOrNull { it.id == floating.itemId }?.children ?: emptyList(),
                        iconSize,
                        Modifier.align(Alignment.TopStart),
                    )
                } else if (info != null) {
                    if (info.isWidget) QuoteCard(Modifier.fillMaxSize(), lifted = true)
                    else AppIcon(
                        info,
                        lifted = true,
                        size = iconSize,
                        modifier = Modifier.align(Alignment.TopStart),
                    )
                }
            }
        }

        // 打开文件夹：铺一层卡片，点外面关掉
        val opened = openFolderId.value?.let { id -> desk.viewFor().firstOrNull { it.id == id } }
        if (opened != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x331F1B16))
                    .pointerInput(Unit) { detectTapGestures { openFolderId.value = null } },
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 380.dp)
                        .clip(RoundedCornerShape(30.dp))
                        .background(Color(0xFFFCF8F0))
                        .border(1.dp, Color.White, RoundedCornerShape(30.dp))
                        .pointerInput(Unit) { detectTapGestures { } }
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        opened.title.ifBlank { "文件夹" },
                        color = Ink,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(16.dp))
                    val rows = (opened.children.size + 2) / 3
                    for (row in 0 until rows) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            for (col in 0 until 3) {
                                val appId = opened.children.getOrNull(row * 3 + col)
                                val info = appId?.let { appInfo(it) }
                                if (info != null && appId != null) {
                                    Box(
                                        Modifier.pointerInput(appId) {
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = { },
                                                onDrag = { change, _ -> change.consume() },
                                                onDragEnd = {
                                                    desk.removeFromFolder(opened.id, appId)
                                                    openFolderId.value = null
                                                },
                                            )
                                        },
                                    ) {
                                        AppIcon(info, size = 54.dp)
                                    }
                                } else {
                                    Spacer(Modifier.size(54.dp))
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                    }
                    Text(
                        "长按应用可以拖出来",
                        color = Muted,
                        fontSize = 10.5.sp,
                    )
                }
            }
        }

        // 文件夹改名
        val renaming = renameId.value?.let { id -> desk.items.firstOrNull { it.id == id } }
        if (renaming != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x2216181B))
                    .pointerInput(Unit) { detectTapGestures { renameId.value = null } },
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 320.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.White)
                        .border(1.dp, Color(0xFFEDEDED), RoundedCornerShape(24.dp))
                        .pointerInput(Unit) { detectTapGestures { } }
                        .padding(20.dp),
                ) {
                    Text("文件夹名字", color = Muted, fontSize = 11.sp)
                    Spacer(Modifier.height(10.dp))
                    BasicTextField(
                        value = renameText.value,
                        onValueChange = { renameText.value = it },
                        textStyle = TextStyle(color = Ink, fontSize = 15.sp),
                        cursorBrush = SolidColor(Ink),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(18.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        Text(
                            "取消",
                            color = Muted,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .clickable { renameId.value = null }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "保存",
                            color = Ink,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .clickable {
                                    renaming.let { desk.renameItem(it.id, renameText.value) }
                                    renameId.value = null
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }
    }
}
@Composable
private fun DeskItemView(
    item: DeskItem,
    cellW: Dp,
    cellH: Dp,
    iconSize: Dp,
    editing: Boolean,
    onTap: () -> Unit,
) {
    Box(
        modifier = Modifier
            .offset(
                x = cellW * item.col + GapX * item.col,
                y = cellH * item.row + GapY * item.row,
            )
            .size(
                width = cellW * item.spanX + GapX * (item.spanX - 1),
                height = cellH * item.spanY + GapY * (item.spanY - 1),
            )
            .pointerInput(item.id) { detectTapGestures { onTap() } },
    ) {
        val info = appInfo(item.appId)
        if (editing && item.appId == FOLDER) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 2.dp, bottom = 2.dp)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(1.dp, Color(0xFFD9D9D9), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.OpenInFull,
                    contentDescription = "调整大小",
                    tint = Muted,
                    modifier = Modifier.size(12.dp),
                )
            }
        }
        when {
            item.appId == FOLDER -> FolderIcon(
                item.children,
                iconSize,
                Modifier.align(Alignment.TopCenter),
            )

            info != null && info.isWidget -> QuoteCard(Modifier.fillMaxSize())
            info != null -> AppIcon(info, size = iconSize, modifier = Modifier.align(Alignment.TopCenter))
        }
    }
}

/** 文件夹：2×2 的小图标积木。 */
@Composable
private fun FolderIcon(children: List<String>, size: Dp, modifier: Modifier = Modifier) {
    val pad = size * 0.10f
    val gap = size * 0.06f
    val mini = (size - pad * 2 - gap) / 2
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(size)
                .shadow(
                    elevation = 9.dp,
                    shape = RoundedCornerShape(17.dp),
                    ambientColor = Color(0x33B08A5A),
                    spotColor = Color(0x33B08A5A),
                )
                .clip(RoundedCornerShape(17.dp))
                .background(Brush.linearGradient(listOf(Color.White, Color(0xFFF7F7F7))))
                .border(1.dp, Color(0xFFE8E8E8), RoundedCornerShape(17.dp)),
        ) {
            Column(
                modifier = Modifier.padding(pad),
                verticalArrangement = Arrangement.spacedBy(gap),
            ) {
                for (row in 0 until 2) {
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        for (col in 0 until 2) {
                            val info = children.getOrNull(row * 2 + col)?.let { appInfo(it) }
                            Box(
                                modifier = Modifier
                                    .size(mini)
                                    .clip(RoundedCornerShape(mini * 0.30f))
                                    .background(
                                        if (info != null) {
                                            Brush.linearGradient(
                                                listOf(Color(0xFFF2F2F2), Color.White),
                                            )
                                        } else {
                                            SolidColor(Color(0xFFF2F2F2))
                                        },
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (info != null) {
                                    Icon(
                                        info.icon,
                                        contentDescription = null,
                                        tint = Ink,
                                        modifier = Modifier.size(mini * 0.58f),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "文件夹",
            color = Ink.copy(alpha = 0.82f),
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun ClockWidget(clockText: String) {
    Column {
        Text(clockText, color = Ink, fontSize = 52.sp, fontWeight = FontWeight.Light)
        Text("12月1日 周一", color = Muted, fontSize = 12.sp)
    }
}

@Composable
private fun QuoteCard(modifier: Modifier = Modifier, lifted: Boolean = false) {
    Column(
        modifier = modifier
            .then(
                if (lifted) Modifier.shadow(24.dp, RoundedCornerShape(24.dp))
                else Modifier.shadow(10.dp, RoundedCornerShape(24.dp), spotColor = Color(0x22A8443E)),
            )
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color.White, Color(0xFFFAFAFA))))
            .border(1.dp, Color(0xFFEDEDED), RoundedCornerShape(24.dp))
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            "诗 意", color = Color(0xFFA8443E), fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(6.dp))
        Text("山静似太古", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        Text("日长如小年", color = Muted, fontSize = 11.5.sp)
    }
}

@Composable
private fun AppIcon(
    info: AppInfo,
    modifier: Modifier = Modifier,
    lifted: Boolean = false,
    size: Dp = 56.dp,
) {
    Column(
        modifier = modifier.then(
            if (lifted) Modifier.graphicsLayer { scaleX = 1.12f; scaleY = 1.12f } else Modifier,
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(size)
                .shadow(
                    elevation = if (lifted) 22.dp else 10.dp,
                    shape = RoundedCornerShape(17.dp),
                    ambientColor = info.tint.copy(alpha = 0.45f),
                    spotColor = info.tint.copy(alpha = 0.5f),
                )
                .clip(RoundedCornerShape(17.dp))
                .background(Brush.linearGradient(listOf(Color.White, Color(0xFFF7F7F7))))
                .border(1.dp, Color(0xFFE8E8E8), RoundedCornerShape(17.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                info.icon,
                contentDescription = info.name,
                tint = Ink,
                modifier = Modifier.size(size * 0.46f),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            info.name,
            color = Ink.copy(alpha = 0.82f),
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun DockIcon(info: AppInfo, dimmed: Boolean = false) {
    Box(
        modifier = Modifier
            .size(52.dp)
            .alpha(if (dimmed) 0.3f else 1f)
            .clip(RoundedCornerShape(15.dp))
            .background(Brush.linearGradient(listOf(Color.White, Color(0xFFF7F7F7))))
            .border(1.dp, Color(0xFFE8E8E8), RoundedCornerShape(15.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(info.icon, contentDescription = null, tint = Ink, modifier = Modifier.size(26.dp))
    }
}

@Composable
private fun DockPlaceholder() {
    Box(
        modifier = Modifier
            .size(52.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(Color.White.copy(alpha = 0.45f))
            .border(1.5.dp, Ink.copy(alpha = 0.18f), RoundedCornerShape(15.dp)),
    )
}

@Composable
private fun PageDots(current: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (index in 0 until PAGES) {
            val active = index == current
            Box(
                Modifier
                    .size(if (active) 7.dp else 6.dp)
                    .clip(CircleShape)
                    .background(Ink.copy(alpha = if (active) 1f else 0.22f))
                    .clickable { onSelect(index) },
            )
            if (index < PAGES - 1) Spacer(Modifier.size(7.dp))
        }
    }
}
