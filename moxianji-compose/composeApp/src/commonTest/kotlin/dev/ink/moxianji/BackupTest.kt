package dev.ink.moxianji

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class BackupTest {

    /** 独立内存 store：MemoryLayoutStore 是全局单例，别的测试会往里写，计数会被污染。 */
    private class FakeStore : LayoutStore {
        private val map = mutableMapOf<String, String>()
        override fun get(key: String): String? = map[key]
        override fun put(key: String, value: String) { map[key] = value }
        override fun keys(): Set<String> = map.keys.toSet()
    }

    @Test
    fun roundTripRestoresEverything() {
        val from = FakeStore()
        from.put("account.nickname", "阿箬")
        from.put("chat.v2.c1", "user|0|第一行\n第二行|我|123|\\p 竖线")
        val text = Backup.export(from)

        val to = FakeStore()
        val (count, error) = Backup.restore(to, text)
        assertNull(error)
        assertEquals(2, count)
        assertEquals("阿箬", to.get("account.nickname"))
        assertEquals("user|0|第一行\n第二行|我|123|\\p 竖线", to.get("chat.v2.c1"))
    }

    @Test
    fun wrongFormatChangesNothing() {
        val target = FakeStore()
        target.put("keep", "1")
        val (count, error) = Backup.restore(target, "随便一段文字")
        assertEquals(0, count)
        assertNotNull(error)
        assertEquals("1", target.get("keep"))
    }
}
