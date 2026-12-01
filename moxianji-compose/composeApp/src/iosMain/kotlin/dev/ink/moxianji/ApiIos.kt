package dev.ink.moxianji

/** iOS 的网络还没接（要 NSURLSession + cinterop），先明确报错，别假装能用。 */
actual suspend fun postJson(url: String, headers: Map<String, String>, body: String): String =
    throw IllegalStateException("iOS 版还没接网络，先在安卓上用")
