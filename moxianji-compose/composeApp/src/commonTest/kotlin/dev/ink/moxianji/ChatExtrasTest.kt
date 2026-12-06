package dev.ink.moxianji

import dev.ink.moxianji.domain.StoredMessage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ChatExtrasTest {

    private fun message(role: String, text: String, ts: Long, speaker: String = "") =
        StoredMessage(role = role, text = text, ts = ts, speaker = speaker)

    @Test
    fun favoritesSurviveEscapingAndSorting() {
        val store = FavoritesStore(MemoryLayoutStore)
        assertTrue(
            store.toggle(
                FavoriteItem("c1", "小墨", "assistant", "小墨", "第一行\n第二行 | 竖线", 100L),
            ),
        )
        assertTrue(store.toggle(FavoriteItem("c1", "小墨", "user", "", "晚一点", 200L)))
        val all = store.all()
        assertEquals(2, all.size)
        // 新的在前
        assertEquals(200L, all.first().ts)
        assertTrue(all.any { it.text == "第一行\n第二行 | 竖线" })
        // 同一条再点一次是取消
        assertFalse(store.toggle(FavoriteItem("c1", "小墨", "user", "", "晚一点", 200L)))
        assertEquals(1, store.all().size)
        assertTrue(store.isFavorite("c1", 100L))
    }

    @Test
    fun titleIsClampedAndStripped() {
        assertEquals("雨夜咖啡店", TitleGen.clean("「雨夜咖啡店」。"))
        assertEquals("一二三四五六七八九十", TitleGen.clean("一二三四五六七八九十，多出来的字"))
        assertEquals("", TitleGen.clean("   "))
        // 取第一行，后面的解释不要
        assertEquals("初次见面", TitleGen.clean("初次见面\n解释：因为..."))
    }

    @Test
    fun forksAreNumberedPerCharacter() {
        val store = MemoryLayoutStore
        val meta = ConvMeta(store)
        val a1 = meta.newFork("card1")
        val a2 = meta.newFork("card1")
        val b1 = meta.newFork("card2")
        assertEquals("f:card1:1", a1.key)
        assertEquals("f:card1:2", a2.key)
        assertEquals("f:card2:1", b1.key)
        assertEquals(3, meta.forks().size)
        meta.removeFork(a1)
        assertEquals(2, meta.forks().size)
        assertEquals(listOf("f:card1:2", "f:card2:1"), meta.forks().map { it.key })
    }

    @Test
    fun markdownExportHasDaySectionsAndSpeakers() {
        val text = ConversationExport.markdown(
            title = "雨夜",
            userName = "阿箬",
            messages = listOf(
                message("assistant", "你来了。", 1_700_000_000_000, speaker = "小墨"),
                message("user", "嗯。", 1_700_000_100_000),
            ),
        )
        assertTrue(text.startsWith("# 雨夜"))
        assertTrue(text.contains("**小墨**"))
        assertTrue(text.contains("**阿箬**"))
        assertTrue(text.contains("你来了。"))

        val plain = ConversationExport.plain(
            userName = "阿箬",
            messages = listOf(message("user", "嗯。", 1L), StoredMessage(role = "assistant", text = "", ts = 2L, imagePath = "/x.png", speaker = "小墨")),
        )
        assertEquals("阿箬：嗯。\n小墨：[图片]", plain)
    }
}
