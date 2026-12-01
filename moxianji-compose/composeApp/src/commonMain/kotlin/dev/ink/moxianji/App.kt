package dev.ink.moxianji

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Ink = Color(0xFF1C1E22)
private val Muted = Color(0xFF8A8F98)

private val Wallpaper = Brush.linearGradient(
    colors = listOf(Color(0xFFF8FAFE), Color(0xFFE9EFF8), Color(0xFFF7F1F4)),
)

/** 宽屏上把桌面放进一个手机壳里，避免平板拉成一盘散沙。 */
private val PHONE_WIDTH = 402.dp

@Composable
fun App(clockText: String) {
    MaterialTheme(colorScheme = lightColorScheme(background = Color(0xFFF5F6F8))) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxSize().background(Wallpaper),
            contentAlignment = Alignment.Center,
        ) {
            val wide = maxWidth > 720.dp
            if (wide) {
                Box(
                    modifier = Modifier
                        .width(PHONE_WIDTH)
                        .height(minOf(maxHeight - 80.dp, 860.dp))
                        .shadow(30.dp, RoundedCornerShape(48.dp))
                        .clip(RoundedCornerShape(48.dp))
                        .background(Wallpaper),
                ) {
                    DesktopContent(clockText, padding = 18.dp)
                }
            } else {
                DesktopContent(clockText, padding = 20.dp)
            }
        }
    }
}

@Composable
private fun DesktopContent(clockText: String, padding: Dp) {
    Column(
        modifier = Modifier
            .widthIn(max = 540.dp)
            .fillMaxWidth()
            .padding(horizontal = padding),
    ) {
        Spacer(Modifier.height(26.dp))
        ClockWidget(clockText)
        Spacer(Modifier.height(18.dp))

        // 第一排：5 个应用，网格对齐
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AppIcon(Icons.Outlined.ChatBubbleOutline, Color(0xFF4A93FF), "聊天",
                Modifier.weight(1f))
            AppIcon(Icons.Outlined.PersonOutline, Color(0xFFFF9A4A), "角色",
                Modifier.weight(1f))
            AppIcon(Icons.Outlined.PhotoLibrary, Color(0xFF8E6BFF), "相册",
                Modifier.weight(1f))
            AppIcon(Icons.Outlined.MenuBook, Color(0xFF3FB979), "日记",
                Modifier.weight(1f))
            AppIcon(Icons.Outlined.Settings, Color(0xFF7C8796), "设置",
                Modifier.weight(1f))
        }

        Spacer(Modifier.height(20.dp))

        // 第二排：整齐的小组件（诗句 2×1）
        Row(modifier = Modifier.fillMaxWidth()) {
            QuoteWidget(
                modifier = Modifier
                    .weight(2f)
                    .height(78.dp),
            )
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.weight(1f))
        }

        Spacer(Modifier.weight(1f))
        PageDots()
        Spacer(Modifier.height(12.dp))
        Dock()
        Spacer(Modifier.height(18.dp))
    }
}

@Composable
private fun ClockWidget(clockText: String) {
    Column {
        Text(clockText, color = Ink, fontSize = 52.sp, fontWeight = FontWeight.Light)
        Text("12月1日 周一", color = Muted, fontSize = 12.sp)
    }
}

@Composable
private fun QuoteWidget(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White.copy(alpha = 0.5f))
            .border(1.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(22.dp))
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text("诗意", color = Color(0xFFB4544E), fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(4.dp))
        Text("山静似太古", color = Ink, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        Text("日长如小年", color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun AppIcon(
    icon: ImageVector,
    tint: Color,
    label: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.92f),
                            tint.copy(alpha = 0.14f),
                        ),
                    ),
                )
                .border(1.dp, Color.White.copy(alpha = 0.9f), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(25.dp))
        }
        Spacer(Modifier.height(5.dp))
        Text(label, color = Ink, fontSize = 10.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun PageDots() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(Ink))
        Spacer(Modifier.size(7.dp))
        Box(Modifier.size(6.dp).clip(CircleShape).background(Ink.copy(alpha = 0.22f)))
        Spacer(Modifier.size(7.dp))
        Box(Modifier.size(6.dp).clip(CircleShape).background(Ink.copy(alpha = 0.22f)))
    }
}

@Composable
private fun Dock() {
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Row(
            modifier = Modifier
                .shadow(18.dp, RoundedCornerShape(28.dp))
                .clip(RoundedCornerShape(28.dp))
                .background(Color.White.copy(alpha = 0.42f))
                .border(1.dp, Color.White.copy(alpha = 0.6f), RoundedCornerShape(28.dp))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DockIcon(Icons.Outlined.ChatBubbleOutline, Color(0xFF4A93FF))
            DockIcon(Icons.Outlined.PersonOutline, Color(0xFFFF9A4A))
            DockIcon(Icons.Outlined.PhotoLibrary, Color(0xFF8E6BFF))
            DockIcon(Icons.Outlined.Settings, Color(0xFF7C8796))
        }
    }
}

@Composable
private fun DockIcon(icon: ImageVector, tint: Color) {
    Box(
        modifier = Modifier
            .size(52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White.copy(alpha = 0.62f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(26.dp))
    }
}
