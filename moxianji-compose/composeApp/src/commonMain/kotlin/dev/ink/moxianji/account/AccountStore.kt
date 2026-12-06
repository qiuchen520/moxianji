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

    var onboarded: Boolean
        get() = store.get("account.onboarded") == "1"
        set(value) = store.put("account.onboarded", if (value) "1" else "0")

    var language: String
        get() = store.get("account.language") ?: "zh"
        set(value) = store.put("account.language", value)
}
