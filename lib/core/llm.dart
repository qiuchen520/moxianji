import 'dart:async';
import 'dart:convert';

import 'package:http/http.dart' as http;

import 'models.dart';
import 'services.dart';

/// 内核提供的底层 AI 接口：OpenAI 兼容 /chat/completions 流式调用。
/// 插件不自己造请求，统一走这里。

class LlmStream {
  LlmStream({required this.onDelta, required this.onDone, required this.onError});

  final void Function(String delta) onDelta;
  final void Function() onDone;
  final void Function(String error) onError;

  http.Client? _client;
  bool _stopped = false;

  void stop() {
    _stopped = true;
    _client?.close();
  }

  static String normalize(String base) {
    var b = base.trim();
    while (b.endsWith('/')) {
      b = b.substring(0, b.length - 1);
    }
    const suffix = '/chat/completions';
    if (b.endsWith(suffix)) {
      b = b.substring(0, b.length - suffix.length);
    }
    return b;
  }

  Future<void> start({
    required String apiBase,
    required String apiKey,
    required String model,
    required CharacterBrief character,
    required String userName,
    required List<ChatMessage> history,
  }) async {
    final url = '${normalize(apiBase)}/chat/completions';
    try {
      final client = http.Client();
      _client = client;
      final request = http.Request('POST', Uri.parse(url));
      request.headers.addAll({
        'Content-Type': 'application/json',
        'Authorization': 'Bearer $apiKey',
      });
      final systemPrompt = [
        '你叫${character.name}。${character.tagline}',
        character.persona,
        '你正在和「$userName」用手机聊天。回复自然、简短，不要解释自己是 AI，不要用列表和 markdown。',
      ].where((e) => e.trim().isNotEmpty).join('\n');
      final messages = <Map<String, String>>[
        {'role': 'system', 'content': systemPrompt},
        for (final m in history) {'role': m.role, 'content': m.text},
      ];
      request.body = jsonEncode({
        'model': model,
        'messages': messages,
        'stream': true,
        'temperature': 0.9,
      });
      final response = await client.send(request);
      if (response.statusCode != 200) {
        final body = await response.stream.bytesToString();
        if (_stopped) {
          onDone();
        } else {
          onError('HTTP ${response.statusCode}：${_short(body)}');
        }
        return;
      }
      await for (final chunk
          in response.stream.transform(utf8.decoder).transform(const LineSplitter())) {
        if (_stopped) break;
        if (!chunk.startsWith('data:')) continue;
        final data = chunk.substring(5).trim();
        if (data.isEmpty) continue;
        if (data == '[DONE]') break;
        try {
          final json = jsonDecode(data) as Map<String, dynamic>;
          final choices = json['choices'] as List<dynamic>? ?? [];
          if (choices.isEmpty) continue;
          final delta = (choices.first as Map<String, dynamic>)['delta']
              as Map<String, dynamic>?;
          final content = delta?['content'];
          if (content is String && content.isNotEmpty) onDelta(content);
        } catch (_) {
          // 半截 JSON 跳过，流继续
        }
      }
      onDone();
    } catch (e) {
      if (_stopped) {
        onDone();
      } else {
        onError('连不上这个地址：$e');
      }
    } finally {
      _client = null;
    }
  }

  static String _short(String body) =>
      body.length > 160 ? '${body.substring(0, 160)}…' : body;
}
