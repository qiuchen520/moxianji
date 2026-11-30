import 'dart:io';

import 'package:flutter/material.dart';

import '../../theme.dart';

/// 图片位：白底圆角 + 加号，点一下从相册选图。
class PhotoSlot extends StatelessWidget {
  const PhotoSlot({super.key, this.path, required this.onTap});

  final String? path;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return AspectRatio(
      aspectRatio: 0.88,
      child: Material(
        color: Colors.white,
        borderRadius: BorderRadius.circular(inkRadius),
        child: InkWell(
          borderRadius: BorderRadius.circular(inkRadius),
          onTap: onTap,
          child: Ink(
            decoration: BoxDecoration(
              borderRadius: BorderRadius.circular(inkRadius),
              border: Border.all(color: inkLine),
            ),
            child: ClipRRect(
              borderRadius: BorderRadius.circular(inkRadius),
              child: path == null
                  ? const Center(
                      child: Icon(
                        Icons.add_rounded,
                        size: 26,
                        color: inkMuted,
                      ),
                    )
                  : Image.file(
                      File(path!),
                      fit: BoxFit.cover,
                      width: double.infinity,
                      height: double.infinity,
                    ),
            ),
          ),
        ),
      ),
    );
  }
}
