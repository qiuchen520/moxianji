package dev.ink.moxianji.domain.tavern

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TavernDomainTest {

    // ---------- 宏 ----------

    @Test
    fun basicMacros() {
        val out = Macros.expand(
            "{{char}} 对 {{user}} 说：今天{{weekday}}，现在 {{time}}（{{date}}）",
            char = "小墨",
            user = "阿丘",
            time = "23:10",
            date = "2026-12-03",
            weekday = "周四",
        )
        assertEquals("小墨 对 阿丘 说：今天周四，现在 23:10（2026-12-03）", out)
    }

    @Test
    fun extrasAndCaseInsensitive() {
        val out = Macros.expand(
            "{{Description}} / {{CHAR}}",
            char = "墨",
            user = "我",
            extras = mapOf("description" to "安静的助手"),
        )
        assertEquals("安静的助手 / 墨", out)
    }

    @Test
    fun randomAndPickUseInjectedSource() {
        assertEquals("b", Macros.expand("{{random:a,b,c}}", "c", "u", random = { 0.5 }))
        assertEquals("x", Macros.expand("{{pick::x::y}}", "c", "u", random = { 0.1 }))
    }

    @Test
    fun variablesSetGetAddInc() {
        val vars = mutableMapOf<String, String>()
        assertEquals("", Macros.expand("{{setvar::好感::3}}", "c", "u", variables = vars))
        assertEquals("3", Macros.expand("{{getvar::好感}}", "c", "u", variables = vars))
        Macros.expand("{{addvar::好感::2}}", "c", "u", variables = vars)
        assertEquals("5", vars["好感"])
        Macros.expand("{{incvar::好感}}", "c", "u", variables = vars)
        assertEquals("6", vars["好感"])
    }

    @Test
    fun unknownMacroStaysLiteral() {
        assertEquals("{{nope}}", Macros.expand("{{nope}}", "c", "u"))
    }

    // ---------- 世界书 ----------

    private fun entry(
        id: String,
        keys: List<String>,
        content: String = "内容$id",
        secondary: List<String> = emptyList(),
        constant: Boolean = false,
        probability: Float = 1f,
        regex: Boolean = false,
        group: String = "",
        order: Int = 100,
    ) = LoreEntryV2(
        id = id,
        keys = keys,
        content = content,
        secondaryKeys = secondary,
        constant = constant,
        probability = probability,
        regexKeys = regex,
        inclusionGroup = group,
        order = order,
    )

    @Test
    fun primaryKeyTriggers() {
        val hits = WorldScanner.scan(listOf(entry("a", listOf("咖啡"))), "我想喝咖啡")
        assertEquals(listOf("a"), hits.map { it.id })
        assertEquals(listOf("咖啡"), hits.first().keys)
    }

    @Test
    fun secondaryKeyGates() {
        val entries = listOf(entry("a", listOf("咖啡"), secondary = listOf("加糖")))
        assertTrue(WorldScanner.scan(entries, "我想喝咖啡").isEmpty())
        assertEquals(1, WorldScanner.scan(entries, "咖啡要加糖").size)
    }

    @Test
    fun constantAlwaysAndProbabilityZeroNever() {
        val entries = listOf(
            entry("const", emptyList(), constant = true),
            entry("never", listOf("雨"), probability = 0f),
        )
        val hits = WorldScanner.scan(entries, "下雨了", random = { 0.99 })
        assertEquals(listOf("const"), hits.map { it.id })
    }

    @Test
    fun regexKeyMatches() {
        val entries = listOf(entry("r", listOf("喝(咖啡|茶)"), regex = true))
        assertEquals(1, WorldScanner.scan(entries, "我们去喝茶吧").size)
    }

    @Test
    fun recursionFindsChainedEntry() {
        val entries = listOf(
            entry("a", listOf("A"), content = "这里提到 B"),
            entry("b", listOf("B"), content = "B 的内容"),
        )
        val hits = WorldScanner.scan(entries, "A 出现了", maxRecursion = 2)
        assertEquals(listOf("a", "b"), hits.map { it.id })
    }

    @Test
    fun budgetStopsInjection() {
        val entries = (1..5).map { entry("e$it", listOf("关键词"), content = "x".repeat(100)) }
        val hits = WorldScanner.scan(entries, "关键词", budgetChars = 250)
        assertEquals(2, hits.size)
    }

    @Test
    fun groupOnlyOneEntry() {
        val entries = listOf(
            entry("a", listOf("天气"), group = "weather", order = 1),
            entry("b", listOf("天气"), group = "weather", order = 2),
        )
        assertEquals(1, WorldScanner.scan(entries, "今天天气如何").size)
    }
}
