package dev.ink.moxianji.account

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ink.moxianji.LocalAppEnv
import dev.ink.moxianji.copyToClipboard
import dev.ink.moxianji.nowMillis
import dev.ink.moxianji.designsystem.MoxAccent
import dev.ink.moxianji.designsystem.MoxAccentSoft
import dev.ink.moxianji.designsystem.MoxAvatar
import dev.ink.moxianji.designsystem.MoxBar
import dev.ink.moxianji.designsystem.MoxBg
import dev.ink.moxianji.designsystem.MoxChip
import dev.ink.moxianji.designsystem.MoxField
import dev.ink.moxianji.designsystem.MoxGroup
import dev.ink.moxianji.designsystem.MoxHairline
import dev.ink.moxianji.designsystem.MoxInk
import dev.ink.moxianji.designsystem.MoxNotice
import dev.ink.moxianji.designsystem.MoxPrimaryButton
import dev.ink.moxianji.designsystem.MoxSection
import dev.ink.moxianji.designsystem.MoxSub
import dev.ink.moxianji.rememberImagePicker
import dev.ink.moxianji.httpGet
import dev.ink.moxianji.nowMillis
import dev.ink.moxianji.saveImageBytes

private val EmailRegex = Regex("^[\\w.+-]+@[\\w.-]+\\.[A-Za-z]{2,}$")

/** 公测密钥：先客户端校验，服务端严格校验等公测结束再上。 */
private const val BETA_INVITE_KEY = "sh_墨线"

/** 登录成功后尽力记一下公网 IP（失败就算了，不影响登录）。 */
private suspend fun recordLogin(account: AccountStore) {
    account.lastLoginAt = nowMillis()
    runCatching {
        val ip = httpGet("https://api.ipify.org", emptyMap()).trim()
        if (ip.isNotBlank() && ip.length < 64) account.lastLoginIp = ip
    }
}

/** 语义错误色，只用于校验提示。 */
private val MoxDanger = Color(0xFFD9534F)

/** 引导流程：语言 / 登录（可跳过）/ 注册 / 成功。全部纯本地。 */
enum class AccountPage { Language, Login, Register, Success }

@Composable
fun AccountFlow(onDone: () -> Unit) {
    val env = LocalAppEnv.current
    val account = remember { AccountStore(env.store) }
    // 首启（或退出登录后）直接进登录页，登录页上就能切去注册；语言不再单独挡一道
    var page by remember { mutableStateOf(AccountPage.Login) }
    Box(Modifier.fillMaxSize().background(MoxBg)) {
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

/** 页面骨架：底色 + 固定顶栏（可选）+ 可滚动表单。 */
@Composable
private fun AccountPage(
    header: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize().background(MoxBg).imePadding()) {
        header?.invoke()
        Column(Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState())) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                Column(
                    Modifier
                        .widthIn(max = 440.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 24.dp),
                    content = content,
                )
            }
        }
    }
}

/** 没有顶栏的引导页头部：品牌块 + 19sp 标题 + 12sp 说明。 */
@Composable
private fun AccountHero(title: String, subtitle: String) {
    Column(Modifier.fillMaxWidth().padding(top = 32.dp, bottom = 24.dp)) {
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(MoxAccentSoft),
            contentAlignment = Alignment.Center,
        ) {
            Text("墨", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = MoxAccent)
        }
        Spacer(Modifier.height(16.dp))
        Text(title, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = MoxInk)
        Spacer(Modifier.height(4.dp))
        Text(subtitle, fontSize = 12.sp, color = MoxSub)
    }
}

/** 字段下方的就地错误：12sp 红字，说清哪里错。 */
@Composable
private fun FieldError(text: String) {
    Text(
        text,
        fontSize = 12.sp,
        color = MoxDanger,
        modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 4.dp, bottom = 8.dp),
    )
}

/** 次要动作：整行可点，命中区 44dp。 */
@Composable
private fun TextAction(text: String, color: Color, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = color)
    }
}

@Composable
fun LanguageScreen(current: String, onPick: (String) -> Unit) {
    AccountPage {
        AccountHero("选择语言", "只影响账号页文案，之后可以在设置里改。")
        MoxGroup {
            LanguageOption("简体中文", current == "zh") { onPick("zh") }
            Box(Modifier.fillMaxWidth().padding(start = 16.dp).height(1.dp).background(MoxHairline))
            LanguageOption("English", current == "en") { onPick("en") }
        }
    }
}

@Composable
private fun LanguageOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(if (selected) MoxAccentSoft else Color.Transparent)
            .clickable(onClick = onClick)
            .height(52.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = 15.sp, color = MoxInk, modifier = Modifier.weight(1f))
        if (selected) {
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = "已选择",
                tint = MoxAccent,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
fun LoginScreen(account: AccountStore, onRegister: () -> Unit, onDone: () -> Unit) {
    var email by remember { mutableStateOf(account.email) }
    var password by remember { mutableStateOf("") }
    var emailError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    var keyError by remember { mutableStateOf<String?>(null) }
    var inviteKey by remember { mutableStateOf(account.inviteKey) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AccountPage {
        AccountHero("登录", "登进墨线机官网账号；注册和登录都走 moxian.cloudzyro.app。")
        MoxGroup {
            MoxField(
                label = "邮箱",
                value = email,
                onChange = { email = it; emailError = null },
                placeholder = "name@example.com",
            )
            emailError?.let { FieldError(it) }
            MoxField(
                label = "密码",
                value = password,
                onChange = { password = it; passwordError = null },
                placeholder = "至少 8 位",
                secret = true,
            )
            passwordError?.let { FieldError(it) }
            MoxField(
                label = "公测密钥",
                value = inviteKey,
                onChange = { inviteKey = it; keyError = null },
                placeholder = "内测分发的密钥",
            )
            keyError?.let { FieldError(it) }
        }
        Spacer(Modifier.height(16.dp))
        MoxPrimaryButton(if (busy) "正在登录…" else "登录", enabled = !busy) {
            emailError = if (!EmailRegex.matches(email.trim())) "邮箱格式不对，检查 @ 和域名" else null
            passwordError = if (password.length < 8) "密码至少 8 位" else null
            keyError = if (inviteKey.trim() != BETA_INVITE_KEY) "密钥不对，找管理员要" else null
            if (emailError == null && passwordError == null && keyError == null) {
                scope.launch {
                    busy = true
                    try {
                        signInRemote(email.trim(), password)
                        account.email = email.trim()
                        account.inviteKey = inviteKey.trim()
                        account.onboarded = true
                        recordLogin(account)
                        onDone()
                    } catch (e: Exception) {
                        passwordError = readableAuthError(e)
                    } finally {
                        busy = false
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        // 明牌彩蛋：密钥栏直接填暗号也能进（拉新用，不做防刷）
        MoxChip("🔑 用暗号直接进入体验") {
            if (inviteKey.trim() == BETA_INVITE_KEY) {
                account.inviteKey = inviteKey.trim()
                account.guest = true
                account.onboarded = true
                onDone()
            } else {
                keyError = "暗号不对：$BETA_INVITE_KEY"
            }
        }
        Spacer(Modifier.height(6.dp))
        MoxChip("先随便逛逛（免注册）") {
            account.guest = true
            account.onboarded = true
            onDone()
        }
        Spacer(Modifier.height(12.dp))
        TextAction("注册新账号", MoxAccent, onRegister)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun RegisterScreen(onBack: () -> Unit, onSuccess: (String, String) -> Unit) {
    var nickname by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    var nicknameError by remember { mutableStateOf<String?>(null) }
    var emailError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    var repeatError by remember { mutableStateOf<String?>(null) }
    var keyError by remember { mutableStateOf<String?>(null) }
    var inviteKey by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    AccountPage(header = { MoxBar("注册", "账号注册到 moxian.cloudzyro.app，昵称之后可改。", onBack = onBack) }) {
        Spacer(Modifier.height(8.dp))
        MoxGroup {
            MoxField(
                label = "昵称",
                value = nickname,
                onChange = { nickname = it; nicknameError = null },
                placeholder = "你的名字",
            )
            nicknameError?.let { FieldError(it) }
            MoxField(
                label = "邮箱",
                value = email,
                onChange = { email = it; emailError = null },
                placeholder = "name@example.com",
            )
            emailError?.let { FieldError(it) }
            MoxField(
                label = "密码",
                value = password,
                onChange = { password = it; passwordError = null },
                placeholder = "至少 8 位",
                secret = true,
            )
            passwordError?.let { FieldError(it) }
            MoxField(
                label = "再输一次密码",
                value = repeat,
                onChange = { repeat = it; repeatError = null },
                placeholder = "和上面一致",
                secret = true,
            )
            repeatError?.let { FieldError(it) }
            MoxField(
                label = "公测密钥",
                value = inviteKey,
                onChange = { inviteKey = it; keyError = null },
                placeholder = "内测分发的密钥",
            )
            keyError?.let { FieldError(it) }
        }
        Spacer(Modifier.height(16.dp))
        MoxPrimaryButton(if (busy) "正在注册…" else "创建账号", enabled = !busy) {
            nicknameError = if (nickname.isBlank()) "昵称还没填" else null
            emailError = if (!EmailRegex.matches(email.trim())) "邮箱格式不对，检查 @ 和域名" else null
            passwordError = if (password.length < 8) "密码至少 8 位" else null
            repeatError = if (password != repeat) "两次输入不一致" else null
            keyError = if (inviteKey.trim() != BETA_INVITE_KEY) "密钥不对，找管理员要" else null
            if (nicknameError == null && emailError == null && passwordError == null && repeatError == null && keyError == null) {
                scope.launch {
                    busy = true
                    try {
                        signUpRemote(nickname.trim(), email.trim(), password)
                        onSuccess(nickname.trim(), email.trim())
                    } catch (e: Exception) {
                        emailError = readableAuthError(e)
                    } finally {
                        busy = false
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        TextAction("返回登录", MoxSub, onBack)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun RegisterSuccessScreen(email: String, nickname: String, onDone: () -> Unit) {
    AccountPage {
        Column(
            Modifier.fillMaxWidth().padding(top = 48.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier.size(72.dp).clip(CircleShape).background(MoxAccentSoft),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = MoxAccent,
                    modifier = Modifier.size(36.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
            Text("注册成功", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = MoxInk)
            Spacer(Modifier.height(4.dp))
            Text("账号已经创建好，可以开始使用。", fontSize = 12.sp, color = MoxSub)
        }
        MoxGroup {
            Row(
                Modifier.fillMaxWidth().padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MoxAvatar(imagePath = null, fallback = nickname, color = MoxAccent, size = 48.dp)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        nickname.ifBlank { "未设置昵称" },
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = MoxInk,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(email.ifBlank { "本机账号" }, fontSize = 12.sp, color = MoxSub)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        MoxNotice("账号只保存在这台设备上，不会上传。")
        Spacer(Modifier.height(16.dp))
        MoxPrimaryButton("开始使用", onClick = onDone)
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
fun ProfileScreen(onBack: () -> Unit) {
    val env = LocalAppEnv.current
    val account = remember { AccountStore(env.store) }
    var showAuth by remember { mutableStateOf(false) }
    if (showAuth) {
        AccountFlow {
            showAuth = false
            onBack()
        }
        return
    }
    var nickname by remember { mutableStateOf(env.settings.userName.ifBlank { account.nickname }) }
    var avatarPath by remember { mutableStateOf(account.avatarPath) }
    val pickAvatar = rememberImagePicker { bytes ->
        val path = saveImageBytes(bytes)
        if (path.isNotBlank()) {
            avatarPath = path
            account.avatarPath = path
        }
    }
    val totalMessages = env.chat.state.value.values.sumOf { it.size }

    AccountPage(header = { MoxBar("个人资料", "昵称 · 头像 · 使用统计", onBack = onBack) }) {
        Spacer(Modifier.height(8.dp))
        MoxGroup {
            Column(Modifier.fillMaxWidth().padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    MoxAvatar(imagePath = avatarPath, fallback = nickname, color = MoxAccent, size = 72.dp)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            nickname.ifBlank { "未设置昵称" },
                            fontSize = 19.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MoxInk,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(account.email.ifBlank { "本机账号" }, fontSize = 12.sp, color = MoxSub)
                    }
                }
                Spacer(Modifier.height(16.dp))
                MoxChip("上传头像", selected = false) { pickAvatar() }
            }
        }
        MoxSection("账号")
        MoxGroup {
            MoxField(
                label = "昵称",
                value = nickname,
                onChange = { nickname = it },
                placeholder = "你的名字",
            )
        }
        MoxSection("使用统计")
        MoxGroup {
            Row(
                Modifier.fillMaxWidth().padding(vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                Stat("角色", env.tavern.characters.size.toString())
                Stat("群聊", env.tavern.groups.size.toString())
                Stat("消息", totalMessages.toString())
            }
        }
        Spacer(Modifier.height(24.dp))
        MoxPrimaryButton("保存") {
            env.settings.userName = nickname.trim()
            env.settings.saveApi()
            account.nickname = nickname.trim()
            account.avatarPath = avatarPath
            onBack()
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Stat(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = MoxInk)
        Spacer(Modifier.height(4.dp))
        Text(label, fontSize = 12.sp, color = MoxSub)
    }
}
