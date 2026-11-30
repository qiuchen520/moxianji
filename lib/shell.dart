import 'package:flutter/material.dart';

import '../apps/album_app.dart';
import '../apps/characters_app.dart';
import '../apps/chat_app.dart';
import '../apps/diary_app.dart';
import '../apps/settings_app.dart';
import '../store.dart';
import '../theme.dart';
import 'desktop_screen.dart';

/// 小手机外壳：桌面 + 应用切换（不需要系统级路由）。
class Shell extends StatefulWidget {
  const Shell({super.key});

  @override
  State<Shell> createState() => _ShellState();
}

class _ShellState extends State<Shell> {
  String? _app;
  String? _arg;

  void _open(String app, {String? arg}) {
    setState(() {
      _app = app;
      _arg = arg;
    });
  }

  void _backToDesktop() {
    setState(() {
      _app = null;
      _arg = null;
    });
  }

  @override
  Widget build(BuildContext context) {
    Widget page;
    switch (_app) {
      case 'chat':
        page = ChatApp(characterId: _arg, onBack: _backToDesktop);
        break;
      case 'characters':
        page = CharactersApp(onBack: _backToDesktop);
        break;
      case 'album':
        page = AlbumApp(onBack: _backToDesktop);
        break;
      case 'diary':
        page = DiaryApp(onBack: _backToDesktop);
        break;
      case 'settings':
        page = SettingsApp(onBack: _backToDesktop);
        break;
      default:
        page = DesktopScreen(onOpen: _open);
    }
    return Scaffold(
      backgroundColor: inkBg,
      body: SafeArea(
        child: AnimatedSwitcher(
          duration: const Duration(milliseconds: 220),
          child: KeyedSubtree(
            key: ValueKey<String?>(_app),
            child: page,
          ),
        ),
      ),
    );
  }
}
