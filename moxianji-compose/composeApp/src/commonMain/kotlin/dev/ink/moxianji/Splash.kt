package dev.ink.moxianji

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text as MaterialText
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

/**
 * 开场：水墨 + 书法，纯代码绘制（没有视频、没有外链资源）。
 * 3D 感用三层不同速度的墨点视差、绕中心旋转的墨环、墨滴景深缩放来伪造。
 */
@Composable
fun InkSplash(staticFrame: Boolean = false, onDone: () -> Unit) {
    val progress = remember { Animatable(if (staticFrame) 1f else 0f) }
    var finished by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    fun finish() {
        if (finished) return
        finished = true
        onDone()
    }
    if (!staticFrame) {
        LaunchedEffect(Unit) {
            progress.animateTo(1f, tween(durationMillis = 20000, easing = FastOutSlowInEasing))
            delay(160)
            finish()
        }
    }
    val p = progress.value
    val measurer = rememberTextMeasurer()

    Box(
        Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF06070A), Color(0xFF10151D), Color(0xFF07090C)),
                ),
            ),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val cx = size.width / 2f
            val cy = size.height * 0.44f
            val unit = size.minDimension

            // 宣纸：细纤维纹理 + 四周压暗，镜头感更厚
            for (i in 0 until 140) {
                val seed = (i * 7919 + 104729) % 104729
                val a = seed / 104729f
                val b = ((i * 6151 + 31337) % 65537) / 65537f
                val y = a * size.height
                drawLine(
                    color = Color(0xFFE8E2D4).copy(alpha = 0.018f + 0.02f * b),
                    start = Offset(0f, y),
                    end = Offset(size.width, y + (b - 0.5f) * 6f),
                    strokeWidth = 1f,
                )
            }
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, Color(0xCC03050A)),
                    center = Offset(cx, cy),
                    radius = size.maxDimension * 0.75f,
                ),
            )

            // 镜头：整幅画面缓慢推近 + 轻微平移（3D 推镜）
            withTransform({
                val zoom = 1f + 0.28f * p
                scale(zoom, zoom, pivot = Offset(cx, cy))
                translate(left = -unit * 0.05f * p, top = unit * 0.025f * p)
            }) {

            // 墨晕：慢慢散开
            val halo = 0.25f + 0.75f * p
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color(0x552F6BFF), Color(0x221A2A44), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = unit * (0.18f + 0.55f * halo),
                ),
                radius = unit * (0.18f + 0.55f * halo),
                center = Offset(cx, cy),
            )

            // 3D 墨环：三层椭圆，越远越小越淡
            for (layer in 0..2) {
                val depth = 1f - layer * 0.24f
                withTransform({
                    rotate(degrees = p * 40f * (layer + 1) * 0.4f, pivot = Offset(cx, cy))
                    scale(scaleX = depth, scaleY = depth * 0.40f, pivot = Offset(cx, cy))
                }) {
                    drawOval(
                        color = Color(0xFF2F6BFF).copy(alpha = 0.12f + 0.05f * (2 - layer)),
                        topLeft = Offset(cx - unit * 0.30f, cy - unit * 0.30f),
                        size = Size(unit * 0.60f, unit * 0.60f),
                        style = Stroke(width = 1.2f + layer * 0.8f),
                    )
                }
            }

            // 墨滴：向外飞散，近大远小
            for (i in 0 until 46) {
                val seed = (i * 9301 + 49297) % 233280
                val rnd = seed / 233280f
                val rnd2 = ((i * 4373 + 1777) % 9973) / 9973f
                val angle = rnd * 6.2832f + p * 0.4f
                val travel = (0.04f + rnd2 * 0.42f) * p
                val dist = unit * travel
                val radius = unit * (0.004f + 0.012f * rnd2) * (0.4f + 0.9f * p)
                drawCircle(
                    color = Color(0xFFBFD3FF).copy(alpha = (1f - travel).coerceIn(0f, 1f) * 0.5f),
                    radius = radius,
                    center = Offset(cx + cos(angle) * dist, cy + sin(angle) * dist * 0.62f),
                )
            }

            // 书法横画：从中间向两边拉开的笔锋
            val strokeP = ((p - 0.30f) / 0.45f).coerceIn(0f, 1f)
            if (strokeP > 0f) {
                val half = size.width * 0.20f * strokeP
                val y = cy + unit * 0.30f
                val path = Path().apply {
                    moveTo(cx - half, y)
                    cubicTo(cx - half * 0.3f, y - 10f, cx + half * 0.3f, y + 10f, cx + half, y)
                }
                drawPath(
                    path = path,
                    color = Color(0xFFE9EFFA).copy(alpha = 0.75f * strokeP),
                    style = Stroke(width = 2.5f + 4.5f * strokeP),
                )
            }

            // 标题：墨迹散开后浮现
            val titleAlpha = ((p - 0.45f) / 0.35f).coerceIn(0f, 1f)
            if (titleAlpha > 0f) {
                val title = measurer.measure(
                    "墨线机",
                    TextStyle(
                        fontSize = 46.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 10.sp,
                        color = Color.White.copy(alpha = titleAlpha),
                    ),
                )
                drawText(
                    textLayoutResult = title,
                    topLeft = Offset(cx - title.size.width / 2f, cy - title.size.height / 2f - unit * 0.05f),
                )
            }

            val subAlpha = ((p - 0.72f) / 0.28f).coerceIn(0f, 1f)
            if (subAlpha > 0f) {
                val sub = measurer.measure(
                    "一支笔，一整台 AI 手机",
                    TextStyle(
                        fontSize = 13.sp,
                        letterSpacing = 3.sp,
                        color = Color(0xFF9FB4D6).copy(alpha = subAlpha),
                    ),
                )
                drawText(
                    textLayoutResult = sub,
                    topLeft = Offset(cx - sub.size.width / 2f, cy + unit * 0.14f),
                )
            }
            }
        }
        if (!staticFrame) MaterialText(
            "跳过",
            color = Color(0xFF8A9099).copy(alpha = 0.8f),
            fontSize = 13.sp,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(24.dp)
                .clickable { finish() },
        )
    }
}
