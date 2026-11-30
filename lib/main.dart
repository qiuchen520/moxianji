import 'package:flutter/material.dart';

import 'home/home_screen.dart';
import 'theme.dart';

void main() => runApp(const InkApp());

class InkApp extends StatelessWidget {
  const InkApp({super.key});

  @override
  Widget build(BuildContext context) {
    return MaterialApp(
      title: '墨线机',
      debugShowCheckedModeBanner: false,
      theme: inkTheme,
      home: const HomeScreen(),
    );
  }
}
