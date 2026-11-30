import 'dart:io';

import 'package:flutter/material.dart';

import '../image_utils.dart';
import '../models.dart';
import '../store.dart';
import '../theme.dart';
import '../widgets/common.dart';

/// 拾画：相册。
class AlbumApp extends StatelessWidget {
  const AlbumApp({super.key, required this.onBack});

  final VoidCallback onBack;

  Future<void> _add(BuildContext context) async {
    final path = await pickImagePath();
    if (path == null) return;
    await AppStore.instance.addPhoto(path);
  }

  @override
  Widget build(BuildContext context) {
    final store = AppStore.instance;
    return AnimatedBuilder(
      animation: store,
      builder: (context, _) => AppPage(
        title: '拾画',
        onBack: onBack,
        action: RoundTapButton(
          icon: Icons.add_photo_alternate_rounded,
          onTap: () => _add(context),
        ),
        child: store.photos.isEmpty
            ? const EmptyHint(text: '还没有画。点右上角从相册挑一张')
            : GridView.builder(
                padding: const EdgeInsets.fromLTRB(16, 6, 16, 24),
                gridDelegate:
                    const SliverGridDelegateWithFixedCrossAxisCount(
                  crossAxisCount: 3,
                  mainAxisSpacing: 10,
                  crossAxisSpacing: 10,
                  childAspectRatio: 0.86,
                ),
                itemCount: store.photos.length,
                itemBuilder: (context, index) {
                  final photo = store.photos[index];
                  return GestureDetector(
                    onTap: () => Navigator.of(context).push(
                      MaterialPageRoute<void>(
                        builder: (_) => PhotoDetail(photo: photo),
                      ),
                    ),
                    child: ClipRRect(
                      borderRadius: BorderRadius.circular(18),
                      child: Image.file(
                        File(photo.path),
                        fit: BoxFit.cover,
                        errorBuilder: (context, error, stack) => Container(
                          color: inkSoft,
                          alignment: Alignment.center,
                          child: const Icon(
                            Icons.broken_image_outlined,
                            color: inkMuted,
                          ),
                        ),
                      ),
                    ),
                  );
                },
              ),
      ),
    );
  }
}

class PhotoDetail extends StatefulWidget {
  const PhotoDetail({super.key, required this.photo});

  final PhotoItem photo;

  @override
  State<PhotoDetail> createState() => _PhotoDetailState();
}

class _PhotoDetailState extends State<PhotoDetail> {
  late final TextEditingController _note;

  @override
  void initState() {
    super.initState();
    _note = TextEditingController(text: widget.photo.note);
  }

  @override
  void dispose() {
    _note.dispose();
    super.dispose();
  }

  Future<void> _saveNote() async {
    widget.photo.note = _note.text.trim();
    await AppStore.instance.save();
    if (mounted) Navigator.of(context).pop();
  }

  Future<void> _delete() async {
    await AppStore.instance.removePhoto(widget.photo.id);
    if (mounted) Navigator.of(context).pop();
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      backgroundColor: inkBg,
      body: SafeArea(
        child: Column(
          children: [
            Padding(
              padding: const EdgeInsets.fromLTRB(14, 10, 14, 4),
              child: Row(
                children: [
                  RoundTapButton(
                    icon: Icons.arrow_back_ios_new_rounded,
                    onTap: () => Navigator.of(context).pop(),
                  ),
                  const SizedBox(width: 10),
                  const Text(
                    '这一张',
                    style: TextStyle(
                      fontSize: 17,
                      fontWeight: FontWeight.w600,
                      color: inkInk,
                    ),
                  ),
                  const Spacer(),
                  RoundTapButton(
                    icon: Icons.delete_outline_rounded,
                    onTap: _delete,
                  ),
                ],
              ),
            ),
            Expanded(
              child: SingleChildScrollView(
                padding: const EdgeInsets.fromLTRB(16, 8, 16, 20),
                child: Column(
                  children: [
                    ClipRRect(
                      borderRadius: BorderRadius.circular(24),
                      child: Image.file(File(widget.photo.path)),
                    ),
                    const SizedBox(height: 14),
                    Container(
                      padding: const EdgeInsets.symmetric(
                        horizontal: 14,
                        vertical: 4,
                      ),
                      decoration: BoxDecoration(
                        color: Colors.white,
                        borderRadius: BorderRadius.circular(18),
                        border: Border.all(color: inkLine),
                      ),
                      child: TextField(
                        controller: _note,
                        minLines: 1,
                        maxLines: 3,
                        decoration: const InputDecoration(
                          hintText: '写一句落款',
                          hintStyle: TextStyle(fontSize: 13, color: inkMuted),
                          border: InputBorder.none,
                        ),
                        style: const TextStyle(fontSize: 13.5, color: inkInk),
                      ),
                    ),
                    const SizedBox(height: 12),
                    SizedBox(
                      width: double.infinity,
                      child: FilledButton(
                        onPressed: _saveNote,
                        style: FilledButton.styleFrom(
                          backgroundColor: inkAccent,
                          padding: const EdgeInsets.symmetric(vertical: 14),
                          shape: RoundedRectangleBorder(
                            borderRadius: BorderRadius.circular(18),
                          ),
                        ),
                        child: const Text('收好'),
                      ),
                    ),
                  ],
                ),
              ),
            ),
          ],
        ),
      ),
    );
  }
}
