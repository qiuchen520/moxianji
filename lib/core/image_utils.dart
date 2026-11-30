import 'dart:io';

import 'package:image_picker/image_picker.dart';
import 'package:path_provider/path_provider.dart';

/// 从系统相册挑一张图，返回临时路径。
Future<String?> pickImagePath() async {
  final picker = ImagePicker();
  final picked = await picker.pickImage(
    source: ImageSource.gallery,
    maxWidth: 1600,
    imageQuality: 88,
  );
  return picked?.path;
}

/// 把相册临时图片复制进应用私有目录，避免系统清缓存后丢图。
Future<String> copyIntoAppDir(String sourcePath, String prefix) async {
  final dir = await getApplicationDocumentsDirectory();
  final folder = Directory('${dir.path}/photos');
  if (!await folder.exists()) await folder.create(recursive: true);
  final ext = sourcePath.contains('.')
      ? sourcePath.substring(sourcePath.lastIndexOf('.'))
      : '.jpg';
  final target = '${folder.path}/$prefix${DateTime.now().millisecondsSinceEpoch}$ext';
  await File(sourcePath).copy(target);
  return target;
}
