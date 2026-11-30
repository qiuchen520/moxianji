import 'package:flutter/material.dart';

import '../../theme.dart';

/// 底部 dock：应用名 + 四个入口。
class AppDock extends StatelessWidget {
  const AppDock({super.key});

  @override
  Widget build(BuildContext context) {
    return Container(
      height: 76,
      padding: const EdgeInsets.symmetric(horizontal: 14),
      decoration: BoxDecoration(
        color: Colors.white,
        borderRadius: BorderRadius.circular(30),
        border: Border.all(color: inkLine),
        boxShadow: const [
          BoxShadow(
            color: Color(0x14000000),
            blurRadius: 24,
            offset: Offset(0, 12),
          ),
        ],
      ),
      child: Row(
        children: [
          Container(
            width: 38,
            height: 38,
            decoration: BoxDecoration(
              color: inkAccent,
              borderRadius: BorderRadius.circular(13),
            ),
            child: const Icon(Icons.brush_rounded, size: 19, color: Colors.white),
          ),
          const SizedBox(width: 9),
          const Text(
            '墨线机',
            style: TextStyle(
              fontSize: 14.5,
              fontWeight: FontWeight.w600,
              color: inkInk,
            ),
          ),
          const SizedBox(width: 8),
          Container(width: 1, height: 26, color: inkLine),
          const SizedBox(width: 4),
          const Expanded(
            child: Row(
              mainAxisAlignment: MainAxisAlignment.spaceAround,
              children: [
                _DockItem(icon: Icons.chat_bubble_outline_rounded, label: '聊天'),
                _DockItem(icon: Icons.face_retouching_natural, label: '角色'),
                _DockItem(icon: Icons.menu_book_outlined, label: '日记'),
                _DockItem(icon: Icons.photo_outlined, label: '相册'),
              ],
            ),
          ),
        ],
      ),
    );
  }
}

class _DockItem extends StatelessWidget {
  const _DockItem({required this.icon, required this.label});

  final IconData icon;
  final String label;

  @override
  Widget build(BuildContext context) {
    return InkWell(
      borderRadius: BorderRadius.circular(14),
      onTap: () => ScaffoldMessenger.of(context).showSnackBar(
        SnackBar(
          content: Text('$label 下个版本接入'),
          behavior: SnackBarBehavior.floating,
          duration: const Duration(milliseconds: 1200),
        ),
      ),
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 6, vertical: 6),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Icon(icon, size: 21, color: inkInk),
            const SizedBox(height: 4),
            Text(
              label,
              style: const TextStyle(fontSize: 10, color: inkMuted),
            ),
          ],
        ),
      ),
    );
  }
}
