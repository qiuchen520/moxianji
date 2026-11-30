import 'package:flutter/material.dart';

import '../llm.dart';
import '../models.dart';
import '../store.dart';
import '../theme.dart';
import '../widgets/common.dart';

/// 砚友：角色列表 + 聊天。
class ChatApp extends StatefulWidget {
  const ChatApp({super.key, required this.characterId, required this.onBack});

  final String? characterId;
  final VoidCallback onBack;

  @override
  State<ChatApp> createState() => _ChatAppState();
}

class _ChatAppState extends State<ChatApp> {
  final AppStore _store = AppStore.instance;
  final TextEditingController _input = TextEditingController();
  final ScrollController _scroll = ScrollController();
  String? _currentId;
  bool _busy = false;
  LlmStream? _stream;

  @override
  void initState() {
    super.initState();
    _currentId = widget.characterId;
    if (_currentId != null) {
      WidgetsBinding.instance.addPostFrameCallback((_) => _ensureGreeting());
    }
  }

  @override
  void dispose() {
    _stream?.stop();
    _input.dispose();
    _scroll.dispose();
    super.dispose();
  }

  Character? get _current {
    if (_currentId == null) return null;
    for (final c in _store.characters) {
      if (c.id == _currentId) return c;
    }
    return null;
  }

  void _ensureGreeting() {
    final ch = _current;
    if (ch == null) return;
    final messages = _store.messagesOf(ch.id);
    if (messages.isEmpty && ch.greeting.trim().isNotEmpty) {
      messages.add(ChatMessage(
        role: 'assistant',
        text: ch.greeting,
        at: DateTime.now().millisecondsSinceEpoch,
      ));
      _store.save();
      if (mounted) setState(() {});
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
    final ch = _current;
    final text = _input.text.trim();
    if (ch == null || text.isEmpty || _busy) return;
    _input.clear();
    final now = DateTime.now().millisecondsSinceEpoch;
    _store.addMessage(ch.id, ChatMessage(role: 'user', text: text, at: now));
    final history = List<ChatMessage>.from(_store.messagesOf(ch.id));
    final reply = ChatMessage(role: 'assistant', text: '', at: now);
    _store.addMessage(ch.id, reply);
    setState(() => _busy = true);
    _scrollToBottom();
    if (_store.apiKey.trim().isEmpty) {
      reply.text = '还没接上模型。去「机枢」填接口地址和密钥，再回来聊。';
      _store.save();
      setState(() => _busy = false);
      return;
    }
    final stream = LlmStream(
      onDelta: (delta) {
        reply.text += delta;
        if (mounted) setState(() {});
        _scrollToBottom();
      },
      onDone: () {
        if (!mounted) return;
        setState(() => _busy = false);
        _store.save();
      },
      onError: (error) {
        reply.text = error;
        if (!mounted) return;
        setState(() => _busy = false);
        _store.save();
      },
    );
    _stream = stream;
    await stream.start(
      apiBase: _store.apiBase,
      apiKey: _store.apiKey,
      model: _store.apiModel,
      character: ch,
      userName: _store.userName,
      history: history,
    );
  }

  void _stop() {
    _stream?.stop();
    setState(() => _busy = false);
  }

  void _regenerate() {
    final ch = _current;
    if (ch == null || _busy) return;
    final messages = _store.messagesOf(ch.id);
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
    }
  }

  @override
  Widget build(BuildContext context) {
    return AnimatedBuilder(
      animation: _store,
      builder: (context, _) {
        if (_current == null) return _buildList();
        return _buildThread(_current!);
      },
    );
  }

  Widget _buildList() {
    final characters = _store.characters;
    return AppPage(
      title: '砚友',
      onBack: widget.onBack,
      child: characters.isEmpty
          ? const EmptyHint(text: '墨谱里还没有人，先去添一位')
          : ListView.separated(
              padding: const EdgeInsets.fromLTRB(16, 6, 16, 20),
              itemCount: characters.length,
              separatorBuilder: (_, __) => const SizedBox(height: 10),
              itemBuilder: (context, index) {
                final c = characters[index];
                final messages = _store.messagesOf(c.id);
                final last = messages.isEmpty ? '' : messages.last.text;
                return InkCard(
                  padding: const EdgeInsets.all(14),
                  radius: 22,
                  onTap: () {
                    setState(() => _currentId = c.id);
                    _ensureGreeting();
                    _scrollToBottom();
                  },
                  child: Row(
                    children: [
                      _Avatar(character: c, size: 48),
                      const SizedBox(width: 13),
                      Expanded(
                        child: Column(
                          crossAxisAlignment: CrossAxisAlignment.start,
                          children: [
                            Row(
                              children: [
                                Text(
                                  c.name,
                                  style: const TextStyle(
                                    fontSize: 15.5,
                                    fontWeight: FontWeight.w600,
                                    color: inkInk,
                                  ),
                                ),
                                const SizedBox(width: 7),
                                Text(
                                  c.tagline,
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

  Widget _buildThread(Character c) {
    final messages = _store.messagesOf(c.id);
    return AppPage(
      title: c.name,
      onBack: () {
        if (widget.characterId == null) {
          setState(() => _currentId = null);
        } else {
          widget.onBack();
        }
      },
      action: RoundTapButton(
        icon: Icons.refresh_rounded,
        onTap: _regenerate,
      ),
      child: Column(
        children: [
          Expanded(
            child: ListView.builder(
              controller: _scroll,
              padding: const EdgeInsets.fromLTRB(16, 8, 16, 8),
              itemCount: messages.length,
              itemBuilder: (context, index) {
                final m = messages[index];
                return _Bubble(message: m, character: c);
              },
            ),
          ),
          Padding(
            padding: const EdgeInsets.fromLTRB(14, 6, 14, 12),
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
  const _Avatar({required this.character, required this.size});

  final Character character;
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
        character.name.isEmpty ? '墨' : character.name.characters.first,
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
  const _Bubble({required this.message, required this.character});

  final ChatMessage message;
  final Character character;

  @override
  Widget build(BuildContext context) {
    final mine = message.role == 'user';
    if (message.text.isEmpty) {
      return Padding(
        padding: const EdgeInsets.only(bottom: 10),
        child: Row(
          children: [
            _Avatar(character: character, size: 30),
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
