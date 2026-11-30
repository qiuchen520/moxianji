import 'package:image_picker/image_picker.dart';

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
