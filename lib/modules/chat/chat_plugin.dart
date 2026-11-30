import 'package:flutter/material.dart';

import '../../core/app_mode.dart';
import '../../core/llm.dart';
import '../../core/models.dart';
import '../../core/plugin.dart';
import '../../core/services.dart';
import '../../core/slot.dart';
import '../../core/storage.dart';
import '../../core/widgets/common.dart';
import '../../theme.dart';

/// 砚友：聊天。聊天记录只在自己 Box（moxianji_chat）里，
/// 人物卡通过 CharactersService 契约读，不碰别人的 Box。
class ChatPlugin extends MoXianPlugin {
  final ModuleStore _store = ModuleStore('chat');
  final Map<String, List<ChatMessage>> _chats = {};

  @override
  String get id => 'chat';

  @override
  String get version => '0.2.0';

  @override
  String name(AppMode mode) => mode == AppMode.modern ? '聊天' : '砚友';

  @override
  IconData icon(AppMode mode) => mode == AppMode.modern
      ? Icons.chat_bubble_rounded
      : Icons.forum_rounded;

  @override
  bool get showInDock => true;

  @override
  Future<void> init() async {
    await _store.open();
    final raw = _store.readJson('chats');
    if (raw is Map) {
      for (final entry in raw.entries) {
        final key = entry.key;
        final value = entry.value;
        if (key is String && value is List) {
          _chats[key] = value
              .whereType<Map>()
              .map((m) => ChatMessage.fromJson(Map<String, dynamic>.from(m)))
              .toList();
        }
      }
    }
    notifyListeners();
  }

  List<ChatMessage> messagesOf(String characterId) =>
      _chats[characterId] ??= <ChatMessage>[];

  CharactersService? charactersOf(PluginHost host) {
    final plugin = host.registry.byId('characters');
    if (plugin == null) return null;
    return plugin is CharactersService
        ? plugin as CharactersService
        : null;
  }

  Future<void> persist() => _store.writeJson(
        'chats',
        _chats.map((k, v) => MapEntry(k, v.map((m) => m.toJson()).toList())),
      );

  /// 流式回复时逐字刷新界面用。
  void touch() => notifyListeners();

  @override
  Future<void> reset() async {
    _chats.clear();
    await _store.writeJson('chats', <String, dynamic>{});
    notifyListeners();
  }

  @override
  Widget? buildUI(PluginHost host) => _ChatPage(plugin: this, host: host);
}

class _ChatPage extends StatefulWidget {
  const _ChatPage({required this.plugin, required this.host});

  final ChatPlugin plugin;
  final PluginHost host;

  @override
  State<_ChatPage> createState() => _ChatPageState();
}

class _ChatPageState extends State<_ChatPage> {
  final TextEditingController _input = TextEditingController();
  final ScrollController _scroll = ScrollController();
  String? _characterId;
  bool _busy = false;
  LlmStream? _stream;

  CharactersService? get _service => widget.plugin.charactersOf(widget.host);

  @override
  void dispose() {
    _stream?.stop();
    _input.dispose();
    _scroll.dispose();
    super.dispose();
  }

  void _openThread(String characterId) {
    setState(() => _characterId = characterId);
    _ensureGreeting();
    _scrollToBottom();
  }

  void _ensureGreeting() {
    final id = _characterId;
    if (id == null) return;
    final character = _service?.find(id);
    if (character == null) return;
    final messages = widget.plugin.messagesOf(id);
    if (messages.isEmpty && character.greeting.trim().isNotEmpty) {
      messages.add(ChatMessage(
        role: 'assistant',
        text: character.greeting,
        at: DateTime.now().millisecondsSinceEpoch,
      ));
      widget.plugin.persist();
      setState(() {});
    }
  }

  void _scrollToBottom() {
    WidgetsBinding.instance.addPostFrameCallback((_) {
      if (!_scroll.hasClients) return;
      _scroll.animateTo(
        _scroll.position.maxScrollExtent,
        duration: const Duration(milliseconds: 180),
        curve: Curves.easeOut,
      );
    });
  }

  Future<void> _send() async {
    final id = _characterId;
    final character = id == null ? null : _service?.find(id);
    final text = _input.text.trim();
    if (id == null || character == null || text.isEmpty || _busy) return;
    _input.clear();
    final now = DateTime.now().millisecondsSinceEpoch;
    final messages = widget.plugin.messagesOf(id);
    messages.add(ChatMessage(role: 'user', text: text, at: now));
    final history = List<ChatMessage>.from(messages);
    final reply = ChatMessage(role: 'assistant', text: '', at: now);
    messages.add(reply);
    widget.plugin.touch();
    setState(() => _busy = true);
    _scrollToBottom();

    final kernel = widget.host.kernel;
    if (!kernel.connected) {
      reply.text = '还没接上模型。去「机枢」填接口地址和密钥，再回来聊。';
      await widget.plugin.persist();
      widget.plugin.touch();
      if (mounted) setState(() => _busy = false);
      return;
    }
    final stream = LlmStream(
      onDelta: (delta) {
        reply.text += delta;
        widget.plugin.touch();
        if (mounted) setState(() {});
        _scrollToBottom();
      },
      onDone: () {
        if (!mounted) return;
        setState(() => _busy = false);
        widget.plugin.persist();
        widget.plugin.touch();
      },
      onError: (error) {
        reply.text = error;
        if (!mounted) return;
        setState(() => _busy = false);
        widget.plugin.persist();
        widget.plugin.touch();
      },
    );
    _stream = stream;
    await stream.start(
      apiBase: kernel.apiBase,
      apiKey: kernel.apiKey,
      model: kernel.apiModel,
      character: character,
      userName: kernel.userName,
      history: history,
    );
  }

  void _stop() {
    _stream?.stop();
    setState(() => _busy = false);
  }

  void _regenerate() {
    final id = _characterId;
    if (id == null || _busy) return;
    final messages = widget.plugin.messagesOf(id);
    if (messages.isEmpty) return;
    var index = messages.length - 1;
    if (messages[index].role == 'assistant') {
      messages.removeAt(index);
      index -= 1;
    }
    if (index >= 0 && messages[index].role == 'user') {
      final last = messages.removeAt(index);
      _input.text = last.text;
      _send();
    } else {
      widget.plugin.touch();
    }
  }

  @override
  Widget build(BuildContext context) {
    return AnimatedBuilder(
      animation: widget.plugin,
      builder: (context, _) {
        final id = _characterId;
        if (id == null) return _buildList();
        final character = _service?.find(id);
        if (character == null) {
          return AppPage(
            title: widget.plugin.name(widget.host.mode),
            onBack: widget.host.back,
            child: const EmptyHint(text: '这个人不在了'),
          );
        }
        return _buildThread(character);
      },
    );
  }

  Widget _buildList() {
    final characters = _service?.allCharacters ?? const <CharacterBrief>[];
    return AppPage(
      title: widget.plugin.name(widget.host.mode),
      onBack: widget.host.back,
      child: characters.isEmpty
          ? const EmptyHint(text: '墨谱里还没有人，先去添一位')
          : ListView.separated(
              padding: const EdgeInsets.fromLTRB(16, 6, 16, 20),
              itemCount: characters.length,
              separatorBuilder: (_, __) => const SizedBox(height: 10),
              itemBuilder: (context, index) {
                final character = characters[index];
                final messages = widget.plugin.messagesOf(character.id);
                final last = messages.isEmpty ? '' : messages.last.text;
                return InkCard(
                  padding: const EdgeInsets.all(14),
                  radius: 22,
                  onTap: () => _openThread(character.id),
                  child: Row(
                    children: [
                      _Avatar(name: character.name, size: 48),
                      const SizedBox(width: 13),
                      Expanded(
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Row(
                              children: [
                                Text(
                                  character.name,
                                  style: const TextStyle(
                                    fontSize: 15.5,
                                    fontWeight: FontWeight.w600,
                                    color: inkInk,
                                  ),
                                ),
                                const SizedBox(width: 7),
                                Text(
                                  character.tagline,
                                  style: const TextStyle(
                                    fontSize: 10.5,
                                    color: inkMuted,
                                  ),
                                ),
                              ],
                            ),
                            const SizedBox(height: 5),
                            Text(
                              last.isEmpty ? '还没开始聊' : last,
                              maxLines: 1,
                              overflow: TextOverflow.ellipsis,
                              style: const TextStyle(
                                fontSize: 12,
                                color: inkMuted,
                              ),
                            ),
                          ],
                        ),
                      ),
                    ],
                  ),
                );
              },
            ),
    );
  }

  Widget _buildThread(CharacterBrief character) {
    final messages = widget.plugin.messagesOf(character.id);
    return AppPage(
      title: character.name,
      onBack: () => setState(() => _characterId = null),
      action: RoundTapButton(icon: Icons.refresh_rounded, onTap: _regenerate),
      child: Column(
        children: [
          Expanded(
            child: ListView.builder(
              controller: _scroll,
              padding: const EdgeInsets.fromLTRB(16, 8, 16, 8),
              itemCount: messages.length,
              itemBuilder: (context, index) => _Bubble(
                message: messages[index],
                characterName: character.name,
              ),
            ),
          ),
          Padding(
            padding: const EdgeInsets.fromLTRB(14, 0, 14, 4),
            child: Align(
              alignment: Alignment.centerLeft,
              child: ExtensionSlot(
                slotId: 'chat_input',
                data: {'character': character.name},
                onEmit: (value) {
                  if (value is String) {
                    setState(() => _input.text = _input.text + value);
                  }
                },
              ),
            ),
          ),
          Padding(
            padding: const EdgeInsets.fromLTRB(14, 4, 14, 12),
            child: Row(
              crossAxisAlignment: CrossAxisAlignment.end,
              children: [
                Expanded(
                  child: Container(
                    padding: const EdgeInsets.symmetric(horizontal: 14),
                    decoration: BoxDecoration(
                      color: Colors.white,
                      borderRadius: BorderRadius.circular(22),
                      border: Border.all(color: inkLine),
                    ),
                    child: TextField(
                      controller: _input,
                      minLines: 1,
                      maxLines: 4,
                      textInputAction: TextInputAction.send,
                      onSubmitted: (_) => _send(),
                      decoration: const InputDecoration(
                        hintText: '说点什么…',
                        hintStyle: TextStyle(fontSize: 13, color: inkMuted),
                        border: InputBorder.none,
                      ),
                      style: const TextStyle(fontSize: 13.5, color: inkInk),
                    ),
                  ),
                ),
                const SizedBox(width: 9),
                GestureDetector(
                  onTap: _busy ? _stop : _send,
                  child: Container(
                    width: 44,
                    height: 44,
                    decoration: BoxDecoration(
                      color: _busy ? inkMuted : inkAccent,
                      shape: BoxShape.circle,
                    ),
                    child: Icon(
                      _busy ? Icons.stop_rounded : Icons.arrow_upward_rounded,
                      color: Colors.white,
                      size: 20,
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

class _Avatar extends StatelessWidget {
  const _Avatar({required this.name, required this.size});

  final String name;
  final double size;

  @override
  Widget build(BuildContext context) {
    return Container(
      width: size,
      height: size,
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
        style: TextStyle(
          fontSize: size * 0.38,
          fontWeight: FontWeight.w600,
          color: inkInk,
        ),
      ),
    );
  }
}

class _Bubble extends StatelessWidget {
  const _Bubble({required this.message, required this.characterName});

  final ChatMessage message;
  final String characterName;

  @override
  Widget build(BuildContext context) {
    final mine = message.role == 'user';
    if (message.text.isEmpty) {
      return Padding(
        padding: const EdgeInsets.only(bottom: 10),
        child: Row(
          children: [
            _Avatar(name: characterName, size: 30),
            const SizedBox(width: 8),
            const Text(
              '落笔中…',
              style: TextStyle(fontSize: 12, color: inkMuted),
            ),
          ],
        ),
      );
    }
    return Align(
      alignment: mine ? Alignment.centerRight : Alignment.centerLeft,
      child: Container(
        margin: const EdgeInsets.only(bottom: 10),
        padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 11),
        constraints: const BoxConstraints(maxWidth: 270),
        decoration: BoxDecoration(
          color: mine ? inkAccent : Colors.white,
          borderRadius: BorderRadius.only(
            topLeft: const Radius.circular(18),
            topRight: const Radius.circular(18),
            bottomLeft: Radius.circular(mine ? 18 : 5),
            bottomRight: Radius.circular(mine ? 5 : 18),
          ),
          border: mine ? null : Border.all(color: inkLine),
        ),
        child: Text(
          message.text,
          style: TextStyle(
            fontSize: 13.5,
            height: 1.5,
            color: mine ? Colors.white : inkInk,
          ),
        ),
      ),
    );
  }
}
