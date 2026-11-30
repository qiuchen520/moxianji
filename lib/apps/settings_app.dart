import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:http/http.dart' as http;

import '../store.dart';
import '../theme.dart';
import '../widgets/common.dart';

/// 机枢：模型接入与数据。
class SettingsApp extends StatefulWidget {
  const SettingsApp({super.key, required this.onBack});

  final VoidCallback onBack;

  @override
  State<SettingsApp> createState() => _SettingsAppState();
}

class _SettingsAppState extends State<SettingsApp> {
  final AppStore _store = AppStore.instance;
  late final TextEditingController _name;
  late final TextEditingController _base;
  late final TextEditingController _key;
  late final TextEditingController _model;
  bool _testing = false;

  @override
  void initState() {
    super.initState();
    _name = TextEditingController(text: _store.userName);
    _base = TextEditingController(text: _store.apiBase);
    _key = TextEditingController(text: _store.apiKey);
    _model = TextEditingController(text: _store.apiModel);
  }

  @override
  void dispose() {
    _name.dispose();
    _base.dispose();
    _key.dispose();
    _model.dispose();
    super.dispose();
  }

  Future<void> _save({bool quiet = false}) async {
    await _store.setSettings(
      name: _name.text.trim().isEmpty ? '旅人' : _name.text.trim(),
      base: _base.text.trim(),
      key: _key.text.trim(),
      model: _model.text.trim().isEmpty ? 'deepseek-chat' : _model.text.trim(),
    );
    if (!mounted) return;
    if (!quiet) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(
          content: Text('已经存下'),
          behavior: SnackBarBehavior.floating,
          duration: Duration(milliseconds: 1200),
        ),
      );
    }
  }

  Future<void> _test() async {
    await _save(quiet: true);
    setState(() => _testing = true);
    final stopwatch = Stopwatch()..start();
    String message;
    try {
      var base = _store.apiBase.trim();
      while (base.endsWith('/')) {
        base = base.substring(0, base.length - 1);
      }
      if (base.endsWith('/chat/completions')) {
        base = base.substring(0, base.length - '/chat/completions'.length);
      }
      final response = await http
          .post(
            Uri.parse('$base/chat/completions'),
            headers: {
              'Content-Type': 'application/json',
              'Authorization': 'Bearer ${_store.apiKey}',
            },
            body: jsonEncode({
              'model': _store.apiModel,
              'messages': [
                {'role': 'user', 'content': '只回一个字：好'}
              ],
              'max_tokens': 16,
            }),
          )
          .timeout(const Duration(seconds: 25));
      final body = utf8.decode(response.bodyBytes);
      if (response.statusCode == 200) {
        final json = jsonDecode(body) as Map<String, dynamic>;
        final choices = json['choices'] as List<dynamic>? ?? [];
        final content = choices.isEmpty
            ? ''
            : ((choices.first as Map<String, dynamic>)['message']
                    as Map<String, dynamic>?)?['content'] as String? ??
                '';
        message = '通了：$content';
      } else {
        message = 'HTTP ${response.statusCode}：${_short(body)}';
      }
    } catch (e) {
      message = '连不上：$e';
    }
    stopwatch.stop();
    if (!mounted) return;
    setState(() => _testing = false);
    showDialog<void>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('试笔结果'),
        content: Text('$message\n\n耗时 ${stopwatch.elapsedMilliseconds} ms'),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(context).pop(),
            child: const Text('知道了'),
          ),
        ],
      ),
    );
  }

  Future<void> _clear() async {
    final ok = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('清空重来？'),
        content: const Text('角色、聊天、日记、相册全部清掉，不能恢复。'),
        actions: [
          TextButton(
            onPressed: () => Navigator.of(context).pop(false),
            child: const Text('不了'),
          ),
          TextButton(
            onPressed: () => Navigator.of(context).pop(true),
            child: const Text('清空'),
          ),
        ],
      ),
    );
    if (ok == true) {
      await _store.clearAll();
    }
  }

  static String _short(String body) =>
      body.length > 120 ? '${body.substring(0, 120)}…' : body;

  @override
  Widget build(BuildContext context) {
    return AppPage(
      title: '机枢',
      onBack: widget.onBack,
      child: ListView(
        padding: const EdgeInsets.fromLTRB(16, 6, 16, 24),
        children: [
          const _SectionLabel('称呼'),
          _Field(controller: _name, hint: '角色怎么称呼你'),
          const _SectionLabel('模型接入（OpenAI 兼容）'),
          _Field(controller: _base, hint: 'https://api.deepseek.com/v1'),
          _Field(controller: _key, hint: 'API Key', obscure: true),
          _Field(controller: _model, hint: 'deepseek-chat'),
          const SizedBox(height: 6),
          Row(
            children: [
              Expanded(
                child: FilledButton(
                  onPressed: _save,
                  style: FilledButton.styleFrom(
                    backgroundColor: inkAccent,
                    padding: const EdgeInsets.symmetric(vertical: 14),
                    shape: RoundedRectangleBorder(
                      borderRadius: BorderRadius.circular(18),
                    ),
                  ),
                  child: const Text('存下'),
                ),
              ),
              const SizedBox(width: 10),
              Expanded(
                child: OutlinedButton(
                  onPressed: _testing ? null : _test,
                  style: OutlinedButton.styleFrom(
                    padding: const EdgeInsets.symmetric(vertical: 14),
                    side: const BorderSide(color: inkLine),
                    shape: RoundedRectangleBorder(
                      borderRadius: BorderRadius.circular(18),
                    ),
                  ),
                  child: Text(_testing ? '试笔中…' : '试笔'),
                ),
              ),
            ],
          ),
          const SizedBox(height: 26),
          const _SectionLabel('数据'),
          InkCard(
            padding: const EdgeInsets.all(16),
            radius: 20,
            onTap: _clear,
            child: const Row(
              children: [
                Text(
                  '清空重来',
                  style: TextStyle(fontSize: 14, color: Color(0xFFB4544E)),
                ),
                Spacer(),
                Icon(Icons.delete_outline_rounded,
                    size: 18, color: Color(0xFFB4544E)),
              ],
            ),
          ),
          const SizedBox(height: 18),
          const Center(
            child: Text(
              '墨线机 0.2.0 · 数据只在这台手机上',
              style: TextStyle(fontSize: 10.5, color: inkMuted),
            ),
          ),
        ],
      ),
    );
  }
}

class _SectionLabel extends StatelessWidget {
  const _SectionLabel(this.text);

  final String text;

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.fromLTRB(4, 10, 4, 8),
      child: Text(
        text,
        style: const TextStyle(fontSize: 12, color: inkMuted),
      ),
    );
  }
}

class _Field extends StatelessWidget {
  const _Field({
    required this.controller,
    required this.hint,
    this.obscure = false,
  });

  final TextEditingController controller;
  final String hint;
  final bool obscure;

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.only(bottom: 10),
      child: Container(
        padding: const EdgeInsets.symmetric(horizontal: 14, vertical: 4),
        decoration: BoxDecoration(
          color: Colors.white,
          borderRadius: BorderRadius.circular(18),
          border: Border.all(color: inkLine),
        ),
        child: TextField(
          controller: controller,
          obscureText: obscure,
          decoration: InputDecoration(
            hintText: hint,
            hintStyle: const TextStyle(fontSize: 13, color: inkMuted),
            border: InputBorder.none,
          ),
          style: const TextStyle(fontSize: 13.5, color: inkInk),
        ),
      ),
    );
  }
}
