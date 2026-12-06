package dev.ink.moxianji

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class BackupTest {

    @Test
    fun roundTripRestoresEverything() {
        val from = MemoryLayoutStore
        from.put("account.nickname", "阿箬")
        from.put("chat.v2.c1", "user|0|第一行\n第二行|我|123|\\p 竖线")
        val text = Backup.export(from)

        val to = MemoryLayoutStore
        val (count, error) = Backup.restore(to, text)
        assertNull(error)
        assertEquals(2, count)
        assertEquals("阿箬", to.get("account.nickname"))
        assertEquals("user|0|第一行\n第二行|我|123|\\p 竖线", to.get("chat.v2.c1"))
    }

    @Test
    fun wrongFormatChangesNothing() {
        val target = MemoryLayoutStore
        target.put("keep", "1")
        val (count, error) = Backup.restore(target, "随便一段文字")
        assertEquals(0, count)
        assertNotNull(error)
        assertEquals("1", target.get("keep"))
    }
}
