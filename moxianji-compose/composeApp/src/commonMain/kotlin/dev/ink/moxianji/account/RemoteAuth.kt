package dev.ink.moxianji.account

import dev.ink.moxianji.postJson

/**
 * 官网账号（Neon Auth）客户端：只做注册与登录，令牌不落盘。
 * 站点：https://moxian.cloudzyro.app；地址是公开信息，不放密钥。
 */
private const val AUTH_BASE =
    "https://ep-late-queen-biegcufh.neonauth.c-5.ap-southeast-1.aws.neon.tech/neondb/auth"
private const val CALLBACK = "https://moxian.cloudzyro.app/account.html"

private fun esc(text: String): String =
    text.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n")

private suspend fun auth(path: String, body: String): String =
    postJson("$AUTH_BASE/$path", mapOf("Content-Type" to "application/json"), body)

suspend fun signUpRemote(name: String, email: String, password: String) {
    auth(
        "sign-up/email",
        """{"name":"${esc(name)}","email":"${esc(email)}","password":"${esc(password)}","callbackURL":"$CALLBACK"}""",
    )
}

suspend fun signInRemote(email: String, password: String) {
    auth(
        "sign-in/email",
        """{"email":"${esc(email)}","password":"${esc(password)}","callbackURL":"$CALLBACK"}""",
    )
}

/** 把接口/网络错误翻成人话，交给界面就地显示。 */
fun readableAuthError(error: Throwable): String {
    val raw = error.message.orEmpty()
    val server = Regex("\"message\"\\s*:\\s*\"([^\"]+)\"").find(raw)?.groupValues?.get(1)
    return when {
        raw.contains("iOS", ignoreCase = true) -> "iOS 版还连不上网，先在安卓上注册"
        server?.contains("already", ignoreCase = true) == true ||
            raw.contains("already", ignoreCase = true) -> "这个邮箱注册过了，直接登录"
        server?.contains("Invalid email or password", ignoreCase = true) == true ||
            raw.contains("INVALID_EMAIL_OR_PASSWORD") -> "邮箱或密码不对"
        server?.contains("password", ignoreCase = true) == true ||
            raw.contains("PASSWORD_TOO_SHORT") -> "密码太短，至少 8 位"
        server != null -> server
        raw.contains("Unable to resolve host", ignoreCase = true) ||
            raw.contains("Failed to connect", ignoreCase = true) ||
            raw.contains("timeout", ignoreCase = true) -> "网络不通，检查一下网络再来"
        else -> "没成功，稍后再试一次"
    }
}
