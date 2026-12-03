package dev.ink.moxianji.account

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.ink.moxianji.LocalAppEnv
import dev.ink.moxianji.designsystem.ChirpAvatar
import dev.ink.moxianji.designsystem.ChirpButton
import dev.ink.moxianji.designsystem.ChirpChip
import dev.ink.moxianji.designsystem.ChirpTextField
import dev.ink.moxianji.designsystem.ChirpBrand600
import dev.ink.moxianji.designsystem.chirp

private val EmailRegex = Regex("^[\\w.+-]+@[\\w.-]+\\.[A-Za-z]{2,}$")

/** 引导流程：语言 → 登录（可跳过）→ 注册 → 成功。全部纯本地。 */
enum class AccountPage { Language, Login, Register, Success }

@Composable
fun AccountFlow(onDone: () -> Unit) {
    val env = LocalAppEnv.current
    val account = remember { AccountStore(env.store) }
    var page by remember {
        mutableStateOf(if (account.email.isBlank()) AccountPage.Language else AccountPage.Login)
    }
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
    ) {
        when (page) {
            AccountPage.Language -> LanguageScreen(
                current = account.language,
                onPick = {
                    account.language = it
                    page = AccountPage.Login
                },
            )

            AccountPage.Login -> LoginScreen(
                account = account,
                onRegister = { page = AccountPage.Register },
                onDone = onDone,
            )

            AccountPage.Register -> RegisterScreen(
                onBack = { page = AccountPage.Login },
                onSuccess = { nickname, email ->
                    account.nickname = nickname
                    account.email = email
                    account.onboarded = true
                    page = AccountPage.Success
                },
            )

            AccountPage.Success -> RegisterSuccessScreen(
                email = account.email,
                nickname = account.nickname,
                onDone = onDone,
            )
        }
    }
}

@Composable
private fun AuthScaffold(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit,
) {
    Column(
        Modifier
            .widthIn(max = 460.dp)
            .fillMaxWidth()
            .padding(24.dp)
            .verticalScroll(rememberScrollState()),
    ) {
        Text("墨线机", style = MaterialTheme.typography.titleLarge, color = ChirpBrand600)
        Spacer(Modifier.height(8.dp))
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.chirp.textSecondary)
        Spacer(Modifier.height(24.dp))
        content()
    }
}

@Composable
fun LanguageScreen(current: String, onPick: (String) -> Unit) {
    AuthScaffold(title = "选择语言", subtitle = "这个设置只影响账号页文案，之后可以在设置里改。") {
        listOf("zh" to "简体中文", "en" to "English").forEach { (code, label) ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (current == code) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surface,
                    )
                    .clickable { onPick(code) }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Text(label, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
fun LoginScreen(account: AccountStore, onRegister: () -> Unit, onDone: () -> Unit) {
    var email by remember { mutableStateOf(account.email) }
    var password by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AuthScaffold(title = "登录", subtitle = "本机账号只存在这台设备上，不会上传任何服务器。") {
        ChirpTextField(email, { email = it }, Modifier.fillMaxWidth(), placeholder = "邮箱")
        Spacer(Modifier.height(10.dp))
        ChirpTextField(password, { password = it }, Modifier.fillMaxWidth(), placeholder = "密码（至少 6 位）")
        error?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(20.dp))
        ChirpButton(
            text = "登录",
            onClick = {
                error = when {
                    !EmailRegex.matches(email.trim()) -> "邮箱格式不对"
                    password.length < 6 -> "密码至少 6 位"
                    account.email.isNotBlank() && email.trim() != account.email -> "这台设备上只有 ${account.email}"
                    else -> null
                }
                if (error == null) {
                    account.email = email.trim()
                    account.onboarded = true
                    onDone()
                }
            },
        )
        Spacer(Modifier.height(10.dp))
        ChirpButton(text = "注册新账号", primary = false, onClick = onRegister)
        Spacer(Modifier.height(16.dp))
        Text(
            "先跳过，直接使用 →",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.chirp.textSecondary,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable {
                    account.onboarded = true
                    onDone()
                }
                .padding(vertical = 8.dp),
        )
    }
}

@Composable
fun RegisterScreen(onBack: () -> Unit, onSuccess: (String, String) -> Unit) {
    var nickname by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    AuthScaffold(title = "注册", subtitle = "昵称、头像之后都能在个人资料里改。") {
        ChirpTextField(nickname, { nickname = it }, Modifier.fillMaxWidth(), placeholder = "昵称")
        Spacer(Modifier.height(10.dp))
        ChirpTextField(email, { email = it }, Modifier.fillMaxWidth(), placeholder = "邮箱")
        Spacer(Modifier.height(10.dp))
        ChirpTextField(password, { password = it }, Modifier.fillMaxWidth(), placeholder = "密码（至少 6 位）")
        Spacer(Modifier.height(10.dp))
        ChirpTextField(repeat, { repeat = it }, Modifier.fillMaxWidth(), placeholder = "再输一次密码")
        error?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(20.dp))
        ChirpButton(
            text = "注册",
            onClick = {
                error = when {
                    nickname.isBlank() -> "昵称不能为空"
                    !EmailRegex.matches(email.trim()) -> "邮箱格式不对"
                    password.length < 6 -> "密码至少 6 位"
                    password != repeat -> "两次密码不一致"
                    else -> null
                }
                if (error == null) onSuccess(nickname.trim(), email.trim())
            },
        )
        Spacer(Modifier.height(10.dp))
        ChirpButton(text = "返回登录", primary = false, onClick = onBack)
    }
}

@Composable
fun RegisterSuccessScreen(email: String, nickname: String, onDone: () -> Unit) {
    AuthScaffold(title = "注册成功", subtitle = "本机账号已就绪（$email）。") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ChirpAvatar(nickname, ChirpBrand600, 56.dp)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(nickname, style = MaterialTheme.typography.titleMedium)
                Text("本机账号", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.chirp.textSecondary)
            }
        }
        Spacer(Modifier.height(24.dp))
        ChirpButton(text = "开始使用", onClick = onDone)
    }
}

/** 个人资料：照 Chirp 的 ProfileScreen，本地可改昵称/头像，显示统计。 */
@Composable
fun ProfileScreen(onBack: () -> Unit) {
    val env = LocalAppEnv.current
    val account = remember { AccountStore(env.store) }
    var nickname by remember { mutableStateOf(env.settings.userName.ifBlank { account.nickname }) }
    var emoji by remember { mutableStateOf(account.avatarEmoji) }
    val emojis = listOf("🙂", "🐱", "🌙", "🖋", "🍵", "🎧", "🌿", "✨")
    val totalMessages = env.chat.state.value.values.sumOf { it.size }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ChirpButton(text = "返回", primary = false, onClick = onBack)
            Spacer(Modifier.width(12.dp))
            Text("个人资料", style = MaterialTheme.typography.titleMedium)
        }
        Column(
            Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState()),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ChirpAvatar(emoji, ChirpBrand600, 72.dp)
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(nickname.ifBlank { "未设置昵称" }, style = MaterialTheme.typography.titleMedium)
                    Text(
                        account.email.ifBlank { "本机账号" },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.chirp.textSecondary,
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            Text("昵称", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.chirp.textSecondary)
            Spacer(Modifier.height(6.dp))
            ChirpTextField(nickname, { nickname = it }, Modifier.fillMaxWidth(), placeholder = "你的名字")
            Spacer(Modifier.height(16.dp))
            Text("头像", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.chirp.textSecondary)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                emojis.take(4).forEach { e ->
                    ChirpChip(e, selected = emoji == e) { emoji = e }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                emojis.drop(4).forEach { e ->
                    ChirpChip(e, selected = emoji == e) { emoji = e }
                }
            }
            Spacer(Modifier.height(20.dp))
            Text("统计", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.chirp.textSecondary)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Stat("角色", env.tavern.characters.size.toString())
                Stat("群聊", env.tavern.groups.size.toString())
                Stat("消息", totalMessages.toString())
            }
            Spacer(Modifier.height(24.dp))
            ChirpButton(
                text = "保存",
                onClick = {
                    env.settings.userName = nickname.trim()
                    env.settings.saveApi()
                    account.nickname = nickname.trim()
                    account.avatarEmoji = emoji
                    onBack()
                },
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.chirp.textSecondary)
    }
}
