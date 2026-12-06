package dev.ink.moxianji

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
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
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource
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
    val edgeSince: TimeMark? = null,
    val createPage: Boolean = false,
)

private data class OpenFolder(
    val itemId: String?, // null = dock 里的文件夹
    val dockEntry: String?,
    val title: String,
    val children: List<String>,
)

@Composable
fun DesktopContent(
    clockText: String,
    desk: DeskState,
    settings: AppSettings,
    custom: CustomStore,
    onOpenApp: (String) -> Unit,
) {
    val pager = rememberPagerState(initialPage = 0) { desk.pageCount }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val drag = remember { mutableStateOf<DragInfo?>(null) }
    val editing = remember { mutableStateOf(false) }
    val openFolder = remember { mutableStateOf<OpenFolder?>(null) }
    val renameId = remember { mutableStateOf<String?>(null) }
    val renameText = remember { mutableStateOf("") }
    val pickerOpen = remember { mutableStateOf(false) }
    val gridFrame = remember { mutableStateOf(Rect.Zero) }
    val dockFrame = remember { mutableStateOf(Rect.Zero) }
    val pagerFrame = remember { mutableStateOf(Rect.Zero) }
    val origin = remember { mutableStateOf(Offset.Zero) }
    val rootFrame = remember { mutableStateOf(Rect.Zero) }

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
        val wide = maxWidth > 720.dp
        val contentMax = if (wide) 1000.dp else 560.dp
        val cols = if (wide) 7 else 5
        val cellHdp = if (wide) 112.dp else 92.dp
        val iconSize = if (wide) 64.dp else 56.dp
        val solidIcons = settings.iconStyle == "solid"
        val topPad = if (wide) 30.dp else 24.dp
        val reserved = topPad + 20.dp + 10.dp + 80.dp + 16.dp
        val gridAvail = maxHeight - reserved
        val rows = (((gridAvail + GapY) / (cellHdp + GapY)).toInt())
            .coerceIn(2, if (wide) 7 else 6)

        LaunchedEffect(cols, rows) { desk.configure(cols, rows) }

        val gapX = with(density) { GapX.toPx() }
        val gapY = with(density) { GapY.toPx() }
        val cellH = with(density) { cellHdp.toPx() }
        val edge = with(density) { 56.dp.toPx() }
        val dockPad = with(density) { 14.dp.toPx() }
        val dockIconPx = with(density) { 52.dp.toPx() }
        val dockSpace = with(density) { 16.dp.toPx() }
        val corner = with(density) { 30.dp.toPx() }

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
            desk.commitView()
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
            val bounds = if (pagerFrame.value.width > 0f) pagerFrame.value else rootFrame.value
            val page = pager.currentPage
            // 拖到页面左右边缘：停一会儿就翻页；已经在最后一页就往右加一页
            val atLeft = pos.x < bounds.left + edge
            val atRight = pos.x > bounds.right - edge
            // 关键：拖动过程中绝不主动滚 pager（滚动会抢走手势，图标会突然消失）。
            // 只在边缘停留后记住「松手去哪一页」，真正过去发生在松手之后。
            var edgeSince = cur.edgeSince
            var targetPage = page
            var flip = cur.flip
            var createPage = cur.createPage
            if (atLeft || atRight) {
                if (flip == 0 && !createPage) {
                    if (edgeSince == null) {
                        edgeSince = TimeSource.Monotonic.markNow()
                    } else if (edgeSince!!.elapsedNow() > 700.milliseconds) {
                        when {
                            atRight && page < desk.pageCount - 1 -> {
                                flip = 1
                                targetPage = page + 1
                                edgeSince = null
                            }

                            atRight -> createPage = true

                            atLeft && page > 0 -> {
                                flip = -1
                                targetPage = page - 1
                                edgeSince = null
                            }
                        }
                    }
                }
                if (flip != 0) targetPage = (page + flip).coerceIn(0, desk.pageCount - 1)
            } else {
                edgeSince = null
                flip = 0
                createPage = false
            }
            val overDock = dockFrame.value.contains(pos)
            val target =
                if (overDock) null
                else cellAt(pos, targetPage, cur.spanX, cur.spanY, cur.itemId)
            drag.value = cur.copy(
                pos = pos,
                moved = moved,
                target = target,
                targetPage = targetPage,
                overDock = overDock,
                flip = flip,
                edgeSince = edgeSince,
                createPage = createPage,
            )
        }

        fun finishDrag() {
            val info = drag.value ?: return
            drag.value = null
            if (info.resizing) {
                info.itemId?.let { desk.resizeItem(it, info.spanX, info.spanY) }
                return
            }
            if (info.createPage) {
                desk.addPage()
                val newPage = desk.pageCount - 1
                if (info.itemId == null) desk.moveFromDockAnywhere(info.appId, newPage)
                else desk.placeAnywhere(info.itemId, newPage)
                scope.launch { pager.animateScrollToPage(newPage) }
                return
            }
            if (info.flip != 0) {
                val page = info.targetPage
                val cell = cellAt(info.pos, page, info.spanX, info.spanY, info.itemId)
                val ok = when {
                    cell == null -> false
                    info.itemId == null -> desk.moveFromDock(info.appId, page, cell.col, cell.row)
                    else -> desk.moveItem(info.itemId, page, cell.col, cell.row)
                }
                if (!ok) {
                    if (info.itemId == null) desk.moveFromDockAnywhere(info.appId, page)
                    else desk.placeAnywhere(info.itemId, page)
                }
                desk.trimEmptyPages()
                scope.launch { pager.animateScrollToPage(page) }
                return
            }
            if (info.itemId == null && !info.moved && info.overDock) {
                // 点 dock 图标（没拖动）：打开应用或文件夹
                if (isDockFolder(info.appId)) {
                    openFolder.value = OpenFolder(
                        itemId = null,
                        dockEntry = info.appId,
                        title = "文件夹",
                        children = dockFolderChildren(info.appId),
                    )
                } else {
                    onOpenApp(info.appId)
                }
                return
            }
            if (info.itemId != null && !info.moved) {
                val item = desk.items.firstOrNull { it.id == info.itemId }
                if (item != null && item.appId == FOLDER) {
                    renameId.value = item.id
                    renameText.value = item.title.ifBlank { "文件夹" }
                    return
                }
            }
            if (info.overDock && info.spanX == 1 && info.spanY == 1) {
                val index = dockIndexAt(info.pos.x)
                val entry = desk.dock.getOrNull(index)
                if (entry != null && isDockFolder(entry) && info.itemId != null &&
                    info.appId != FOLDER
                ) {
                    desk.addToDockFolder(entry, info.appId, info.itemId)
                    return
                }
                if (info.itemId == null) desk.reorderDock(info.appId, index)
                else desk.moveToDock(info.appId, index, info.itemId)
                return
            }
            if (info.target == null) {
                val under = itemAtWindow(info.pos, info.targetPage)
                val canCombine = info.appId != FOLDER && !isDockFolder(info.appId)
                if (under != null && under.id != info.itemId && canCombine && (under.appId == FOLDER || appInfo(under.appId) != null)) {
                    desk.combine(under.id, info.appId, info.itemId)
                } else if (info.itemId == null) {
                    // dock 里的文件夹落到桌面空位
                    desk.moveFromDockAnywhere(info.appId, info.targetPage)
                }
                return
            }
            val target = info.target
            val ok = if (info.itemId == null) {
                desk.moveFromDock(info.appId, info.targetPage, target.col, target.row)
            } else {
                desk.moveItem(info.itemId, info.targetPage, target.col, target.row)
            }
            if (!ok) {
                if (info.itemId == null) desk.moveFromDockAnywhere(info.appId, info.targetPage)
                else desk.placeAnywhere(info.itemId, info.targetPage)
            }
            desk.trimEmptyPages()
            val lastPage = desk.pageCount - 1
            if (pager.currentPage > lastPage) scope.launch { pager.animateScrollToPage(lastPage) }
        }

        Column(
            modifier = Modifier
                .widthIn(max = contentMax)
                .fillMaxSize()
                .padding(horizontal = 18.dp),
        ) {
            Spacer(Modifier.height(topPad))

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
                            // 编辑模式下两根手指往外滑：调出组件库
                            .pointerInput(page, editing.value) {
                                if (!editing.value) return@pointerInput
                                awaitEachGesture {
                                    awaitFirstDown(requireUnconsumed = false)
                                    var lastDistance = 0f
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val pressed = event.changes.filter { it.pressed }
                                        if (pressed.isEmpty()) break
                                        if (pressed.size >= 2) {
                                            val distance =
                                                (pressed[0].position - pressed[1].position).getDistance()
                                            if (lastDistance > 0f && distance - lastDistance > 12f) {
                                                pickerOpen.value = true
                                                break
                                            }
                                            lastDistance = distance
                                        } else {
                                            lastDistance = 0f
                                        }
                                    }
                                }
                            }
                            .pointerInput(page) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { local ->
                                        val item = itemAt(local, page)
                                        if (item == null) {
                                            // 长按空白：先进入编辑模式，编辑模式里再长按打开组件库
                                            if (!editing.value) editing.value = true
                                            else pickerOpen.value = true
                                        } else {
                                            val start = gridRect().topLeft + local
                                            val stepX = cellWidthPx() + gapX
                                            val stepY = cellH + gapY
                                            val itemRight = item.col * stepX +
                                                item.spanX * cellWidthPx() + (item.spanX - 1) * gapX
                                            val itemBottom = item.row * stepY +
                                                item.spanY * cellH + (item.spanY - 1) * gapY
                                            val resizable = item.appId == FOLDER ||
                                                appInfo(item.appId)?.isWidget == true
                                            val resizing = editing.value && resizable &&
                                                local.x > itemRight - corner &&
                                                local.x < itemRight + corner &&
                                                local.y > itemBottom - corner &&
                                                local.y < itemBottom + corner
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
                            DeskItemView(
                                item = item,
                                cellW = cellW,
                                cellH = cellHdp,
                                iconSize = iconSize,
                                editing = editing.value,
                                clockText = clockText,
                                solid = solidIcons,
                                customWidget = custom.widgets.firstOrNull {
                                    "custom.${it.id}" == item.appId
                                },
                                onTap = {
                                    if (item.appId == FOLDER) {
                                        openFolder.value = OpenFolder(
                                            itemId = item.id,
                                            dockEntry = null,
                                            title = item.title.ifBlank { "文件夹" },
                                            children = item.children,
                                        )
                                    } else if (appInfo(item.appId)?.isWidget != true) {
                                        onOpenApp(item.appId)
                                    }
                                },
                                onDelete = { desk.removeItem(item.id) },
                            )
                        }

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
                                        .background(Color.White.copy(alpha = 0.6f))
                                        .border(
                                            1.dp,
                                            Color(0xFFDCDCDC),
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
                count = desk.pageCount,
                onSelect = { index -> scope.launch { pager.animateScrollToPage(index) } },
            )
            Spacer(Modifier.height(10.dp))

            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                val drop = drag.value
                val hovering = drop != null && drop.overDock && drop.spanX == 1
                val insertAt = if (drop != null && hovering) dockIndexAt(drop.pos.x) else -1
                val fromDock = drop != null && drop.itemId == null
                Row(
                    modifier = Modifier
                        .onGloballyPositioned { dockFrame.value = it.boundsInWindow() }
                        .pointerInput(desk.dock.size) {
                            detectTapGestures { local ->
                                val step = dockIconPx + dockSpace
                                val index = ((local.x - dockPad + dockSpace / 2) / step)
                                    .toInt()
                                val entry = desk.dock.getOrNull(index) ?: return@detectTapGestures
                                if (isDockFolder(entry)) {
                                    openFolder.value = OpenFolder(
                                        itemId = null,
                                        dockEntry = entry,
                                        title = "文件夹",
                                        children = dockFolderChildren(entry),
                                    )
                                } else {
                                    onOpenApp(entry)
                                }
                            }
                        }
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
                                            val start = dockFrame.value.topLeft + Offset(
                                                dockPad + index * step + dockIconPx / 2,
                                                local.y,
                                            )
                                            startDrag(
                                                DragInfo(
                                                    appId = appId,
                                                    itemId = null,
                                                    spanX = 1,
                                                    spanY = 1,
                                                    pos = start,
                                                    target = null,
                                                    targetPage = pager.currentPage,
                                                    overDock = true,
                                                    flip = 0,
                                                    startPos = start,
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
                        // 毛玻璃 dock：API 31+ 真模糊，低版本自动降级成着色 + 描边
                        .glassSurface(
                            shape = RoundedCornerShape(26.dp),
                            tint = Color(0xFFF0F0F0).copy(alpha = if (hovering) 0.9f else 0.7f),
                        )
                        .then(
                            if (hovering) {
                                Modifier.border(1.5.dp, Color(0xFFD5D5D5), RoundedCornerShape(26.dp))
                            } else {
                                Modifier
                            },
                        )
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (desk.dock.isEmpty() && !hovering) {
                        Text(
                            "长按应用，拖到这儿常驻",
                            color = Muted.copy(alpha = 0.9f),
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    } else {
                        for (slot in 0..desk.dock.size) {
                            if (hovering && slot == insertAt) DockPlaceholder()
                            if (slot == desk.dock.size) break
                            val entry = desk.dock[slot]
                            val dimmed = fromDock && drop?.appId == entry
                            if (isDockFolder(entry)) {
                                DockFolderIcon(dockFolderChildren(entry), dimmed)
                            } else {
                                val info = appInfo(entry) ?: continue
                                DockIcon(info, dimmed = dimmed, solid = solidIcons)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        if (editing.value) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 18.dp, end = 18.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(1.dp, Color(0xFFE4E4E4), CircleShape)
                    .clickable { editing.value = false }
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
                Text("完成", color = Ink, fontSize = 12.sp)
            }
        }

        // 跟着手指走的那一份
        val floating = drag.value
        if (floating != null && !floating.resizing) {
            val wPx = cellWidthPx() * floating.spanX + gapX * (floating.spanX - 1)
            val hPx = cellH * floating.spanY + gapY * (floating.spanY - 1)
            val info = appInfo(floating.appId)
            val folder = desk.items.firstOrNull { it.id == floating.itemId }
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
                when {
                    isDockFolder(floating.appId) -> FolderTile(
                        children = dockFolderChildren(floating.appId),
                        title = "",
                        spanX = 1,
                        spanY = 1,
                        width = with(density) { wPx.toDp() },
                        height = with(density) { hPx.toDp() },
                        lifted = true,
                        modifier = Modifier.align(Alignment.TopStart),
                    )

                    floating.appId == FOLDER -> FolderTile(
                        children = folder?.children ?: emptyList(),
                        title = "",
                        spanX = floating.spanX,
                        spanY = floating.spanY,
                        width = with(density) { wPx.toDp() },
                        height = with(density) { hPx.toDp() },
                        lifted = true,
                        modifier = Modifier.align(Alignment.TopStart),
                    )

                    info?.appId == "widget.clock" -> ClockCard(
                        clockText,
                        Modifier.align(Alignment.TopStart),
                    )

                    info != null && info.isWidget -> QuoteCard(Modifier.fillMaxSize(), lifted = true)
                    info != null -> AppIcon(
                        info,
                        lifted = true,
                        size = iconSize,
                        modifier = Modifier.align(Alignment.TopStart),
                    )
                }
            }
        }

        val pageHint = drag.value?.let { info ->
            when {
                info.createPage -> "松手新建一页"
                info.flip > 0 -> "松手放到第 ${info.targetPage + 1} 页"
                info.flip < 0 -> "松手放到第 ${info.targetPage + 1} 页"
                else -> null
            }
        }
        if (pageHint != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Ink.copy(alpha = 0.88f))
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            ) {
                Text(pageHint, color = Color.White, fontSize = 12.sp)
            }
        }

        // 打开文件夹（桌面上的和 dock 里的都走这里）；内容每帧从真实布局读，不会显示过期成员
        val openSnapshot = openFolder.value
        val openedItem = openSnapshot?.itemId?.let { id -> desk.viewFor().firstOrNull { it.id == id } }
        val openedEntry = openSnapshot?.dockEntry?.let { entry -> desk.dock.firstOrNull { it == entry } }
        val openedKids: List<String>? = when {
            openSnapshot == null -> null
            openSnapshot.itemId != null && openedItem == null -> emptyList()
            openSnapshot.itemId != null -> openedItem?.children ?: emptyList()
            else -> openedEntry?.let { dockFolderChildren(it) } ?: emptyList()
        }
        val openedTitle = openedItem?.title ?: openSnapshot?.title ?: "文件夹"
        // 文件夹被解散/拖空后，别在原地留一个空壳弹窗
        val folderGone = openSnapshot != null &&
            ((openSnapshot.itemId != null && openedItem == null) ||
                (openSnapshot.itemId == null && openedEntry == null) ||
                openedKids.isNullOrEmpty())
        LaunchedEffect(folderGone) { if (folderGone) openFolder.value = null }
        if (openSnapshot != null && openedKids != null && !folderGone) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x2216181B))
                    .pointerInput(Unit) { detectTapGestures { openFolder.value = null } },
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 380.dp)
                        .clip(RoundedCornerShape(30.dp))
                        .background(Color.White)
                        .border(1.dp, Color(0xFFEDEDED), RoundedCornerShape(30.dp))
                        .pointerInput(Unit) { detectTapGestures { } }
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        openedTitle.ifBlank { "文件夹" },
                        color = Ink,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = openSnapshot.itemId != null) {
                                openFolder.value = null
                                renameId.value = openSnapshot.itemId
                                renameText.value = openedTitle
                            }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                    Spacer(Modifier.height(16.dp))
                    val rowCount = (openedKids.size + 2) / 3
                    for (row in 0 until rowCount) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(18.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            for (col in 0 until 3) {
                                val appId = openedKids.getOrNull(row * 3 + col)
                                val info = appId?.let { appInfo(it) }
                                if (info != null && appId != null) {
                                    Box(
                                        Modifier.pointerInput(appId) {
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = { },
                                                onDrag = { change, _ -> change.consume() },
                                                onDragEnd = {
                                                    val folderId = openSnapshot.itemId
                                                    val dockEntry = openSnapshot.dockEntry
                                                    when {
                                                        folderId != null ->
                                                            desk.removeFromFolder(folderId, appId)

                                                        dockEntry != null ->
                                                            desk.removeFromDockFolder(dockEntry, appId)
                                                    }
                                                    openFolder.value = null
                                                },
                                            )
                                        },
                                    ) {
                                        AppIcon(
                                            info,
                                            size = 54.dp,
                                            modifier = Modifier.clickable {
                                                openFolder.value = null
                                                onOpenApp(appId)
                                            },
                                        )
                                    }
                                } else {
                                    Spacer(Modifier.size(54.dp))
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                    }
                    Text("长按应用可以拖出来", color = Muted, fontSize = 10.5.sp)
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
                                    desk.renameItem(renaming.id, renameText.value)
                                    renameId.value = null
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }

        // 组件库
        if (pickerOpen.value) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x2216181B))
                    .pointerInput(Unit) { detectTapGestures { pickerOpen.value = false } },
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 340.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .background(Color.White)
                        .border(1.dp, Color(0xFFEDEDED), RoundedCornerShape(26.dp))
                        .pointerInput(Unit) { detectTapGestures { } }
                        .padding(18.dp),
                ) {
                    Text("组件", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(4.dp))
                    Text("点一下放到桌面空位", color = Muted, fontSize = 10.5.sp)
                    Spacer(Modifier.height(14.dp))
                    AppCatalog.filter { it.isWidget }.forEach { info ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    desk.addWidget(info.appId, pager.currentPage)
                                    pickerOpen.value = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PickerIcon(info)
                            Spacer(Modifier.width(12.dp))
                            Text(info.name, color = Ink, fontSize = 13.sp)
                        }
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
    clockText: String,
    solid: Boolean,
    customWidget: CustomWidget? = null,
    onTap: () -> Unit,
    onDelete: () -> Unit,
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
            .pointerInput(item.id, editing) {
                detectTapGestures { if (!editing) onTap() }
            },
    ) {
        val info = appInfo(item.appId)
        when {
            item.appId == FOLDER -> FolderTile(
                children = item.children,
                title = item.title.ifBlank { "文件夹" },
                spanX = item.spanX,
                spanY = item.spanY,
                width = cellW * item.spanX + GapX * (item.spanX - 1),
                height = cellH * item.spanY + GapY * (item.spanY - 1),
                lifted = false,
                iconSize = iconSize,
                modifier = Modifier.align(Alignment.TopCenter),
            )

            customWidget != null -> CustomWidgetCard(customWidget, Modifier.fillMaxSize())
            info?.appId == "widget.clock" -> ClockCard(clockText, Modifier.fillMaxSize())
            info != null && info.isWidget -> QuoteCard(Modifier.fillMaxSize())
            info != null -> AppIcon(
                info, size = iconSize, solid = solid,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }

        if (editing) {
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(2.dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(1.dp, Color(0xFFDDDDDD), CircleShape)
                    .clickable { onDelete() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = "移除",
                    tint = Muted,
                    modifier = Modifier.size(12.dp),
                )
            }
            if (item.appId == FOLDER || info?.isWidget == true) {
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(2.dp)
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                        .border(1.dp, Color(0xFFDDDDDD), CircleShape),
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
        }
    }
}

/** 文件夹：白底圆角块 + 2×2 小图标；尺寸跟着占位走。 */
@Composable
private fun FolderTile(
    children: List<String>,
    title: String,
    spanX: Int,
    spanY: Int,
    width: Dp,
    height: Dp,
    lifted: Boolean,
    iconSize: Dp = 56.dp,
    modifier: Modifier = Modifier,
) {
    val labelH = if (title.isBlank()) 0.dp else 18.dp
    // 只有 1×1 才和应用图标一样大；拉大之后才铺满占位
    val fill = spanX > 1 || spanY > 1
    val boxW = if (fill) width else iconSize
    val boxH = if (fill) height - labelH else iconSize
    val side = minOf(boxW, boxH)
    val pad = side * 0.08f
    val gap = side * 0.06f
    val mini = (side - pad * 2 - gap) / 2
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(width = boxW, height = boxH)
                .then(if (lifted) Modifier.shadow(20.dp, RoundedCornerShape(18.dp)) else Modifier)
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.linearGradient(listOf(Color.White, Color(0xFFF5F5F5))))
                .border(1.dp, Color(0xFFE6E6E6), RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(gap),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                for (row in 0 until 2) {
                    Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                        for (col in 0 until 2) {
                            val info = children.getOrNull(row * 2 + col)?.let { appInfo(it) }
                            Box(
                                modifier = Modifier
                                    .size(mini)
                                    .clip(RoundedCornerShape(mini * 0.28f))
                                    .background(SolidColor(Color(0xFFF1F1F1))),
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
        if (title.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                title,
                color = Ink.copy(alpha = 0.8f),
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun CustomWidgetCard(widget: CustomWidget, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color.White, Color(0xFFFAFAFA))))
            .border(1.dp, Color(0xFFEDEDED), RoundedCornerShape(24.dp))
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(widget.name, color = Muted, fontSize = 10.sp)
        Spacer(Modifier.height(6.dp))
        Text(
            widget.text,
            color = Ink,
            fontSize = 13.sp,
            fontWeight = if (widget.kind == "quote") FontWeight.Medium else FontWeight.Normal,
        )
    }
}

@Composable
private fun ClockCard(clockText: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color.White, Color(0xFFFAFAFA))))
            .border(1.dp, Color(0xFFEDEDED), RoundedCornerShape(24.dp))
            .padding(horizontal = 18.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(clockText, color = Ink, fontSize = 38.sp, fontWeight = FontWeight.Light, maxLines = 1)
        Text("12月1日 周一", color = Muted, fontSize = 11.sp, maxLines = 1)
    }
}

@Composable
private fun QuoteCard(modifier: Modifier = Modifier, lifted: Boolean = false) {
    Column(
        modifier = modifier
            .then(
                if (lifted) Modifier.shadow(24.dp, RoundedCornerShape(24.dp))
                else Modifier.shadow(8.dp, RoundedCornerShape(24.dp), spotColor = Color(0x14000000)),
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
    solid: Boolean = false,
) {
    val iconShape = RoundedCornerShape(LocalAppEnv.current.settings.iconCorner.dp)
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
                    elevation = if (lifted) 20.dp else 8.dp,
                    shape = iconShape,
                    ambientColor = Color(0x22000000),
                    spotColor = Color(0x22000000),
                )
                .clip(iconShape)
                .background(
                    if (solid) Brush.linearGradient(listOf(Ink, Color(0xFF3A3F46)))
                    else Brush.linearGradient(listOf(Color.White, Color(0xFFF7F7F7))),
                )
                .border(
                    1.dp,
                    if (solid) Color(0xFF2A2E34) else Color(0xFFE8E8E8),
                    RoundedCornerShape(17.dp),
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                info.icon,
                contentDescription = info.name,
                tint = if (solid) Color.White.copy(alpha = 0.94f) else Ink,
                modifier = Modifier.size(size * 0.46f),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            info.name,
            color = Ink.copy(alpha = 0.8f),
            fontSize = 10.5.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun DockIcon(info: AppInfo, dimmed: Boolean = false, solid: Boolean = false) {
    Box(
        modifier = Modifier
            .size(52.dp)
            .alpha(if (dimmed) 0.3f else 1f)
            .clip(RoundedCornerShape(15.dp))
            .background(
                if (solid) Brush.linearGradient(listOf(Ink, Color(0xFF3A3F46)))
                else Brush.linearGradient(listOf(Color.White, Color(0xFFF7F7F7))),
            )
            .border(
                1.dp,
                if (solid) Color(0xFF2A2E34) else Color(0xFFE8E8E8),
                RoundedCornerShape(15.dp),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            info.icon,
            contentDescription = null,
            tint = if (solid) Color.White.copy(alpha = 0.94f) else Ink,
            modifier = Modifier.size(26.dp),
        )
    }
}

@Composable
private fun DockFolderIcon(children: List<String>, dimmed: Boolean) {
    Box(
        modifier = Modifier
            .size(52.dp)
            .alpha(if (dimmed) 0.3f else 1f)
            .clip(RoundedCornerShape(15.dp))
            .background(Brush.linearGradient(listOf(Color.White, Color(0xFFF5F5F5))))
            .border(1.dp, Color(0xFFE6E6E6), RoundedCornerShape(15.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            for (row in 0 until 2) {
                Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    for (col in 0 until 2) {
                        val info = children.getOrNull(row * 2 + col)?.let { appInfo(it) }
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(SolidColor(Color(0xFFF1F1F1))),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (info != null) {
                                Icon(
                                    info.icon,
                                    contentDescription = null,
                                    tint = Ink,
                                    modifier = Modifier.size(11.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun PickerIcon(info: AppInfo) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Brush.linearGradient(listOf(Color.White, Color(0xFFF7F7F7))))
            .border(1.dp, Color(0xFFE8E8E8), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(info.icon, contentDescription = null, tint = Ink, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun DockPlaceholder() {
    Box(
        modifier = Modifier
            .size(52.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(Color.White.copy(alpha = 0.6f))
            .border(1.5.dp, Color(0xFFBFBFBF), RoundedCornerShape(15.dp)),
    )
}

@Composable
private fun PageDots(current: Int, count: Int, onSelect: (Int) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (index in 0 until count) {
            val active = index == current
            Box(
                Modifier
                    .size(if (active) 7.dp else 6.dp)
                    .clip(CircleShape)
                    .background(Ink.copy(alpha = if (active) 1f else 0.22f))
                    .clickable { onSelect(index) },
            )
            if (index < count - 1) Spacer(Modifier.size(7.dp))
        }
    }
}
