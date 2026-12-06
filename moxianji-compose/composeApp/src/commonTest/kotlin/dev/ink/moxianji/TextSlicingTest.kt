package dev.ink.moxianji.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TextSlicingTest {

    @Test
    fun groupReplyBecomesMultipleBubbles() {
        val parts = TextSlicing.sliceReply(
            text = "小明：嗨\n*他挥了挥手*\n小红：你好呀",
            members = listOf("小明", "小红"),
        )
        assertEquals(3, parts.size)
        assertEquals(Slice("小明", "嗨"), parts[0])
        assertEquals("他挥了挥手", parts[1].text)
        assertTrue(parts[1].narration)
        assertEquals("小红", parts[2].speaker)
        assertEquals("你好呀", parts[2].text)
    }

    @Test
    fun unknownPrefixFallsBackToSingleSpeaker() {
        val parts = TextSlicing.sliceReply(
            text = "旁白君：这是谁？",
            members = listOf("小明"),
            fallbackSpeaker = "群友",
        )
        assertEquals(1, parts.size)
        assertEquals("群友", parts[0].speaker)
        assertTrue(parts[0].text.contains("旁白君"))
    }

    @Test
    fun privateChatKeepsRealisticSplitting() {
        val parts = TextSlicing.sliceReply(
            text = "今天天气特别好，阳光晒在身上暖洋洋的。我们去河边散步吧，顺便买点吃的回来。晚上再一起看电影。",
            maxBubbles = 3,
        )
        assertEquals(3, parts.size)
        assertTrue(parts.all { it.speaker.isEmpty() && !it.narration })
    }

    @Test
    fun blankLinesBecomeSeparateBubbles() {
        // 模型用空行表示「下一条消息」：这是 RP 最常用的切分写法
        val parts = TextSlicing.sliceReply(
            text = "你来了。\n\n路上有点堵。\n\n先坐吧。",
            maxBubbles = 5,
        )
        assertEquals(3, parts.size)
        assertEquals(listOf("你来了。", "路上有点堵。", "先坐吧。"), parts.map { it.text })
    }

    @Test
    fun dividerLinesAlsoSplit() {
        val parts = TextSlicing.splitBubbles("第一句\n---\n第二句\n***\n第三句", maxBubbles = 5)
        assertEquals(3, parts.size)
    }

    @Test
    fun tooManyBubblesAreMergedIntoLast() {
        val parts = TextSlicing.splitBubbles("一\n\n二\n\n三\n\n四", maxBubbles = 2)
        assertEquals(2, parts.size)
        assertTrue(parts.last().contains("三") && parts.last().contains("四"))
    }

    @Test
    fun parenthesisIsNarration() {
        val parts = TextSlicing.sliceReply(text = "（她低头笑了笑）", fallbackSpeaker = "小墨")
        assertEquals(1, parts.size)
        assertTrue(parts[0].narration)
        assertEquals("她低头笑了笑", parts[0].text)
    }
}
