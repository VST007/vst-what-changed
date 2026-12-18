package com.vst.whatchanged

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class FlagsTest {
    private fun text(field: Int, value: String) = byteArrayOf((field shl 3 or 2).toByte(), value.length.toByte()) + value.toByteArray()
    private fun number(field: Int, value: Int) = byteArrayOf((field shl 3).toByte(), value.toByte())
    private fun flag(body: ByteArray) = byteArrayOf(10, body.size.toByte()) + body

    @Test fun reads() {
        val file = flag(text(1, "com.android.systemui") + text(2, "new_tile") + text(4, "A tile") + text(5, "123") + number(6, 1) + number(7, 2)) +
            flag(text(1, "a.b") + text(2, "off") + number(6, 2) + number(7, 1))
        val flags = readFlags(file)
        assertEquals(listOf("com.android.systemui.new_tile", "a.b.off"), flags.map { it.name })
        assertEquals(listOf(true, false), flags.map { it.on })
        assertEquals(listOf(false, true), flags.map { it.fixed })
        assertEquals("A tile", flags[0].description)
    }

    @Test fun brokenFile() {
        assertThrows(IllegalArgumentException::class.java) { readFlags(byteArrayOf(10, 100, 1)) }
    }
}
