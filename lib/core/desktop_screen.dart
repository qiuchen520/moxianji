import 'dart:async';

import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import '../theme.dart';
import 'app_visuals.dart';
import 'desktop_drag.dart';
import 'desktop_layout.dart';
import 'desktop_metrics.dart';
import 'kernel.dart';
import 'plugin.dart';
import 'registry.dart';
import 'widgets/common.dart';

/// iOS 18 风桌面：固定壁纸、4×6 自由网格、多页翻页、长按拿起、拖拽换位、
/// 边缘自动翻页、拖进/拖出 dock、拖到删除区删除。
class DesktopScreen extends StatefulWidget {
  const DesktopScreen({super.key, required this.host});

  final PluginHost host;

  @override
  State<DesktopScreen> createState() => _DesktopScreenState();
}

class _DesktopScreenState extends State<DesktopScreen> {
  final GlobalKey _rootKey = GlobalKey();
  final GlobalKey _pagesKey = GlobalKey();
  final GlobalKey _dockKey = GlobalKey();
  final GlobalKey _trashKey = GlobalKey();
  final PageController _controller = PageController();
  final DesktopDragController _drag = DesktopDragController();

  bool _editing = false;
  int _page = 0;
  DesktopMetrics _metrics = DesktopMetrics.of(const Size(390, 844));

  Kernel get _kernel => widget.host.kernel;

  @override
  void initState() {
    super.initState();
    _drag
      ..hitTest = _hitTest
      ..onEnterEdit = () {
        if (mounted && !_editing) setState(() => _editing = true);
        _drag.editing = true;
      }
      ..onExitEdit = () {
        _drag.clear();
        _drag.editing = false;
        if (mounted && _editing) setState(() => _editing = false);
      }
      ..requestPage = _animateToPage
      ..onDropGrid = _dropGrid
      ..onDropDock = _dropDock
      ..onDropTrash = _dropTrash
      ..onResizeCommit = _commitResize
      ..onItemMenu = _showItemMenu;
  }

  @override
  void dispose() {
    _controller.dispose();
    _drag.dispose();
    super.dispose();
  }

  Offset _toLocal(Offset global) {
    final box = _rootKey.currentContext?.findRenderObject() as RenderBox?;
    if (box == null) return global;
    return box.globalToLocal(global);
  }

  void _toast(String text) {
    if (!mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(
      SnackBar(
        content: Text(text),
        behavior: SnackBarBehavior.floating,
        duration: const Duration(milliseconds: 1400),
      ),
    );
  }

  void _open(String moduleId) {
    if (_kernel.registry.byId(moduleId) == null) return;
    widget.host.open(moduleId);
  }

  void _animateToPage(int index) {
    if (!_controller.hasClients) return;
    if (index < 0 || index >= _kernel.layout.pages.length) return;
    _controller.animateToPage(
      index,
      duration: const Duration(milliseconds: 220),
      curve: Curves.easeOutCubic,
    );
  }

  DragHit? _hitTest(Offset local) {
    final pages = _kernel.layout.pages;
    if (_page < 0 || _page >= pages.length) return null;
    final page = pages[_page];
    for (final item in page.items) {
      final rect = _metrics.itemRect(item, _drag.gridOrigin);
      if (!rect.contains(local)) continue;
      if (_drag.editing &&
          item.kind == 'widget' &&
          local.dx > rect.right - 30 &&
          local.dy > rect.bottom - 30) {
        return DragHit(
            item: item, page: _page, rect: rect, mode: DragMode.resize);
      }
      return DragHit(item: item, page: _page, rect: rect);
    }
    return null;
  }

  Future<void> _dropGrid(DragSession session, int col, int row) async {
    if (session.fromDock) {
      final ok = await _kernel.addFromDock(session.moduleId, _page);
      if (!ok) _toast('这一页放不下了，换一页');
      return;
    }
    final ok = await _kernel.moveItem(session.itemId!, _page, col, row);
    if (!ok) _toast('这里放不下，换个位置');
  }

  Future<void> _commitResize(String itemId, int spanX, int spanY) async {
    final ok = await _kernel.resizeItem(itemId, spanX, spanY, _page);
    if (!ok) _toast('放不下这么大的组件');
  }

  Future<void> _dropDock(DragSession session) async {
    if (session.kind != 'app') return;
    final ids = _kernel.layout.dock;
    if (session.fromDock) {
      final dock = _drag.dockRect;
      var index = ids.length;
      if (dock != null && ids.isNotEmpty && dock.width > 0) {
        final step = dock.width / ids.length;
        index = ((_drag.pointer.value.dx - dock.left) / step)
            .round()
            .clamp(0, ids.length)
            .toInt();
      }
      await _kernel.insertDock(session.moduleId, index);
      HapticFeedback.selectionClick();
      return;
    }
    if (!ids.contains(session.moduleId) && ids.length >= 4) {
      _toast('dock 满了，先把 dock 里的应用拖出来');
      return;
    }
    final ok = await _kernel.insertDock(session.moduleId, ids.length);
    if (!ok) {
      _toast('dock 满了，先把 dock 里的应用拖出来');
      return;
    }
    // 页面 → dock 是「移动」，不是复制
    final itemId = session.itemId;
    if (itemId != null) await _kernel.deleteItem(itemId);
    HapticFeedback.selectionClick();
  }

  Future<void> _dropTrash(DragSession session) async {
    HapticFeedback.heavyImpact();
    if (session.fromDock) {
      await _kernel.removeFromDock(session.moduleId);
    } else if (session.itemId != null) {
      await _kernel.deleteItem(session.itemId!);
    }
  }

  Future<void> _showItemMenu(
      String moduleId, String? itemId, bool fromDock) async {
    final plugin = _kernel.registry.byId(moduleId);
    if (plugin == null) return;
    final action = await showModalBottomSheet<String>(
      context: context,
      backgroundColor: Colors.transparent,
      builder: (context) => Padding(
        padding: const EdgeInsets.fromLTRB(10, 0, 10, 10),
        child: GlassCard(
          radius: 28,
          opacity: 0.94,
          padding: const EdgeInsets.symmetric(vertical: 6),
          child: SafeArea(
            top: false,
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                ListTile(
                  leading: Icon(plugin.icon(_kernel.mode), size: 22),
                  title: Text(plugin.name(_kernel.mode)),
                  subtitle: fromDock ? const Text('在 dock 里') : null,
                ),
                const Divider(height: 1, color: inkLine),
                ListTile(
                  dense: true,
                  leading: const Icon(Icons.open_in_new_rounded, size: 20),
                  title: const Text('打开'),
                  onTap: () => Navigator.of(context).pop('open'),
                ),
                if (fromDock)
                  ListTile(
                    dense: true,
                    leading: const Icon(Icons.vertical_align_bottom_rounded,
                        size: 20),
                    title: const Text('从 dock 移除'),
                    onTap: () => Navigator.of(context).pop('undock'),
                  )
                else if (itemId != null) ...[
                  if (!_kernel.layout.dockHas(moduleId) &&
                      !_kernel.layout.dockFull)
                    ListTile(
                      dense: true,
                      leading: const Icon(Icons.vertical_align_top_rounded,
                          size: 20),
                      title: const Text('放进 dock'),
                      onTap: () => Navigator.of(context).pop('dock'),
                    ),
                  ListTile(
                    dense: true,
                    leading: const Icon(Icons.delete_outline_rounded,
                        size: 20, color: Color(0xFFB4544E)),
                    title: const Text('删除',
                        style: TextStyle(color: Color(0xFFB4544E))),
                    onTap: () => Navigator.of(context).pop('delete'),
                  ),
                ],
              ],
            ),
          ),
        ),
      ),
    );
    if (!mounted || action == null) return;
    switch (action) {
      case 'open':
        _open(moduleId);
        break;
      case 'undock':
        await _kernel.removeFromDock(moduleId);
        break;
      case 'dock':
        await _kernel.insertDock(moduleId, _kernel.layout.dock.length);
        break;
      case 'delete':
        if (itemId != null) await _kernel.deleteItem(itemId);
        break;
    }
  }

  Future<void> _tidyPage() async {
    await _kernel.updateLayout((layout) {
      final page = layout.pages[_page];
      final items = List<HomeItem>.from(page.items)
        ..sort((a, b) {
          final byRow = a.row.compareTo(b.row);
          return byRow != 0 ? byRow : a.col.compareTo(b.col);
        });
      page.items.clear();
      for (final item in items) {
        final spot = layout.firstFree(page, item.spanX, item.spanY);
        if (spot == null) {
          page.items.add(item);
          continue;
        }
        item.col = spot[0];
        item.row = spot[1];
        page.items.add(item);
      }
    });
    HapticFeedback.selectionClick();
  }

  Future<void> _addItem() async {
    final choice = await showModalBottomSheet<String>(
      context: context,
      backgroundColor: Colors.transparent,
      builder: (context) => _AddSheet(registry: _kernel.registry),
    );
    if (choice == null) return;
    final isWidget = choice.startsWith('widget:');
    final moduleId = choice.substring(choice.indexOf(':') + 1);
    await _kernel.updateLayout((layout) {
      final page = layout.pages[_page.clamp(0, layout.pages.length - 1)];
      final module = isWidget && moduleId != 'clock' && moduleId != 'profile'
          ? _kernel.registry.byId(moduleId)
          : null;
      final spanX = module?.widgetSpanX ?? (isWidget ? 2 : 1);
      final spanY = module?.widgetSpanY ?? (isWidget ? 2 : 1);
      final spot = layout.firstFree(page, spanX, spanY);
      page.items.add(HomeItem(
        id: 'item_${moduleId}_${DateTime.now().microsecondsSinceEpoch}',
        kind: isWidget ? 'widget' : 'app',
        moduleId: moduleId,
        col: spot?[0] ?? 0,
        row: spot?[1] ?? 4,
        spanX: spanX,
        spanY: spanY,
      ));
    });
  }

  void _measure() {
    final pageBox =
        _pagesKey.currentContext?.findRenderObject() as RenderBox?;
    final dockBox = _dockKey.currentContext?.findRenderObject() as RenderBox?;
    final trashBox = _trashKey.currentContext?.findRenderObject() as RenderBox?;

    Rect? pageRect;
    Rect? dockRect;
    Rect? trashRect;
    var origin = _drag.gridOrigin;
    if (pageBox != null && pageBox.hasSize) {
      final topLeft = pageBox.localToGlobal(Offset.zero);
      pageRect = Rect.fromLTWH(
          topLeft.dx, topLeft.dy, pageBox.size.width, pageBox.size.height);
      origin = topLeft + _metrics.gridOffset;
    }
    if (dockBox != null && dockBox.hasSize) {
      final topLeft = dockBox.localToGlobal(Offset.zero);
      dockRect = Rect.fromLTWH(
          topLeft.dx, topLeft.dy, dockBox.size.width, dockBox.size.height);
    }
    if (trashBox != null && trashBox.hasSize) {
      final topLeft = trashBox.localToGlobal(Offset.zero);
      trashRect = Rect.fromLTWH(
          topLeft.dx, topLeft.dy, trashBox.size.width, trashBox.size.height);
    }
    final screen = MediaQuery.sizeOf(context);
    _drag.updateGeometry(
      screen: screen,
      origin: origin,
      cellSize: _metrics.cell,
      gapSize: _metrics.gap,
      height: _metrics.gridHeight,
      pageRect: pageRect,
      dock: dockRect,
      trash: trashRect,
      page: _page,
      pages: _kernel.layout.pages.length,
      isEditing: _editing,
      columnCount: _metrics.columns,
      rowCount: _metrics.rows,
    );
  }

  @override
  Widget build(BuildContext context) {
    return AnimatedBuilder(
      animation: _kernel,
      builder: (context, _) {
        final pages = _kernel.layout.pages;
        if (_page >= pages.length) _page = pages.length - 1;
        return Listener(
          key: _rootKey,
          onPointerDown: (event) => _drag.pointerDown(event.position),
          onPointerMove: (event) => _drag.pointerMove(event.position),
          onPointerUp: (event) => _drag.pointerUp(event.position),
          onPointerCancel: (_) => _drag.pointerCancel(),
          child: Stack(
            children: [
              Column(
                children: [
                  const SimStatusBar(),
                  const SizedBox(height: 4),
                  Expanded(
                    child: Padding(
                      padding: EdgeInsets.only(
                        bottom: 88 + 26 + MediaQuery.viewPaddingOf(context).bottom,
                      ),
                      child: LayoutBuilder(
                        builder: (context, constraints) {
                          _metrics = DesktopMetrics.of(
                            Size(
                              constraints.maxWidth,
                              MediaQuery.sizeOf(context).height,
                            ),
                            availableHeight: constraints.maxHeight,
                          );
                          WidgetsBinding.instance.addPostFrameCallback((_) {
                            _measure();
                            _kernel.setGrid(_metrics.columns, _metrics.rows);
                          });
                          return PageView.builder(
                            key: _pagesKey,
                            controller: _controller,
                            physics: (_editing || _drag.dragging)
                                ? const NeverScrollableScrollPhysics()
                                : const PageScrollPhysics(),
                            onPageChanged: (index) {
                              setState(() => _page = index);
                              _drag.currentPage = index;
                            },
                            itemCount: pages.length,
                            itemBuilder: (context, index) => RepaintBoundary(
                              child: _DesktopPage(
                                host: widget.host,
                                pageIndex: index,
                                editing: _editing,
                                drag: _drag,
                                metrics: _metrics,
                                onOpen: _open,
                              ),
                            ),
                          );
                        },
                      ),
                    ),
                  ),
                ],
              ),
              // dock 永远浮在底部：不参与 Column 高度计算，编辑条也不挤它
              Positioned(
                left: 16,
                right: 16,
                bottom: 8 + MediaQuery.viewPaddingOf(context).bottom,
                child: KeyedSubtree(
                  key: _dockKey,
                  child: _Dock(host: widget.host, drag: _drag),
                ),
              ),
              Positioned(
                left: 0,
                right: 0,
                bottom: 8 +
                    MediaQuery.viewPaddingOf(context).bottom +
                    88 +
                    2,
                child: _Dots(count: pages.length, current: _page),
              ),
              if (_editing)
                Positioned(
                  left: 16,
                  right: 16,
                  bottom:
                      8 + MediaQuery.viewPaddingOf(context).bottom + 88 + 34,
                  child: _EditBar(
                    onAdd: _addItem,
                    onAddPage: () => _kernel.updateLayout((layout) {
                      layout.pages.add(HomePage());
                    }),
                    onTidy: _tidyPage,
                    onDone: () {
                      _drag.clear();
                      _drag.editing = false;
                      setState(() => _editing = false);
                    },
                  ),
                ),
              if (_editing) _buildTrashZone(),
              if (_editing) _buildDropPreview(),
            ],
          ),
        );
      },
    );
  }

  Widget _buildTrashZone() {
    return Positioned(
      left: 0,
      right: 0,
      bottom: 108,
      child: Center(
        child: ListenableBuilder(
          listenable: _drag,
          builder: (context, _) {
            if (!_drag.dragging) return const SizedBox.shrink();
            return Container(
            key: _trashKey,
            width: 132,
            height: 54,
            decoration: BoxDecoration(
              color: _drag.overTrash
                  ? const Color(0xFFB4544E)
                  : Colors.white.withValues(alpha: 0.85),
              borderRadius: BorderRadius.circular(22),
              boxShadow: const [
                BoxShadow(
                    color: Color(0x1A000000),
                    blurRadius: 16,
                    offset: Offset(0, 6)),
              ],
            ),
            child: Row(
              mainAxisAlignment: MainAxisAlignment.center,
              children: [
                Icon(Icons.delete_outline_rounded,
                    size: 20,
                    color:
                        _drag.overTrash ? Colors.white : const Color(0xFFB4544E)),
                const SizedBox(width: 6),
                Text(
                  '删除',
                  style: TextStyle(
                    fontSize: 12.5,
                    color: _drag.overTrash ? Colors.white : inkInk,
                  ),
                ),
              ],
            ),
          );
          },
        ),
      ),
    );
  }

  Widget _buildDropPreview() {
    return Positioned.fill(
      child: IgnorePointer(
        child: ListenableBuilder(
          listenable: _drag,
          builder: (context, _) {
            final session = _drag.session;
            if (session == null) return const SizedBox.shrink();
            final box =
                _rootKey.currentContext?.findRenderObject() as RenderBox?;
            if (box == null) return const SizedBox.shrink();
            final pointer = _drag.pointer.value;
            final localPointer = box.globalToLocal(pointer);
            final children = <Widget>[];

            // 跟手的小幽灵：不是完整图标，只是个小标记，知道手在哪
            children.add(Positioned(
              left: localPointer.dx - 16,
              top: localPointer.dy - 16,
              child: Opacity(
                opacity: 0.55,
                child: _FollowGhost(host: widget.host, session: session),
              ),
            ));

            // 目标格淡色预告：放下去会变成什么样
            if (!_drag.overDock &&
                !_drag.overTrash &&
                (_drag.pageAreaRect?.contains(pointer) ?? false)) {
              final pages = _kernel.layout.pages;
              if (_page >= 0 && _page < pages.length) {
                final page = pages[_page];
                final col = _metrics.columnAt(pointer.dx, _drag.gridOrigin);
                final row = _metrics.rowAt(pointer.dy, _drag.gridOrigin);
                final spot = _kernel.layout.nearestFree(
                  page,
                  col,
                  row,
                  session.spanX,
                  session.spanY,
                  ignoreId: session.itemId,
                );
                if (spot != null) {
                  final rect = _metrics.itemRect(
                    HomeItem(
                      id: 'preview',
                      kind: session.kind,
                      moduleId: session.moduleId,
                      col: spot[0],
                      row: spot[1],
                      spanX: session.spanX,
                      spanY: session.spanY,
                    ),
                    _drag.gridOrigin,
                  );
                  final topLeft = box.globalToLocal(rect.topLeft);
                  children.add(Positioned(
                    left: topLeft.dx,
                    top: topLeft.dy,
                    width: rect.width,
                    height: rect.height,
                    child: Opacity(
                      opacity: 0.28,
                      child: _PreviewGhost(host: widget.host, session: session),
                    ),
                  ));
                }
              }
            }
            return Stack(children: children);
          },
        ),
      ),
    );
  }
}

class _FollowGhost extends StatelessWidget {
  const _FollowGhost({required this.host, required this.session});

  final PluginHost host;
  final DragSession session;

  @override
  Widget build(BuildContext context) {
    final plugin = host.registry.byId(session.moduleId);
    if (session.kind == 'widget') {
      return Container(
        width: 32,
        height: 32,
        decoration: BoxDecoration(
          color: Colors.white.withValues(alpha: 0.85),
          borderRadius: BorderRadius.circular(10),
          boxShadow: const [
            BoxShadow(
                color: Color(0x26000000),
                blurRadius: 8,
                offset: Offset(0, 3)),
          ],
        ),
        child: const Icon(Icons.widgets_outlined, size: 16, color: inkMuted),
      );
    }
    return AppIconTile(
      icon: plugin?.icon(host.mode) ?? Icons.apps_rounded,
      visual: visualOf(session.moduleId),
      size: 32,
    );
  }
}

class _DesktopPage extends StatefulWidget {
  const _DesktopPage({
    required this.host,
    required this.pageIndex,
    required this.editing,
    required this.drag,
    required this.metrics,
    required this.onOpen,
  });

  final PluginHost host;
  final int pageIndex;
  final bool editing;
  final DesktopDragController drag;
  final DesktopMetrics metrics;
  final ValueChanged<String> onOpen;

  @override
  State<_DesktopPage> createState() => _DesktopPageState();
}

class _DesktopPageState extends State<_DesktopPage>
    with SingleTickerProviderStateMixin {
  late final AnimationController _jiggle = AnimationController(
    vsync: this,
    duration: const Duration(milliseconds: 320),
  );

  Kernel get _kernel => widget.host.kernel;
  HomePage get _page => _kernel.layout.pages[widget.pageIndex];
  DesktopMetrics get _m => widget.metrics;

  @override
  void initState() {
    super.initState();
    if (widget.editing) _jiggle.repeat();
  }

  @override
  void didUpdateWidget(covariant _DesktopPage oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (widget.editing && !_jiggle.isAnimating) {
      _jiggle.repeat();
    } else if (!widget.editing && _jiggle.isAnimating) {
      _jiggle.stop();
      _jiggle.value = 0;
    }
  }

  @override
  void dispose() {
    _jiggle.dispose();
    super.dispose();
  }

  // 拉伸时用控制器里的预览尺寸，否则用真实尺寸
  int _spanX(HomeItem item) => widget.drag.resizeItemId == item.id
      ? widget.drag.resizeSpanX
      : item.spanX;

  int _spanY(HomeItem item) => widget.drag.resizeItemId == item.id
      ? widget.drag.resizeSpanY
      : item.spanY;

  @override
  Widget build(BuildContext context) {
    return ListenableBuilder(
      listenable: widget.drag,
      builder: (context, _) {
        final items = List<HomeItem>.from(_page.items);
        final cell = _m.cell;
        final gap = _m.gap;
        return Padding(
          padding: EdgeInsets.symmetric(horizontal: _m.gridOffset.dx),
          child: Align(
            alignment: Alignment.topCenter,
            child: SizedBox(
              height: _m.gridHeight + 20,
              child: Stack(
                children: [
                  for (final item in items)
                    AnimatedPositioned(
                      key: ValueKey(item.id),
                      duration: const Duration(milliseconds: 160),
                      curve: Curves.easeOutCubic,
                      left: item.col * (cell + gap),
                      top: item.row * (cell + gap),
                      width: _spanX(item) * cell + (_spanX(item) - 1) * gap,
                      height: _spanY(item) * cell + (_spanY(item) - 1) * gap,
                      child: AnimatedOpacity(
                        duration: const Duration(milliseconds: 100),
                        opacity:
                            widget.drag.session?.itemId == item.id ? 0 : 1,
                        child: _buildItem(item),
                      ),
                    ),
                ],
              ),
            ),
          ),
        );
      },
    );
  }

  Widget _buildItem(HomeItem item) {
    final isWidget = item.kind == 'widget';

    Widget content = isWidget
        ? _WidgetContent(
            host: widget.host,
            item: item,
            onOpen: widget.onOpen,
          )
        : _AppIconItem(
            host: widget.host,
            item: item,
            iconSize: _m.iconSize,
            labelSize: _m.labelSize,
            onTap: widget.editing ? null : () => widget.onOpen(item.moduleId),
          );

    if (widget.editing) {
      content = Jiggle(
        animation: _jiggle,
        seed: item.id.hashCode,
        child: content,
      );
    }

    return Stack(
      children: [
        Positioned.fill(child: content),
        // 组件右下角的拉伸把手（只是提示，真正拉伸由桌面控制器接管）
        if (widget.editing && isWidget)
          Positioned(
            right: 4,
            bottom: 4,
            child: IgnorePointer(
              child: Container(
                width: 20,
                height: 20,
                decoration: BoxDecoration(
                  color: Colors.white.withValues(alpha: 0.85),
                  shape: BoxShape.circle,
                  border: Border.all(
                    color: inkInk.withValues(alpha: 0.12),
                    width: 0.8,
                  ),
                ),
                child: const Icon(Icons.open_in_full_rounded,
                    size: 11, color: inkMuted),
              ),
            ),
          ),
      ],
    );
  }
}

class _AppIconItem extends StatelessWidget {
  const _AppIconItem({
    required this.host,
    required this.item,
    required this.iconSize,
    required this.labelSize,
    required this.onTap,
  });

  final PluginHost host;
  final HomeItem item;
  final double iconSize;
  final double labelSize;
  final VoidCallback? onTap;

  @override
  Widget build(BuildContext context) {
    final plugin = host.registry.byId(item.moduleId);
    final icon = plugin?.icon(host.mode) ?? Icons.apps_rounded;
    final label = plugin?.name(host.mode) ?? item.moduleId;
    return GestureDetector(
      onTap: onTap,
      child: Column(
        mainAxisAlignment: MainAxisAlignment.center,
        children: [
          const SizedBox(height: 4),
          AppIconTile(
            icon: icon,
            visual: visualOf(item.moduleId),
            size: iconSize,
          ),
          const SizedBox(height: 5),
          Text(
            label,
            maxLines: 1,
            overflow: TextOverflow.ellipsis,
            style: TextStyle(
              fontSize: labelSize,
              fontWeight: FontWeight.w500,
              color: inkInk,
            ),
          ),
        ],
      ),
    );
  }
}

class _PreviewGhost extends StatelessWidget {
  const _PreviewGhost({required this.host, required this.session});

  final PluginHost host;
  final DragSession session;

  @override
  Widget build(BuildContext context) {
    final plugin = host.registry.byId(session.moduleId);
    if (session.kind == 'widget') {
      return GlassCard(
        radius: 24,
        opacity: 0.5,
        child: const Center(
          child: Icon(Icons.widgets_outlined, size: 22, color: inkMuted),
        ),
      );
    }
    final size = (session.spanX * 52.0).clamp(40.0, 64.0).toDouble();
    return Center(
      child: AppIconTile(
        icon: plugin?.icon(host.mode) ?? Icons.apps_rounded,
        visual: visualOf(session.moduleId),
        size: size,
      ),
    );
  }
}

class _WidgetContent extends StatelessWidget {
  const _WidgetContent({
    required this.host,
    required this.item,
    required this.onOpen,
  });

  final PluginHost host;
  final HomeItem item;
  final ValueChanged<String> onOpen;

  @override
  Widget build(BuildContext context) {
    if (item.moduleId == 'clock') return const _ClockWidget();
    if (item.moduleId == 'profile') {
      return _ProfileWidget(host: host, onTap: () => onOpen('settings'));
    }
    final plugin = host.registry.byId(item.moduleId);
    final built = plugin?.buildWidget(host);
    if (built == null) {
      return GlassCard(
        radius: 26,
        child: Center(
          child: Text(item.moduleId,
              style: const TextStyle(fontSize: 11, color: inkMuted)),
        ),
      );
    }
    return GestureDetector(
      onTap: () => onOpen(item.moduleId),
      child: GlassCard(radius: 26, padding: const EdgeInsets.all(8), child: built),
    );
  }
}

class _ClockWidget extends StatefulWidget {
  const _ClockWidget();

  @override
  State<_ClockWidget> createState() => _ClockWidgetState();
}

class _ClockWidgetState extends State<_ClockWidget> {
  Timer? _timer;
  DateTime _now = DateTime.now();

  @override
  void initState() {
    super.initState();
    _timer = Timer.periodic(const Duration(seconds: 20), (_) {
      if (mounted) setState(() => _now = DateTime.now());
    });
  }

  @override
  void dispose() {
    _timer?.cancel();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return GlassCard(
      radius: 26,
      padding: const EdgeInsets.symmetric(horizontal: 20, vertical: 10),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        mainAxisAlignment: MainAxisAlignment.center,
        children: [
          Text(
            '${two(_now.hour)}:${two(_now.minute)}',
            style: const TextStyle(
              fontSize: 38,
              fontWeight: FontWeight.w300,
              letterSpacing: 1.5,
              color: inkInk,
              height: 1.05,
            ),
          ),
          const SizedBox(height: 2),
          Text(
            '${_now.month}月${_now.day}日 ${weekdayName(_now)}',
            style: const TextStyle(fontSize: 11.5, color: inkMuted),
          ),
        ],
      ),
    );
  }
}

class _ProfileWidget extends StatelessWidget {
  const _ProfileWidget({required this.host, required this.onTap});

  final PluginHost host;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final name = host.kernel.userName;
    return GlassCard(
      radius: 26,
      padding: const EdgeInsets.all(16),
      onTap: onTap,
      child: Row(
        children: [
          Container(
            width: 48,
            height: 48,
            alignment: Alignment.center,
            decoration: const BoxDecoration(
              shape: BoxShape.circle,
              gradient: LinearGradient(
                colors: [Color(0xFFEDF0F4), Color(0xFFD9DEE6)],
                begin: Alignment.topLeft,
                end: Alignment.bottomRight,
              ),
            ),
            child: Text(
              name.isEmpty ? '墨' : name.characters.first,
              style: const TextStyle(
                fontSize: 19,
                fontWeight: FontWeight.w600,
                color: inkInk,
              ),
            ),
          ),
          const SizedBox(width: 12),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              mainAxisAlignment: MainAxisAlignment.center,
              children: [
                Text(
                  name,
                  style: const TextStyle(
                    fontSize: 16,
                    fontWeight: FontWeight.w600,
                    color: inkInk,
                  ),
                ),
                const SizedBox(height: 3),
                const Text(
                  '今天也在写自己的故事',
                  style: TextStyle(fontSize: 11.5, color: inkMuted),
                ),
              ],
            ),
          ),
          const Icon(Icons.chevron_right_rounded, size: 20, color: inkMuted),
        ],
      ),
    );
  }
}

class _Dots extends StatelessWidget {
  const _Dots({required this.count, required this.current});

  final int count;
  final int current;

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.only(top: 4, bottom: 2),
      child: Row(
        mainAxisAlignment: MainAxisAlignment.center,
        children: [
          for (var i = 0; i < count; i++)
            AnimatedContainer(
              duration: const Duration(milliseconds: 180),
              margin: const EdgeInsets.symmetric(horizontal: 3.5),
              width: i == current ? 7 : 6,
              height: i == current ? 7 : 6,
              decoration: BoxDecoration(
                shape: BoxShape.circle,
                color: i == current ? inkInk : inkInk.withValues(alpha: 0.25),
              ),
            ),
        ],
      ),
    );
  }
}

class _Dock extends StatelessWidget {
  const _Dock({required this.host, required this.drag});

  final PluginHost host;
  final DesktopDragController drag;

  @override
  Widget build(BuildContext context) {
    final ids = host.kernel.layout.dock;
    final screenW = MediaQuery.sizeOf(context).width;
    final iconSize =
        (screenW * 0.135).clamp(48.0, 58.0).toDouble();
    final pillWidth = ids.isEmpty
        ? 200.0
        : (32 + ids.length * (iconSize + 14.0)).clamp(200.0, 460.0).toDouble();
    return ListenableBuilder(
      listenable: drag,
      builder: (context, _) {
        return SizedBox(
          height: 88,
          child: Center(
            child: SizedBox(
              width: pillWidth,
              child: Container(
                padding: const EdgeInsets.symmetric(horizontal: 16),
                decoration: BoxDecoration(
                  borderRadius: BorderRadius.circular(32),
                  gradient: LinearGradient(
                    begin: Alignment.topLeft,
                    end: Alignment.bottomRight,
                    colors: [
                      Colors.white
                          .withValues(alpha: drag.overDock ? 0.94 : 0.64),
                      Colors.white
                          .withValues(alpha: drag.overDock ? 0.88 : 0.52),
                    ],
                  ),
                  border: Border.all(
                    color: drag.overDock
                        ? const Color(0xFF5B8DEF)
                        : Colors.white.withValues(alpha: 0.55),
                    width: drag.overDock ? 1.6 : 0.8,
                  ),
                  boxShadow: const [
                    BoxShadow(
                        color: Color(0x12000000),
                        blurRadius: 18,
                        offset: Offset(0, 8)),
                  ],
                ),
                child: ids.isEmpty
                    ? const Center(
                        child: Text(
                          '把应用拖到这里',
                          style: TextStyle(fontSize: 11.5, color: inkMuted),
                        ),
                      )
                    : Row(
                        mainAxisAlignment: MainAxisAlignment.spaceEvenly,
                        children: [
                          for (final id in ids)
                            _DockIcon(
                              host: host,
                              drag: drag,
                              moduleId: id,
                              size: iconSize,
                            ),
                        ],
                      ),
              ),
            ),
          ),
        );
      },
    );
  }
}

class _DockIcon extends StatelessWidget {
  const _DockIcon({
    required this.host,
    required this.drag,
    required this.moduleId,
    required this.size,
  });

  final PluginHost host;
  final DesktopDragController drag;
  final String moduleId;
  final double size;

  void _begin(Offset global) {
    drag.beginDockDrag(
      moduleId: moduleId,
      local: global,
      grabOffset: Offset(size / 2, size / 2),
    );
  }

  @override
  Widget build(BuildContext context) {
    final plugin = host.registry.byId(moduleId);
    if (plugin == null) return const SizedBox.shrink();
    final hidden = drag.session?.fromDock == true &&
        drag.session?.moduleId == moduleId;
    final editing = drag.editing;
    return GestureDetector(
      behavior: HitTestBehavior.opaque,
      onTap: (editing || drag.dragging) ? null : () => host.open(moduleId),
      onLongPressStart: editing ? null : (d) => _begin(d.globalPosition),
      onLongPressMoveUpdate:
          editing ? null : (d) => drag.externalMove(d.globalPosition),
      onLongPressEnd:
          editing ? null : (d) => drag.externalUp(d.globalPosition),
      onPanStart: editing ? (d) => _begin(d.globalPosition) : null,
      onPanUpdate:
          editing ? (d) => drag.externalMove(d.globalPosition) : null,
      onPanEnd: editing ? (_) => drag.externalUp(drag.pointer.value) : null,
      child: AnimatedOpacity(
        duration: const Duration(milliseconds: 100),
        opacity: hidden ? 0 : 1,
        child: AppIconTile(
          icon: plugin.icon(host.mode),
          visual: visualOf(moduleId),
          size: size,
        ),
      ),
    );
  }
}

class _EditBar extends StatelessWidget {
  const _EditBar({
    required this.onAdd,
    required this.onAddPage,
    required this.onTidy,
    required this.onDone,
  });

  final VoidCallback onAdd;
  final VoidCallback onAddPage;
  final VoidCallback onTidy;
  final VoidCallback onDone;

  @override
  Widget build(BuildContext context) {
    return SizedBox(
      height: 56,
      child: GlassCard(
        radius: 28,
        opacity: 0.62,
        padding: const EdgeInsets.symmetric(horizontal: 10),
        child: Row(
          children: [
            TextButton.icon(
              onPressed: onAdd,
              icon: const Icon(Icons.add_rounded, size: 18),
              label: const Text('添加'),
            ),
            TextButton.icon(
              onPressed: onAddPage,
              icon: const Icon(Icons.auto_awesome_motion_rounded, size: 18),
              label: const Text('加一页'),
            ),
            TextButton.icon(
              onPressed: onTidy,
              icon: const Icon(Icons.auto_awesome_rounded, size: 18),
              label: const Text('整理'),
            ),
            const Spacer(),
            FilledButton(
              onPressed: onDone,
              style: FilledButton.styleFrom(
                backgroundColor: inkAccent,
                shape: RoundedRectangleBorder(
                  borderRadius: BorderRadius.circular(18),
                ),
              ),
              child: const Text('完成'),
            ),
          ],
        ),
      ),
    );
  }
}

class _AddSheet extends StatelessWidget {
  const _AddSheet({required this.registry});

  final PluginRegistry registry;

  String _labelFor(String id) {
    if (id == 'clock') return '时钟';
    if (id == 'profile') return '个人卡';
    final plugin = registry.byId(id);
    return plugin == null ? id : '${plugin.name(Kernel.instance.mode)} · 组件';
  }

  @override
  Widget build(BuildContext context) {
    final widgets = <String>['clock', 'profile'];
    for (final plugin in registry.all) {
      final built = plugin.buildWidget(
        PluginHost(
          registry: registry,
          kernel: Kernel.instance,
          open: (_, {String? arg}) {},
          back: () {},
        ),
      );
      if (built != null) widgets.add(plugin.id);
    }
    return Padding(
      padding: const EdgeInsets.fromLTRB(10, 0, 10, 10),
      child: GlassCard(
        radius: 30,
        opacity: 0.9,
        padding: const EdgeInsets.fromLTRB(20, 18, 20, 22),
        child: SafeArea(
          top: false,
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              const Text('放到桌面',
                  style: TextStyle(
                      fontSize: 16, fontWeight: FontWeight.w600, color: inkInk)),
              const SizedBox(height: 14),
              const Text('应用', style: TextStyle(fontSize: 11.5, color: inkMuted)),
              const SizedBox(height: 8),
              Wrap(
                spacing: 8,
                runSpacing: 8,
                children: [
                  for (final plugin in registry.apps)
                    ActionChip(
                      label: Text(plugin.name(Kernel.instance.mode)),
                      onPressed: () =>
                          Navigator.of(context).pop('app:${plugin.id}'),
                    ),
                ],
              ),
              const SizedBox(height: 14),
              const Text('小组件',
                  style: TextStyle(fontSize: 11.5, color: inkMuted)),
              const SizedBox(height: 8),
              Wrap(
                spacing: 8,
                runSpacing: 8,
                children: [
                  for (final id in widgets)
                    ActionChip(
                      label: Text(_labelFor(id)),
                      onPressed: () =>
                          Navigator.of(context).pop('widget:$id'),
                    ),
                ],
              ),
            ],
          ),
        ),
      ),
    );
  }
}
