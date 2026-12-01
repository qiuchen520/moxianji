import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

import 'core/kernel.dart';
import 'core/shell.dart';
import 'modules/album/album_plugin.dart';
import 'modules/characters/characters_plugin.dart';
import 'modules/chat/chat_plugin.dart';
import 'modules/diary/diary_plugin.dart';
import 'modules/phrase/phrase_plugin.dart';
import 'modules/settings/settings_plugin.dart';
import 'theme.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  // 全屏：隐藏系统状态栏（WiFi/电量），用户下滑临时出现，不操作会自动隐藏。
  await SystemChrome.setEnabledSystemUIMode(SystemUiMode.immersiveSticky);
  // 注册表：新插件一行。静态注册，以后要做服务器下发只换这一处数据源。
  await Kernel.instance.boot([
    ChatPlugin(),
    CharactersPlugin(),
    AlbumPlugin(),
    DiaryPlugin(),
    SettingsPlugin(),
    PhrasePlugin(), // 扩展示例：只往 chat_input 插槽里塞东西
  ]);
  runApp(const InkApp());
}

class InkApp extends StatelessWidget {
  const InkApp({super.key});

  @override
  Widget build(BuildContext context) {
    return AnimatedBuilder(
      animation: Kernel.instance,
      builder: (context, _) => MaterialApp(
        title: '墨线机',
        debugShowCheckedModeBanner: false,
        theme: inkThemeFor(Kernel.instance.mode),
        home: const Shell(),
      ),
    );
  }
}
