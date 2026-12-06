package dev.ink.moxianji

import dev.ink.moxianji.domain.KvCodec
import kotlin.test.Test
import kotlin.test.assertEquals

class KvCodecTest {

    @Test
    fun pipeAndNewlineSurviveRoundTrip() {
        val samples = listOf(
            "普通文本",
            "markdown 表格 | a | b |",
            "第一行\n第二行",
            "反斜杠 \\ 和 \\p 字面量",
            "全部混在一起 |\n\\p|",
            "",
        )
        samples.forEach { text ->
            assertEquals(text, KvCodec.unesc(KvCodec.esc(text)))
        }
    }

    @Test
    fun fieldsKeepTheirBoundaries() {
        // 模拟「| 分隔的一行多字段」存盘：字段里的竖线不能把行切开
        val fields = listOf("a|b", "c\nd", "e\\f")
        val line = fields.joinToString("|") { KvCodec.esc(it) }
        val back = line.split("|")
        assertEquals(3, back.size)
        assertEquals(fields, back.map { KvCodec.unesc(it) })
    }

    @Test
    fun legacyTextStillReads() {
        // 老数据里没有 \p，普通文本和 \n 还要能读
        assertEquals("老消息\n第二行", KvCodec.unesc("老消息\\n第二行"))
        assertEquals("100% 全角／斜杠", KvCodec.unesc("100% 全角／斜杠"))
    }
}
