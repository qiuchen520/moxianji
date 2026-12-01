import 'package:flutter/material.dart';

import 'app_mode.dart';
import 'kernel.dart';
import 'registry.dart';

/// 插件/应用拿到的宿主上下文：注册表、内核、打开别的模块、回桌面。
class PluginHost {
  const PluginHost({
    required this.registry,
    required this.kernel,
    required this.open,
    required this.back,
  });

  final PluginRegistry registry;
  final Kernel kernel;
  final void Function(String pluginId, {String? arg}) open;
  final VoidCallback back;

  AppMode get mode => kernel.mode;
}

/// 插槽上下文：宿主把当前状态塞进 data，扩展用 emit 把结果回传宿主。
class SlotContext {
  const SlotContext({
    required this.slotId,
    required this.data,
    required this.emit,
  });

  final String slotId;
  final Map<String, Object?> data;
  final void Function(Object? value) emit;
}

/// 微内核唯一的插件契约。应用和扩展都实现它。
///
/// 最小实现（只占桌面）：
/// ```dart
/// class MyPlugin extends MoXianPlugin {
///   @override String get id => 'my';
///   @override String name(AppMode mode) => '我的';
///   @override IconData icon(AppMode mode) => Icons.star_rounded;
///   @override Future<void> init() async {}
///   @override Widget buildUI(PluginHost host) => const MyPage();
/// }
/// ```
abstract class MoXianPlugin extends ChangeNotifier {
  /// 唯一标识，同时是 Hive Box 名（moxianji_<id>）。
  String get id;

  String get version => '0.1.0';

  String name(AppMode mode);

  IconData icon(AppMode mode);

  /// 桌面图标网格里显示。
  bool get showOnDesktop => true;

  /// 底部 dock 里显示。
  bool get showInDock => false;

  /// 扩展：只往插槽里塞东西，不占桌面图标。
  bool get isExtension => false;

  /// 这个插件要插入的插槽 id，例如 chat_input。
  List<String> get slots => const <String>[];

  /// 打开自己的 Hive Box，把数据读回来。
  Future<void> init();

  /// 清空自己的数据（只动自己的 Box，内核不越权）。
  Future<void> reset() async {}

  /// 点开后的界面；扩展可以返回 null。
  Widget? buildUI(PluginHost host) => null;

  /// 桌面小组件；返回 null 表示不上桌面。
  Widget? buildWidget(PluginHost host) => null;

  /// 桌面小组件默认占几格（桌面 4 列 × 6 行）。
  int get widgetSpanX => 2;
  int get widgetSpanY => 2;

  /// 插槽里的内容；返回 null 表示这个插槽不渲染。
  Widget? buildSlot(String slotId, SlotContext ctx) => null;
}
