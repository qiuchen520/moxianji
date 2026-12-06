package dev.ink.moxianji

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 弹层里的一项。icon 为空时只显示文字。 */
data class SheetAction(
    val label: String,
    val summary: String = "",
    val icon: ImageVector? = null,
    val danger: Boolean = false,
    val onClick: () -> Unit,
)

/**
 * 消息操作弹层：底部白色卡片，点遮罩关闭。
 * 用自绘 overlay 而不是 ModalBottomSheet，避免和输入法/手势返回打架。
 */
@Composable
fun MessageActionSheet(
    title: String,
    subtitle: String,
    actions: List<SheetAction>,
    onDismiss: () -> Unit,
) {
    Box(
        Modifier.fillMaxSize().background(Color(0x5516181B)).clickable { onDismiss() },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .background(Color.White)
                .clickable { }
                .padding(bottom = 10.dp),
        ) {
            Spacer(Modifier.height(6.dp))
            Box(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFFE3E5EA)),
            )
            Spacer(Modifier.height(10.dp))
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF16181C))
                Text(
                    subtitle,
                    fontSize = 11.sp,
                    color = Color(0xFF8A9099),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(6.dp))
            actions.forEach { action ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { action.onClick() }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
                        if (action.icon != null) {
                            Icon(
                                action.icon,
                                contentDescription = null,
                                tint = if (action.danger) Color(0xFFD9534F) else Color(0xFF3F4650),
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            action.label,
                            fontSize = 15.sp,
                            color = if (action.danger) Color(0xFFD9534F) else Color(0xFF16181C),
                        )
                        if (action.summary.isNotBlank()) {
                            Text(action.summary, fontSize = 11.sp, color = Color(0xFF8A9099))
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}

/** 多选模式下方的操作条。 */
@Composable
fun SelectionBar(
    count: Int,
    allSelected: Boolean,
    onToggleAll: () -> Unit,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
    onFavorite: () -> Unit,
    onExport: () -> Unit,
    onCancel: () -> Unit,
) {
    Column(Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 10.dp, vertical = 6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("已选 $count 条", fontSize = 13.sp, color = Color(0xFF8A9099), modifier = Modifier.weight(1f))
            Text(
                if (allSelected) "取消全选" else "全选",
                fontSize = 13.sp,
                color = Color(0xFF33B6FF),
                modifier = Modifier.clickable { onToggleAll() }.padding(8.dp),
            )
            Text("退出", fontSize = 13.sp, color = Color(0xFF8A9099), modifier = Modifier.clickable { onCancel() }.padding(8.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SelectionButton("复制", Icons.Outlined.ContentCopy, count > 0, onCopy)
            SelectionButton("收藏", Icons.Outlined.Star, count > 0, onFavorite)
            SelectionButton("导出", Icons.Outlined.Share, count > 0, onExport)
            SelectionButton("删除", Icons.Outlined.Delete, count > 0, onDelete, danger = true)
        }
    }
}

@Composable
private fun SelectionButton(
    label: String,
    icon: ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
    danger: Boolean = false,
) {
    Row(
        Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (danger) Color(0xFFFFF1F0) else Color(0xFFF2F3F5))
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            icon,
            contentDescription = label,
            tint = when {
                !enabled -> Color(0xFFB9BEC6)
                danger -> Color(0xFFD9534F)
                else -> Color(0xFF3F4650)
            },
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(5.dp))
        Text(
            label,
            fontSize = 13.sp,
            color = when {
                !enabled -> Color(0xFFB9BEC6)
                danger -> Color(0xFFD9534F)
                else -> Color(0xFF16181C)
            },
        )
    }
}

/** 多选时消息旁边的勾选圆。 */
@Composable
fun SelectionDot(selected: Boolean) {
    Box(
        Modifier
            .size(22.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(if (selected) Color(0xFF33B6FF) else Color(0x33FFFFFF)),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Text("✓", fontSize = 13.sp, color = Color.White, fontWeight = FontWeight.SemiBold)
    }
}

/** 多选入口的图标（给弹层用）。 */
val MultiSelectIcon: ImageVector get() = Icons.Outlined.Checklist
