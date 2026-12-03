package dev.ink.moxianji

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 聊天气泡形状（照 Chirp 的 ChatBubbleShape 搬过来的）：
 * 圆角矩形 + 底部一个三角小尾巴，尾巴在左就是对方、在右就是自己。
 */
enum class BubbleSide { LEFT, RIGHT }

class ChatBubbleShape(
    private val side: BubbleSide,
    private val triangleSize: Dp = 10.dp,
    private val cornerRadius: Dp = 18.dp,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val tail = with(density) { triangleSize.toPx() }
        val radius = with(density) { cornerRadius.toPx() }
        val effective = when (layoutDirection) {
            LayoutDirection.Ltr -> side
            LayoutDirection.Rtl -> if (side == BubbleSide.LEFT) BubbleSide.RIGHT else BubbleSide.LEFT
        }
        val path = when (effective) {
            BubbleSide.LEFT -> {
                val body = Path().apply {
                    addRoundRect(
                        RoundRect(
                            left = tail,
                            top = 0f,
                            right = size.width,
                            bottom = size.height,
                            cornerRadius = CornerRadius(radius, radius),
                        ),
                    )
                }
                val tri = Path().apply {
                    moveTo(0f, size.height)
                    lineTo(tail, size.height - radius)
                    lineTo(tail + radius, size.height)
                    close()
                }
                Path.combine(PathOperation.Union, body, tri)
            }

            BubbleSide.RIGHT -> {
                val body = Path().apply {
                    addRoundRect(
                        RoundRect(
                            left = 0f,
                            top = 0f,
                            right = size.width - tail,
                            bottom = size.height,
                            cornerRadius = CornerRadius(radius, radius),
                        ),
                    )
                }
                val tri = Path().apply {
                    moveTo(size.width, size.height)
                    lineTo(size.width - tail, size.height - radius)
                    lineTo(size.width - tail - radius, size.height)
                    close()
                }
                Path.combine(PathOperation.Union, body, tri)
            }
        }
        return Outline.Generic(path)
    }
}

/** 一条消息气泡：上面一行小字（谁 + 时间），下面是内容，尾巴朝说话人。 */
@Composable
fun ChatBubble(
    text: String,
    time: String,
    modifier: Modifier = Modifier,
    sender: String? = null,
    mine: Boolean = false,
    color: Color = Color.White,
    contentColor: Color = MiuixTheme.colorScheme.onSurface,
    onLongPress: (() -> Unit)? = null,
) {
    val side = if (mine) BubbleSide.RIGHT else BubbleSide.LEFT
    val inner = Modifier
        .width(IntrinsicSize.Max)
        .then(
            if (onLongPress != null) {
                Modifier.longPressable(onLongPress)
            } else {
                Modifier
            },
        )
        .clip(ChatBubbleShape(side))
        .background(color)
        .padding(
            start = if (mine) 14.dp else 14.dp + 10.dp,
            end = if (mine) 14.dp + 10.dp else 14.dp,
            top = 10.dp,
            bottom = 10.dp,
        )
    Column(inner, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (!sender.isNullOrBlank() || time.isNotEmpty()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (!sender.isNullOrBlank()) {
                    MiuixText(
                        sender,
                        style = MiuixTheme.textStyles.footnote2,
                        color = contentColor.copy(alpha = 0.65f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                }
                Spacer(Modifier.weight(1f))
                if (time.isNotEmpty()) {
                    Spacer(Modifier.width(12.dp))
                    MiuixText(
                        time,
                        style = MiuixTheme.textStyles.footnote2,
                        color = contentColor.copy(alpha = 0.6f),
                    )
                }
            }
        }
        Text(
            text = text,
            color = contentColor,
            fontSize = 16.sp,
            lineHeight = 23.sp,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/** 长按：用 Compose foundation 的手势，不额外引依赖。 */
private fun Modifier.longPressable(onLongPress: () -> Unit): Modifier =
    this.pointerInput(Unit) {
        detectTapGestures(onLongPress = { onLongPress() })
    }

/** 聊天气泡的柔和色（Chirp 的 cake 色系），群聊里按说话人分配。 */
val CakeBubbles = listOf(
    Color(0xFFD9FFF2),
    Color(0xFFD9E8FF),
    Color(0xFFF0D9FF),
    Color(0xFFFFE0E6),
    Color(0xFFFFF9D9),
    Color(0xFFDEFFD9),
    Color(0xFFFFE8D9),
    Color(0xFFE6D9FF),
)
