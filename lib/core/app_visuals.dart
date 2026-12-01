import 'dart:math';

import 'package:flutter/material.dart';

import '../theme.dart';

/// iOS 18 风的图标：实心渐变方糖（squircle），白字，无描边，靠阴影浮起来。
class AppVisual {
  const AppVisual(this.from, this.to);

  final Color from;
  final Color to;
}

const Map<String, AppVisual> _visuals = {
  'chat': AppVisual(Color(0xFF58A6FF), Color(0xFF2F7BFF)),
  'characters': AppVisual(Color(0xFFFFBB7A), Color(0xFFFF8A3D)),
  'album': AppVisual(Color(0xFFBFA6FF), Color(0xFF8E6BFF)),
  'diary': AppVisual(Color(0xFF7BDBAA), Color(0xFF3FB979)),
  'settings': AppVisual(Color(0xFFB4BECB), Color(0xFF7C8796)),
  'phrase': AppVisual(Color(0xFFFFD479), Color(0xFFF0A93B)),
};

AppVisual visualOf(String moduleId) =>
    _visuals[moduleId] ?? const AppVisual(Color(0xFFDDE3EA), Color(0xFFB9C2CE));

class AppIconTile extends StatelessWidget {
  const AppIconTile({
    super.key,
    required this.icon,
    required this.visual,
    this.size = 60,
  });

  final IconData icon;
  final AppVisual visual;
  final double size;

  @override
  Widget build(BuildContext context) {
    final radius = size * 0.29;
    return Container(
      width: size,
      height: size,
      decoration: BoxDecoration(
        borderRadius: BorderRadius.circular(radius),
        gradient: LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: [visual.from, visual.to],
        ),
        boxShadow: const [
          BoxShadow(
            color: Color(0x1F000000),
            blurRadius: 8,
            offset: Offset(0, 4),
          ),
        ],
      ),
      child: Stack(
        children: [
          Positioned.fill(
            child: Container(
              decoration: BoxDecoration(
                borderRadius: BorderRadius.circular(radius),
                gradient: LinearGradient(
                  begin: Alignment.topCenter,
                  end: Alignment.bottomCenter,
                  colors: [
                    Colors.white.withValues(alpha: 0.25),
                    Colors.white.withValues(alpha: 0.0),
                  ],
                  stops: const [0.0, 0.55],
                ),
              ),
            ),
          ),
          Center(
            child: Icon(icon, size: size * 0.44, color: Colors.white),
          ),
        ],
      ),
    );
  }
}

/// 浅色墨晕壁纸：渐变底 + 几团模糊色块 + 底部一层淡墨山影。
class InkWallpaper extends StatelessWidget {
  const InkWallpaper({super.key});

  @override
  Widget build(BuildContext context) {
    return const SizedBox.expand(
      child: CustomPaint(painter: _InkWallPainter()),
    );
  }
}

class _InkWallPainter extends CustomPainter {
  const _InkWallPainter();

  @override
  void paint(Canvas canvas, Size size) {
    final rect = Offset.zero & size;
    canvas.drawRect(
      rect,
      Paint()
        ..shader = const LinearGradient(
          begin: Alignment.topLeft,
          end: Alignment.bottomRight,
          colors: [Color(0xFFF8FAFE), Color(0xFFE9EFF8), Color(0xFFF7F1F4)],
        ).createShader(rect),
    );

    _blob(canvas, Offset(size.width * 0.15, size.height * 0.12),
        size.width * 0.55, const Color(0x338FB6E8));
    _blob(canvas, Offset(size.width * 0.92, size.height * 0.28),
        size.width * 0.45, const Color(0x22F0C9D8));
    _blob(canvas, Offset(size.width * 0.5, size.height * 0.95),
        size.width * 0.75, const Color(0x1A8FA8C8));

    // 底部淡墨山影（渐变模拟柔边，不用 MaskFilter，省性能）
    final mountainRect = Rect.fromLTRB(0, size.height * 0.6, size.width, size.height);
    final mountain = Path()
      ..moveTo(0, size.height * 0.72)
      ..quadraticBezierTo(size.width * 0.22, size.height * 0.64,
          size.width * 0.45, size.height * 0.72)
      ..quadraticBezierTo(size.width * 0.72, size.height * 0.8,
          size.width, size.height * 0.7)
      ..lineTo(size.width, size.height)
      ..lineTo(0, size.height)
      ..close();
    canvas.drawPath(
      mountain,
      Paint()
        ..shader = const LinearGradient(
          begin: Alignment.topCenter,
          end: Alignment.bottomCenter,
          colors: [Color(0x0A000000), Color(0x1A000000)],
        ).createShader(mountainRect),
    );
  }

  void _blob(Canvas canvas, Offset center, double radius, Color color) {
    // 径向渐变当模糊圆，比 MaskFilter.blur 便宜很多
    final rect = Rect.fromCircle(center: center, radius: radius);
    canvas.drawRect(
      rect,
      Paint()
        ..shader = RadialGradient(
          colors: [color, color.withValues(alpha: 0.0)],
          stops: const [0.0, 1.0],
        ).createShader(rect),
    );
  }

  @override
  bool shouldRepaint(covariant CustomPainter oldDelegate) => false;
}

/// 编辑态微抖，像 iOS 长按后的图标。
class Jiggle extends StatelessWidget {
  const Jiggle({
    super.key,
    required this.animation,
    required this.seed,
    required this.child,
  });

  final Animation<double> animation;
  final int seed;
  final Widget child;

  @override
  Widget build(BuildContext context) {
    return AnimatedBuilder(
      animation: animation,
      builder: (context, child) {
        final angle = sin(animation.value * 2 * pi + seed * 1.7) * 0.012;
        return Transform.rotate(angle: angle, child: child);
      },
      child: child,
    );
  }
}
