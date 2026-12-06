package dev.ink.moxianji

import dev.ink.moxianji.domain.tools.FlatJson
import dev.ink.moxianji.domain.tools.ToolFences
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ToolsTest {

    @Test
    fun flatJsonParsesToolArgs() {
        val map = FlatJson.parseObject("""{"name":"guard_add","app":"com.xingin.xhs","label":"小红书"}""")
        assertEquals("guard_add", map["name"])
        assertEquals("com.xingin.xhs", map["app"])
        assertEquals("小红书", map["label"])
    }

    @Test
    fun flatJsonHandlesNumbersEscapesAndArrays() {
        val map = FlatJson.parseObject("""{"n":3,"ok":true,"s":"a\nb","list":["x","y"]}""")
        assertEquals("3", map["n"])
        assertEquals("true", map["ok"])
        assertEquals("a\nb", map["s"])
        assertEquals("x,y", map["list"])
    }

    @Test
    fun fencesAreRemovedAndCollected() {
        val text = """
            好，那我帮你把小红书关掉。
            ```tool {"name":"guard_add","app":"小红书"}
            ```
            别让我抓到。
        """.trimIndent()
        val (clean, actions) = ToolFences.extract(text)
        assertEquals(1, actions.size)
        assertEquals("guard_add", actions[0].name)
        assertEquals("小红书", actions[0].args["app"])
        assertTrue(!clean.contains("```tool"))
        assertTrue(clean.contains("别让我抓到"))
    }

    @Test
    fun guardStoresRulesHitsAndPressure() {
        val guard = GuardStore(MemoryLayoutStore)
        guard.addRule("com.xingin.xhs", "小红书")
        assertEquals("小红书", guard.rules().single().label)
        val before = nowMillis()
        guard.recordHit("com.xingin.xhs", "小红书", before + 10)
        guard.seenAt = before
        assertEquals(1, guard.unseenHits().size)
        // 读过的旧账不再重复念
        guard.seenAt = before + 100
        assertEquals(0, guard.unseenHits().size)
        guard.seenAt = before
        assertTrue(guard.pressureLine().contains("小红书"))
        guard.removeRule("com.xingin.xhs")
        assertTrue(guard.rules().isEmpty())
    }
}
