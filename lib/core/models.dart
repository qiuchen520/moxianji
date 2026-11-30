/// 内核共享的契约模型。模块自己的模型放在各自目录里。
class Character {
  Character({
    required this.id,
    required this.name,
    this.tagline = '',
    this.persona = '',
    this.greeting = '',
  });

  final String id;
  String name;
  String tagline;
  String persona;
  String greeting;

  Map<String, dynamic> toJson() => {
        'id': id,
        'name': name,
        'tagline': tagline,
        'persona': persona,
        'greeting': greeting,
      };

  factory Character.fromJson(Map<String, dynamic> json) => Character(
        id: json['id'] as String,
        name: json['name'] as String? ?? '无名',
        tagline: json['tagline'] as String? ?? '',
        persona: json['persona'] as String? ?? '',
        greeting: json['greeting'] as String? ?? '',
      );
}

class ChatMessage {
  ChatMessage({required this.role, required this.text, required this.at});

  final String role;
  String text;
  final int at;

  Map<String, dynamic> toJson() => {'role': role, 'text': text, 'at': at};

  factory ChatMessage.fromJson(Map<String, dynamic> json) => ChatMessage(
        role: json['role'] as String? ?? 'assistant',
        text: json['text'] as String? ?? '',
        at: json['at'] as int? ?? 0,
      );
}
