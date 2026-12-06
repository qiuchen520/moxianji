package dev.ink.moxianji.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * 气泡里的轻量 Markdown：代码块、行内代码、粗体、斜体、引用、标题、列表。
 * 不引第三方渲染库（体积和版本兼容都不划算），够聊天用。
 */
@Composable
fun MoxMarkdown(
    text: String,
    color: Color,
    fontSize: Float = 15f,
    modifier: Modifier = Modifier,
) {
    val segments = androidx.compose.runtime.remember(text) { splitCodeFences(text) }
    Column(modifier.fillMaxWidth()) {
        segments.forEach { (isCode, body) ->
            if (isCode) {
                Text(
                    body.trimEnd(),
                    fontSize = (fontSize - 1.5f).sp,
                    color = color,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0x11000000))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                )
            } else if (body.isNotBlank()) {
                Text(
                    androidx.compose.runtime.remember(body) { inlineMarkdown(body.trim('\n')) },
                    fontSize = fontSize.sp,
                    color = color,
                )
            }
        }
    }
}

/** 按 ``` 切成「普通文本 / 代码」交替的段。 */
private fun splitCodeFences(text: String): List<Pair<Boolean, String>> {
    val out = mutableListOf<Pair<Boolean, String>>()
    var index = 0
    while (index < text.length) {
        val start = text.indexOf("```", index)
        if (start < 0) {
            out.add(false to text.substring(index))
            break
        }
        if (start > index) out.add(false to text.substring(index, start))
        val lineEnd = text.indexOf('\n', start)
        val bodyStart = if (lineEnd < 0) start + 3 else lineEnd + 1
        val close = text.indexOf("```", bodyStart)
        if (close < 0) {
            out.add(true to text.substring(bodyStart))
            index = text.length
        } else {
            out.add(true to text.substring(bodyStart, close))
            index = close + 3
        }
    }
    return out
}

/** 行内样式：**粗**、*斜*、`代码`、# 标题、> 引用、- 列表。 */
fun inlineMarkdown(text: String): AnnotatedString = buildAnnotatedString {
    val lines = text.split('\n')
    lines.forEachIndexed { lineIndex, rawLine ->
        var line = rawLine
        var prefixStyle: SpanStyle? = null
        when {
            line.startsWith("### ") -> {
                line = line.removePrefix("### ")
                prefixStyle = SpanStyle(fontWeight = FontWeight.SemiBold)
            }
            line.startsWith("## ") -> {
                line = line.removePrefix("## ")
                prefixStyle = SpanStyle(fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
            }
            line.startsWith("# ") -> {
                line = line.removePrefix("# ")
                prefixStyle = SpanStyle(fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
            line.startsWith("> ") -> {
                line = "│ " + line.removePrefix("> ")
                prefixStyle = SpanStyle(color = Color(0xFF6E7681))
            }
            Regex("^[-*] ").containsMatchIn(line) -> line = "• " + line.substring(2)
        }
        appendInline(line, prefixStyle)
        if (lineIndex != lines.lastIndex) append('\n')
    }
}

private fun AnnotatedString.Builder.appendInline(line: String, base: SpanStyle?) {
    var i = 0
    val plain = StringBuilder()
    fun flush() {
        if (plain.isEmpty()) return
        if (base != null) withStyle(base) { append(plain.toString()) } else append(plain.toString())
        plain.clear()
    }
    while (i < line.length) {
        // 行内代码
        if (line[i] == '`') {
            val end = line.indexOf('`', i + 1)
            if (end > i) {
                flush()
                withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = Color(0x11000000))) {
                    append(line.substring(i + 1, end))
                }
                i = end + 1
                continue
            }
        }
        // 粗体
        if (line.startsWith("**", i)) {
            val end = line.indexOf("**", i + 2)
            if (end > i) {
                flush()
                withStyle((base ?: SpanStyle()).merge(SpanStyle(fontWeight = FontWeight.SemiBold))) {
                    append(line.substring(i + 2, end))
                }
                i = end + 2
                continue
            }
        }
        // 斜体（RP 的动作描写）
        if (line[i] == '*') {
            val end = line.indexOf('*', i + 1)
            if (end > i + 1) {
                flush()
                withStyle((base ?: SpanStyle()).merge(SpanStyle(fontStyle = FontStyle.Italic))) {
                    append(line.substring(i + 1, end))
                }
                i = end + 1
                continue
            }
        }
        plain.append(line[i])
        i += 1
    }
    flush()
}
