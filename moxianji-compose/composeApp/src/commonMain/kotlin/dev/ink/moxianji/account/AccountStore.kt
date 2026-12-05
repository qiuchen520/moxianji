package dev.ink.moxianji.account

import dev.ink.moxianji.LayoutStore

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

    var onboarded: Boolean
        get() = store.get("account.onboarded") == "1"
        set(value) = store.put("account.onboarded", if (value) "1" else "0")

    var language: String
        get() = store.get("account.language") ?: "zh"
        set(value) = store.put("account.language", value)
}
