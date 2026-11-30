import 'plugin.dart';

/// 插件注册表：第一版静态注册（main.dart 里一行一个），
/// 以后要做「服务器下发启用列表」时只换这里的数据来源。
class PluginRegistry {
  final List<MoXianPlugin> _plugins = <MoXianPlugin>[];
  final Map<String, MoXianPlugin> _byId = <String, MoXianPlugin>{};

  List<MoXianPlugin> get all => List<MoXianPlugin>.unmodifiable(_plugins);

  /// 桌面图标：应用（非扩展）。
  List<MoXianPlugin> get apps =>
      _plugins.where((p) => p.showOnDesktop && !p.isExtension).toList();

  /// 底部 dock。
  List<MoXianPlugin> get dock => _plugins.where((p) => p.showInDock).toList();

  /// 某个插槽的所有扩展，按注册顺序。
  List<MoXianPlugin> forSlot(String slotId) =>
      _plugins.where((p) => p.slots.contains(slotId)).toList();

  void register(MoXianPlugin plugin) {
    if (_byId.containsKey(plugin.id)) {
      throw StateError('插件 id 重复：${plugin.id}（每个插件必须唯一）');
    }
    _plugins.add(plugin);
    _byId[plugin.id] = plugin;
  }

  MoXianPlugin? byId(String id) => _byId[id];

  T? find<T extends MoXianPlugin>() {
    for (final plugin in _plugins) {
      if (plugin is T) return plugin;
    }
    return null;
  }

  Future<void> initAll() async {
    for (final plugin in _plugins) {
      await plugin.init();
    }
  }

  void disposeAll() {
    for (final plugin in _plugins) {
      plugin.dispose();
    }
  }
}
