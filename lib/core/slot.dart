import 'package:flutter/material.dart';

import 'kernel.dart';
import 'plugin.dart';

/// 插槽：宿主在界面里留一个位置，所有声明了同一个 slotId 的扩展按注册顺序出现。
///
/// ```dart
/// ExtensionSlot(
///   slotId: 'chat_input',
///   data: {'character': character.name},
///   onEmit: (value) { if (value is String) input.text += value; },
/// )
/// ```
class ExtensionSlot extends StatelessWidget {
  const ExtensionSlot({
    super.key,
    required this.slotId,
    this.data = const <String, Object?>{},
    this.onEmit,
    this.spacing = 8,
  });

  final String slotId;
  final Map<String, Object?> data;
  final void Function(Object? value)? onEmit;
  final double spacing;

  @override
  Widget build(BuildContext context) {
    final plugins = Kernel.instance.registry.forSlot(slotId);
    if (plugins.isEmpty) return const SizedBox.shrink();
    final ctx = SlotContext(
      slotId: slotId,
      data: data,
      emit: (value) => onEmit?.call(value),
    );
    final children = <Widget>[];
    for (final plugin in plugins) {
      final widget = plugin.buildSlot(slotId, ctx);
      if (widget != null) children.add(widget);
    }
    if (children.isEmpty) return const SizedBox.shrink();
    return Wrap(spacing: spacing, runSpacing: spacing, children: children);
  }
}
