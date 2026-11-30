import 'models.dart';

/// 内核给别的模块用的人物只读视图（聊天要读名字和人设，但不能改别人的卡）。
class CharacterBrief {
  const CharacterBrief({
    required this.id,
    required this.name,
    required this.tagline,
    required this.persona,
    required this.greeting,
  });

  final String id;
  final String name;
  final String tagline;
  final String persona;
  final String greeting;

  factory CharacterBrief.of(Character c) => CharacterBrief(
        id: c.id,
        name: c.name,
        tagline: c.tagline,
        persona: c.persona,
        greeting: c.greeting,
      );
}

/// 人物卡模块对外提供的服务契约。
abstract class CharactersService {
  List<CharacterBrief> get allCharacters;
  CharacterBrief? find(String id);
}
