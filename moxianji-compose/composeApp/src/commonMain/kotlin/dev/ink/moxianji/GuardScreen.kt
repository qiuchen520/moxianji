package dev.ink.moxianji

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Accessibility
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.BatteryFull
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.ink.moxianji.designsystem.MoxBar
import dev.ink.moxianji.designsystem.MoxBg
import dev.ink.moxianji.designsystem.MoxChip
import dev.ink.moxianji.designsystem.MoxGroup
import dev.ink.moxianji.designsystem.MoxInk
import dev.ink.moxianji.designsystem.MoxNavRow
import dev.ink.moxianji.designsystem.MoxNotice
import dev.ink.moxianji.designsystem.MoxSection
import dev.ink.moxianji.designsystem.MoxSub

/** 守护与权限：角色要能「管住」用户，得先拿到这些权限。 */
@Composable
fun GuardPage(guard: GuardStore, onBack: () -> Unit) {
    val version = guard.version
    val rules = guard.rules()
    val hits = guard.hits().takeLast(20).reversed()
    val permissions = platformPermissions()
    Column(Modifier.fillMaxSize().background(MoxBg)) {
        MoxBar("守护与权限", "禁掉应用 · 抓现行 · 授权", onBack)
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                MoxNotice(
                    if (guardSupported()) {
                        "开了无障碍，被禁的应用一出现就会被踢回桌面，违规记在账上，角色下次进来会点破你。"
                    } else {
                        "这台设备（iOS）暂不支持守护，只能查看。"
                    },
                )
            }
            item { MoxSection("权限") }
            item {
                MoxGroup {
                    permissions.forEachIndexed { index, permission ->
                        MoxNavRow(
                            permissionIcon(permission.id),
                            permission.label,
                            if (permission.granted) "已授权" else "没授权 · 点这里去授权",
                            if (permission.granted) Color(0xFF4FB6A8) else Color(0xFFD9534F),
                            showDivider = index != permissions.lastIndex,
                        ) {
                            if (!permission.granted) requestPlatformPermission(permission.id)
                        }
                    }
                }
            }
            item { MoxSection("被禁止的应用（${rules.size}）") }
            if (rules.isEmpty()) {
                item { MoxNotice("还没有。在聊天里说「不许我看小红书」试试。") }
            } else {
                item {
                    MoxGroup {
                        rules.forEachIndexed { index, rule ->
                            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text(rule.label, fontSize = 15.sp, color = MoxInk)
                                    Text(rule.pkg, fontSize = 11.sp, color = MoxSub)
                                }
                                MoxChip("解除") { guard.removeRule(rule.pkg) }
                            }
                        }
                    }
                }
            }
            item { MoxSection("违规记录（${hits.size}）") }
            if (hits.isEmpty()) {
                item { MoxNotice("还没有违规。") }
            } else {
                item {
                    MoxGroup {
                        hits.forEach { hit ->
                            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) {
                                Text(hit.label, fontSize = 14.sp, color = MoxInk, modifier = Modifier.weight(1f))
                                Text(fmtClock(hit.ts), fontSize = 11.sp, color = MoxSub)
                            }
                        }
                    }
                }
                item {
                    Spacer(Modifier.height(4.dp))
                    MoxChip("清空违规记录") { guard.clearHits() }
                }
            }
            item { Spacer(Modifier.height(28.dp)) }
        }
    }
}

private fun permissionIcon(id: String): ImageVector = when (id) {
    "notifications" -> Icons.Outlined.Notifications
    "accessibility" -> Icons.Outlined.Accessibility
    "overlay" -> Icons.Outlined.Layers
    "usage" -> Icons.Outlined.Assessment
    else -> Icons.Outlined.BatteryFull
}
