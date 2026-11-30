import 'package:flutter/material.dart';

import '../models.dart';
import '../store.dart';
import '../theme.dart';
import '../widgets/common.dart';

/// 日课：日记。
class DiaryApp extends StatelessWidget {
  const DiaryApp({super.key, required this.onBack});

  final VoidCallback onBack;

  @override
  Widget build(BuildContext context) {
    final store = AppStore.instance;
    return AnimatedBuilder(
      animation: store,
      builder: (context, _) => AppPage(
        title: '日课',
        onBack: onBack,
        action: RoundTapButton(
          icon: Icons.edit_note_rounded,
          onTap: () => Navigator.of(context).push(
            MaterialPageRoute<void>(builder: (_) => const DiaryEditor()),
          ),
        ),
        child: store.diaries.isEmpty
            ? const EmptyHint(text: '还没有日课。点右上角写一篇')
            : ListView.separated(
                padding: const EdgeInsets.fromLTRB(16, 6, 16, 24),
                itemCount: store.diaries.length,
                separatorBuilder: (_, __) => const SizedBox(height: 10),
                itemBuilder: (context, index) {
                  final entry = store.diaries[index];
                  return InkCard(
                    padding: const EdgeInsets.all(16),
                    radius: 22,
                    onTap: () => Navigator.of(context).push(
                      MaterialPageRoute<void>(
                        builder: (_) => DiaryEditor(entry: entry),
                      ),
                    ),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Row(
                          children: [
                            Text(
                              entry.date,
                              style: const TextStyle(
                                fontSize: 11,
                                color: inkMuted,
                                letterSpacing: 0.5,
                              ),
                            ),
                            const Spacer(),
                            Text(
                              '${entry.body.characters.length} 字',
                              style: const TextStyle(
                                fontSize: 10.5,
                                color: inkMuted,
                              ),
                            ),
                          ],
                        ),
                        const SizedBox(height: 8),
                        Text(
                          entry.title.isEmpty ? '无题' : entry.title,
                          style: const TextStyle(
                            fontSize: 16,
                            fontWeight: FontWeight.w600,
                            color: inkInk,
                          ),
                        ),
                        if (entry.body.isNotEmpty) ...[
                          const SizedBox(height: 6),
                          Text(
                            entry.body,
                            maxLines: 2,
                            overflow: TextOverflow.ellipsis,
                            style: const TextStyle(
                              fontSize: 12,
                              height: 1.6,
                              color: inkMuted,
                            ),
                          ),
                        ],
                      ],
                    ),
                  );
                },
              ),
      ),
    );
  }
}

class DiaryEditor extends StatefulWidget {
  const DiaryEditor({super.key, this.entry});

  final DiaryEntry? entry;

  @override
  State<DiaryEditor> createState() => _DiaryEditorState();
}

class _DiaryEditorState extends State<DiaryEditor> {
  late final TextEditingController _title;
  late final TextEditingController _body;
  late final String _date;

  @override
  void initState() {
    super.initState();
    final now = DateTime.now();
    _title = TextEditingController(text: widget.entry?.title ?? '');
    _body = TextEditingController(text: widget.entry?.body ?? '');
    _date = widget.entry?.date ??
        '${now.year}.${two(now.month)}.${two(now.day)}';
  }

  @override
  void dispose() {
    _title.dispose();
    _body.dispose();
    super.dispose();
  }

  Future<void> _save() async {
    final store = AppStore.instance;
    final entry = widget.entry ??
        DiaryEntry(id: store.newId('d'), date: _date);
    entry.title = _title.text.trim();
    entry.body = _body.text.trim();
    if (entry.title.isEmpty && entry.body.isEmpty) {
      if (mounted) Navigator.of(context).pop();
      return;
    }
    await store.upsertDiary(entry);
    if (mounted) Navigator.of(context).pop();
  }

  Future<void> _delete() async {
    final entry = widget.entry;
    if (entry == null) return;
    await AppStore.instance.removeDiary(entry.id);
    if (mounted) Navigator.of(context).pop();
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: inkBg,
      body: SafeArea(
        child: Column(
          children: [
            Padding(
              padding: const EdgeInsets.fromLTRB(14, 10, 14, 4),
              child: Row(
                children: [
                  RoundTapButton(
                    icon: Icons.arrow_back_ios_new_rounded,
                    onTap: () {
                      _save();
                    },
                  ),
                  const SizedBox(width: 10),
                  Text(
                    _date,
                    style: const TextStyle(
                      fontSize: 15,
                      fontWeight: FontWeight.w600,
                      color: inkInk,
                    ),
                  ),
                  const Spacer(),
                  if (widget.entry != null)
                    RoundTapButton(
                      icon: Icons.delete_outline_rounded,
                      onTap: _delete,
                    ),
                  const SizedBox(width: 8),
                  TextButton(
                    onPressed: _save,
                    child: const Text('收好'),
                  ),
                ],
              ),
            ),
            Expanded(
              child: Padding(
                padding: const EdgeInsets.fromLTRB(18, 10, 18, 16),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    TextField(
                      controller: _title,
                      decoration: const InputDecoration(
                        hintText: '标题',
                        hintStyle: TextStyle(
                          fontSize: 20,
                          fontWeight: FontWeight.w600,
                          color: inkMuted,
                        ),
                        border: InputBorder.none,
                      ),
                      style: const TextStyle(
                        fontSize: 20,
                        fontWeight: FontWeight.w600,
                        color: inkInk,
                      ),
                    ),
                    const Divider(color: inkLine),
                    Expanded(
                      child: TextField(
                        controller: _body,
                        expands: true,
                        maxLines: null,
                        textAlignVertical: TextAlignVertical.top,
                        decoration: const InputDecoration(
                          hintText: '今天的山水…',
                          hintStyle: TextStyle(fontSize: 13.5, color: inkMuted),
                          border: InputBorder.none,
                        ),
                        style: const TextStyle(
                          fontSize: 14,
                          height: 1.8,
                          color: inkInk,
                        ),
                      ),
                    ),
                  ],
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}
