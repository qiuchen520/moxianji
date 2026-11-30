import 'package:flutter/material.dart';

/// 墨线机配色：白 / 浅灰，干净，不用米黄纸纹。
const Color inkBg = Color(0xFFF6F7F9);
const Color inkInk = Color(0xFF1D1F23);
const Color inkMuted = Color(0xFF8B9099);
const Color inkLine = Color(0xFFEDEFF2);
const Color inkAccent = Color(0xFF2F3338);

const double inkRadius = 26;

final ThemeData inkTheme = ThemeData(
  useMaterial3: true,
  brightness: Brightness.light,
  scaffoldBackgroundColor: inkBg,
  colorScheme: ColorScheme.fromSeed(
    seedColor: inkAccent,
    brightness: Brightness.light,
  ).copyWith(surface: Colors.white),
);
