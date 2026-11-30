import 'package:flutter/material.dart';

import '../../theme.dart';

/// 个人卡：自己画的圆滑样式，不用参考二内置的 mySpace。
class PersonalCard extends StatelessWidget {
  const PersonalCard({super.key});

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.all(20),
      decoration: BoxDecoration(
        color: Colors.white,
        borderRadius: BorderRadius.circular(30),
        border: Border.all(color: inkLine),
        boxShadow: const [
          BoxShadow(
            color: Color(0x0D000000),
            blurRadius: 24,
            offset: Offset(0, 10),
          ),
        ],
      ),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Row(
            children: [
              Container(
                width: 64,
                height: 64,
                alignment: Alignment.center,
                decoration: const BoxDecoration(
                  shape: BoxShape.circle,
                  gradient: LinearGradient(
                    colors: [Color(0xFFECEFF3), Color(0xFFD6DBE2)],
                    begin: Alignment.topLeft,
                    end: Alignment.bottomRight,
                  ),
                ),
                child: const Text(
                  '墨',
                  style: TextStyle(
                    fontSize: 26,
                    fontWeight: FontWeight.w600,
                    color: inkInk,
                  ),
                ),
              ),
              const SizedBox(width: 16),
              const Expanded(
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.start,
                  children: [
                    Text(
                      '墨小线',
                      style: TextStyle(
                        fontSize: 19,
                        fontWeight: FontWeight.w600,
                        color: inkInk,
                      ),
                    ),
                    SizedBox(height: 6),
                    Text(
                      '今天也在写自己的故事',
                      style: TextStyle(fontSize: 13, color: inkMuted),
                    ),
                  ],
                ),
              ),
              const Icon(Icons.chevron_right_rounded, color: inkMuted),
            ],
          ),
          const SizedBox(height: 18),
          const Row(
            children: [
              _Tag(text: '本地存储'),
              SizedBox(width: 8),
              _Tag(text: '离线可用'),
            ],
          ),
        ],
      ),
    );
  }
}

class _Tag extends StatelessWidget {
  const _Tag({required this.text});

  final String text;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 12, vertical: 6),
      decoration: BoxDecoration(
        color: inkBg,
        borderRadius: BorderRadius.circular(999),
        border: Border.all(color: inkLine),
      ),
      child: Text(
        text,
        style: const TextStyle(fontSize: 11.5, color: inkMuted),
      ),
    );
  }
}
