package dev.ink.moxianji

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Ink = Color(0xFF1C1E22)
private val Muted = Color(0xFF8A8F98)

private const val CONTENT_MAX_WIDTH = 540

/** 墨线机桌面（Compose Multiplatform 版）。 */
@Composable
fun App(clockText: String) {
    MaterialTheme(colorScheme = lightColorScheme(background = Color(0xFFF5F6F8))) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFFF8FAFE),
                            Color(0xFFE9EFF8),
                            Color(0xFFF7F1F4),
                        ),
                    ),
                ),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = CONTENT_MAX_WIDTH.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
            ) {
                Spacer(Modifier.height(18.dp))
                StatusBar(clockText)
                Spacer(Modifier.height(16.dp))
                ClockWidget(clockText)
                Spacer(Modifier.height(18.dp))
                QuoteWidget()
                Spacer(Modifier.height(20.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    AppIcon(
                        icon = Icons.Outlined.ChatBubbleOutline,
                        tint = Color(0xFF4A93FF),
                        label = "聊天",
                        modifier = Modifier.weight(1f),
                    )
                    AppIcon(
                        icon = Icons.Outlined.PersonOutline,
                        tint = Color(0xFFFF9A4A),
                        label = "角色",
                        modifier = Modifier.weight(1f),
                    )
                    AppIcon(
                        icon = Icons.Outlined.PhotoLibrary,
                        tint = Color(0xFF8E6BFF),
                        label = "相册",
                        modifier = Modifier.weight(1f),
                    )
                    AppIcon(
                        icon = Icons.Outlined.MenuBook,
                        tint = Color(0xFF3FB979),
                        label = "日记",
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    AppIcon(
                        icon = Icons.Outlined.Settings,
                        tint = Color(0xFF7C8796),
                        label = "设置",
                        modifier = Modifier.weight(1f),
                    )
                    PhotoSlot(modifier = Modifier.weight(1f))
                    PhotoSlot(modifier = Modifier.weight(1f))
                    Spacer(Modifier.weight(1f))
                }
                Spacer(Modifier.weight(1f))
                PageDots()
                Spacer(Modifier.height(12.dp))
                Dock()
                Spacer(Modifier.height(18.dp))
            }
        }
    }
}

@Composable
private fun StatusBar(clockText: String) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(clockText, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.weight(1f))
        Text("信号  Wi-Fi  电亮", color = Muted, fontSize = 10.sp)
        Spacer(Modifier.size(8.dp))
        Text("未接模型", color = Muted, fontSize = 10.sp)
    }
}

@Composable
private fun ClockWidget(clockText: String) {
    Column {
        Text(
            text = clockText,
            color = Ink,
            fontSize = 52.sp,
            fontWeight = FontWeight.Light,
        )
        Text("12月1日 周一", color = Muted, fontSize = 12.sp)
    }
}

@Composable
private fun QuoteWidget() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Color.White.copy(alpha = 0.45f))
            .border(1.dp, Color.White.copy(alpha = 0.65f), RoundedCornerShape(24.dp))
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("诗意", color = Color(0xFFB4544E), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.size(12.dp))
        Text(
            "山静似太古，日长如小年。",
            color = Ink,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
        )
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
                .size(62.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.92f),
                            tint.copy(alpha = 0.14f),
                        ),
                    ),
                )
                .border(1.dp, Color.White.copy(alpha = 0.9f), RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(label, color = Ink, fontSize = 11.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun PhotoSlot(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .height(62.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.35f))
            .border(1.dp, Color.White.copy(alpha = 0.6f), RoundedCornerShape(18.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            Icons.Outlined.Wallpaper,
            contentDescription = "图片位",
            tint = Muted.copy(alpha = 0.7f),
            modifier = Modifier.size(22.dp),
        )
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
                .clip(RoundedCornerShape(26.dp))
                .background(Color.White.copy(alpha = 0.38f))
                .border(1.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(26.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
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
            .size(46.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.White.copy(alpha = 0.55f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
    }
}
