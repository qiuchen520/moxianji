import 'package:flutter/material.dart';

import '../theme.dart';
import 'desktop_screen.dart';
import 'kernel.dart';
import 'plugin.dart';

/// 小手机外壳：桌面 + 插件页面切换，所有页面都从注册表来。
class Shell extends StatefulWidget {
  const Shell({super.key});

  @override
  State<Shell> createState() => _ShellState();
}

class _ShellState extends State<Shell> {
  String? _currentId;
  String? _arg;

  late final PluginHost _host;

  @override
  void initState() {
    super.initState();
    _host = PluginHost(
      registry: Kernel.instance.registry,
      kernel: Kernel.instance,
      open: _open,
      back: _back,
    );
  }

  void _open(String pluginId, {String? arg}) {
    if (Kernel.instance.registry.byId(pluginId) == null) return;
    setState(() {
      _currentId = pluginId;
      _arg = arg;
    });
  }

  void _back() {
    setState(() {
      _currentId = null;
      _arg = null;
    });
  }

  @override
  Widget build(BuildContext context) {
    return AnimatedBuilder(
      animation: Kernel.instance,
      builder: (context, _) {
        Widget page;
        final plugin = _currentId == null
            ? null
            : Kernel.instance.registry.byId(_currentId!);
        final built = plugin?.buildUI(_host);
        page = built ?? DesktopScreen(host: _host);
        return Scaffold(
          backgroundColor: inkBg,
          body: Container(
            decoration: const BoxDecoration(
              gradient: LinearGradient(
                begin: Alignment.topLeft,
                end: Alignment.bottomRight,
                colors: [
                  Color(0xFFF8FAFD),
                  Color(0xFFEDF1F7),
                  Color(0xFFF5F2F8),
                ],
              ),
            ),
            child: SafeArea(
              child: AnimatedSwitcher(
                duration: const Duration(milliseconds: 200),
                child: KeyedSubtree(
                  key: ValueKey<String?>(_currentId ?? 'desktop'),
                  child: page,
                ),
              ),
            ),
          ),
        );
      },
    );
  }
}
