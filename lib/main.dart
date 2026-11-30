import 'package:flutter/material.dart';

import 'shell.dart';
import 'store.dart';
import 'theme.dart';

Future<void> main() async {
  WidgetsFlutterBinding.ensureInitialized();
  await AppStore.instance.load();
  runApp(const InkApp());
}

class InkApp extends StatelessWidget {
  const InkApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: '墨线机',
      debugShowCheckedModeBanner: false,
      theme: inkTheme,
      home: const Shell(),
    );
  }
}
