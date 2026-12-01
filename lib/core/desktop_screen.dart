import 'dart:async';

import 'package:flutter/material.dart';

import '../theme.dart';
import 'app_visuals.dart';
import 'desktop_layout.dart';
import 'kernel.dart';
import 'plugin.dart';
import 'registry.dart';
import 'widgets/common.dart';

/// iOS 18 风的桌面：壁纸固定、图标是实心方糖、页面左右翻、长按编辑可自由摆放。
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

  void _open(String moduleId) {
    if (_kernel.registry.byId(moduleId) == null) return;
    widget.host.open(moduleId);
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
        id: 'item_${moduleId}_${DateTime.now().millisecondsSinceEpoch}',
        kind: isWidget ? 'widget' : 'app',
        moduleId: moduleId,
        col: spot?[0] ?? 0,
        row: spot?[1] ?? 4,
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
            const SimStatusBar(),
            const SizedBox(height: 4),
            Expanded(
              child: PageView.builder(
                controller: _controller,
                physics: _editing
                    ? const NeverScrollableScrollPhysics()
                    : const PageScrollPhysics(),
                onPageChanged: (index) => setState(() => _page = index),
                itemCount: pages.length,
                itemBuilder: (context, index) => RepaintBoundary(
                  child: _DesktopPage(
                    host: widget.host,
                    pageIndex: index,
                    editing: _editing,
                    onEnterEdit: () => setState(() => _editing = true),
                    onOpen: _open,
                  ),
                ),
              ),
            ),
            _Dots(count: pages.length, current: _page),
            const SizedBox(height: 6),
            Padding(
              padding: const EdgeInsets.fromLTRB(16, 0, 16, 8),
              child: _editing
                  ? _EditBar(
                      onAdd: _addItem,
                      onAddPage: () => _kernel.updateLayout((layout) {
                        layout.pages.add(HomePage());
                      }),
                      onDone: () => setState(() => _editing = false),
                    )
                  : _Dock(registry: _kernel.registry, host: widget.host),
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
    required this.onOpen,
  });

  final PluginHost host;
  final int pageIndex;
  final bool editing;
  final VoidCallback onEnterEdit;
  final ValueChanged<String> onOpen;

  @override
  State<_DesktopPage> createState() => _DesktopPageState();
}

class _DesktopPageState extends State<_DesktopPage>
    with SingleTickerProviderStateMixin {
  final GlobalKey _gridKey = GlobalKey();
  late final AnimationController _jiggle = AnimationController(
    vsync: this,
    duration: const Duration(milliseconds: 320),
  );

  String? _resizingId;
  int _resizeSpanX = 1;
  int _resizeSpanY = 1;

  Kernel get _kernel => widget.host.kernel;
  HomePage get _page => _kernel.layout.pages[widget.pageIndex];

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
          page, item.col, item.row, _resizeSpanX, _resizeSpanY,
          ignoreId: id);
      if (spot != null) {
        item.col = spot[0];
        item.row = spot[1];
        item.spanX = _resizeSpanX;
        item.spanY = _resizeSpanY;
      }
    });
    setState(() => _resizingId = null);
  }

  int _spanX(HomeItem item) =>
      _resizingId == item.id ? _resizeSpanX : item.spanX;

  int _spanY(HomeItem item) =>
      _resizingId == item.id ? _resizeSpanY : item.spanY;

  @override
  Widget build(BuildContext context) {
    return LayoutBuilder(
      builder: (context, constraints) {
        // 自适应：小手机/普通手机/大手机/平板共用同一套比例，只换尺寸
        final screenW = MediaQuery.sizeOf(context).width;
        final contentW = screenW < 600 ? screenW : 600.0;
        final margin = (contentW * 0.055).clamp(16.0, 40.0);
        final gap = (contentW * 0.04).clamp(12.0, 22.0);
        var cell =
            (contentW - margin * 2 - gap * 3) / DesktopLayout.columns;
        final cellByHeight = (constraints.maxHeight -
                gap * (DesktopLayout.rows - 1)) /
            DesktopLayout.rows;
        if (cell > cellByHeight) cell = cellByHeight;
        final iconSize = (cell * 0.72).clamp(44.0, 68.0);
        final labelSize = (iconSize * 0.185).clamp(10.0, 12.5);
        final gridHeight =
            cell * DesktopLayout.rows + gap * (DesktopLayout.rows - 1);
        final items = List<HomeItem>.from(_page.items);

        return GestureDetector(
          behavior: HitTestBehavior.translucent,
          onLongPress: widget.onEnterEdit,
          child: Padding(
            padding: EdgeInsets.symmetric(
              horizontal: (screenW - contentW) / 2 + margin,
            ),
            child: Align(
              alignment: Alignment.topCenter,
              child: DragTarget<String>(
                onWillAcceptWithDetails: (_) => widget.editing,
                onAcceptWithDetails: (details) {
                  final box =
                      _gridKey.currentContext?.findRenderObject() as RenderBox?;
                  if (box == null) return;
                  final local = box.globalToLocal(details.offset);
                  final col = (local.dx / (cell + gap))
                      .floor()
                      .clamp(0, DesktopLayout.columns - 1);
                  final row = (local.dy / (cell + gap))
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
                        for (var i = 0; i < items.length; i++)
                          Positioned(
                            left: items[i].col * (cell + gap),
                            top: items[i].row * (cell + gap),
                            width: _spanX(items[i]) * cell +
                                (_spanX(items[i]) - 1) * gap,
                            height: _spanY(items[i]) * cell +
                                (_spanY(items[i]) - 1) * gap,
                            child: _buildItem(items[i], cell, i, iconSize,
                                labelSize, gap),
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

  Widget _buildItem(HomeItem item, double cell, int index, double iconSize,
      double labelSize, double gap) {
    final isWidget = item.kind == 'widget';

    Widget content = isWidget
        ? _WidgetContent(host: widget.host, item: item, onOpen: widget.onOpen)
        : _AppIconItem(
            host: widget.host,
            item: item,
            iconSize: iconSize,
            labelSize: labelSize,
            onTap: () => widget.onOpen(item.moduleId),
          );

    if (widget.editing) {
      content = Jiggle(
        animation: _jiggle,
        seed: index,
        child: content,
      );
      content = LongPressDraggable<String>(
        data: item.id,
        dragAnchorStrategy: pointerDragAnchorStrategy,
        feedback: Material(
          color: Colors.transparent,
          child: SizedBox(
            width: _spanX(item) * cell + (_spanX(item) - 1) * gap,
            height: _spanY(item) * cell + (_spanY(item) - 1) * gap,
            child: Opacity(opacity: 0.92, child: content),
          ),
        ),
        child: content,
      );
    }

    return Stack(
      children: [
        Positioned.fill(child: content),
        if (widget.editing)
          Positioned(
            left: 0,
            top: 0,
            child: GestureDetector(
              onTap: () => _remove(item.id),
              child: Container(
                width: 22,
                height: 22,
                decoration: const BoxDecoration(
                  color: Color(0xE6FFFFFF),
                  shape: BoxShape.circle,
                  boxShadow: [
                    BoxShadow(
                        color: Color(0x22000000), blurRadius: 6, offset: Offset(0, 2)),
                  ],
                ),
                child: const Icon(Icons.close_rounded,
                    size: 15, color: Color(0xFF3A3F47)),
              ),
            ),
          ),
        if (widget.editing && isWidget)
          Positioned(
            right: 0,
            bottom: 0,
            child: GestureDetector(
              onPanStart: (_) {
                setState(() {
                  _resizingId = item.id;
                  _resizeSpanX = item.spanX;
                  _resizeSpanY = item.spanY;
                });
              },
              onPanUpdate: (details) {
                setState(() {
                  _resizeSpanX = (item.spanX +
                          (details.delta.dx / (cell + gap)).round())
                      .clamp(1, DesktopLayout.columns - item.col);
                  _resizeSpanY = (item.spanY +
                          (details.delta.dy / (cell + gap)).round())
                      .clamp(1, DesktopLayout.rows - item.row);
                });
              },
              onPanEnd: (_) => _commitResize(item.id),
              child: Container(
                width: 26,
                height: 26,
                decoration: const BoxDecoration(
                  color: Color(0xE6FFFFFF),
                  shape: BoxShape.circle,
                  boxShadow: [
                    BoxShadow(
                        color: Color(0x22000000), blurRadius: 6, offset: Offset(0, 2)),
                  ],
                ),
                child: const Icon(Icons.open_in_full_rounded,
                    size: 14, color: Color(0xFF3A3F47)),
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
  final VoidCallback onTap;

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
      padding: const EdgeInsets.only(top: 6, bottom: 2),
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
  const _Dock({required this.registry, required this.host});

  final PluginRegistry registry;
  final PluginHost host;

  @override
  Widget build(BuildContext context) {
    final items = registry.dock;
    final dockIcon = (MediaQuery.sizeOf(context).width * 0.142).clamp(44.0, 60.0);
    return SizedBox(
      height: 84,
      child: GlassCard(
        radius: 34,
        opacity: 0.55,
        blur: 24,
        padding: const EdgeInsets.symmetric(horizontal: 10),
        child: Row(
          mainAxisAlignment: MainAxisAlignment.spaceAround,
          children: [
            for (final plugin in items)
              GestureDetector(
                onTap: () => host.open(plugin.id),
                child: AppIconTile(
                  icon: plugin.icon(host.mode),
                  visual: visualOf(plugin.id),
                  size: dockIcon,
                ),
              ),
          ],
        ),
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
    return SizedBox(
      height: 62,
      child: GlassCard(
        radius: 30,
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
        blur: 30,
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
                      onPressed: () => Navigator.of(context).pop('widget:$id'),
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
