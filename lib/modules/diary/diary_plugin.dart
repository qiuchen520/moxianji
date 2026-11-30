import 'package:flutter/material.dart';

import '../../core/app_mode.dart';
import '../../core/plugin.dart';
import '../../core/storage.dart';
import '../../core/widgets/common.dart';
import '../../theme.dart';

/// 日课自己的模型。
class DiaryEntry {
  DiaryEntry({
    required this.id,
    required this.date,
    this.title = '',
    this.body = '',
  });

  final String id;
  final String date;
  String title;
  String body;

  Map<String, dynamic> toJson() =>
      {'id': id, 'date': date, 'title': title, 'body': body};

  factory DiaryEntry.fromJson(Map<String, dynamic> json) => DiaryEntry(
        id: json['id'] as String,
        date: json['date'] as String,
        title: json['title'] as String? ?? '',
        body: json['body'] as String? ?? '',
      );
}

/// 日课：日记。数据只在 moxianji_diary 里。
class DiaryPlugin extends MoXianPlugin {
  final ModuleStore _store = ModuleStore('diary');
  final List<DiaryEntry> _entries = <DiaryEntry>[];

  @override
  String get id => 'diary';

  @override
  String get version => '0.2.0';

  @override
  String name(AppMode mode) => mode == AppMode.modern ? '日记' : '日课';

  @override
  IconData icon(AppMode mode) =>
      mode == AppMode.modern ? Icons.edit_calendar_rounded : Icons.menu_book_rounded;

  @override
  bool get showInDock => true;

  List<DiaryEntry> get entries => List<DiaryEntry>.unmodifiable(_entries);

  @override
  Future<void> init() async {
    await _store.open();
    final raw = _store.readJson('list');
    if (raw is List) {
      for (final item in raw) {
        if (item is Map) {
          _entries.add(DiaryEntry.fromJson(Map<String, dynamic>.from(item)));
        }
      }
    }
    _entries.sort((a, b) => b.date.compareTo(a.date));
    notifyListeners();
  }

  Future<void> _persist() => _store.writeJson(
        'list',
        _entries.map((e) => e.toJson()).toList(),
      );

  Future<void> upsert(DiaryEntry entry) async {
    final index = _entries.indexWhere((e) => e.id == entry.id);
    if (index >= 0) {
      _entries[index] = entry;
    } else {
      _entries.add(entry);
    }
    _entries.sort((a, b) => b.date.compareTo(a.date));
    await _persist();
    notifyListeners();
  }

  Future<void> remove(String id) async {
    _entries.removeWhere((e) => e.id == id);
    await _persist();
    notifyListeners();
  }

  @override
  Future<void> reset() async {
    _entries.clear();
    await _persist();
    notifyListeners();
  }

  String newId() => 'd${DateTime.now().millisecondsSinceEpoch}';

  @override
  Widget? buildUI(PluginHost host) => _DiaryPage(plugin: this, host: host);
}

class _DiaryPage extends StatelessWidget {
  const _DiaryPage({required this.plugin, required this.host});

  final DiaryPlugin plugin;
  final PluginHost host;

  @override
  Widget build(BuildContext context) {
    return AnimatedBuilder(
      animation: plugin,
      builder: (context, _) => AppPage(
        title: plugin.name(host.mode),
        onBack: host.back,
        action: RoundTapButton(
          icon: Icons.edit_note_rounded,
          onTap: () => Navigator.of(context).push(
            MaterialPageRoute<void>(
              builder: (_) => DiaryEditor(plugin: plugin),
            ),
          ),
        ),
        child: plugin.entries.isEmpty
            ? const EmptyHint(text: '还没有日课。点右上角写一篇')
            : ListView.separated(
                padding: const EdgeInsets.fromLTRB(16, 6, 16, 24),
                itemCount: plugin.entries.length,
                separatorBuilder: (_, __) => const SizedBox(height: 10),
                itemBuilder: (context, index) {
                  final entry = plugin.entries[index];
                  return InkCard(
                    padding: const EdgeInsets.all(16),
                    radius: 22,
                    onTap: () => Navigator.of(context).push(
                      MaterialPageRoute<void>(
                        builder: (_) => DiaryEditor(plugin: plugin, entry: entry),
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
  const DiaryEditor({super.key, required this.plugin, this.entry});

  final DiaryPlugin plugin;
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
    final entry =
        widget.entry ?? DiaryEntry(id: widget.plugin.newId(), date: _date);
    entry.title = _title.text.trim();
    entry.body = _body.text.trim();
    if (entry.title.isEmpty && entry.body.isEmpty) {
      if (mounted) Navigator.of(context).pop();
      return;
    }
    await widget.plugin.upsert(entry);
    if (mounted) Navigator.of(context).pop();
  }

  Future<void> _delete() async {
    final entry = widget.entry;
    if (entry == null) return;
    await widget.plugin.remove(entry.id);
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
                    onTap: _save,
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
                  TextButton(onPressed: _save, child: const Text('收好')),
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
