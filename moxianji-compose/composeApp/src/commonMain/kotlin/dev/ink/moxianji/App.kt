package dev.ink.moxianji

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Ink = Color(0xFF1C1E22)
private val Muted = Color(0xFF8A8F98)
private val Line = Color(0xFFE9EBEF)

/** 墨线机桌面：Compose Multiplatform 版的第一版视觉基准。 */
@Composable
fun App(clockText: String) {
    MaterialTheme(colorScheme = lightColorScheme(background = Color(0xFFF5F6F8))) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFF8FAFE),
                            Color(0xFFE9EFF8),
                            Color(0xFFF7F1F4),
                        ),
                    ),
                ),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 18.dp),
            ) {
                Spacer(Modifier.height(14.dp))
                StatusBar(clockText)
                Spacer(Modifier.height(14.dp))
                ClockWidget(clockText)
                Spacer(Modifier.height(24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AppIcon(
                        glyph = "聊",
                        colors = listOf(Color(0xFF58A6FF), Color(0xFF2F7BFF)),
                        label = "聊天",
                        modifier = Modifier.weight(1f),
                    )
                    AppIcon(
                        glyph = "角",
                        colors = listOf(Color(0xFFFFBB7A), Color(0xFFFF8A3D)),
                        label = "角色",
                        modifier = Modifier.weight(1f),
                    )
                    AppIcon(
                        glyph = "画",
                        colors = listOf(Color(0xFFBFA6FF), Color(0xFF8E6BFF)),
                        label = "相册",
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AppIcon(
                        glyph = "日",
                        colors = listOf(Color(0xFF7BDBAA), Color(0xFF3FB979)),
                        label = "日记",
                        modifier = Modifier.weight(1f),
                    )
                    AppIcon(
                        glyph = "设",
                        colors = listOf(Color(0xFFB4BECB), Color(0xFF7C8796)),
                        label = "设置",
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.weight(1f))
                }
                Spacer(Modifier.weight(1f))
                PageDots()
                Spacer(Modifier.height(10.dp))
                Dock()
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}

@Composable
private fun StatusBar(clockText: String) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(clockText, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.weight(1f))
        Text("信号", color = Muted, fontSize = 10.sp)
        Spacer(Modifier.size(6.dp))
        Text("Wi-Fi", color = Muted, fontSize = 10.sp)
        Spacer(Modifier.size(6.dp))
        Text("电量", color = Muted, fontSize = 10.sp)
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
            fontSize = 54.sp,
            fontWeight = FontWeight.Light,
        )
        Text(
            text = "12月1日 周一",
            color = Muted,
            fontSize = 12.sp,
        )
    }
}

@Composable
private fun AppIcon(
    glyph: String,
    colors: List<Color>,
    label: String,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(62.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.linearGradient(colors)),
            contentAlignment = Alignment.Center,
        ) {
            Text(glyph, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.height(6.dp))
        Text(label, color = Ink, fontSize = 11.sp, textAlign = TextAlign.Center)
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
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(30.dp))
                .background(Color.White.copy(alpha = 0.55f))
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            DockIcon("聊", listOf(Color(0xFF58A6FF), Color(0xFF2F7BFF)))
            DockIcon("角", listOf(Color(0xFFFFBB7A), Color(0xFFFF8A3D)))
            DockIcon("画", listOf(Color(0xFFBFA6FF), Color(0xFF8E6BFF)))
            DockIcon("设", listOf(Color(0xFFB4BECB), Color(0xFF7C8796)))
        }
    }
}

@Composable
private fun DockIcon(glyph: String, colors: List<Color>) {
    Box(
        modifier = Modifier
            .size(52.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(Brush.linearGradient(colors)),
        contentAlignment = Alignment.Center,
    ) {
        Text(glyph, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Medium)
    }
}
