import 'dart:convert';

import 'package:flutter/foundation.dart';
import 'package:hive_flutter/hive_flutter.dart';

import 'app_mode.dart';
import 'plugin.dart';
import 'registry.dart';

/// 微内核：只做四件事——全局模式、全局设置（含 AI 接口）、插件注册表、
/// 内核自己的 Hive Box（moxianji_kernel）。
///
/// 插件不能直接读写这个 Box，只能走这里的方法。
class Kernel extends ChangeNotifier {
  Kernel._();

  static final Kernel instance = Kernel._();

  static const String boxName = 'moxianji_kernel';

  final PluginRegistry registry = PluginRegistry();

  AppMode mode = AppMode.modern;
  String userName = '旅人';
  String apiBase = 'https://api.deepseek.com/v1';
  String apiKey = '';
  String apiModel = 'deepseek-chat';
  bool ready = false;

  Box<dynamic>? _box;

  bool get connected => apiKey.trim().isNotEmpty;

  Future<void> boot(List<MoXianPlugin> plugins) async {
    await Hive.initFlutter();
    final box = await Hive.openBox<dynamic>(boxName);
    _box = box;

    final modeRaw = box.get('mode');
    mode = modeRaw == 'classic' ? AppMode.classic : AppMode.modern;

    final raw = box.get('settings');
    if (raw is String) {
      try {
        final map = jsonDecode(raw) as Map<String, dynamic>;
        userName = map['userName'] as String? ?? userName;
        apiBase = map['apiBase'] as String? ?? apiBase;
        apiKey = map['apiKey'] as String? ?? apiKey;
        apiModel = map['apiModel'] as String? ?? apiModel;
      } catch (e) {
        debugPrint('内核读设置失败: $e');
      }
    }

    for (final plugin in plugins) {
      registry.register(plugin);
    }
    await registry.initAll();
    ready = true;
    notifyListeners();
  }

  Future<void> setMode(AppMode value) async {
    if (mode == value) return;
    mode = value;
    await _box?.put('mode', value == AppMode.classic ? 'classic' : 'modern');
    notifyListeners();
  }

  Future<void> saveSettings({
    required String name,
    required String base,
    required String key,
    required String model,
  }) async {
    userName = name.trim().isEmpty ? '旅人' : name.trim();
    apiBase = base.trim();
    apiKey = key.trim();
    apiModel = model.trim().isEmpty ? 'deepseek-chat' : model.trim();
    await _box?.put(
      'settings',
      jsonEncode({
        'userName': userName,
        'apiBase': apiBase,
        'apiKey': apiKey,
        'apiModel': apiModel,
      }),
    );
    notifyListeners();
  }
}
