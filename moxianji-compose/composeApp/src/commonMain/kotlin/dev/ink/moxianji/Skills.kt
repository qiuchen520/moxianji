package dev.ink.moxianji

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ink.moxianji.designsystem.MoxBar
import dev.ink.moxianji.designsystem.MoxBg
import dev.ink.moxianji.designsystem.MoxChip
import dev.ink.moxianji.designsystem.MoxField
import dev.ink.moxianji.designsystem.MoxGroup
import dev.ink.moxianji.designsystem.MoxInk
import dev.ink.moxianji.designsystem.MoxNotice
import dev.ink.moxianji.designsystem.MoxPrimaryButton
import dev.ink.moxianji.designsystem.MoxSection
import dev.ink.moxianji.designsystem.MoxSub
import dev.ink.moxianji.domain.KvCodec

/** 一份技能：SKILL.md 的 frontmatter（name/description）+ 正文。 */
data class Skill(val name: String, val description: String, val body: String, val enabled: Boolean = true)

/**
 * 技能库：用户粘贴 SKILL.md 就能加一份，启用后整段正文会作为系统提示注入。
 * 存储一行一条：name|description|enabled|body（KvCodec 转义）。
 */
class SkillStore(private val store: LayoutStore) {
    var version by mutableIntStateOf(0)
        private set

    fun all(): List<Skill> {
        val raw = store.get(KEY) ?: return emptyList()
        return raw.lineSequence().filter { it.isNotBlank() }.mapNotNull { line ->
            val f = line.split("|", limit = 4)
            if (f.size < 4) null else Skill(
                name = KvCodec.unesc(f[0]),
                description = KvCodec.unesc(f[1]),
                body = KvCodec.unesc(f[3]),
                enabled = f[2] == "1",
            )
        }.toList()
    }

    fun enabled(): List<Skill> = all().filter { it.enabled && it.body.isNotBlank() }

    fun add(skill: Skill) = save(all().filterNot { it.name == skill.name } + skill)

    fun remove(name: String) = save(all().filterNot { it.name == name })

    fun toggle(name: String) = save(all().map { if (it.name == name) it.copy(enabled = !it.enabled) else it })

    private fun save(list: List<Skill>) {
        store.put(
            KEY,
            list.joinToString("\n") {
                "${KvCodec.esc(it.name)}|${KvCodec.esc(it.description)}|${if (it.enabled) "1" else "0"}|${KvCodec.esc(it.body)}"
            },
        )
        version += 1
    }

    /** 解析 SKILL.md：支持 `---` frontmatter，没有就第一行当名字。 */
    fun parse(text: String): Skill? {
        val trimmed = text.trim()
        if (trimmed.isBlank()) return null
        var name = ""
        var description = ""
        var body = trimmed
        if (trimmed.startsWith("---")) {
            val end = trimmed.indexOf("\n---", startIndex = 3)
            if (end > 0) {
                val front = trimmed.substring(3, end)
                body = trimmed.substring(end + 4).trim()
                front.lines().forEach { line ->
                    val idx = line.indexOf(':')
                    if (idx <= 0) return@forEach
                    val key = line.substring(0, idx).trim().lowercase()
                    val value = line.substring(idx + 1).trim()
                    when (key) {
                        "name" -> name = value
                        "description" -> description = value
                    }
                }
            }
        }
        if (name.isBlank()) name = trimmed.lineSequence().first().removePrefix("#").trim().take(20)
        if (name.isBlank()) return null
        return Skill(name = name, description = description, body = body)
    }

    private companion object {
        const val KEY = "skills.v1"
    }
}

/**
 * 给提示词用的技能目录：只放名字+用途，正文由模型按需调 read_skill 取，
 * 这样装几十个技能也不会把上下文撑爆。
 */
fun SkillStore.catalogBlock(): String {
    val list = enabled()
    if (list.isEmpty()) return ""
    return "可用技能（需要完整内容时调用 read_skill 读取）：\n" +
        list.joinToString("\n") { "- ${it.name}：${it.description.ifBlank { "（无说明）" }}" }
}

/** 导出：每份技能一段 SKILL.md，用 ---8<--- 分隔，方便一整段复制走。 */
fun SkillStore.exportText(): String = all().joinToString("\n---8<---\n") { skill ->
    buildString {
        appendLine("---")
        appendLine("name: ${skill.name}")
        if (skill.description.isNotBlank()) appendLine("description: ${skill.description}")
        appendLine("---")
        append(skill.body)
    }
}

/** 导入：按分隔线切开逐份解析，返回导入数量。 */
fun SkillStore.importText(text: String): Int {
    val parts = text.split("---8<---").map { it.trim() }.filter { it.isNotBlank() }
    var count = 0
    parts.forEach { part ->
        parse(part)?.let { add(it); count++ }
    }
    return count
}

/** 技能管理页：粘贴一份 SKILL.md 就能加。 */
@Composable
fun SkillsScreen(store: SkillStore, onBack: () -> Unit) {
    val version = store.version
    val skills = store.all()
    var draft by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf<String?>(null) }
    Column(Modifier.fillMaxSize().background(MoxBg)) {
        MoxBar("技能", "${skills.count { it.enabled }} 个启用 / 共 ${skills.size} 个", onBack)
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                MoxNotice("粘贴一份 SKILL.md（开头可写 --- name: 名字 / description: 用途 ---），启用后每次聊天都会带上。")
            }
            if (skills.isNotEmpty()) {
                item { MoxSection("已有技能") }
                item {
                    MoxGroup {
                        skills.forEach { skill ->
                            Row(
                                Modifier.fillMaxWidth().clickable { store.toggle(skill.name) }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(skill.name, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = MoxInk)
                                    if (skill.description.isNotBlank()) {
                                        Text(skill.description, fontSize = 12.sp, color = MoxSub, maxLines = 2)
                                    }
                                }
                                MoxChip(if (skill.enabled) "已启用" else "启用", selected = skill.enabled) {
                                    store.toggle(skill.name)
                                }
                                Spacer(Modifier.width(6.dp))
                                MoxChip("删除") { store.remove(skill.name) }
                            }
                        }
                    }
                }
            }
            if (notice != null) item { MoxNotice(notice!!) }
            item { MoxSection("导入导出") }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MoxChip("导出全部到剪贴板") {
                        copyToClipboard(store.exportText())
                        notice = "已复制 ${skills.size} 份技能，换机粘过去点「从剪贴板导入」"
                    }
                    MoxChip("从剪贴板导入") {
                        val count = store.importText(clipboardText())
                        notice = if (count == 0) "剪贴板里没读到技能" else "已导入 $count 份技能"
                    }
                }
            }
            item { MoxSection("添加技能") }
            item {
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).padding(14.dp),
                ) {
                    MoxField("SKILL.md 内容", draft, { draft = it }, placeholder = "--- name: 写作助手 ---", multiline = true)
                    Spacer(Modifier.height(8.dp))
                    MoxPrimaryButton("添加") {
                        val parsed = store.parse(draft)
                        if (parsed == null) {
                            notice = "没解析出名字，检查一下内容"
                        } else {
                            store.add(parsed)
                            draft = ""
                            notice = "已添加「${parsed.name}」"
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(28.dp)) }
        }
    }
}
