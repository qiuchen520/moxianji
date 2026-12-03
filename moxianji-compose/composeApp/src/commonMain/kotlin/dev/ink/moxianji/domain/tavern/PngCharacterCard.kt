package dev.ink.moxianji.domain.tavern

/**
 * 角色卡 PNG 读写：酒馆生态把 Character Card V2 的 JSON 塞在 PNG 的 tEXt/iTXt 里
 * （keyword 一般是 `chara`，新版也有 `ccv3`）。
 *
 * 纯 Kotlin，不用 Java 的 zip/deflate：写 PNG 时用 deflate 的 stored（不压缩）块 + 自算 CRC32/Adler32，
 * 读 PNG 时只解析 chunk，不碰 IDAT。shortcut: 只处理不压缩的 zTXt/stored 块，
 * 真遇到压缩过的 iTXt（compressionFlag=1）就当读不到，需要时再接 inflate。
 */
object PngCharacterCard {

    private val signature = byteArrayOf(
        0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
    )

    // ---------- 读 ----------

    /** 从 PNG 字节里取角色卡 JSON；不是 PNG / 没有角色卡数据返回 null。 */
    fun extractJson(bytes: ByteArray): String? {
        if (bytes.size < 8) return null
        for (i in signature.indices) if (bytes[i] != signature[i]) return null
        var pos = 8
        while (pos + 8 <= bytes.size) {
            val length = readInt(bytes, pos)
            if (length < 0 || pos + 12 + length > bytes.size) return null
            val type = slice(bytes, pos + 4, 4)
            val dataStart = pos + 8
            when (type) {
                "tEXt" -> {
                    val text = readLatin(bytes, dataStart, length)
                    val zero = text.indexOf('\u0000')
                    if (zero > 0) {
                        val keyword = text.substring(0, zero).lowercase()
                        if (keyword == "chara" || keyword == "ccv3" || keyword == "character") {
                            val payload = text.substring(zero + 1)
                            return decodeBase64(payload)?.decodeToString()
                        }
                    }
                }

                "iTXt" -> {
                    val text = readLatin(bytes, dataStart, length)
                    // keyword\0 compFlag compMethod languageTag\0 translatedKeyword\0 text
                    val parts = text.split('\u0000')
                    if (parts.size >= 3) {
                        val keyword = parts[0].lowercase()
                        val compressed = parts[1].firstOrNull() == '1'
                        if (!compressed && (keyword == "chara" || keyword == "ccv3" || keyword == "character")) {
                            return parts.last()
                        }
                    }
                }

                "IEND" -> return null
            }
            pos += 12 + length
        }
        return null
    }

    // ---------- 写 ----------

    /**
     * 生成一张带角色卡数据的 PNG（64×64 纯色方块）。
     * @param colorRgb 0xRRGGBB 的底色
     */
    fun build(json: String, colorRgb: Int = 0x19BA87): ByteArray {
        val width = 64
        val height = 64
        val r = ((colorRgb shr 16) and 0xFF).toByte()
        val g = ((colorRgb shr 8) and 0xFF).toByte()
        val b = (colorRgb and 0xFF).toByte()

        // 原始像素：每行前面一个 filter 字节 0
        val raw = ByteArray((width * 3 + 1) * height)
        var p = 0
        repeat(height) {
            raw[p++] = 0
            repeat(width) {
                raw[p++] = r
                raw[p++] = g
                raw[p++] = b
            }
        }
        val idat = zlibStored(raw)

        val out = ArrayList<Byte>(idat.size + 256)
        out.addAll(signature.toList())
        // IHDR
        val ihdr = ByteArray(13)
        writeInt(ihdr, 0, width)
        writeInt(ihdr, 4, height)
        ihdr[8] = 8  // bit depth
        ihdr[9] = 2  // color type: truecolor
        ihdr[10] = 0 // compression
        ihdr[11] = 0 // filter
        ihdr[12] = 0 // interlace
        out.addAll(chunk("IHDR", ihdr).toList())
        // tEXt: keyword chara + JSON (base64)
        val payload = encodeBase64(json.encodeToByteArray())
        out.addAll(chunk("tEXt", "chara\u0000$payload".encodeToByteArray()).toList())
        out.addAll(chunk("IDAT", idat).toList())
        out.addAll(chunk("IEND", ByteArray(0)).toList())
        return out.toByteArray()
    }

    // ---------- 内部 ----------

    private fun chunk(type: String, data: ByteArray): ByteArray {
        val typeBytes = type.encodeToByteArray()
        val out = ByteArray(12 + data.size)
        writeInt(out, 0, data.size)
        typeBytes.copyInto(out, 4)
        data.copyInto(out, 8)
        val crc = crc32(typeBytes, data, 0, data.size)
        writeInt(out, 8 + data.size, crc.toInt())
        return out
    }

    private fun zlibStored(raw: ByteArray): ByteArray {
        val out = ArrayList<Byte>(raw.size + 16)
        out.add(0x78.toByte())
        out.add(0x01.toByte())
        var offset = 0
        while (offset < raw.size) {
            val len = minOf(65535, raw.size - offset)
            // 最后一块置 final 位，前面都是非 final
            out.add(if (offset + len >= raw.size) 0x01.toByte() else 0x00.toByte())
            out.add((len and 0xFF).toByte())
            out.add(((len shr 8) and 0xFF).toByte())
            val nlen = len.inv() and 0xFFFF
            out.add((nlen and 0xFF).toByte())
            out.add(((nlen shr 8) and 0xFF).toByte())
            for (i in 0 until len) out.add(raw[offset + i])
            offset += len
        }
        val adler = adler32(raw)
        out.add(((adler shr 24) and 0xFF).toByte())
        out.add(((adler shr 16) and 0xFF).toByte())
        out.add(((adler shr 8) and 0xFF).toByte())
        out.add((adler and 0xFF).toByte())
        return out.toByteArray()
    }

    private fun readInt(bytes: ByteArray, at: Int): Int =
        ((bytes[at].toInt() and 0xFF) shl 24) or
            ((bytes[at + 1].toInt() and 0xFF) shl 16) or
            ((bytes[at + 2].toInt() and 0xFF) shl 8) or
            (bytes[at + 3].toInt() and 0xFF)

    private fun writeInt(bytes: ByteArray, at: Int, value: Int) {
        bytes[at] = (value ushr 24).toByte()
        bytes[at + 1] = (value ushr 16).toByte()
        bytes[at + 2] = (value ushr 8).toByte()
        bytes[at + 3] = value.toByte()
    }

    private fun slice(bytes: ByteArray, start: Int, length: Int): String =
        bytes.copyOfRange(start, start + length).decodeToString()

    private fun readLatin(bytes: ByteArray, start: Int, length: Int): String =
        bytes.copyOfRange(start, start + length).decodeToString()

    private val crcTable: IntArray by lazy {
        IntArray(256) { n ->
            var c = n
            repeat(8) { c = if (c and 1 != 0) (0xEDB88320.toInt() xor (c ushr 1)) else (c ushr 1) }
            c
        }
    }

    private fun crc32(type: ByteArray, data: ByteArray, dataStart: Int, dataLength: Int): Int {
        var crc = -1
        for (b in type) crc = crcTable[(crc xor b.toInt()) and 0xFF] xor (crc ushr 8)
        for (i in 0 until dataLength) {
            crc = crcTable[(crc xor data[dataStart + i].toInt()) and 0xFF] xor (crc ushr 8)
        }
        return crc.inv()
    }

    private fun adler32(data: ByteArray): Int {
        var a = 1
        var b = 0
        for (byte in data) {
            a = (a + (byte.toInt() and 0xFF)) % 65521
            b = (b + a) % 65521
        }
        return ((b shl 16) or a)
    }

    // base64：不依赖实验性 API，自己实现（只用于 JSON 文本）
    private val b64Chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"

    fun encodeBase64(bytes: ByteArray): String {
        val out = StringBuilder((bytes.size + 2) / 3 * 4)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val b1 = if (i + 1 < bytes.size) bytes[i + 1].toInt() and 0xFF else 0
            val b2 = if (i + 2 < bytes.size) bytes[i + 2].toInt() and 0xFF else 0
            out.append(b64Chars[b0 ushr 2])
            out.append(b64Chars[((b0 and 0x03) shl 4) or (b1 ushr 4)])
            out.append(if (i + 1 < bytes.size) b64Chars[((b1 and 0x0F) shl 2) or (b2 ushr 6)] else '=')
            out.append(if (i + 2 < bytes.size) b64Chars[b2 and 0x3F] else '=')
            i += 3
        }
        return out.toString()
    }

    fun decodeBase64(text: String): ByteArray? {
        val clean = text.filter { !it.isWhitespace() }
        if (clean.length % 4 != 0) return null
        val out = ArrayList<Byte>(clean.length / 4 * 3)
        var i = 0
        while (i < clean.length) {
            val c0 = b64Chars.indexOf(clean[i])
            val c1 = b64Chars.indexOf(clean[i + 1])
            if (c0 < 0 || c1 < 0) return null
            val c2 = if (clean[i + 2] == '=') -1 else b64Chars.indexOf(clean[i + 2])
            val c3 = if (clean[i + 3] == '=') -1 else b64Chars.indexOf(clean[i + 3])
            if (c2 == -1 && c3 != -1) return null
            out.add(((c0 shl 2) or (c1 ushr 4)).toByte())
            if (c2 >= 0) {
                out.add((((c1 and 0x0F) shl 4) or (c2 ushr 2)).toByte())
                if (c3 >= 0) out.add((((c2 and 0x03) shl 6) or c3).toByte())
            }
            i += 4
        }
        return out.toByteArray()
    }
}
