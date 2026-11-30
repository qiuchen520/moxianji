import 'dart:convert';

import 'package:hive_flutter/hive_flutter.dart';

/// 模块私有的存储：一个模块一个 Hive Box，数据以 JSON 字符串存，
/// 模块之间不共享 Box，不互相污染。
class ModuleStore {
  ModuleStore(this.boxName);

  final String boxName;
  Box<dynamic>? _box;

  Future<void> open() async {
    if (_box != null) return;
    _box = await Hive.openBox<dynamic>('moxianji_$boxName');
  }

  dynamic readJson(String key) {
    final raw = _box?.get(key);
    if (raw is String) {
      try {
        return jsonDecode(raw);
      } catch (_) {
        return null;
      }
    }
    return null;
  }

  Future<void> writeJson(String key, Object? value) async {
    final box = _box;
    if (box == null) return;
    if (value == null) {
      await box.delete(key);
    } else {
      await box.put(key, jsonEncode(value));
    }
  }

  String? readString(String key) {
    final raw = _box?.get(key);
    return raw is String ? raw : null;
  }

  Future<void> writeString(String key, String value) async {
    await _box?.put(key, value);
  }
}
