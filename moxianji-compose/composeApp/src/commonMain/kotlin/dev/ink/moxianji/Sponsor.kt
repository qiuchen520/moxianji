package dev.ink.moxianji

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ink.moxianji.designsystem.MoxBg
import dev.ink.moxianji.designsystem.MoxChip
import dev.ink.moxianji.designsystem.MoxField
import dev.ink.moxianji.designsystem.MoxInk
import dev.ink.moxianji.designsystem.MoxNotice
import dev.ink.moxianji.designsystem.MoxPrimaryButton
import dev.ink.moxianji.designsystem.MoxSub

/**
 * 赞赏（公测期）：不收钱，赞赏过的用户以后正式收费时按「两倍时长」返还。
 * 赞助卡密 = 9 元/月档，每个码兑换 2 个月。
 */
class SponsorStore(private val store: LayoutStore) {
    var version by mutableIntStateOf(0)
        private set

    var seen: Boolean
        get() = store.get("sponsor.seen") == "1"
        set(value) {
            store.put("sponsor.seen", if (value) "1" else "0")
            version += 1
        }

    /** 已兑换的卡密（一行一个：code|until）。 */
    fun redeemed(): List<Pair<String, Long>> {
        val raw = store.get("sponsor.codes") ?: return emptyList()
        return raw.lineSequence().filter { it.isNotBlank() }.mapNotNull { line ->
            val f = line.split("|", limit = 2)
            val until = f.getOrNull(1)?.toLongOrNull() ?: return@mapNotNull null
            f[0] to until
        }.toList()
    }

    val until: Long
        get() = redeemed().map { it.second }.maxOrNull() ?: 0L

    val active: Boolean get() = until > nowMillis()

    /** 兑换：校验格式后加 60 天（一码一设备）。返回提示文案。 */
    var wrongTries by mutableIntStateOf(0)
    var lockUntil by mutableIntStateOf(0)

    fun redeem(code: String): String {
        val now = nowMillis()
        if (now < lockUntil) return "错误次数太多，${(lockUntil - now) / 1000 + 1} 秒后再试"
        val c = code.trim().uppercase()
        if (!c.startsWith("MX2M-") || c.length < 15) {
            wrongTries += 1
            if (wrongTries >= 3) { lockUntil = now + 60_000; wrongTries = 0 }
            return "卡密格式不对，应该是 MX2M-XXXX-XXXX"
        }
        if (redeemed().any { it.first == c }) return "这个码已经在这台设备上用过了"
        val base = maxOf(nowMillis(), until)
        val next = base + 60L * 24 * 60 * 60 * 1000
        store.put(
            "sponsor.codes",
            (redeemed().joinToString("\n") { "${it.first}|${it.second}" } + "\n$c|$next").trim(),
        )
        version += 1
        return "兑换成功，有效期到 ${fmtDay(next)}"
    }
}

/** 赞助与兑换页：首次启动过一次，之后从设置进。 */
@Composable
fun SponsorScreen(store: SponsorStore, onDone: () -> Unit) {
    var code by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf<String?>(null) }
    val version = store.version
    val until = store.until
    Column(Modifier.fillMaxSize().background(MoxBg)) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 32.dp),
        ) {
            Text("墨线机还在公测", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = MoxInk)
            Spacer(Modifier.height(10.dp))
            Text(
                "现在全部功能免费、不限量、不限登录。\n" +
                    "当前内测赞赏，未来公测 9 元/月时，赞赏金额可双倍兑换 Pro 时长。",
                fontSize = 15.sp,
                color = MoxSub,
            )
            Spacer(Modifier.height(18.dp))
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color(0xFFE4EFFF)).padding(16.dp),
            ) {
                Text("以后价格：9 元 / 月", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = MoxInk)
                Spacer(Modifier.height(4.dp))
                Text("赞赏卡密一个码 = 2 个月（和以后的普通月卡不一样）", fontSize = 13.sp, color = MoxSub)
            }
            Spacer(Modifier.height(18.dp))
            MoxPrimaryButton("去赞赏页") { openUrl(SPONSOR_URL) }
            Spacer(Modifier.height(10.dp))
            MoxChip("先逛逛，晚点再说") { onDone() }
            Spacer(Modifier.height(26.dp))
            Text("有赞助卡密？在这里兑换", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = MoxInk)
            Spacer(Modifier.height(8.dp))
            MoxField("卡密", code, { code = it }, placeholder = "MX2M-XXXX-XXXX")
            Spacer(Modifier.height(8.dp))
            MoxPrimaryButton("兑换") { notice = store.redeem(code) }
            notice?.let {
                Spacer(Modifier.height(8.dp))
                MoxNotice(it)
            }
            if (until > 0) {
                Spacer(Modifier.height(8.dp))
                Text(
                    if (until > nowMillis()) "赞助有效期到 ${fmtDay(until)}"
                    else "赞助已过期（${fmtDay(until)}）",
                    fontSize = 13.sp,
                    color = MoxSub,
                )
            }
            Spacer(Modifier.height(24.dp))
            MoxChip("完成") { onDone() }
        }
    }
}

const val SPONSOR_URL = "https://moxian.cloudzyro.app/sponsor.html"
