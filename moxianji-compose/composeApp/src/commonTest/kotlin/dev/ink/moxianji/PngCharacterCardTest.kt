package dev.ink.moxianji.domain.tavern

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PngCharacterCardTest {

    @Test
    fun jsonRoundTripThroughPng() {
        val json = """{"spec":"chara_card_v2","data":{"name":"小墨","description":"安静"}}"""
        val png = PngCharacterCard.build(json)
        // 真正的 PNG 签名
        assertEquals(0x89.toByte(), png[0])
        assertEquals(0x50.toByte(), png[1])
        assertEquals(json, PngCharacterCard.extractJson(png))
    }

    @Test
    fun randomBytesAreNotACharacterCard() {
        assertNull(PngCharacterCard.extractJson(ByteArray(64) { (it * 7).toByte() }))
    }

    @Test
    fun base64RoundTrip() {
        val text = "墨线机 moxianji 1234567890 +/- _"
        val encoded = PngCharacterCard.encodeBase64(text.toByteArray())
        val decoded = PngCharacterCard.decodeBase64(encoded)?.toString(Charsets.UTF_8)
        assertEquals(text, decoded)
    }

    @Test
    fun base64KnownVector() {
        assertEquals("aGVsbG8=", PngCharacterCard.encodeBase64("hello".toByteArray()))
        assertEquals("hello", PngCharacterCard.decodeBase64("aGVsbG8=")?.toString(Charsets.UTF_8))
    }

    @Test
    fun pngWithoutTextChunkHasNoJson() {
        // 只截前 8 字节签名 + 随便垫一点，读不到角色卡
        val png = PngCharacterCard.build("{}")
        val truncated = png.copyOfRange(0, 8)
        assertNull(PngCharacterCard.extractJson(truncated))
        assertTrue(png.size > 100)
    }
}
