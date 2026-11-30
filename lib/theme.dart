import 'package:flutter/material.dart';

/// 墨线机：白 / 浅灰，干净圆角，不用米黄纸纹。
const Color inkBg = Color(0xFFF5F6F8);
const Color inkSurface = Colors.white;
const Color inkInk = Color(0xFF1C1E22);
const Color inkMuted = Color(0xFF8A8F98);
const Color inkLine = Color(0xFFE9EBEF);
const Color inkSoft = Color(0xFFF0F2F5);
const Color inkAccent = Color(0xFF2E3238);

const double rCard = 26;
const double rWidget = 30;
const double rAppIcon = 18;

final ThemeData inkTheme = ThemeData(
  useMaterial3: true,
  brightness: Brightness.light,
  scaffoldBackgroundColor: inkBg,
  colorScheme: ColorScheme.fromSeed(
    seedColor: inkAccent,
    brightness: Brightness.light,
  ).copyWith(surface: Colors.white),
  textTheme: const TextTheme(
    bodyMedium: TextStyle(color: inkInk, fontSize: 14),
    bodySmall: TextStyle(color: inkMuted, fontSize: 12),
  ),
);

const BoxShadow inkShadow = BoxShadow(
  color: Color(0x0F000000),
  blurRadius: 22,
  offset: Offset(0, 8),
);

const BoxShadow inkDockShadow = BoxShadow(
  color: Color(0x16000000),
  blurRadius: 26,
  offset: Offset(0, 12),
);
