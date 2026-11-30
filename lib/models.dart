class Character {
  Character({
    required this.id,
    required this.name,
    this.tagline = '',
    this.persona = '',
    this.greeting = '',
    this.avatar,
  });

  final String id;
  String name;
  String tagline;
  String persona;
  String greeting;
  String? avatar;

  Map<String, dynamic> toJson() => {
        'id': id,
        'name': name,
        'tagline': tagline,
        'persona': persona,
        'greeting': greeting,
        'avatar': avatar,
      };

  factory Character.fromJson(Map<String, dynamic> json) => Character(
        id: json['id'] as String,
        name: json['name'] as String? ?? '无名',
        tagline: json['tagline'] as String? ?? '',
        persona: json['persona'] as String? ?? '',
        greeting: json['greeting'] as String? ?? '',
        avatar: json['avatar'] as String?,
      );
}

class ChatMessage {
  ChatMessage({required this.role, required this.text, required this.at});

  final String role; // user / assistant
  String text;
  final int at;

  Map<String, dynamic> toJson() => {'role': role, 'text': text, 'at': at};

  factory ChatMessage.fromJson(Map<String, dynamic> json) => ChatMessage(
        role: json['role'] as String? ?? 'assistant',
        text: json['text'] as String? ?? '',
        at: json['at'] as int? ?? 0,
      );
}

class DiaryEntry {
  DiaryEntry({
    required this.id,
    required this.date,
    this.title = '',
    this.body = '',
  });

  final String id;
  final String date; // yyyy-MM-dd
  String title;
  String body;

  Map<String, dynamic> toJson() =>
      {'id': id, 'date': date, 'title': title, 'body': body};

  factory DiaryEntry.fromJson(Map<String, dynamic> json) => DiaryEntry(
        id: json['id'] as String,
        date: json['date'] as String,
        title: json['title'] as String? ?? '',
        body: json['body'] as String? ?? '',
      );
}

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
