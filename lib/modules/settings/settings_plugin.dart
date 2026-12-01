import 'dart:convert';

import 'package:flutter/material.dart';
import 'package:http/http.dart' as http;

import '../../core/app_mode.dart';
import '../../core/llm.dart';
import '../../core/plugin.dart';
import '../../core/registry.dart';
import '../../core/storage.dart';
import '../../core/widgets/common.dart';
import '../../theme.dart';

/// 机枢：全局设置、古今切换、插件注册表、数据清理。
/// 它自己的 Box（moxianji_settings）只存界面偏好。
class SettingsPlugin extends MoXianPlugin {
  final ModuleStore _store = ModuleStore('settings');

  @override
  String get id => 'settings';

  @override
  String get version => '0.2.0';

  @override
  String name(AppMode mode) => mode == AppMode.modern ? '设置' : '机枢';

  @override
  IconData icon(AppMode mode) =>
      mode == AppMode.modern ? Icons.tune_rounded : Icons.settings_rounded;

  @override
  bool get showInDock => true;

  @override
  Future<void> init() async {
    await _store.open();
    notifyListeners();
  }

  @override
  Widget? buildUI(PluginHost host) => _SettingsPage(plugin: this, host: host);
}

class _SettingsPage extends StatefulWidget {
  const _SettingsPage({required this.plugin, required this.host});

  final SettingsPlugin plugin;
  final PluginHost host;

  @override
  State<_SettingsPage> createState() => _SettingsPageState();
}

class _SettingsPageState extends State<_SettingsPage> {
  late final TextEditingController _name;
  late final TextEditingController _base;
  late final TextEditingController _key;
  late final TextEditingController _model;
  bool _testing = false;

  @override
  void initState() {
    super.initState();
    final kernel = widget.host.kernel;
    _name = TextEditingController(text: kernel.userName);
    _base = TextEditingController(text: kernel.apiBase);
    _key = TextEditingController(text: kernel.apiKey);
    _model = TextEditingController(text: kernel.apiModel);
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
    await widget.host.kernel.saveSettings(
      name: _name.text,
      base: _base.text,
      key: _key.text,
      model: _model.text,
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
    final kernel = widget.host.kernel;
    final stopwatch = Stopwatch()..start();
    String message;
    try {
      final url =
          '${LlmStream.normalize(kernel.apiBase)}/chat/completions';
      final response = await http
          .post(
            Uri.parse(url),
            headers: {
              'Content-Type': 'application/json',
              'Authorization': 'Bearer ${kernel.apiKey}',
            },
            body: jsonEncode({
              'model': kernel.apiModel,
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

  Future<void> _resetAll() async {
    final ok = await showDialog<bool>(
      context: context,
      builder: (context) => AlertDialog(
        title: const Text('清空所有插件数据？'),
        content: const Text('每个插件只清自己的 Box：聊天、相册、日记、人物卡都会没。'),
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
      for (final plugin in widget.host.registry.all) {
        await plugin.reset();
      }
    }
  }

  static String _short(String body) =>
      body.length > 120 ? '${body.substring(0, 120)}…' : body;

  @override
  Widget build(BuildContext context) {
    final kernel = widget.host.kernel;
    return AppPage(
      title: widget.plugin.name(widget.host.mode),
      onBack: widget.host.back,
      child: ListView(
        padding: const EdgeInsets.fromLTRB(16, 6, 16, 24),
        children: [
          const _SectionLabel('称呼'),
          _Field(controller: _name, hint: '角色怎么称呼你'),
          const _SectionLabel('模式'),
          Row(
            children: [
              for (final mode in AppMode.values)
                Padding(
                  padding: const EdgeInsets.only(right: 8),
                  child: ChoiceChip(
                    label: Text(mode == AppMode.modern ? '今 · 白话' : '古 · 雅称'),
                    selected: kernel.mode == mode,
                    onSelected: (_) => widget.host.kernel.setMode(mode),
                  ),
                ),
            ],
          ),
          const _SectionLabel('模型接入（OpenAI 兼容）'),
          _Field(controller: _base, hint: 'https://api.deepseek.com/v1'),
          _Field(controller: _key, hint: 'API Key', obscure: true),
          _Field(controller: _model, hint: 'deepseek-chat'),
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
          const _SectionLabel('插件注册表（静态注册）'),
          _PluginList(registry: widget.host.registry),
          const _SectionLabel('桌面'),
          InkCard(
            padding: const EdgeInsets.all(16),
            radius: 20,
            onTap: () => widget.host.kernel.resetLayout(),
            child: const Row(
              children: [
                Text('重置桌面布局', style: TextStyle(fontSize: 14, color: inkInk)),
                Spacer(),
                Icon(Icons.restart_alt_rounded, size: 18, color: inkMuted),
              ],
            ),
          ),
          const _SectionLabel('数据'),
          InkCard(
            padding: const EdgeInsets.all(16),
            radius: 20,
            onTap: _resetAll,
            child: const Row(
              children: [
                Text(
                  '清空所有插件数据',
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
              '墨线机 0.2.0 · 微内核 + 插件',
              style: TextStyle(fontSize: 10.5, color: inkMuted),
            ),
          ),
        ],
      ),
    );
  }
}

class _PluginList extends StatelessWidget {
  const _PluginList({required this.registry});

  final PluginRegistry registry;

  @override
  Widget build(BuildContext context) {
    final plugins = registry.all;
    return InkCard(
      padding: const EdgeInsets.symmetric(horizontal: 16, vertical: 6),
      radius: 20,
      child: Column(
        children: [
          for (final plugin in plugins)
            Padding(
              padding: const EdgeInsets.symmetric(vertical: 8),
              child: Row(
                children: [
                  Text(
                    plugin.id,
                    style: const TextStyle(fontSize: 12.5, color: inkInk),
                  ),
                  const SizedBox(width: 8),
                  Container(
                    padding:
                        const EdgeInsets.symmetric(horizontal: 7, vertical: 2),
                    decoration: BoxDecoration(
                      color: inkSoft,
                      borderRadius: BorderRadius.circular(99),
                    ),
                    child: Text(
                      plugin.isExtension ? '扩展' : '应用',
                      style: const TextStyle(fontSize: 9.5, color: inkMuted),
                    ),
                  ),
                  const Spacer(),
                  Text(
                    'v${plugin.version}',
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

class _SectionLabel extends StatelessWidget {
  const _SectionLabel(this.text);

  final String text;

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.fromLTRB(4, 12, 4, 8),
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
