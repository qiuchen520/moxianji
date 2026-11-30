import 'dart:async';
import 'dart:io';

import 'package:flutter/material.dart';

import 'image_utils.dart';
import 'store.dart';
import 'theme.dart';
import 'widgets/common.dart';

typedef OpenApp = void Function(String app, {String? arg});

/// 桌面：小手机的第一屏。
class DesktopScreen extends StatefulWidget {
  const DesktopScreen({super.key, required this.onOpen});

  final OpenApp onOpen;

  @override
  State<DesktopScreen> createState() => _DesktopScreenState();
}

class _DesktopScreenState extends State<DesktopScreen> {
  final AppStore _store = AppStore.instance;

  Future<void> _pickPhoto() async {
    final path = await pickImagePath();
    if (path == null) return;
    await _store.addPhoto(path);
    if (mounted) {
      ScaffoldMessenger.of(context).showSnackBar(
        const SnackBar(
          content: Text('已放进图片位'),
          behavior: SnackBarBehavior.floating,
          duration: Duration(milliseconds: 1200),
        ),
      );
    }
  }

  @override
  Widget build(BuildContext context) {
    return AnimatedBuilder(
      animation: _store,
      builder: (context, _) {
        final photos = _store.photos.take(3).toList();
        return Column(
          children: [
            SimStatusBar(onRightTap: () => widget.onOpen('settings')),
            Expanded(
              child: SingleChildScrollView(
                padding: const EdgeInsets.fromLTRB(20, 6, 20, 8),
                child: Column(
                  crossAxisAlignment: CrossAxisAlignment.stretch,
                  children: [
                    const _DesktopHeader(),
                    const SizedBox(height: 16),
                    _PersonalCard(
                      name: _store.userName,
                      onTap: () => widget.onOpen('settings'),
                    ),
                    const SizedBox(height: 14),
                    _PhotoWidget(
                      photos: photos,
                      onPick: _pickPhoto,
                      onOpenAlbum: () => widget.onOpen('album'),
                    ),
                    const SizedBox(height: 22),
                    _AppGrid(
                      onOpen: (app) => widget.onOpen(app),
                    ),
                    const SizedBox(height: 14),
                    const _PageDots(),
                    const SizedBox(height: 10),
                  ],
                ),
              ),
            ),
            Padding(
              padding: const EdgeInsets.fromLTRB(16, 4, 16, 10),
              child: _Dock(onOpen: (app) => widget.onOpen(app)),
            ),
          ],
        );
      },
    );
  }
}

class _DesktopHeader extends StatelessWidget {
  const _DesktopHeader();

  @override
  Widget build(BuildContext context) {
    return Row(
      crossAxisAlignment: CrossAxisAlignment.end,
      children: [
        const Text(
          '墨线机',
          style: TextStyle(
            fontSize: 26,
            fontWeight: FontWeight.w700,
            letterSpacing: 2,
            color: inkInk,
          ),
        ),
        const SizedBox(width: 10),
        const Padding(
          padding: EdgeInsets.only(bottom: 4),
          child: Text(
            '一线墨，一屏山水',
            style: TextStyle(fontSize: 11.5, color: inkMuted),
          ),
        ),
        const Spacer(),
        _LiveClock(),
      ],
    );
  }
}

class _LiveClock extends StatefulWidget {
  const _LiveClock({super.key});

  @override
  State<_LiveClock> createState() => _LiveClockState();
}

class _LiveClockState extends State<_LiveClock> {
  Timer? _timer;
  DateTime _now = DateTime.now();

  @override
  void initState() {
    super.initState();
    _timer = Timer.periodic(const Duration(seconds: 20), (_) {
      if (mounted) setState(() => _now = DateTime.now());
    });
  }

  @override
  void dispose() {
    _timer?.cancel();
    super.dispose();
  }

  @override
  Widget build(BuildContext context) {
    return Column(
      crossAxisAlignment: CrossAxisAlignment.end,
      children: [
        Text(
          '${two(_now.hour)}:${two(_now.minute)}',
          style: const TextStyle(
            fontSize: 24,
            fontWeight: FontWeight.w600,
            color: inkInk,
            letterSpacing: 1,
          ),
        ),
        Text(
          '${_now.month}月${_now.day}日 ${weekdayName(_now)}',
          style: const TextStyle(fontSize: 10.5, color: inkMuted),
        ),
      ],
    );
  }
}

class _PersonalCard extends StatelessWidget {
  const _PersonalCard({required this.name, required this.onTap});

  final String name;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return InkCard(
      onTap: onTap,
      padding: const EdgeInsets.all(18),
      child: Row(
        children: [
          Container(
            width: 58,
            height: 58,
            alignment: Alignment.center,
            decoration: const BoxDecoration(
              shape: BoxShape.circle,
              gradient: LinearGradient(
                colors: [Color(0xFFEDF0F4), Color(0xFFD9DEE6)],
                begin: Alignment.topLeft,
                end: Alignment.bottomRight,
              ),
            ),
            child: Text(
              name.isEmpty ? '墨' : name.characters.first,
              style: const TextStyle(
                fontSize: 23,
                fontWeight: FontWeight.w600,
                color: inkInk,
              ),
            ),
          ),
          const SizedBox(width: 15),
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  name,
                  style: const TextStyle(
                    fontSize: 18,
                    fontWeight: FontWeight.w600,
                    color: inkInk,
                  ),
                ),
                const SizedBox(height: 5),
                const Text(
                  '今天也在写自己的故事',
                  style: TextStyle(fontSize: 12.5, color: inkMuted),
                ),
                const SizedBox(height: 10),
                Row(
                  children: const [
                    _MiniTag('本地存储'),
                    SizedBox(width: 6),
                    _MiniTag('离线可用'),
                  ],
                ),
              ],
            ),
          ),
          const Icon(Icons.chevron_right_rounded, color: inkMuted),
        ],
      ),
    );
  }
}

class _MiniTag extends StatelessWidget {
  const _MiniTag(this.text);

  final String text;

  @override
  Widget build(BuildContext context) {
    return Container(
      padding: const EdgeInsets.symmetric(horizontal: 9, vertical: 4),
      decoration: BoxDecoration(
        color: inkSoft,
        borderRadius: BorderRadius.circular(999),
      ),
      child: Text(
        text,
        style: const TextStyle(fontSize: 10, color: inkMuted),
      ),
    );
  }
}

class _PhotoWidget extends StatelessWidget {
  const _PhotoWidget({
    required this.photos,
    required this.onPick,
    required this.onOpenAlbum,
  });

  final List photos;
  final VoidCallback onPick;
  final VoidCallback onOpenAlbum;

  @override
  Widget build(BuildContext context) {
    return Row(
      children: [
        for (var i = 0; i < 3; i++)
          Expanded(
            child: Padding(
              padding: EdgeInsets.only(right: i == 2 ? 0 : 11),
              child: AspectRatio(
                aspectRatio: 0.92,
                child: i < photos.length && photos[i].path != null
                    ? _FilledSlot(
                        path: photos[i].path as String,
                        onTap: onOpenAlbum,
                      )
                    : _EmptySlot(onTap: onPick),
              ),
            ),
          ),
      ],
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

class _FilledSlot extends StatelessWidget {
  const _FilledSlot({required this.path, required this.onTap});

  final String path;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return GestureDetector(
      onTap: onTap,
      child: ClipRRect(
        borderRadius: BorderRadius.circular(rCard),
        child: Image.file(
          File(path),
          fit: BoxFit.cover,
          width: double.infinity,
          height: double.infinity,
          errorBuilder: (context, error, stack) => Container(
            color: inkSoft,
            alignment: Alignment.center,
            child: const Icon(Icons.broken_image_outlined, color: inkMuted),
          ),
        ),
      ),
    );
  }
}

class _AppGrid extends StatelessWidget {
  const _AppGrid({required this.onOpen});

  final ValueChanged<String> onOpen;

  static const _items = [
    ('chat', Icons.forum_rounded, '砚友'),
    ('characters', Icons.badge_rounded, '墨谱'),
    ('album', Icons.photo_library_rounded, '拾画'),
    ('diary', Icons.menu_book_rounded, '日课'),
    ('settings', Icons.tune_rounded, '机枢'),
  ];

  @override
  Widget build(BuildContext context) {
    return Wrap(
      spacing: 0,
      runSpacing: 16,
      children: [
        for (final item in _items)
          SizedBox(
            width: MediaQuery.sizeOf(context).width / 3 - 14,
            child: _AppIcon(
              icon: item.$2,
              label: item.$3,
              onTap: () => onOpen(item.$1),
            ),
          ),
      ],
    );
  }
}

class _AppIcon extends StatelessWidget {
  const _AppIcon({
    required this.icon,
    required this.label,
    required this.onTap,
  });

  final IconData icon;
  final String label;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return Column(
      children: [
        Material(
          color: Colors.white,
          borderRadius: BorderRadius.circular(rAppIcon + 8),
          child: InkWell(
            borderRadius: BorderRadius.circular(rAppIcon + 8),
            onTap: onTap,
            child: Container(
              width: 56,
              height: 56,
              decoration: BoxDecoration(
                borderRadius: BorderRadius.circular(rAppIcon + 8),
                border: Border.all(color: inkLine),
              ),
              child: Icon(icon, size: 24, color: inkInk),
            ),
          ),
        ),
        const SizedBox(height: 7),
        Text(
          label,
          style: const TextStyle(fontSize: 11.5, color: inkInk),
        ),
      ],
    );
  }
}

class _PageDots extends StatelessWidget {
  const _PageDots();

  @override
  Widget build(BuildContext context) {
    return Row(
      mainAxisAlignment: MainAxisAlignment.center,
      children: [
        for (var i = 0; i < 3; i++)
          Container(
            margin: const EdgeInsets.symmetric(horizontal: 3),
            width: i == 0 ? 6 : 5,
            height: i == 0 ? 6 : 5,
            decoration: BoxDecoration(
              shape: BoxShape.circle,
              color: i == 0 ? inkInk : inkInk.withValues(alpha: 0.18),
            ),
          ),
      ],
    );
  }
}

class _Dock extends StatelessWidget {
  const _Dock({required this.onOpen});

  final ValueChanged<String> onOpen;

  @override
  Widget build(BuildContext context) {
    return Container(
      height: 74,
      padding: const EdgeInsets.symmetric(horizontal: 13),
      decoration: BoxDecoration(
        color: Colors.white,
        borderRadius: BorderRadius.circular(30),
        border: Border.all(color: inkLine),
        boxShadow: const [inkDockShadow],
      ),
      child: Row(
        children: [
          Container(
            width: 36,
            height: 36,
            decoration: BoxDecoration(
              color: inkAccent,
              borderRadius: BorderRadius.circular(12),
            ),
            child: const Icon(Icons.brush_rounded, size: 18, color: Colors.white),
          ),
          const SizedBox(width: 9),
          const Text(
            '墨线机',
            style: TextStyle(
              fontSize: 14,
              fontWeight: FontWeight.w600,
              color: inkInk,
            ),
          ),
          const SizedBox(width: 8),
          Container(width: 1, height: 24, color: inkLine),
          const SizedBox(width: 4),
          Expanded(
            child: Row(
              mainAxisAlignment: MainAxisAlignment.spaceAround,
              children: [
                _DockItem(
                  icon: Icons.forum_rounded,
                  label: '聊天',
                  onTap: () => onOpen('chat'),
                ),
                _DockItem(
                  icon: Icons.photo_library_rounded,
                  label: '相册',
                  onTap: () => onOpen('album'),
                ),
                _DockItem(
                  icon: Icons.menu_book_rounded,
                  label: '日记',
                  onTap: () => onOpen('diary'),
                ),
                _DockItem(
                  icon: Icons.tune_rounded,
                  label: '设置',
                  onTap: () => onOpen('settings'),
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }
}

class _DockItem extends StatelessWidget {
  const _DockItem({
    required this.icon,
    required this.label,
    required this.onTap,
  });

  final IconData icon;
  final String label;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    return InkWell(
      borderRadius: BorderRadius.circular(14),
      onTap: onTap,
      child: Padding(
        padding: const EdgeInsets.symmetric(horizontal: 5, vertical: 5),
        child: Column(
          mainAxisSize: MainAxisSize.min,
          children: [
            Icon(icon, size: 20, color: inkInk),
            const SizedBox(height: 4),
            Text(label, style: const TextStyle(fontSize: 9.5, color: inkMuted)),
          ],
        ),
      ),
    );
  }
}
