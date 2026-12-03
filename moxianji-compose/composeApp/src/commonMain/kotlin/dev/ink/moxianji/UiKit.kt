package dev.ink.moxianji

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.nadeemiqbal.liquidglass.LiquidGlassState
import io.github.nadeemiqbal.liquidglass.liquidGlass
import top.yukonga.miuix.kmp.basic.Button
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * 全 App 共用的 Miuix 组件。各页面只从这里拿按钮/卡片/输入框，
 * 以后换样式只改这一处。
 */

/** liquid-glass 的共享状态：App 里 rememberLiquidGlassState() 提供，各页面取。null = 不用玻璃。 */
val LocalGlass = staticCompositionLocalOf<LiquidGlassState?> { null }

/** 卡片统一的柔和投影：浅灰底 + 白卡 + 一点点影子 = 不脏也不平。 */
fun Modifier.cardShadow(shape: Shape = RoundedCornerShape(20.dp)): Modifier =
    shadow(
        elevation = 6.dp,
        shape = shape,
        clip = false,
        ambientColor = Color(0x14000000),
        spotColor = Color(0x0D000000),
    )

/** 玻璃表面：能模糊的平台真模糊，API<31 自动降级成着色 + 边缘高光（零离屏分配）。 */
@Composable
fun Modifier.glassSurface(
    shape: Shape = RoundedCornerShape(18.dp),
    tint: Color = Color.White.copy(alpha = 0.55f),
): Modifier {
    val state = LocalGlass.current
    return if (state == null) {
        background(Color.White.copy(alpha = 0.82f), shape).border(1.dp, Color(0xFFEDEDED), shape)
    } else {
        liquidGlass(state = state, shape = shape, tint = tint)
    }
}

/** 圆形返回键：一个圆圈里一个 ‹，全 App 统一。 */
@Composable
fun MxBackButton(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.size(44.dp),
        shape = CircleShape,
        color = Ink.copy(alpha = 0.06f),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
            Icon(
                imageVector = Icons.Outlined.ChevronLeft,
                contentDescription = "返回",
                tint = Ink,
                modifier = Modifier.size(26.dp),
            )
        }
    }
}

/** 圆形小按钮：聊天输入条左边的「＋」这类。 */
@Composable
fun MxCircleButton(text: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.size(44.dp),
        shape = CircleShape,
        color = MiuixTheme.colorScheme.secondaryContainer,
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
            androidx.compose.material3.Text(text, color = Ink, fontSize = 20.sp)
        }
    }
}

/** 页面顶栏：圆形返回键 + 标题，Miuix 风格。 */
@Composable
fun MxHeader(title: String, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    SmallTopAppBar(
        title = title,
        color = Color.Transparent,
        defaultWindowInsetsPadding = false,
        navigationIcon = { MxBackButton(onBack) },
        actions = actions,
    )
}

/** 主按钮 / 次按钮。 */
@Composable
fun MxButton(
    text: String,
    modifier: Modifier = Modifier,
    primary: Boolean = true,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    Button(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        cornerRadius = 18.dp,
        minHeight = 46.dp,
        colors = if (primary) {
            ButtonDefaults.buttonColorsPrimary()
        } else {
            ButtonDefaults.buttonColors(color = Color.White, contentColor = Ink)
        },
    ) {
        Text(text, fontSize = 13.sp)
    }
}

/** 小chip：开关式选项（背景、字号、气泡数这类）。 */
@Composable
fun MxChip(text: String, selected: Boolean, enabled: Boolean = true, onClick: () -> Unit) {
    TextButton(
        text = text,
        onClick = onClick,
        enabled = enabled,
        cornerRadius = 14.dp,
        minWidth = 0.dp,
        minHeight = 36.dp,
        colors = ButtonDefaults.textButtonColors(
            color = if (selected) {
                MiuixTheme.colorScheme.primary
            } else {
                Color.White.copy(alpha = 0.9f)
            },
            textColor = if (selected) {
                MiuixTheme.colorScheme.onPrimary
            } else {
                Ink
            },
        ),
        insideMargin = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
    )
}

/** 输入框（地址、密钥、名字…）。 */
@Composable
fun MxField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    secret: Boolean = false,
) {
    TextField(
        value = value,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth().padding(bottom = 12.dp),
        label = label,
        useLabelAsPlaceholder = true,
        singleLine = true,
        cornerRadius = 14.dp,
        visualTransformation = if (secret) {
            PasswordVisualTransformation()
        } else {
            VisualTransformation.None
        },
    )
}

/** 卡片容器。 */
@Composable
fun MxCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = modifier.cardShadow(RoundedCornerShape(20.dp)),
        cornerRadius = 20.dp,
        insideMargin = PaddingValues(16.dp),
        content = content,
    )
}
