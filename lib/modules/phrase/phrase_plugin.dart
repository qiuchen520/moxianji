import 'package:flutter/material.dart';

import '../../core/app_mode.dart';
import '../../core/plugin.dart';
import '../../core/storage.dart';
import '../../theme.dart';

/// 扩展示例：往聊天的 chat_input 插槽里塞一个「落一句」，
/// 点一下把一句现成的话交给宿主插进输入框。
///
/// 它有自己的 Hive Box（moxianji_phrase），只记自己用了几次。
class PhrasePlugin extends MoXianPlugin {
  final ModuleStore _store = ModuleStore('phrase');
  int _used = 0;

  static const List<String> _phrases = [
    '今天的风里有山里的味道。',
    '你那儿天黑了吗？',
    '我路过一片很静的水。',
    '先别说话，听一会儿。',
    '这件小事，值得记一笔。',
  ];

  @override
  String get id => 'phrase';

  @override
  String get version => '0.1.0';

  @override
  String name(AppMode mode) => mode == AppMode.modern ? '短语' : '笺注';

  @override
  IconData icon(AppMode mode) => Icons.auto_awesome_rounded;

  @override
  bool get showOnDesktop => false;

  @override
  bool get isExtension => true;

  @override
  List<String> get slots => const <String>['chat_input'];

  @override
  Future<void> init() async {
    await _store.open();
    final used = _store.readJson('used');
    if (used is int) _used = used;
  }

  @override
  Widget? buildSlot(String slotId, SlotContext ctx) {
    if (slotId != 'chat_input') return null;
    return Align(
      alignment: Alignment.centerLeft,
      child: ActionChip(
        avatar: const Icon(Icons.auto_awesome_rounded, size: 14, color: inkMuted),
        label: const Text(
          '落一句',
          style: TextStyle(fontSize: 11, color: inkMuted),
        ),
        backgroundColor: Colors.white,
        side: const BorderSide(color: inkLine),
        onPressed: () {
          _used += 1;
          _store.writeJson('used', _used);
          ctx.emit(_phrases[_used % _phrases.length]);
        },
      ),
    );
  }
}
