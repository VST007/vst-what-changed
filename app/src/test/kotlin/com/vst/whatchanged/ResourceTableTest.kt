package com.vst.whatchanged

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

class ResourceTableTest {
    private fun bytes(size: Int, fill: ByteBuffer.() -> Unit) = ByteBuffer.allocate(size).order(ByteOrder.LITTLE_ENDIAN).apply(fill).array()
    private fun join(vararg parts: ByteArray) = ByteArrayOutputStream().also { all -> parts.forEach(all::write) }.toByteArray()

    private fun pool(vararg texts: String): ByteArray {
        val data = join(*texts.map { bytes(it.length * 2 + 4) { putShort(it.length.toShort()); it.forEach(::putChar) } }.toTypedArray())
        val start = 28 + texts.size * 4
        return join(
            bytes(start) {
                putShort(1); putShort(28); putInt(start + data.size); putInt(texts.size); putInt(0); putInt(0); putInt(start); putInt(0)
                var at = 0
                texts.forEach { putInt(at); at += it.length * 2 + 4 }
            },
            data,
        )
    }

    private fun spec(type: Int, entries: Int) = bytes(16 + entries * 4) { putShort(0x0202); putShort(16); putInt(16 + entries * 4); put(type.toByte()); put(0); putShort(0); putInt(entries) }

    private fun app(id: Int, name: String, offset: Int, types: ByteArray, vararg rest: ByteArray): ByteArray {
        val body = join(types, *rest)
        return join(
            bytes(288) {
                putShort(0x0200); putShort(288); putInt(288 + body.size); putInt(id)
                name.forEach(::putChar)
                position(268); putInt(288); putInt(0); putInt(0); putInt(0); putInt(offset)
            },
            body,
        )
    }

    private fun table(vararg apps: ByteArray) = join(pool("a text"), *apps).let { body -> join(bytes(12) { putShort(2); putShort(12); putInt(12 + body.size); putInt(apps.size) }, body) }

    @Test fun `finds the app's own number`() {
        val found = readTable(table(app(0x7e, "com.example.bars", 0, pool("attr", "string"), pool("some_key"), spec(1, 3), spec(2, 5))).inputStream())
        assertEquals(listOf("attr", "string"), found.map { it.name })
        assertEquals(listOf(3, 5), found.map { it.entries })
        assertEquals("com.example.bars", found[0].appName)
        assertEquals(0x7e020004, found[1].id(4))
    }

    @Test fun `several apps in one table, and types that start later`() {
        val found = readTable(table(app(0x7f, "one", 0, pool("string"), spec(1, 1)), app(0x7f, "two", 9, pool("string"), spec(1, 2))).inputStream())
        assertEquals(listOf(0x7f010000, 0x7f0a0000), found.map { it.id(0) })
    }

    @Test fun `a broken table is an error and never hangs`() {
        val good = table(app(0x7f, "one", 0, pool("string"), spec(1, 4)))
        for (length in 0 until good.size step 7) assertTrue(runCatching { readTable(good.copyOf(length).inputStream()) }.isFailure)
        assertTrue(runCatching { readTable(ByteArray(64).inputStream()) }.isFailure)
    }

    @Test fun `only apps with their own number are asked another way`() {
        fun type(app: Int) = TableType(app, "x", 1, "string", 1)
        assertEquals(1, ownNumbers(listOf(type(0x7e)))?.size)
        for (usual in listOf(listOf(0x7f), listOf(0x7f, 0x80), listOf(0x01), listOf(0x00), emptyList())) assertEquals(null, ownNumbers(usual.map(::type)))
    }
}
