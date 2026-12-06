package dev.ink.moxianji

import dev.ink.moxianji.domain.KvCodec
import androidx.compose.runtime.setValue

import androidx.compose.runtime.getValue

import androidx.compose.runtime.mutableStateOf

import androidx.compose.runtime.mutableStateListOf

/**
 * 酒馆（SillyTavern）级数据模型，字段对齐 Character Card V2：
 * name / description / personality / scenario / first_mes / mes_example /
 * system_prompt / post_history_instructions / alternate_greetings / tags。
 * 另外补上本机的头像（emoji+配色）与每角色模型覆盖。
 */
data class CharacterCard(
    val id: String,
    val name: String,
    val avatar: String = "",            // 旧字段：表情头像（已不用）
    val avatarColor: String = "2F63C8", // 头像底色（hex）
    val avatarImage: String = "",       // 上传的头像图片路径（空 = 用首字）
    val bgImage: String = "",           // 这个角色聊天页的自定义背景图（空 = 默认）
    val rpScene: String = "",           // "" = 跟随全局；offline / online
    val rpSetting: String = "",         // 这个角色专属的场景设定
    val description: String = "",       // 人设
    val personality: String = "",
    val scenario: String = "",
    val firstMes: String = "",
    val mesExample: String = "",
    val systemPrompt: String = "",
    val postHistory: String = "",
    val alternateGreetings: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val model: String = "",             // 空 = 用全局模型
    val lorebookId: String = "",        // 关联世界书
    val presetId: String = "",          // 关联预设
    val memory: String = "",            // 长期记忆摘要（由聊天记录总结而来）
    val builtin: Boolean = false,
)

/** 玩家自己的「皮」：换一个身份去和角色聊。 */
data class Persona(
    val id: String,
    val name: String,
    val desc: String = "",
    val avatarImage: String = "",
)

/** 群聊：多个角色同一个房间。 */
data class GroupChat(
    val id: String,
    val name: String,
    val memberIds: List<String>,
    val greeting: String = "",
    val presetId: String = "",
)

/** 世界书：关键词触发（酒馆的 lorebook / World Info）。 */
data class LoreEntry(
    val id: String,
    val keys: List<String>,
    val content: String,
    val order: Int = 100,
    val enabled: Boolean = true,
    val constant: Boolean = false, // 常驻，不需要关键词命中
    val depth: Int = 0,            // 0 = 末尾；N>0 = 历史倒数第 N 条之前
    val probability: Float = 1f,   // 命中关键词后仍按概率触发（酒馆的 probability）
)

data class Lorebook(
    val id: String,
    val name: String,
    val entries: List<LoreEntry> = emptyList(),
)

/** 预设里的分层提示块（酒馆的 prompt + prompt_order + injection_depth）。 */
data class PromptBlock(
    val id: String,
    val name: String,
    val role: String = "system",
    val content: String = "",
    val depth: Int = 999,
    val order: Int = 0,
    val enabled: Boolean = true,
)

/** 预设：生成参数 + 系统提示。 */
data class Preset(
    val id: String,
    val name: String,
    val temperature: Float = 1.0f,
    val topP: Float = 1.0f,
    val topK: Float = 0f,
    val minP: Float = 0f,
    val maxTokens: Int = 1024,
    val maxContext: Int = 8192,
    val frequencyPenalty: Float = 0f,
    val presencePenalty: Float = 0f,
    val repetitionPenalty: Float = 1f,
    val systemPrompt: String = "",
    val prompts: List<PromptBlock> = emptyList(),
    val builtin: Boolean = false,
)

/** 正则脚本：回复里替换（酒馆的 regex）。 */
data class RegexRule(
    val id: String,
    val name: String,
    val find: String,
    val replace: String,
    val enabled: Boolean = true,
)

/** 酒馆数据存储（本地）。 */
class TavernStore(private val store: LayoutStore) {
    val characters = mutableStateListOf<CharacterCard>()
    val lorebooks = mutableStateListOf<Lorebook>()
    val presets = mutableStateListOf<Preset>()
    val regexes = mutableStateListOf<RegexRule>()
    val groups = mutableStateListOf<GroupChat>()
    val personas = mutableStateListOf<Persona>()
    var currentPersonaId by mutableStateOf(store.get("persona.current") ?: "")
    private var seq = 100

    init {
        seedIfEmpty()
        load()
    }

    private fun nid(prefix: String): String = "$prefix${seq++}"

    private fun seedIfEmpty() {
        characters.add(
            CharacterCard(
                id = "xiaomo",
                name = "小墨",
                avatar = "",
                avatarColor = "2A2E34",
                avatarImage = "res:xiaomo",
                description = "墨线机里的助手。安静、靠谱，会帮用户做桌面组件和小应用。",
                personality = "温和、简洁、少废话",
                firstMes = "我是小墨。想要个组件、小应用，或者随便聊聊，都行。",
                systemPrompt = "你是墨线机里的助手「小墨」，说话温和、简洁，用中文。",
                builtin = true,
                presetId = "default",
            ),
        )
        presets.add(Preset(id = "default", name = "默认", builtin = true))
        presets.add(
            Preset(
                id = "roleplay",
                name = "角色扮演",
                temperature = 1.1f,
                maxTokens = 1024,
                systemPrompt = "你正在扮演 {{char}}，用第一人称和 {{user}} 对话，不要跳出角色。",
            ),
        )
        lorebooks.add(Lorebook(id = "empty", name = "空世界书"))
        regexes.add(RegexRule(id = "strip_tags", name = "去掉控制标记", find = "<[^>]+>", replace = ""))
    }

    // ---------- 编解码 ----------
    private fun splitList(text: String): List<String> =
        if (text.isBlank()) emptyList() else text.split("\u0001").filter { it.isNotBlank() }

    private fun joinList(items: List<String>): String = items.joinToString("\u0001")

    /** 当前使用的玩家身份；没设置就用第一个，再没有就给一个默认「我」。 */
    fun currentPersona(): Persona {
        personas.firstOrNull { it.id == currentPersonaId }?.let { return it }
        personas.firstOrNull()?.let { return it }
        val fallback = Persona("me", "我")
        personas.add(fallback)
        currentPersonaId = fallback.id
        return fallback
    }

    fun setPersona(id: String) {
        currentPersonaId = id
        store.put("persona.current", id)
    }

    fun addPersona(name: String, desc: String, avatarImage: String): Persona {
        val persona = Persona(nid("p"), name, desc, avatarImage)
        personas.add(persona)
        persistPersonas()
        return persona
    }

    fun updatePersona(persona: Persona) {
        val index = personas.indexOfFirst { it.id == persona.id }
        if (index >= 0) {
            personas[index] = persona
            persistPersonas()
        }
    }

    fun removePersona(id: String) {
        personas.removeAll { it.id == id }
        if (currentPersonaId == id) currentPersonaId = personas.firstOrNull()?.id.orEmpty()
        persistPersonas()
    }

    private fun persistPersonas() {
        store.put(
            "persona.items",
            personas.joinToString("\n") {
                listOf(it.id, KvCodec.esc(it.name), KvCodec.esc(it.desc), KvCodec.esc(it.avatarImage)).joinToString("|")
            },
        )
        store.put("persona.current", currentPersonaId)
    }

    private fun loadPersonas() {
        store.get("persona.items")?.lineSequence()?.filter { it.isNotBlank() }?.forEach { line ->
            val f = line.split("|")
            if (f.size >= 2) personas.add(Persona(f[0], KvCodec.unesc(f[1]), KvCodec.unesc(f.getOrElse(2) { "" }), KvCodec.unesc(f.getOrElse(3) { "" })))
        }
        if (personas.isEmpty()) personas.add(Persona("me", "我"))
        currentPersonaId = store.get("persona.current") ?: personas.first().id
    }

    private fun persist() {
        store.put(
            "tavern.characters",
            characters.joinToString("\n") { c ->
                listOf(
                    c.id, KvCodec.esc(c.name), c.avatar, c.avatarColor, KvCodec.esc(c.description),
                    KvCodec.esc(c.personality), KvCodec.esc(c.scenario), KvCodec.esc(c.firstMes), KvCodec.esc(c.mesExample),
                    KvCodec.esc(c.systemPrompt), KvCodec.esc(c.postHistory),
                    KvCodec.esc(joinList(c.alternateGreetings)), KvCodec.esc(joinList(c.tags)),
                    KvCodec.esc(c.model), c.lorebookId, c.presetId, if (c.builtin) "1" else "0",
                    KvCodec.esc(c.memory), KvCodec.esc(c.avatarImage), KvCodec.esc(c.bgImage),
                    c.rpScene, KvCodec.esc(c.rpSetting),
                ).joinToString("|")
            },
        )
        store.put(
            "tavern.lorebooks",
            lorebooks.joinToString("\n") { book ->
                val entries = book.entries.joinToString("\u0002") { e ->
                    listOf(
                        e.id, KvCodec.esc(joinList(e.keys)), KvCodec.esc(e.content),
                        e.order.toString(), if (e.enabled) "1" else "0", if (e.constant) "1" else "0",
                        e.depth.toString(),
                    ).joinToString("|")
                }
                listOf(book.id, KvCodec.esc(book.name), entries).joinToString("|")
            },
        )
        store.put(
            "tavern.presets",
            presets.joinToString("\n") { p ->
                listOf(
                    p.id, KvCodec.esc(p.name), p.temperature.toString(), p.topP.toString(),
                    p.topK.toString(), p.minP.toString(), p.maxTokens.toString(),
                    p.maxContext.toString(), p.frequencyPenalty.toString(),
                    p.presencePenalty.toString(), p.repetitionPenalty.toString(),
                    KvCodec.esc(p.systemPrompt), if (p.builtin) "1" else "0",
                    p.prompts.joinToString("\u0002") { b ->
                        listOf(
                            b.id, KvCodec.esc(b.name), b.role, KvCodec.esc(b.content),
                            b.depth.toString(), b.order.toString(), if (b.enabled) "1" else "0",
                        ).joinToString("\u0001")
                    },
                ).joinToString("|")
            },
        )
        store.put(
            "tavern.groups",
            groups.joinToString("\n") { g ->
                listOf(
                    g.id, KvCodec.esc(g.name), g.memberIds.joinToString(";"), KvCodec.esc(g.greeting), g.presetId,
                ).joinToString("|")
            },
        )
        store.put(
            "tavern.regex",
            regexes.joinToString("\n") { r ->
                listOf(r.id, KvCodec.esc(r.name), KvCodec.esc(r.find), KvCodec.esc(r.replace), if (r.enabled) "1" else "0")
                    .joinToString("|")
            },
        )
    }

    private fun load() {
        loadPersonas()
        store.get("tavern.characters")?.let { raw ->
            characters.clear()
            raw.lineSequence().filter { it.isNotBlank() }.forEach { line ->
                val f = line.split("|")
                if (f.size < 17) return@forEach
                characters.add(
                    CharacterCard(
                        id = f[0], name = KvCodec.unesc(f[1]), avatar = f[2], avatarColor = f[3],
                        description = KvCodec.unesc(f[4]), personality = KvCodec.unesc(f[5]), scenario = KvCodec.unesc(f[6]),
                        firstMes = KvCodec.unesc(f[7]), mesExample = KvCodec.unesc(f[8]), systemPrompt = KvCodec.unesc(f[9]),
                        postHistory = KvCodec.unesc(f[10]),
                        alternateGreetings = splitList(KvCodec.unesc(f[11])).map { KvCodec.unesc(it) },
                        tags = splitList(KvCodec.unesc(f[12])).map { KvCodec.unesc(it) },
                        model = KvCodec.unesc(f[13]), lorebookId = f[14], presetId = f[15], builtin = f[16] == "1",
                        memory = if (f.size > 17) KvCodec.unesc(f[17]) else "",
                        avatarImage = if (f.size > 18) KvCodec.unesc(f[18]) else "",
                        bgImage = if (f.size > 19) KvCodec.unesc(f[19]) else "",
                        rpScene = if (f.size > 20) f[20] else "",
                        rpSetting = if (f.size > 21) KvCodec.unesc(f[21]) else "",
                    ),
                )
            }
            seq = characters.size + presets.size + lorebooks.size + regexes.size + 1
        }
        store.get("tavern.lorebooks")?.let { raw ->
            lorebooks.clear()
            raw.lineSequence().filter { it.isNotBlank() }.forEach { line ->
                val f = line.split("|")
                if (f.size < 2) return@forEach
                val entries = if (f.size >= 3 && f[2].isNotBlank()) {
                    f[2].split("\u0002").mapNotNull { e ->
                        val p = e.split("|")
                        if (p.size < 6) null else LoreEntry(
                            id = p[0],
                            keys = splitList(KvCodec.unesc(p[1])).map { KvCodec.unesc(it) },
                            content = KvCodec.unesc(p[2]),
                            order = p[3].toIntOrNull() ?: 100,
                            enabled = p[4] == "1",
                            constant = p[5] == "1",
                            depth = p.getOrNull(6)?.toIntOrNull() ?: 0,
                            probability = p.getOrNull(7)?.toFloatOrNull() ?: 1f,
                        )
                    }
                } else emptyList()
                lorebooks.add(Lorebook(f[0], KvCodec.unesc(f[1]), entries))
            }
        }
        store.get("tavern.presets")?.let { raw ->
            presets.clear()
            raw.lineSequence().filter { it.isNotBlank() }.forEach { line ->
                val f = line.split("|")
                if (f.size < 13) return@forEach
                presets.add(
                    Preset(
                        id = f[0], name = KvCodec.unesc(f[1]),
                        temperature = f[2].toFloatOrNull() ?: 1f,
                        topP = f[3].toFloatOrNull() ?: 1f,
                        topK = f[4].toFloatOrNull() ?: 0f,
                        minP = f[5].toFloatOrNull() ?: 0f,
                        maxTokens = f[6].toIntOrNull() ?: 1024,
                        maxContext = f[7].toIntOrNull() ?: 8192,
                        frequencyPenalty = f[8].toFloatOrNull() ?: 0f,
                        presencePenalty = f[9].toFloatOrNull() ?: 0f,
                        repetitionPenalty = f[10].toFloatOrNull() ?: 1f,
                        systemPrompt = KvCodec.unesc(f[11]), builtin = f[12] == "1",
                        prompts = if (f.size >= 14 && f[13].isNotBlank()) {
                            f[13].split("\u0002").mapNotNull { block ->
                                val p = block.split("\u0001")
                                if (p.size < 7) null else PromptBlock(
                                    id = p[0],
                                    name = KvCodec.unesc(p[1]),
                                    role = p[2],
                                    content = KvCodec.unesc(p[3]),
                                    depth = p[4].toIntOrNull() ?: 999,
                                    order = p[5].toIntOrNull() ?: 0,
                                    enabled = p[6] == "1",
                                )
                            }
                        } else emptyList(),
                    ),
                )
            }
        }
        store.get("tavern.groups")?.let { raw ->
            groups.clear()
            raw.lineSequence().filter { it.isNotBlank() }.forEach { line ->
                val f = line.split("|")
                if (f.size < 5) return@forEach
                groups.add(
                    GroupChat(
                        id = f[0],
                        name = KvCodec.unesc(f[1]),
                        memberIds = f[2].split(";").filter { it.isNotBlank() },
                        greeting = KvCodec.unesc(f[3]),
                        presetId = f[4],
                    ),
                )
            }
        }
        store.get("tavern.regex")?.let { raw ->
            regexes.clear()
            raw.lineSequence().filter { it.isNotBlank() }.forEach { line ->
                val f = line.split("|")
                if (f.size < 5) return@forEach
                regexes.add(RegexRule(f[0], KvCodec.unesc(f[1]), KvCodec.unesc(f[2]), KvCodec.unesc(f[3]), f[4] == "1"))
            }
        }
        // 老存档里的内置小墨没有头像图：补上内置那张
        val xm = characters.indexOfFirst { it.id == "xiaomo" || (it.builtin && it.name == "小墨") }
        if (xm >= 0 && characters[xm].avatarImage.isBlank()) {
            characters[xm] = characters[xm].copy(avatarImage = "res:xiaomo")
        }
        if (characters.isEmpty()) characters.add(
            CharacterCard("xiaomo", "小墨", "", "2A2E34", builtin = true, presetId = "default", avatarImage = "res:xiaomo"),
        )
        if (presets.isEmpty()) presets.add(Preset("default", "默认", builtin = true))
        if (lorebooks.isEmpty()) lorebooks.add(Lorebook("empty", "空世界书"))
    }

    fun save() = persist()

    fun addCharacter(card: CharacterCard): CharacterCard {
        val saved = card.copy(id = if (card.id.isBlank()) nid("c") else card.id)
        characters.add(saved)
        persist()
        return saved
    }

    fun updateCharacter(card: CharacterCard) {
        val index = characters.indexOfFirst { it.id == card.id }
        if (index < 0) return
        characters[index] = card
        persist()
    }

    fun removeCharacter(id: String) {
        characters.removeAll { it.id == id && !it.builtin }
        // 分支跟着角色一起删，不然存储里留孤儿（列表已过滤，但会一直占着）
        val rawForks = store.get("meta.forks").orEmpty()
        if (rawForks.isNotBlank()) {
            val all = rawForks.lineSequence().filter { it.isNotBlank() }.toList()
            all.filter { it.substringBefore("|") == id }.forEach { line ->
                val n = line.substringAfter("|", "")
                if (n.isNotBlank()) store.put("meta.title.f:$id:$n", "")
            }
            store.put("meta.forks", all.filterNot { it.substringBefore("|") == id }.joinToString("\n"))
        }
        persist()
    }

    fun addLorebook(name: String): Lorebook {
        val book = Lorebook(nid("l"), name.ifBlank { "新世界书" })
        lorebooks.add(book)
        persist()
        return book
    }

    fun updateLorebook(book: Lorebook) {
        val index = lorebooks.indexOfFirst { it.id == book.id }
        if (index < 0) return
        lorebooks[index] = book
        persist()
    }

    fun removeLorebook(id: String) {
        lorebooks.removeAll { it.id == id }
        persist()
    }

    fun updatePreset(preset: Preset) {
        val index = presets.indexOfFirst { it.id == preset.id }
        if (index < 0) return
        presets[index] = preset
        persist()
    }

    fun addPreset(): Preset {
        val preset = Preset(nid("p"), "新预设")
        presets.add(preset)
        persist()
        return preset
    }

    fun removePreset(id: String) {
        presets.removeAll { it.id == id && !it.builtin }
        persist()
    }

    fun updateRegex(rule: RegexRule) {
        val index = regexes.indexOfFirst { it.id == rule.id }
        if (index < 0) return
        regexes[index] = rule
        persist()
    }

    fun addGroup(name: String, memberIds: List<String>): GroupChat {
        val group = GroupChat(nid("g"), name.ifBlank { "新群聊" }, memberIds)
        groups.add(group)
        persist()
        return group
    }

    fun renameGroup(id: String, name: String) {
        val index = groups.indexOfFirst { it.id == id }
        if (index < 0 || name.isBlank()) return
        groups[index] = groups[index].copy(name = name.trim())
        persist()
    }

    fun setGroupMembers(id: String, memberIds: List<String>) {
        val index = groups.indexOfFirst { it.id == id }
        if (index < 0) return
        groups[index] = groups[index].copy(memberIds = memberIds)
        persist()
    }

    fun removeGroup(id: String) {
        groups.removeAll { it.id == id }
        persist()
    }

    fun addRegex(): RegexRule {
        val rule = RegexRule(nid("r"), "新规则", "", "")
        regexes.add(rule)
        persist()
        return rule
    }

    fun removeRegex(id: String) {
        regexes.removeAll { it.id == id }
        persist()
    }
}
