import 'package:flutter/material.dart';

import '../../core/app_mode.dart';
import '../../core/models.dart';
import '../../core/plugin.dart';
import '../../core/services.dart';
import '../../core/storage.dart';
import '../../core/widgets/common.dart';
import '../../theme.dart';

/// 墨谱：人物卡。数据只在 moxianji_characters 这个 Box 里。
class CharactersPlugin extends MoXianPlugin implements CharactersService {
  final ModuleStore _store = ModuleStore('characters');
  final List<Character> _characters = <Character>[];

  @override
  String get id => 'characters';

  @override
  String get version => '0.2.0';

  @override
  String name(AppMode mode) => mode == AppMode.modern ? '角色' : '墨谱';

  @override
  IconData icon(AppMode mode) =>
      mode == AppMode.modern ? Icons.people_alt_rounded : Icons.badge_rounded;

  List<Character> get characters => List<Character>.unmodifiable(_characters);

  @override
  List<CharacterBrief> get allCharacters =>
      _characters.map(CharacterBrief.of).toList();

  @override
  CharacterBrief? find(String id) {
    for (final character in _characters) {
      if (character.id == id) return CharacterBrief.of(character);
    }
    return null;
  }

  Character? byId(String id) {
    for (final character in _characters) {
      if (character.id == id) return character;
    }
    return null;
  }

  @override
  Future<void> init() async {
    await _store.open();
    final raw = _store.readJson('list');
    if (raw is List) {
      for (final item in raw) {
        if (item is Map) {
          _characters.add(Character.fromJson(Map<String, dynamic>.from(item)));
        }
      }
    }
    if (_characters.isEmpty) _seed();
    notifyListeners();
  }

  void _seed() {
    _characters.addAll([
      Character(
        id: 'ch_qingchuan',
        name: '青川',
        tagline: '山野画师',
        persona: '说话慢，只讲眼前看到的景，不讲大道理。',
        greeting: '山里的雾还没散。你来得早。',
      ),
      Character(
        id: 'ch_wujiu',
        name: '无咎',
        tagline: '负酒游侠',
        persona: '嘴贫，爱酒，但知道什么时候收住。',
        greeting: '来得正好，坛子刚开。坐。',
      ),
      Character(
        id: 'ch_amo',
        name: '阿墨',
        tagline: '墨池小灵',
        persona: '天真，话短，喜欢问问题。',
        greeting: '你身上有墨的味道。',
      ),
    ]);
  }

  Future<void> _persist() => _store.writeJson(
        'list',
        _characters.map((c) => c.toJson()).toList(),
      );

  Future<void> upsert(Character character) async {
    final index = _characters.indexWhere((c) => c.id == character.id);
    if (index >= 0) {
      _characters[index] = character;
    } else {
      _characters.add(character);
    }
    await _persist();
    notifyListeners();
  }

  Future<void> remove(String id) async {
    _characters.removeWhere((c) => c.id == id);
    await _persist();
    notifyListeners();
  }

  @override
  Future<void> reset() async {
    _characters.clear();
    _seed();
    await _persist();
    notifyListeners();
  }

  String newId() => 'ch${DateTime.now().millisecondsSinceEpoch}';

  @override
  Widget? buildUI(PluginHost host) => _CharactersPage(plugin: this, host: host);
}

class _CharactersPage extends StatelessWidget {
  const _CharactersPage({required this.plugin, required this.host});

  final CharactersPlugin plugin;
  final PluginHost host;

  void _openEditor(BuildContext context, Character? character) {
    Navigator.of(context).push(
      MaterialPageRoute<void>(
        builder: (_) => CharacterEditor(plugin: plugin, character: character),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    return AnimatedBuilder(
      animation: plugin,
      builder: (context, _) => AppPage(
        title: plugin.name(host.mode),
        onBack: host.back,
        action: RoundTapButton(
          icon: Icons.add_rounded,
          onTap: () => _openEditor(context, null),
        ),
        child: plugin.characters.isEmpty
            ? const EmptyHint(text: '还没有角色，点右上角添一位')
            : ListView.separated(
                padding: const EdgeInsets.fromLTRB(16, 6, 16, 24),
                itemCount: plugin.characters.length,
                separatorBuilder: (_, __) => const SizedBox(height: 10),
                itemBuilder: (context, index) {
                  final character = plugin.characters[index];
                  return InkCard(
                    padding: const EdgeInsets.all(15),
                    radius: 22,
                    onTap: () => _openEditor(context, character),
                    child: Column(
                      crossAxisAlignment: CrossAxisAlignment.start,
                      children: [
                        Row(
                          children: [
                            Text(
                              character.name,
                              style: const TextStyle(
                                fontSize: 16,
                                fontWeight: FontWeight.w600,
                                color: inkInk,
                              ),
                            ),
                            const SizedBox(width: 8),
                            Text(
                              character.tagline,
                              style: const TextStyle(
                                fontSize: 11,
                                color: inkMuted,
                              ),
                            ),
                            const Spacer(),
                            const Icon(
                              Icons.edit_rounded,
                              size: 16,
                              color: inkMuted,
                            ),
                          ],
                        ),
                        const SizedBox(height: 8),
                        Text(
                          character.persona.isEmpty
                              ? '还没写人设'
                              : character.persona,
                          maxLines: 2,
                          overflow: TextOverflow.ellipsis,
                          style: const TextStyle(
                            fontSize: 12,
                            height: 1.5,
                            color: inkMuted,
                          ),
                        ),
                        if (character.greeting.isNotEmpty) ...[
                          const SizedBox(height: 8),
                          Container(
                            padding: const EdgeInsets.symmetric(
                              horizontal: 10,
                              vertical: 7,
                            ),
                            decoration: BoxDecoration(
                              color: inkSoft,
                              borderRadius: BorderRadius.circular(12),
                            ),
                            child: Text(
                              '开场：${character.greeting}',
                              maxLines: 1,
                              overflow: TextOverflow.ellipsis,
                              style: const TextStyle(
                                fontSize: 11,
                                color: inkMuted,
                              ),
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

class CharacterEditor extends StatefulWidget {
  const CharacterEditor({super.key, required this.plugin, this.character});

  final CharactersPlugin plugin;
  final Character? character;

  @override
  State<CharacterEditor> createState() => _CharacterEditorState();
}

class _CharacterEditorState extends State<CharacterEditor> {
  late final TextEditingController _name;
  late final TextEditingController _tagline;
  late final TextEditingController _persona;
  late final TextEditingController _greeting;

  @override
  void initState() {
    super.initState();
    final c = widget.character;
    _name = TextEditingController(text: c?.name ?? '');
    _tagline = TextEditingController(text: c?.tagline ?? '');
    _persona = TextEditingController(text: c?.persona ?? '');
    _greeting = TextEditingController(text: c?.greeting ?? '');
  }

  @override
  void dispose() {
    _name.dispose();
    _tagline.dispose();
    _persona.dispose();
    _greeting.dispose();
    super.dispose();
  }

  Future<void> _save() async {
    final name = _name.text.trim();
    if (name.isEmpty) return;
    final character =
        widget.character ?? Character(id: widget.plugin.newId(), name: name);
    character.name = name;
    character.tagline = _tagline.text.trim();
    character.persona = _persona.text.trim();
    character.greeting = _greeting.text.trim();
    await widget.plugin.upsert(character);
    if (mounted) Navigator.of(context).pop();
  }

  Future<void> _delete() async {
    final character = widget.character;
    if (character == null) return;
    final ok = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('删掉这位？'),
        content: Text('「${character.name}」和 TA 的聊天会一起清掉。'),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(context).pop(false),
            child: const Text('留着'),
          ),
          TextButton(
            onPressed: () => Navigator.of(context).pop(true),
            child: const Text('删掉'),
          ),
        ],
      ),
    );
    if (ok == true && mounted) {
      await widget.plugin.remove(character.id);
      if (mounted) Navigator.of(context).pop();
    }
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
                    icon: Icons.close_rounded,
                    onTap: () => Navigator.of(context).pop(),
                  ),
                  const SizedBox(width: 10),
                  Text(
                    widget.character == null ? '添一位' : '改这一位',
                    style: const TextStyle(
                      fontSize: 17,
                      fontWeight: FontWeight.w600,
                      color: inkInk,
                    ),
                  ),
                  const Spacer(),
                  TextButton(onPressed: _save, child: const Text('收下')),
                ],
              ),
            ),
            Expanded(
              child: ListView(
                padding: const EdgeInsets.fromLTRB(16, 8, 16, 24),
                children: [
                  _Field(label: '名字', controller: _name, hint: '比如 青川'),
                  _Field(label: '称呼', controller: _tagline, hint: '比如 山野画师'),
                  _Field(
                    label: '人设',
                    controller: _persona,
                    hint: '性格、说话方式、在意的事…',
                    maxLines: 4,
                  ),
                  _Field(
                    label: '开场白',
                    controller: _greeting,
                    hint: '第一次打开聊天时 TA 说的第一句',
                    maxLines: 3,
                  ),
                  if (widget.character != null) ...[
                    const SizedBox(height: 14),
                    Center(
                      child: TextButton(
                        onPressed: _delete,
                        child: const Text(
                          '删掉这位',
                          style: TextStyle(color: Color(0xFFB4544E)),
                        ),
                      ),
                    ),
                  ],
                ],
              ),
            ),
          ],
        ),
      ),
    );
  }
}

class _Field extends StatelessWidget {
  const _Field({
    required this.label,
    required this.controller,
    required this.hint,
    this.maxLines = 1,
  });

  final String label;
  final TextEditingController controller;
  final String hint;
  final int maxLines;

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.only(bottom: 14),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Padding(
            padding: const EdgeInsets.only(left: 4, bottom: 7),
            child: Text(
              label,
              style: const TextStyle(fontSize: 12, color: inkMuted),
            ),
          ),
          Container(
            padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 4),
            decoration: BoxDecoration(
              color: Colors.white,
              borderRadius: BorderRadius.circular(18),
              border: Border.all(color: inkLine),
            ),
            child: TextField(
              controller: controller,
              maxLines: maxLines,
              minLines: 1,
              decoration: InputDecoration(
                hintText: hint,
                hintStyle: const TextStyle(fontSize: 13, color: inkMuted),
                border: InputBorder.none,
              ),
              style: const TextStyle(fontSize: 13.5, color: inkInk, height: 1.5),
            ),
          ),
        ],
      ),
    );
  }
}
