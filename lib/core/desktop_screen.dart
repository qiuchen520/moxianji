import 'dart:async';
import 'dart:io';

import 'package:flutter/material.dart';

import 'image_utils.dart';
import 'plugin.dart';
import 'registry.dart';
import 'widgets/common.dart';
import '../theme.dart';

/// 桌面：小手机的第一屏。图标、dock、小组件全部从插件注册表遍历出来。
class DesktopScreen extends StatelessWidget {
  const DesktopScreen({super.key, required this.host});

  final PluginHost host;

  @override
  Widget build(BuildContext context) {
    final registry = host.registry;
    final widgets = registry.all
        .where((p) => p.buildWidget(host) != null)
        .map((p) => AnimatedBuilder(
              animation: p,
              builder: (context, _) => p.buildWidget(host) ?? const SizedBox.shrink(),
            ))
        .toList();
    return Column(
      children: [
        SimStatusBar(onRightTap: () => host.open('settings')),
        Expanded(
          child: SingleChildScrollView(
            padding: const EdgeInsets.fromLTRB(20, 6, 20, 8),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.stretch,
              children: [
                _Header(host: host),
                const SizedBox(height: 16),
                _PersonalCard(host: host),
                for (final widget in widgets) ...[
                  const SizedBox(height: 14),
                  widget,
                ],
                const SizedBox(height: 22),
                _AppGrid(registry: registry, host: host),
                const SizedBox(height: 14),
                const _PageDots(),
                const SizedBox(height: 10),
              ],
            ),
          ),
        ),
        Padding(
          padding: const EdgeInsets.fromLTRB(16, 4, 16, 10),
          child: _Dock(registry: registry, host: host),
        ),
      ],
    );
  }
}

class _Header extends StatelessWidget {
  const _Header({required this.host});

  final PluginHost host;

  @override
  Widget build(BuildContext context) {
    return Row(
      crossAxisAlignment: CrossAxisAlignment.end,
      children: [
        const Text(
          '墨线机',
          style: TextStyle(
            fontSize: 26,
            fontWeight: FontWeight.w700,
            letterSpacing: 2,
            color: inkInk,
          ),
        ),
        const SizedBox(width: 10),
        const Padding(
          padding: EdgeInsets.only(bottom: 4),
          child: Text(
            '一线墨，一屏山水',
            style: TextStyle(fontSize: 11.5, color: inkMuted),
          ),
        ),
        const Spacer(),
        _LiveClock(),
      ],
    );
  }
}

class _LiveClock extends StatefulWidget {
  @override
  State<_LiveClock> createState() => _LiveClockState();
}

class _LiveClockState extends State<_LiveClock> {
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
    return Column(
      crossAxisAlignment: CrossAxisAlignment.end,
      children: [
        Text(
          '${two(_now.hour)}:${two(_now.minute)}',
          style: const TextStyle(
            fontSize: 24,
            fontWeight: FontWeight.w600,
            color: inkInk,
            letterSpacing: 1,
          ),
        ),
        Text(
          '${_now.month}月${_now.day}日 ${weekdayName(_now)}',
          style: const TextStyle(fontSize: 10.5, color: inkMuted),
        ),
      ],
    );
  }
}

class _PersonalCard extends StatelessWidget {
  const _PersonalCard({required this.host});

  final PluginHost host;

  @override
  Widget build(BuildContext context) {
    final name = host.kernel.userName;
    return InkCard(
      onTap: () => host.open('settings'),
      padding: const EdgeInsets.all(18),
      child: Row(
        children: [
          Container(
            width: 58,
            height: 58,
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
                fontSize: 23,
                fontWeight: FontWeight.w600,
                color: inkInk,
              ),
            ),
          ),
          const SizedBox(width: 15),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  name,
                  style: const TextStyle(
                    fontSize: 18,
                    fontWeight: FontWeight.w600,
                    color: inkInk,
                  ),
                ),
                const SizedBox(height: 5),
                const Text(
                  '今天也在写自己的故事',
                  style: TextStyle(fontSize: 12.5, color: inkMuted),
                ),
                const SizedBox(height: 10),
                const Row(
                  children: [
                    _MiniTag('本地存储'),
                    SizedBox(width: 6),
                    _MiniTag('插件化'),
                  ],
                ),
              ],
            ),
          ),
          const Icon(Icons.chevron_right_rounded, color: inkMuted),
        ],
      ),
    );
  }
}

class _MiniTag extends StatelessWidget {
  const _MiniTag(this.text);

  final String text;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 9, vertical: 4),
      decoration: BoxDecoration(
        color: inkSoft,
        borderRadius: BorderRadius.circular(999),
      ),
      child: Text(
        text,
        style: const TextStyle(fontSize: 10, color: inkMuted),
      ),
    );
  }
}

class _AppGrid extends StatelessWidget {
  const _AppGrid({required this.registry, required this.host});

  final PluginRegistry registry;
  final PluginHost host;

  @override
  Widget build(BuildContext context) {
    final apps = registry.apps;
    return Wrap(
      children: [
        for (final plugin in apps)
          SizedBox(
            width: MediaQuery.sizeOf(context).width / 3 - 14,
            child: _AppIcon(
              icon: plugin.icon(host.mode),
              label: plugin.name(host.mode),
              onTap: () => host.open(plugin.id),
            ),
          ),
      ],
    );
  }
}

class _AppIcon extends StatelessWidget {
  const _AppIcon({
    required this.icon,
    required this.label,
    required this.onTap,
  });

  final IconData icon;
  final String label;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return Column(
      children: [
        Material(
          color: Colors.white,
          borderRadius: BorderRadius.circular(rAppIcon + 8),
          child: InkWell(
            borderRadius: BorderRadius.circular(rAppIcon + 8),
            onTap: onTap,
            child: Container(
              width: 56,
              height: 56,
              decoration: BoxDecoration(
                borderRadius: BorderRadius.circular(rAppIcon + 8),
                border: Border.all(color: inkLine),
              ),
              child: Icon(icon, size: 24, color: inkInk),
            ),
          ),
        ),
        const SizedBox(height: 7),
        Text(
          label,
          style: const TextStyle(fontSize: 11.5, color: inkInk),
        ),
      ],
    );
  }
}

class _PageDots extends StatelessWidget {
  const _PageDots();

  @override
  Widget build(BuildContext context) {
    return Row(
      mainAxisAlignment: MainAxisAlignment.center,
      children: [
        for (var i = 0; i < 3; i++)
          Container(
            margin: const EdgeInsets.symmetric(horizontal: 3),
            width: i == 0 ? 6 : 5,
            height: i == 0 ? 6 : 5,
            decoration: BoxDecoration(
              shape: BoxShape.circle,
              color: i == 0 ? inkInk : inkInk.withValues(alpha: 0.18),
            ),
          ),
      ],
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
                  _DockItem(
                    icon: plugin.icon(host.mode),
                    label: plugin.name(host.mode),
                    onTap: () => host.open(plugin.id),
                  ),
              ],
            ),
          ),
        ],
      ),
    );
  }
}

class _DockItem extends StatelessWidget {
  const _DockItem({
    required this.icon,
    required this.label,
    required this.onTap,
  });

  final IconData icon;
  final String label;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return InkWell(
      borderRadius: BorderRadius.circular(14),
      onTap: onTap,
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 5, vertical: 5),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Icon(icon, size: 20, color: inkInk),
            const SizedBox(height: 4),
            Text(label, style: const TextStyle(fontSize: 9.5, color: inkMuted)),
          ],
        ),
      ),
    );
  }
}
