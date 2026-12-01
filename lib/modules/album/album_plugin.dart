import 'dart:io';

import 'package:flutter/material.dart';

import '../../core/app_mode.dart';
import '../../core/image_utils.dart';
import '../../core/plugin.dart';
import '../../core/storage.dart';
import '../../core/widgets/common.dart';
import '../../theme.dart';

/// 拾画自己的模型，不放到内核里。
class PhotoItem {
  PhotoItem({required this.id, required this.path, this.note = '', this.at = 0});

  final String id;
  String path;
  String note;
  int at;

  Map<String, dynamic> toJson() =>
      {'id': id, 'path': path, 'note': note, 'at': at};

  factory PhotoItem.fromJson(Map<String, dynamic> json) => PhotoItem(
        id: json['id'] as String,
        path: json['path'] as String,
        note: json['note'] as String? ?? '',
        at: json['at'] as int? ?? 0,
      );
}

/// 拾画：相册。图片只在自己 Box（moxianji_album）里；桌面小组件由这个模块提供。
class AlbumPlugin extends MoXianPlugin {
  final ModuleStore _store = ModuleStore('album');
  final List<PhotoItem> _photos = <PhotoItem>[];

  @override
  String get id => 'album';

  @override
  String get version => '0.2.0';

  @override
  String name(AppMode mode) => mode == AppMode.modern ? '相册' : '拾画';

  @override
  IconData icon(AppMode mode) => mode == AppMode.modern
      ? Icons.photo_library_rounded
      : Icons.photo_outlined;

  @override
  bool get showInDock => true;

  List<PhotoItem> get photos => List<PhotoItem>.unmodifiable(_photos);

  @override
  Future<void> init() async {
    await _store.open();
    final raw = _store.readJson('list');
    if (raw is List) {
      for (final item in raw) {
        if (item is Map) {
          _photos.add(PhotoItem.fromJson(Map<String, dynamic>.from(item)));
        }
      }
    }
    notifyListeners();
  }

  Future<void> _persist() => _store.writeJson(
        'list',
        _photos.map((p) => p.toJson()).toList(),
      );

  Future<void> addFromPicker() async {
    final picked = await pickImagePath();
    if (picked == null) return;
    final local = await copyIntoAppDir(picked, 'ph');
    _photos.insert(
      0,
      PhotoItem(
        id: 'ph${DateTime.now().millisecondsSinceEpoch}',
        path: local,
        at: DateTime.now().millisecondsSinceEpoch,
      ),
    );
    await _persist();
    notifyListeners();
  }

  Future<void> remove(String id) async {
    final index = _photos.indexWhere((p) => p.id == id);
    if (index < 0) return;
    final photo = _photos.removeAt(index);
    try {
      final file = File(photo.path);
      if (await file.exists()) await file.delete();
    } catch (_) {
      // 删不掉就留着，不影响列表
    }
    await _persist();
    notifyListeners();
  }

  Future<void> updateNote(String id, String note) async {
    final index = _photos.indexWhere((p) => p.id == id);
    if (index < 0) return;
    _photos[index].note = note;
    await _persist();
    notifyListeners();
  }

  @override
  Future<void> reset() async {
    _photos.clear();
    await _persist();
    notifyListeners();
  }

  @override
  Widget? buildWidget(PluginHost host) => _PhotoWidget(plugin: this, host: host);

  @override
  Widget? buildUI(PluginHost host) => _AlbumPage(plugin: this, host: host);
}

class _PhotoWidget extends StatelessWidget {
  const _PhotoWidget({required this.plugin, required this.host});

  final AlbumPlugin plugin;
  final PluginHost host;

  @override
  Widget build(BuildContext context) {
    final photos = plugin.photos;
    if (photos.isEmpty) {
      return GestureDetector(
        onTap: () => plugin.addFromPicker(),
        child: Container(
          decoration: BoxDecoration(
            color: Colors.white.withValues(alpha: 0.35),
            borderRadius: BorderRadius.circular(20),
          ),
          alignment: Alignment.center,
          child: const Column(
            mainAxisSize: MainAxisSize.min,
            children: [
              Icon(Icons.add_photo_alternate_outlined,
                  size: 26, color: inkMuted),
              SizedBox(height: 6),
              Text('添一张',
                  style: TextStyle(fontSize: 11, color: inkMuted)),
            ],
          ),
        ),
      );
    }
    if (photos.length == 1) {
      return GestureDetector(
        onTap: () => host.open('album'),
        child: ClipRRect(
          borderRadius: BorderRadius.circular(20),
          child: Image.file(
            File(photos.first.path),
            fit: BoxFit.cover,
            width: double.infinity,
            height: double.infinity,
            errorBuilder: (context, error, stack) =>
                const Center(child: Icon(Icons.broken_image_outlined)),
          ),
        ),
      );
    }
    final shown = photos.take(4).toList();
    return GestureDetector(
      onTap: () => host.open('album'),
      child: ClipRRect(
        borderRadius: BorderRadius.circular(20),
        child: GridView.count(
          physics: const NeverScrollableScrollPhysics(),
          crossAxisCount: 2,
          mainAxisSpacing: 3,
          crossAxisSpacing: 3,
          children: [
            for (final photo in shown)
              Image.file(
                File(photo.path),
                fit: BoxFit.cover,
                errorBuilder: (context, error, stack) => Container(
                  color: inkSoft,
                  child: const Icon(Icons.broken_image_outlined,
                      size: 18, color: inkMuted),
                ),
              ),
          ],
        ),
      ),
    );
  }
}

class _EmptySlot extends StatelessWidget {
  const _EmptySlot({required this.onTap});

  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return Material(
      color: Colors.white,
      borderRadius: BorderRadius.circular(rCard),
      child: InkWell(
        borderRadius: BorderRadius.circular(rCard),
        onTap: onTap,
        child: Ink(
          decoration: BoxDecoration(
            borderRadius: BorderRadius.circular(rCard),
            border: Border.all(color: inkLine),
          ),
          child: const Center(
            child: Icon(Icons.add_rounded, size: 26, color: inkMuted),
          ),
        ),
      ),
    );
  }
}

class _AlbumPage extends StatelessWidget {
  const _AlbumPage({required this.plugin, required this.host});

  final AlbumPlugin plugin;
  final PluginHost host;

  @override
  Widget build(BuildContext context) {
    return AnimatedBuilder(
      animation: plugin,
      builder: (context, _) => AppPage(
        title: plugin.name(host.mode),
        onBack: host.back,
        action: RoundTapButton(
          icon: Icons.add_photo_alternate_rounded,
          onTap: () => plugin.addFromPicker(),
        ),
        child: plugin.photos.isEmpty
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
                itemCount: plugin.photos.length,
                itemBuilder: (context, index) {
                  final photo = plugin.photos[index];
                  return GestureDetector(
                    onTap: () => Navigator.of(context).push(
                      MaterialPageRoute<void>(
                        builder: (_) => _PhotoDetail(plugin: plugin, photo: photo),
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

class _PhotoDetail extends StatefulWidget {
  const _PhotoDetail({required this.plugin, required this.photo});

  final AlbumPlugin plugin;
  final PhotoItem photo;

  @override
  State<_PhotoDetail> createState() => _PhotoDetailState();
}

class _PhotoDetailState extends State<_PhotoDetail> {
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
                    onTap: () async {
                      await widget.plugin.remove(widget.photo.id);
                      if (context.mounted) Navigator.of(context).pop();
                    },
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
                        onPressed: () async {
                          await widget.plugin
                              .updateNote(widget.photo.id, _note.text.trim());
                          if (context.mounted) Navigator.of(context).pop();
                        },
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
