package dev.ink.moxianji.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 墨线机通用外观：所有设置类页面的统一底色与卡片。 */
val MoxBg = Color(0xFFF5F6F8)
val MoxInk = Color(0xFF16181C)
val MoxSub = Color(0xFF8A9099)
val MoxHairline = Color(0xFFE9EBEF)
val MoxAccent = Color(0xFF2F6BFF)
val MoxAccentSoft = Color(0xFFE4EFFF)
val MoxCardShape = RoundedCornerShape(20.dp)

/** 顶栏：45dp 圆形返回 + 标题/副标题。 */
@Composable
fun MoxBar(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(Color.White, CircleShape)
                .border(1.dp, MoxHairline, CircleShape).clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Outlined.ChevronLeft, contentDescription = "返回", tint = MoxInk, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = MoxInk)
            if (subtitle != null) Text(subtitle, fontSize = 12.sp, color = MoxSub, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        trailing?.invoke()
    }
}

/** 分组小标题。 */
@Composable
fun MoxSection(text: String) {
    Text(
        text,
        fontSize = 12.sp,
        color = MoxSub,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(start = 6.dp, top = 10.dp, bottom = 6.dp),
    )
}

/** 白色圆角卡片，内容自动纵向排列。 */
@Composable
fun MoxGroup(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MoxCardShape)
            .background(Color.White, MoxCardShape),
    ) { content() }
}

/** 卡片里的一行：图标块 + 标题/副标题 + 右箭头。 */
@Composable
fun MoxNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    tint: Color = MoxAccent,
    showDivider: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(tint.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 15.sp, color = MoxInk, fontWeight = FontWeight.Medium)
            if (!subtitle.isNullOrBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, fontSize = 12.sp, color = MoxSub, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MoxHairline, modifier = Modifier.size(18.dp))
    }
    if (showDivider) {
        Box(Modifier.fillMaxWidth().padding(start = 64.dp).height(1.dp).background(MoxHairline))
    }
}

/** 输入行：上面标签，下面白底描边框；占位符和输入文字放同一个 Box，输入时不会跳位置。 */
@Composable
fun MoxField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    placeholder: String = "",
    secret: Boolean = false,
    multiline: Boolean = false,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
        Text(label, fontSize = 12.sp, color = MoxSub)
        Spacer(Modifier.height(6.dp))
        val shape = RoundedCornerShape(16.dp)
        val focus = androidx.compose.runtime.remember { androidx.compose.ui.focus.FocusRequester() }
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = if (multiline) 96.dp else 48.dp)
                .clip(shape)
                .background(MoxBg, shape)
                .border(1.dp, MoxHairline, shape)
                .clickable { focus.requestFocus() }
                .padding(horizontal = 14.dp, vertical = if (multiline) 12.dp else 0.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            BasicTextField(
                value = value,
                onValueChange = onChange,
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                singleLine = !multiline,
                minLines = if (multiline) 3 else 1,
                textStyle = TextStyle(fontSize = 15.sp, color = MoxInk, lineHeight = 20.sp),
                cursorBrush = SolidColor(MoxAccent),
                visualTransformation = if (secret) androidx.compose.ui.text.input.PasswordVisualTransformation()
                else androidx.compose.ui.text.input.VisualTransformation.None,
                decorationBox = { inner ->
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                        if (value.isEmpty()) Text(placeholder, fontSize = 15.sp, color = MoxSub)
                        inner()
                    }
                },
            )
        }
    }
}

/** 主按钮：蓝色胶囊。 */
@Composable
fun MoxPrimaryButton(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(52.dp)
            .clip(RoundedCornerShape(26.dp))
            .background(if (enabled) MoxAccent else MoxHairline)
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontSize = 15.sp, fontWeight = FontWeight.Medium, color = Color.White)
    }
}

/** 小胶囊 chip。 */
@Composable
fun MoxChip(text: String, selected: Boolean = false, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Text(
        text,
        fontSize = 13.sp,
        color = if (selected) Color.White else MoxInk,
        modifier = Modifier
            .clip(shape)
            .background(if (selected) MoxAccent else Color.White, shape)
            .border(1.dp, if (selected) MoxAccent else MoxHairline, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

/** 轻提示卡片。 */
@Composable
fun MoxNotice(text: String, error: Boolean = false) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(if (error) Color(0xFFFFEDEC) else MoxAccentSoft, shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(8.dp).clip(CircleShape).background(if (error) Color(0xFFD9534F) else MoxAccent),
        )
        Spacer(Modifier.width(10.dp))
        Text(text, fontSize = 13.sp, color = if (error) Color(0xFFB33A34) else Color(0xFF1F3F7A))
    }
}

/** 页面骨架：底色 + 顶栏 + 可滚动内容。 */
@Composable
fun MoxPage(title: String, subtitle: String? = null, onBack: () -> Unit, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().background(MoxBg)) {
        MoxBar(title, subtitle, onBack)
        // 内容区必须有确定高度，页面才能正常上下滚动
        Box(Modifier.weight(1f).fillMaxWidth()) { content() }
    }
}

/** 统一头像：优先本地图片，其次打包资源（小墨），最后纯色字母。 */
@Composable
fun MoxAvatar(
    imagePath: String?,
    fallback: String,
    color: Color,
    size: androidx.compose.ui.unit.Dp,
    onClick: (() -> Unit)? = null,
) {
    val shape = androidx.compose.foundation.shape.CircleShape
    androidx.compose.foundation.layout.Box(
        Modifier
            .size(size)
            .clip(shape)
            .background(color, shape)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        when {
            imagePath == "res:xiaomo" -> {
                val path = androidx.compose.runtime.remember { dev.ink.moxianji.XiaomoAvatar.path() }
                dev.ink.moxianji.LocalImage(path, Modifier.fillMaxWidth().height(size))
            }
            !imagePath.isNullOrBlank() -> dev.ink.moxianji.LocalImage(imagePath, Modifier.fillMaxWidth().height(size))
            else -> Text(
                fallback.take(1).ifBlank { "?" },
                fontSize = (size.value * 0.4f).sp,
                color = Color.White,
            )
        }
    }
}
