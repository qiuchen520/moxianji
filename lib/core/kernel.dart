import 'dart:convert';

import 'package:flutter/foundation.dart';
import 'package:hive_flutter/hive_flutter.dart';

import 'app_mode.dart';
import 'desktop_layout.dart';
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

  /// 桌面布局：多页 + 自由摆放。
  DesktopLayout layout = DesktopLayout(pages: [HomePage()]);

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
    _loadLayout(box);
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

  void _loadLayout(Box<dynamic> box) {
    final raw = box.get('layout');
    if (raw is String) {
      try {
        layout = DesktopLayout.fromJson(
          jsonDecode(raw) as Map<String, dynamic>,
        );
        if (layout.pages.isEmpty) layout = _defaultLayout();
      } catch (e) {
        debugPrint('内核读桌面布局失败: $e');
        layout = _defaultLayout();
      }
    } else {
      layout = _defaultLayout();
    }
  }

  DesktopLayout _defaultLayout() {
    HomeItem? app(String id, int col, int row) {
      if (registry.byId(id) == null) return null;
      return HomeItem(
        id: 'item_$id',
        kind: 'app',
        moduleId: id,
        col: col,
        row: row,
      );
    }

    final items = <HomeItem>[
      HomeItem(
        id: 'item_clock',
        kind: 'widget',
        moduleId: 'clock',
        col: 0,
        row: 0,
        spanX: 4,
        spanY: 1,
      ),
      HomeItem(
        id: 'item_album_widget',
        kind: 'widget',
        moduleId: 'album',
        col: 2,
        row: 1,
        spanX: 2,
        spanY: 2,
      ),
      HomeItem(
        id: 'item_profile',
        kind: 'widget',
        moduleId: 'profile',
        col: 0,
        row: 3,
        spanX: 4,
        spanY: 2,
      ),
      if (app('chat', 0, 1) != null) app('chat', 0, 1)!,
      if (app('characters', 1, 1) != null) app('characters', 1, 1)!,
      if (app('diary', 0, 5) != null) app('diary', 0, 5)!,
      if (app('settings', 1, 5) != null) app('settings', 1, 5)!,
    ];
    return DesktopLayout(pages: [HomePage(items: items)]);
  }

  Future<void> saveLayout() async {
    await _box?.put('layout', jsonEncode(layout.toJson()));
  }

  Future<void> updateLayout(void Function(DesktopLayout layout) mutate) async {
    mutate(layout);
    await saveLayout();
    notifyListeners();
  }

  /// 重置成默认桌面（设置里用）。
  Future<void> resetLayout() async {
    layout = _defaultLayout();
    await saveLayout();
    notifyListeners();
  }
}
