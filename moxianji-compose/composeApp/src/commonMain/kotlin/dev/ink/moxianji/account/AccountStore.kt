package dev.ink.moxianji.account

import dev.ink.moxianji.LayoutStore

/**
 * 本机账号（照 Chirp 的账号流程搬过来，但没有后端：所有校验都在本地做，
 * 密码不落盘，注册只是把昵称/邮箱写进本地）。
 */
class AccountStore(private val store: LayoutStore) {
    var nickname: String
        get() = store.get("account.nickname") ?: ""
        set(value) = store.put("account.nickname", value)

    var email: String
        get() = store.get("account.email") ?: ""
        set(value) = store.put("account.email", value)

    var avatarEmoji: String
        get() = store.get("account.avatarEmoji") ?: "🙂"
        set(value) = store.put("account.avatarEmoji", value)

    var onboarded: Boolean
        get() = store.get("account.onboarded") == "1"
        set(value) = store.put("account.onboarded", if (value) "1" else "0")

    var language: String
        get() = store.get("account.language") ?: "zh"
        set(value) = store.put("account.language", value)
}
