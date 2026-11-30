import 'dart:async';

import 'package:flutter/material.dart';

import '../store.dart';
import '../theme.dart';

/// 模拟小手机的状态栏：时间、信号、电量。
class SimStatusBar extends StatefulWidget {
  const SimStatusBar({super.key, this.onRightTap});

  final VoidCallback? onRightTap;

  @override
  State<SimStatusBar> createState() => _SimStatusBarState();
}

class _SimStatusBarState extends State<SimStatusBar> {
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

  String get _clock {
    final h = _now.hour.toString().padLeft(2, '0');
    final m = _now.minute.toString().padLeft(2, '0');
    return '$h:$m';
  }

  @override
  Widget build(BuildContext context) {
    final connected = AppStore.instance.apiKey.trim().isNotEmpty;
    return Padding(
      padding: const EdgeInsets.fromLTRB(22, 10, 18, 4),
      child: Row(
        children: [
          Text(
            _clock,
            style: const TextStyle(
              fontSize: 13,
              fontWeight: FontWeight.w600,
              color: inkInk,
            ),
          ),
          const Spacer(),
          Icon(Icons.signal_cellular_alt_rounded,
              size: 15, color: inkInk.withValues(alpha: 0.7)),
          const SizedBox(width: 5),
          Icon(Icons.wifi_rounded,
              size: 15, color: inkInk.withValues(alpha: 0.7)),
          const SizedBox(width: 7),
          Container(
            width: 22,
            height: 11,
            decoration: BoxDecoration(
              border: Border.all(color: inkInk.withValues(alpha: 0.7), width: 1.2),
              borderRadius: BorderRadius.circular(3),
            ),
            alignment: Alignment.centerLeft,
            child: FractionallySizedBox(
              widthFactor: 0.72,
              child: Container(
                margin: const EdgeInsets.all(1.4),
                decoration: BoxDecoration(
                  color: inkInk.withValues(alpha: 0.7),
                  borderRadius: BorderRadius.circular(1.5),
                ),
              ),
            ),
          ),
          const SizedBox(width: 8),
          GestureDetector(
            onTap: widget.onRightTap,
            child: Row(
              mainAxisSize: MainAxisSize.min,
              children: [
                Container(
                  width: 6,
                  height: 6,
                  decoration: BoxDecoration(
                    shape: BoxShape.circle,
                    color: connected ? const Color(0xFF63B36B) : inkMuted,
                  ),
                ),
                const SizedBox(width: 4),
                Text(
                  connected ? '已接模型' : '未接模型',
                  style: const TextStyle(fontSize: 10.5, color: inkMuted),
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }
}

/// 小手机里每个应用页的统一外壳：状态栏 + 页头 + 内容。
class AppPage extends StatelessWidget {
  const AppPage({
    super.key,
    required this.title,
    required this.onBack,
    required this.child,
    this.action,
  });

  final String title;
  final VoidCallback onBack;
  final Widget child;
  final Widget? action;

  @override
  Widget build(BuildContext context) {
    return Column(
      children: [
        const SimStatusBar(),
        Padding(
          padding: const EdgeInsets.fromLTRB(14, 6, 14, 6),
          child: Row(
            children: [
              _RoundButton(icon: Icons.arrow_back_ios_new_rounded, onTap: onBack),
              const SizedBox(width: 10),
              Text(
                title,
                style: const TextStyle(
                  fontSize: 17,
                  fontWeight: FontWeight.w600,
                  color: inkInk,
                ),
              ),
              const Spacer(),
              if (action != null) action!,
            ],
          ),
        ),
        Expanded(child: child),
      ],
    );
  }
}

class RoundTapButton extends StatelessWidget {
  const RoundTapButton({
    super.key,
    required this.icon,
    required this.onTap,
    this.color = inkInk,
  });

  final IconData icon;
  final VoidCallback onTap;
  final Color color;

  @override
  Widget build(BuildContext context) => _RoundButton(
        icon: icon,
        onTap: onTap,
        color: color,
      );
}

class _RoundButton extends StatelessWidget {
  const _RoundButton({required this.icon, required this.onTap, this.color = inkInk});

  final IconData icon;
  final VoidCallback onTap;
  final Color color;

  @override
  Widget build(BuildContext context) {
    return Material(
      color: Colors.white,
      shape: const CircleBorder(side: BorderSide(color: inkLine)),
      child: InkWell(
        customBorder: const CircleBorder(),
        onTap: onTap,
        child: Padding(
          padding: const EdgeInsets.all(9),
          child: Icon(icon, size: 17, color: color),
        ),
      ),
    );
  }
}

class InkCard extends StatelessWidget {
  const InkCard({
    super.key,
    required this.child,
    this.padding = const EdgeInsets.all(18),
    this.radius = rWidget,
    this.onTap,
  });

  final Widget child;
  final EdgeInsets padding;
  final double radius;
  final VoidCallback? onTap;

  @override
  Widget build(BuildContext context) {
    final content = Container(
      padding: padding,
      decoration: BoxDecoration(
        color: Colors.white,
        borderRadius: BorderRadius.circular(radius),
        border: Border.all(color: inkLine),
        boxShadow: const [inkShadow],
      ),
      child: child,
    );
    if (onTap == null) return content;
    return GestureDetector(onTap: onTap, child: content);
  }
}

class EmptyHint extends StatelessWidget {
  const EmptyHint({super.key, required this.text, this.icon = Icons.inbox_rounded});

  final String text;
  final IconData icon;

  @override
  Widget build(BuildContext context) {
    return Center(
      child: Column(
        mainAxisSize: MainAxisSize.min,
        children: [
          Icon(icon, size: 34, color: inkMuted.withValues(alpha: 0.6)),
          const SizedBox(height: 10),
          Text(text, style: const TextStyle(fontSize: 13, color: inkMuted)),
        ],
      ),
    );
  }
}

String two(int n) => n.toString().padLeft(2, '0');

String formatDate(DateTime d) => '${d.year}.${two(d.month)}.${two(d.day)}';

String weekdayName(DateTime d) {
  const names = ['周一', '周二', '周三', '周四', '周五', '周六', '周日'];
  return names[(d.weekday - 1) % 7];
}
