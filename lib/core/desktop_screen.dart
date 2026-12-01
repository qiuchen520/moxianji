import 'dart:async';

import 'package:flutter/material.dart';

import '../theme.dart';
import 'desktop_layout.dart';
import 'kernel.dart';
import 'plugin.dart';
import 'registry.dart';
import 'widgets/common.dart';

/// 桌面：仿 Android Launcher 的自由摆放小手机桌面。
/// 4 列 × 6 行网格、长按编辑、拖动换位、小组件拉大、多页。
class DesktopScreen extends StatefulWidget {
  const DesktopScreen({super.key, required this.host});

  final PluginHost host;

  @override
  State<DesktopScreen> createState() => _DesktopScreenState();
}

class _DesktopScreenState extends State<DesktopScreen> {
  final PageController _controller = PageController();
  bool _editing = false;
  int _page = 0;

  Kernel get _kernel => widget.host.kernel;

  void _openModule(String moduleId) {
    if (_kernel.registry.byId(moduleId) == null) return;
    widget.host.open(moduleId);
  }

  Future<void> _addItem() async {
    final registry = _kernel.registry;
    final choice = await showModalBottomSheet<String>(
      context: context,
      backgroundColor: inkBg,
      shape: const RoundedRectangleBorder(
        borderRadius: BorderRadius.vertical(top: Radius.circular(26)),
      ),
      builder: (context) => _AddSheet(registry: registry),
    );
    if (choice == null) return;
    final isWidget = choice.startsWith('widget:');
    final moduleId = choice.substring(choice.indexOf(':') + 1);
    await _kernel.updateLayout((layout) {
      final page = layout.pages[_page.clamp(0, layout.pages.length - 1)];
      final module =
          isWidget && moduleId != 'clock' && moduleId != 'profile'
              ? registry.byId(moduleId)
              : null;
      final spanX = module?.widgetSpanX ?? (isWidget ? 2 : 1);
      final spanY = module?.widgetSpanY ?? (isWidget ? 2 : 1);
      final spot = layout.firstFree(page, spanX, spanY);
      final col = spot?[0] ?? 0;
      final row = spot?[1] ?? 4;
      page.items.add(HomeItem(
        id: 'item_${moduleId}_${DateTime.now().millisecondsSinceEpoch}',
        kind: isWidget ? 'widget' : 'app',
        moduleId: moduleId,
        col: col,
        row: row,
        spanX: spanX,
        spanY: spanY,
      ));
    });
  }

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return AnimatedBuilder(
      animation: _kernel,
      builder: (context, _) {
        final pages = _kernel.layout.pages;
        if (_page >= pages.length) _page = pages.length - 1;
        return Column(
          children: [
            SimStatusBar(onRightTap: () => _openModule('settings')),
            Expanded(
              child: PageView.builder(
                controller: _controller,
                onPageChanged: (index) => setState(() => _page = index),
                itemCount: pages.length,
                itemBuilder: (context, index) => _DesktopPage(
                  host: widget.host,
                  pageIndex: index,
                  editing: _editing,
                  onEnterEdit: () => setState(() => _editing = true),
                  onOpenModule: _openModule,
                ),
              ),
            ),
            _Dots(count: pages.length, current: _page),
            const SizedBox(height: 8),
            Padding(
              padding: const EdgeInsets.fromLTRB(16, 0, 16, 10),
              child: _editing
                  ? _EditBar(
                      onAdd: _addItem,
                      onAddPage: () => _kernel.updateLayout((layout) {
                        layout.pages.add(HomePage());
                      }),
                      onDone: () => setState(() => _editing = false),
                    )
                  : _Dock(
                      registry: _kernel.registry,
                      host: widget.host,
                    ),
            ),
          ],
        );
      },
    );
  }
}

class _DesktopPage extends StatefulWidget {
  const _DesktopPage({
    required this.host,
    required this.pageIndex,
    required this.editing,
    required this.onEnterEdit,
    required this.onOpenModule,
  });

  final PluginHost host;
  final int pageIndex;
  final bool editing;
  final VoidCallback onEnterEdit;
  final ValueChanged<String> onOpenModule;

  @override
  State<_DesktopPage> createState() => _DesktopPageState();
}

class _DesktopPageState extends State<_DesktopPage> {
  static const double _gap = 10;
  static const double _padding = 16;

  final GlobalKey _gridKey = GlobalKey();
  String? _resizingId;
  int _resizeSpanX = 1;
  int _resizeSpanY = 1;

  Kernel get _kernel => widget.host.kernel;

  HomePage get _page => _kernel.layout.pages[widget.pageIndex];

  void _move(String id, int col, int row) {
    _kernel.updateLayout((layout) {
      final page = layout.pages[widget.pageIndex];
      final item = layout.find(id);
      if (item == null) return;
      final spot = layout.nearestFree(page, col, row, item.spanX, item.spanY,
          ignoreId: id);
      if (spot != null) {
        item.col = spot[0];
        item.row = spot[1];
      }
    });
  }

  void _remove(String id) {
    _kernel.updateLayout((layout) {
      layout.pages[widget.pageIndex].items.removeWhere((e) => e.id == id);
    });
  }

  void _commitResize(String id) {
    _kernel.updateLayout((layout) {
      final page = layout.pages[widget.pageIndex];
      final item = layout.find(id);
      if (item == null) return;
      final spot = layout.nearestFree(
        page,
        item.col,
        item.row,
        _resizeSpanX,
        _resizeSpanY,
        ignoreId: id,
      );
      if (spot != null) {
        item.col = spot[0];
        item.row = spot[1];
        item.spanX = _resizeSpanX;
        item.spanY = _resizeSpanY;
      }
    });
    setState(() => _resizingId = null);
  }

  @override
  Widget build(BuildContext context) {
    return LayoutBuilder(
      builder: (context, constraints) {
        final cell =
            (constraints.maxWidth - _padding * 2 - _gap * 3) / DesktopLayout.columns;
        final gridHeight = cell * DesktopLayout.rows + _gap * (DesktopLayout.rows - 1);
        final items = List<HomeItem>.from(_page.items);

        return GestureDetector(
          behavior: HitTestBehavior.translucent,
          onLongPress: widget.onEnterEdit,
          child: SingleChildScrollView(
            physics: const NeverScrollableScrollPhysics(),
            child: Padding(
              padding: const EdgeInsets.symmetric(horizontal: _padding),
              child: DragTarget<String>(
                onWillAcceptWithDetails: (_) => widget.editing,
                onAcceptWithDetails: (details) {
                  final box =
                      _gridKey.currentContext?.findRenderObject() as RenderBox?;
                  if (box == null) return;
                  final local = box.globalToLocal(details.offset);
                  final col = (local.dx / (cell + _gap))
                      .floor()
                      .clamp(0, DesktopLayout.columns - 1);
                  final row = (local.dy / (cell + _gap))
                      .floor()
                      .clamp(0, DesktopLayout.rows - 1);
                  _move(details.data, col, row);
                },
                builder: (context, candidate, rejected) {
                  return SizedBox(
                    key: _gridKey,
                    height: gridHeight,
                    child: Stack(
                      children: [
                        for (final item in items)
                          Positioned(
                            left: item.col * (cell + _gap),
                            top: item.row * (cell + _gap),
                            width: _spanX(item) * cell + (_spanX(item) - 1) * _gap,
                            height: _spanY(item) * cell + (_spanY(item) - 1) * _gap,
                            child: _buildItem(item, cell),
                          ),
                      ],
                    ),
                  );
                },
              ),
            ),
          ),
        );
      },
    );
  }

  int _spanX(HomeItem item) =>
      _resizingId == item.id ? _resizeSpanX : item.spanX;

  int _spanY(HomeItem item) =>
      _resizingId == item.id ? _resizeSpanY : item.spanY;

  Widget _buildItem(HomeItem item, double cell) {
    final isWidget = item.kind == 'widget';

    Widget content = isWidget
        ? _WidgetContent(host: widget.host, item: item, onOpenModule: widget.onOpenModule)
        : _AppIcon(
            host: widget.host,
            item: item,
            cell: cell,
            onTap: () => widget.onOpenModule(item.moduleId),
          );

    // 拖动换位（编辑态才可拖）
    if (widget.editing) {
      content = LongPressDraggable<String>(
        data: item.id,
        dragAnchorStrategy: pointerDragAnchorStrategy,
        feedback: Material(
          color: Colors.transparent,
          child: Opacity(
            opacity: 0.9,
            child: SizedBox(
              width: _spanX(item) * cell + (_spanX(item) - 1) * _gap,
              height: _spanY(item) * cell + (_spanY(item) - 1) * _gap,
              child: content,
            ),
          ),
        ),
        child: content,
      );
    }

    Widget overlay = Stack(
      children: [
        Positioned.fill(child: content),
        if (widget.editing)
          Positioned(
            left: 2,
            top: 2,
            child: GestureDetector(
              onTap: () => _remove(item.id),
              child: Container(
                width: 20,
                height: 20,
                decoration: const BoxDecoration(
                  color: Color(0xFFB4544E),
                  shape: BoxShape.circle,
                ),
                child: const Icon(Icons.close_rounded, size: 13, color: Colors.white),
              ),
            ),
          ),
        if (widget.editing && isWidget)
          Positioned(
            right: 2,
            bottom: 2,
            child: GestureDetector(
              onPanStart: (_) {
                setState(() {
                  _resizingId = item.id;
                  _resizeSpanX = item.spanX;
                  _resizeSpanY = item.spanY;
                });
              },
              onPanUpdate: (details) {
                final spanX = (item.spanX +
                        (details.delta.dx / (cell + _gap)).round())
                    .clamp(1, DesktopLayout.columns - item.col);
                final spanY = (item.spanY +
                        (details.delta.dy / (cell + _gap)).round())
                    .clamp(1, DesktopLayout.rows - item.row);
                setState(() {
                  _resizeSpanX = spanX;
                  _resizeSpanY = spanY;
                });
              },
              onPanEnd: (_) => _commitResize(item.id),
              child: Container(
                width: 24,
                height: 24,
                decoration: BoxDecoration(
                  color: Colors.white,
                  shape: BoxShape.circle,
                  border: Border.all(color: inkLine),
                ),
                child: const Icon(Icons.open_in_full_rounded,
                    size: 13, color: inkMuted),
              ),
            ),
          ),
      ],
    );

    // 编辑态外框微动，提示可拖动
    return AnimatedRotation(
      turns: widget.editing && isWidget ? 0 : 0,
      duration: const Duration(milliseconds: 200),
      child: overlay,
    );
  }
}

class _AppIcon extends StatelessWidget {
  const _AppIcon({
    required this.host,
    required this.item,
    required this.cell,
    required this.onTap,
  });

  final PluginHost host;
  final HomeItem item;
  final double cell;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final plugin = host.registry.byId(item.moduleId);
    final icon = plugin?.icon(host.mode) ?? Icons.apps_rounded;
    final label = plugin?.name(host.mode) ?? item.moduleId;
    return GestureDetector(
      onTap: onTap,
      child: Column(
        children: [
          Expanded(
            child: Container(
              margin: const EdgeInsets.all(4),
              decoration: BoxDecoration(
                color: Colors.white,
                borderRadius: BorderRadius.circular(19),
                border: Border.all(color: inkLine),
                boxShadow: const [
                  BoxShadow(
                    color: Color(0x0A000000),
                    blurRadius: 10,
                    offset: Offset(0, 4),
                  ),
                ],
              ),
              child: Icon(icon, size: cell * 0.42, color: inkInk),
            ),
          ),
          Padding(
            padding: const EdgeInsets.only(bottom: 2),
            child: Text(
              label,
              maxLines: 1,
              overflow: TextOverflow.ellipsis,
              style: const TextStyle(fontSize: 10.5, color: inkInk),
            ),
          ),
        ],
      ),
    );
  }
}

class _WidgetContent extends StatelessWidget {
  const _WidgetContent({
    required this.host,
    required this.item,
    required this.onOpenModule,
  });

  final PluginHost host;
  final HomeItem item;
  final ValueChanged<String> onOpenModule;

  @override
  Widget build(BuildContext context) {
    Widget? child;
    if (item.moduleId == 'clock') {
      child = const _ClockWidget();
    } else if (item.moduleId == 'profile') {
      child = _ProfileWidget(host: host, onTap: () => onOpenModule('settings'));
    } else {
      final plugin = host.registry.byId(item.moduleId);
      final built = plugin?.buildWidget(host);
      if (built != null) {
        child = GestureDetector(
          onTap: () => onOpenModule(item.moduleId),
          child: ClipRRect(
            borderRadius: BorderRadius.circular(24),
            child: Container(
              color: Colors.white,
              padding: const EdgeInsets.all(12),
              child: built,
            ),
          ),
        );
      }
    }
    if (child == null) {
      return Container(
        decoration: BoxDecoration(
          color: Colors.white,
          borderRadius: BorderRadius.circular(24),
          border: Border.all(color: inkLine),
        ),
        alignment: Alignment.center,
        child: Text(
          item.moduleId,
          style: const TextStyle(fontSize: 11, color: inkMuted),
        ),
      );
    }
    return child;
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
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 18, vertical: 8),
      decoration: BoxDecoration(
        color: Colors.white,
        borderRadius: BorderRadius.circular(24),
        border: Border.all(color: inkLine),
        boxShadow: const [inkShadow],
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        mainAxisAlignment: MainAxisAlignment.center,
        children: [
          Text(
            '${two(_now.hour)}:${two(_now.minute)}',
            style: const TextStyle(
              fontSize: 34,
              fontWeight: FontWeight.w300,
              letterSpacing: 2,
              color: inkInk,
              height: 1.1,
            ),
          ),
          Text(
            '${_now.month}月${_now.day}日 ${weekdayName(_now)}',
            style: const TextStyle(fontSize: 11, color: inkMuted),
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
    return GestureDetector(
      onTap: onTap,
      child: Container(
        padding: const EdgeInsets.all(14),
        decoration: BoxDecoration(
          color: Colors.white,
          borderRadius: BorderRadius.circular(24),
          border: Border.all(color: inkLine),
          boxShadow: const [inkShadow],
        ),
        child: Row(
          children: [
            Container(
              width: 52,
              height: 52,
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
                  fontSize: 20,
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
                  const SizedBox(height: 4),
                  const Text(
                    '今天也在写自己的故事',
                    style: TextStyle(fontSize: 11.5, color: inkMuted),
                  ),
                ],
              ),
            ),
            const Icon(Icons.chevron_right_rounded, color: inkMuted),
          ],
        ),
      ),
    );
  }
}

class _Dock extends StatelessWidget {
  const _Dock({required this.registry, required this.host});

  final PluginRegistry registry;
  final PluginHost host;

  @override
  Widget build(BuildContext context) {
    final items = registry.dock;
    return Container(
      height: 74,
      padding: const EdgeInsets.symmetric(horizontal: 13),
      decoration: BoxDecoration(
        color: Colors.white,
        borderRadius: BorderRadius.circular(30),
        border: Border.all(color: inkLine),
        boxShadow: const [inkDockShadow],
      ),
      child: Row(
        children: [
          Container(
            width: 36,
            height: 36,
            decoration: BoxDecoration(
              color: inkAccent,
              borderRadius: BorderRadius.circular(12),
            ),
            child: const Icon(Icons.brush_rounded, size: 18, color: Colors.white),
          ),
          const SizedBox(width: 9),
          const Text(
            '墨线机',
            style: TextStyle(
              fontSize: 14,
              fontWeight: FontWeight.w600,
              color: inkInk,
            ),
          ),
          const SizedBox(width: 8),
          Container(width: 1, height: 24, color: inkLine),
          const SizedBox(width: 4),
          Expanded(
            child: Row(
              mainAxisAlignment: MainAxisAlignment.spaceAround,
              children: [
                for (final plugin in items)
                  InkWell(
                    borderRadius: BorderRadius.circular(14),
                    onTap: () => host.open(plugin.id),
                    child: Padding(
                      padding: const EdgeInsets.symmetric(
                          horizontal: 5, vertical: 5),
                      child: Column(
                        mainAxisSize: MainAxisSize.min,
                        children: [
                          Icon(plugin.icon(host.mode),
                              size: 20, color: inkInk),
                          const SizedBox(height: 4),
                          Text(
                            plugin.name(host.mode),
                            style: const TextStyle(
                                fontSize: 9.5, color: inkMuted),
                          ),
                        ],
                      ),
                    ),
                  ),
              ],
            ),
          ),
        ],
      ),
    );
  }
}

class _EditBar extends StatelessWidget {
  const _EditBar({
    required this.onAdd,
    required this.onAddPage,
    required this.onDone,
  });

  final VoidCallback onAdd;
  final VoidCallback onAddPage;
  final VoidCallback onDone;

  @override
  Widget build(BuildContext context) {
    return Container(
      height: 64,
      padding: const EdgeInsets.symmetric(horizontal: 12),
      decoration: BoxDecoration(
        color: Colors.white,
        borderRadius: BorderRadius.circular(28),
        border: Border.all(color: inkLine),
        boxShadow: const [inkDockShadow],
      ),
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
          const Spacer(),
          FilledButton(
            onPressed: onDone,
            style: FilledButton.styleFrom(
              backgroundColor: inkAccent,
              shape: RoundedRectangleBorder(
                borderRadius: BorderRadius.circular(16),
              ),
            ),
            child: const Text('完成'),
          ),
        ],
      ),
    );
  }
}

class _AddSheet extends StatelessWidget {
  const _AddSheet({required this.registry});

  final PluginRegistry registry;

  @override
  Widget build(BuildContext context) {
    final widgets = <String>['clock', 'profile'];
    for (final plugin in registry.all) {
      if (plugin.buildWidget(
            PluginHost(
              registry: registry,
              kernel: Kernel.instance,
              open: (_, {String? arg}) {},
              back: () {},
            ),
          ) !=
          null) {
        widgets.add(plugin.id);
      }
    }
    return SafeArea(
      child: Padding(
        padding: const EdgeInsets.fromLTRB(20, 16, 20, 20),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          crossAxisAlignment: CrossAxisAlignment.start,
          children: [
            const Text(
              '放到桌面',
              style: TextStyle(
                  fontSize: 16, fontWeight: FontWeight.w600, color: inkInk),
            ),
            const SizedBox(height: 12),
            const Text('应用', style: TextStyle(fontSize: 11.5, color: inkMuted)),
            const SizedBox(height: 8),
            Wrap(
              spacing: 8,
              runSpacing: 8,
              children: [
                for (final plugin in registry.apps)
                  ActionChip(
                    label: Text(plugin.name(Kernel.instance.mode)),
                    onPressed: () => Navigator.of(context).pop('app:${plugin.id}'),
                  ),
              ],
            ),
            const SizedBox(height: 16),
            const Text('小组件', style: TextStyle(fontSize: 11.5, color: inkMuted)),
            const SizedBox(height: 8),
            Wrap(
              spacing: 8,
              runSpacing: 8,
              children: [
                for (final id in widgets)
                  ActionChip(
                    label: Text(_labelFor(id)),
                    onPressed: () => Navigator.of(context).pop('widget:$id'),
                  ),
              ],
            ),
          ],
        ),
      ),
    );
  }

  String _labelFor(String id) {
    if (id == 'clock') return '时钟';
    if (id == 'profile') return '个人卡';
    final plugin = registry.byId(id);
    return plugin == null ? id : '${plugin.name(Kernel.instance.mode)} · 组件';
  }
}

class _Dots extends StatelessWidget {
  const _Dots({required this.count, required this.current});

  final int count;
  final int current;

  @override
  Widget build(BuildContext context) {
    return Row(
      mainAxisAlignment: MainAxisAlignment.center,
      children: [
        for (var i = 0; i < count; i++)
          Container(
            margin: const EdgeInsets.symmetric(horizontal: 3),
            width: i == current ? 6 : 5,
            height: i == current ? 6 : 5,
            decoration: BoxDecoration(
              shape: BoxShape.circle,
              color: i == current ? inkInk : inkInk.withValues(alpha: 0.18),
            ),
          ),
      ],
    );
  }
}
