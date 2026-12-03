package dev.ink.moxianji.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import dev.ink.moxianji.GroupChat
import dev.ink.moxianji.LocalAppEnv
import dev.ink.moxianji.TavernStore
import dev.ink.moxianji.designsystem.ChirpAvatar
import dev.ink.moxianji.designsystem.ChirpButton
import dev.ink.moxianji.designsystem.ChirpChip
import dev.ink.moxianji.designsystem.ChirpRow
import dev.ink.moxianji.designsystem.ChirpTextField
import dev.ink.moxianji.designsystem.chirp

/**
 * 管理会话（照 Chirp 的 ManageChatScreen）：改名、加/减成员、解散。
 * 数据只动 TavernStore + ChatRepository，不联网。
 */
@Composable
fun ManageChatScreen(groupId: String, onBack: () -> Unit, onDeleted: () -> Unit) {
    val env = LocalAppEnv.current
    val tavern: TavernStore = env.tavern
    val group: GroupChat? = tavern.groups.firstOrNull { it.id == groupId }
    if (group == null) {
        Column(Modifier.fillMaxSize().padding(24.dp)) {
            Text("这个群已经不在了", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(16.dp))
            ChirpButton(text = "返回", onClick = onBack)
        }
        return
    }
    var name by remember { mutableStateOf(group.name) }
    var members by remember { mutableStateOf(group.memberIds.toSet()) }
    var confirmDelete by remember { mutableStateOf(false) }
    val allCharacters = tavern.characters.toList()

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChirpButton(text = "返回", primary = false, onClick = onBack)
            Spacer(Modifier.width(12.dp))
            Text("管理会话", style = MaterialTheme.typography.titleMedium)
        }
        Column(
            Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Text("群名", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.chirp.textSecondary)
            Spacer(Modifier.height(6.dp))
            ChirpTextField(name, { name = it }, Modifier.fillMaxWidth(), placeholder = "群名")
            Spacer(Modifier.height(20.dp))
            Text(
                "成员（${members.size}）",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.chirp.textSecondary,
            )
            Spacer(Modifier.height(8.dp))
            allCharacters.forEach { card ->
                val on = members.contains(card.id)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            if (on) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surface,
                        )
                        .clickable {
                            members = if (on) members - card.id else members + card.id
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ChirpAvatar(card.name, hexColor(card.avatarColor), 34.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(card.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    if (on) {
                        Text("在群里", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            ChirpButton(
                text = "保存修改",
                onClick = {
                    tavern.renameGroup(group.id, name.trim().ifBlank { group.name })
                    if (members.size >= 2) tavern.setGroupMembers(group.id, members.toList())
                    onBack()
                },
            )
            Spacer(Modifier.height(24.dp))
            if (confirmDelete) {
                Text(
                    "确定解散这个群？聊天记录也会一起删掉。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ChirpButton(
                        text = "确认解散",
                        onClick = {
                            env.chat.clear("g:${group.id}")
                            tavern.removeGroup(group.id)
                            onDeleted()
                        },
                    )
                    ChirpButton(text = "取消", primary = false, onClick = { confirmDelete = false })
                }
            } else {
                ChirpButton(text = "解散群聊", primary = false, onClick = { confirmDelete = true })
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

private fun hexColor(hex: String): androidx.compose.ui.graphics.Color {
    val value = hex.removePrefix("#").toLongOrNull(16) ?: 0x2A2E34
    return androidx.compose.ui.graphics.Color(0xFF000000 or value)
}
