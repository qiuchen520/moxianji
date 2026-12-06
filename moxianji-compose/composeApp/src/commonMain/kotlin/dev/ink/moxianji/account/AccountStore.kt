package dev.ink.moxianji.account

import dev.ink.moxianji.LayoutStore
import dev.ink.moxianji.nowMillis

/**
  * 密码不落盘，注册只是把昵称/邮箱写进本地）。
 */
class AccountStore(private val store: LayoutStore) {
    var nickname: String
        get() = store.get("account.nickname") ?: ""
        set(value) = store.put("account.nickname", value)

    var email: String
        get() = store.get("account.email") ?: ""
        set(value) = store.put("account.email", value)

    /** 上传的用户头像图片路径（空 = 首字头像）。 */
    var avatarPath: String
        get() = store.get("account.avatarPath") ?: ""
        set(value) = store.put("account.avatarPath", value)

    /** 每台设备一个推送 key，之后接推送服务时用它在服务端定位设备。 */
    var pushKey: String
        get() {
            val saved = store.get("account.pushKey").orEmpty()
            if (saved.isNotBlank()) return saved
            val key = "mx-" + (1..24).map { "0123456789abcdef"[(nowMillis().toInt() shr it xor it * 7919) and 15] }.joinToString("")
            store.put("account.pushKey", key)
            return key
        }
        set(value) = store.put("account.pushKey", value)

    /** 公测邀请密钥（登录/注册都要）。 */
    var inviteKey: String
        get() = store.get("account.inviteKey") ?: ""
        set(value) = store.put("account.inviteKey", value)

    /** 最近一次登录的公网 IP（人肉统计用，服务端才是权威）。 */
    var lastLoginIp: String
        get() = store.get("account.lastLoginIp") ?: ""
        set(value) = store.put("account.lastLoginIp", value)

    var lastLoginAt: Long
        get() = store.get("account.lastLoginAt")?.toLongOrNull() ?: 0L
        set(value) = store.put("account.lastLoginAt", value.toString())

    /** 免注册体验（访客）。云同步等高级功能要注册后才开。 */
    var guest: Boolean
        get() = store.get("account.guest") == "1"
        set(value) = store.put("account.guest", if (value) "1" else "0")

    /** Pro 到期时间（毫秒）；0 = 没有。云端卡密兑换后写入。 */
    var proUntil: Long
        get() = store.get("account.proUntil")?.toLongOrNull() ?: 0L
        set(value) = store.put("account.proUntil", value.toString())

    /** 这一版要求的登录/暗号通过标记（老版本升级上来会强制再走一次）。 */
    var authPassed: Boolean
        get() = store.get("account.authV2") == "1"
        set(value) = store.put("account.authV2", if (value) "1" else "0")

    var onboarded: Boolean
        get() = store.get("account.onboarded") == "1"
        set(value) = store.put("account.onboarded", if (value) "1" else "0")

    var language: String
        get() = store.get("account.language") ?: "zh"
        set(value) = store.put("account.language", value)
}
