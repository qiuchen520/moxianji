import 'dart:convert';
import 'dart:io';

import 'package:flutter/foundation.dart';
import 'package:path_provider/path_provider.dart';
import 'package:shared_preferences/shared_preferences.dart';

import 'models.dart';

/// 全部数据本地存：文字进 SharedPreferences，图片复制到应用私有目录。
class AppStore extends ChangeNotifier {
  AppStore._();
  static final AppStore instance = AppStore._();

  static const _key = 'moxianji_state_v1';

  List<Character> characters = [];
  Map<String, List<ChatMessage>> chats = {};
  List<DiaryEntry> diaries = [];
  List<PhotoItem> photos = [];

  String userName = '旅人';
  String apiBase = 'https://api.deepseek.com/v1';
  String apiKey = '';
  String apiModel = 'deepseek-chat';

  bool loaded = false;
  int _seq = 0;

  String newId(String prefix) {
    _seq += 1;
    return '$prefix${DateTime.now().millisecondsSinceEpoch}$_seq';
  }

  Future<void> load() async {
    final sp = await SharedPreferences.getInstance();
    final raw = sp.getString(_key);
    if (raw != null && raw.isNotEmpty) {
      try {
        final map = jsonDecode(raw) as Map<String, dynamic>;
        userName = map['userName'] as String? ?? userName;
        apiBase = map['apiBase'] as String? ?? apiBase;
        apiKey = map['apiKey'] as String? ?? apiKey;
        apiModel = map['apiModel'] as String? ?? apiModel;
        characters = (map['characters'] as List<dynamic>? ?? [])
            .map((e) => Character.fromJson(e as Map<String, dynamic>))
            .toList();
        diaries = (map['diaries'] as List<dynamic>? ?? [])
            .map((e) => DiaryEntry.fromJson(e as Map<String, dynamic>))
            .toList();
        photos = (map['photos'] as List<dynamic>? ?? [])
            .map((e) => PhotoItem.fromJson(e as Map<String, dynamic>))
            .toList();
        final chatMap = map['chats'] as Map<String, dynamic>? ?? {};
        chatMap.forEach((key, value) {
          chats[key] = (value as List<dynamic>)
              .map((e) => ChatMessage.fromJson(e as Map<String, dynamic>))
              .toList();
        });
      } catch (e) {
        debugPrint('墨线机 读取失败: $e');
      }
    }
    if (characters.isEmpty) _seed();
    loaded = true;
    notifyListeners();
  }

  void _seed() {
    characters = [
      Character(
        id: 'ch_qingchuan',
        name: '青川',
        tagline: '山野画师',
        persona: '说话慢，只讲眼前看到的景，不讲大道理。',
        greeting: '山里的雾还没散。你来得早。',
      ),
      Character(
        id: 'ch_wujiu',
        name: '无咎',
        tagline: '负酒游侠',
        persona: '嘴贫，爱酒，但知道什么时候收住。',
        greeting: '来得正好，坛子刚开。坐。',
      ),
      Character(
        id: 'ch_amo',
        name: '阿墨',
        tagline: '墨池小灵',
        persona: '天真，话短，喜欢问问题。',
        greeting: '你身上有墨的味道。',
      ),
    ];
  }

  Future<void> save() async {
    final sp = await SharedPreferences.getInstance();
    final map = {
      'userName': userName,
      'apiBase': apiBase,
      'apiKey': apiKey,
      'apiModel': apiModel,
      'characters': characters.map((e) => e.toJson()).toList(),
      'chats': chats.map((k, v) => MapEntry(k, v.map((e) => e.toJson()).toList())),
      'diaries': diaries.map((e) => e.toJson()).toList(),
      'photos': photos.map((e) => e.toJson()).toList(),
    };
    await sp.setString(_key, jsonEncode(map));
  }

  List<ChatMessage> messagesOf(String characterId) =>
      chats[characterId] ??= <ChatMessage>[];

  void addMessage(String characterId, ChatMessage message) {
    messagesOf(characterId).add(message);
    save();
    notifyListeners();
  }

  void notify() => notifyListeners();

  /// 把相册选出来的临时图片复制进应用目录，避免系统清缓存后丢图。
  Future<String> importImage(String sourcePath) async {
    final dir = await getApplicationDocumentsDirectory();
    final folder = Directory('${dir.path}/photos');
    if (!await folder.exists()) await folder.create(recursive: true);
    final ext = sourcePath.contains('.')
        ? sourcePath.substring(sourcePath.lastIndexOf('.'))
        : '.jpg';
    final target = '${folder.path}/${newId('img')}$ext';
    await File(sourcePath).copy(target);
    return target;
  }

  Future<PhotoItem> addPhoto(String sourcePath, {String note = ''}) async {
    final path = await importImage(sourcePath);
    final photo = PhotoItem(
      id: newId('ph'),
      path: path,
      note: note,
      at: DateTime.now().millisecondsSinceEpoch,
    );
    photos.insert(0, photo);
    await save();
    notifyListeners();
    return photo;
  }

  Future<void> removePhoto(String id) async {
    final i = photos.indexWhere((p) => p.id == id);
    if (i < 0) return;
    final photo = photos.removeAt(i);
    try {
      final f = File(photo.path);
      if (await f.exists()) await f.delete();
    } catch (_) {}
    await save();
    notifyListeners();
  }

  Future<void> upsertDiary(DiaryEntry entry) async {
    final i = diaries.indexWhere((d) => d.id == entry.id);
    if (i >= 0) {
      diaries[i] = entry;
    } else {
      diaries.insert(0, entry);
    }
    diaries.sort((a, b) => b.date.compareTo(a.date));
    await save();
    notifyListeners();
  }

  Future<void> removeDiary(String id) async {
    diaries.removeWhere((d) => d.id == id);
    await save();
    notifyListeners();
  }

  Future<void> upsertCharacter(Character character) async {
    final i = characters.indexWhere((c) => c.id == character.id);
    if (i >= 0) {
      characters[i] = character;
    } else {
      characters.add(character);
      chats[character.id] = <ChatMessage>[];
    }
    await save();
    notifyListeners();
  }

  Future<void> removeCharacter(String id) async {
    characters.removeWhere((c) => c.id == id);
    chats.remove(id);
    await save();
    notifyListeners();
  }

  Future<void> setSettings({
    required String name,
    required String base,
    required String key,
    required String model,
  }) async {
    userName = name;
    apiBase = base;
    apiKey = key;
    apiModel = model;
    await save();
    notifyListeners();
  }

  Future<void> clearAll() async {
    characters = [];
    chats = {};
    diaries = [];
    photos = [];
    _seed();
    await save();
    notifyListeners();
  }
}
