package com.vst.whatchanged

import java.io.DataInputStream
import java.io.EOFException
import java.io.File
import java.io.InputStream
import java.util.zip.ZipFile

/** One kind of resource in an app, such as all its texts. The number of a resource is [app], then [type], then 0 until [entries]. */
class TableType(val app: Int, val appName: String, val type: Int, val name: String, val entries: Int) {
    fun id(entry: Int) = (app shl 24) or (type shl 16) or entry
}

/**
 * Which numbers the resources of an app have, from the table of contents in its own file. Nearly all apps are 0x7f and Android
 * itself is 0x01, but the maker of a phone is free to choose another one for its own apps.
 */
fun tableTypes(apks: List<File>): List<TableType> = apks.flatMap { apk ->
    ZipFile(apk).use { zip -> zip.getEntry("resources.arsc")?.let { entry -> zip.getInputStream(entry).buffered().use(::readTable) } }.orEmpty()
}

/** The types to ask for one by one, or null for an app with the usual numbers, where looking around finds everything. */
internal fun ownNumbers(types: List<TableType>): List<TableType>? =
    types.filter { it.app > 1 }.takeIf { own -> own.isNotEmpty() && own.none { it.app == 0x7f } && types.none { it.app == 1 } }

private const val TABLE = 0x0002
private const val PACKAGE = 0x0200
private const val TYPE_SPEC = 0x0202
private const val POOL = 0x0001

/** Reads only the headers and the names of the types, and skips everything else. */
internal fun readTable(input: InputStream): List<TableType> {
    val data = DataInputStream(input)
    fun u8() = data.readUnsignedByte()
    fun u16() = u8() or (u8() shl 8)
    fun u32() = u16() or (u16() shl 16)
    fun skip(count: Int) {
        var left = count.toLong()
        while (left > 0) {
            val done = data.skip(left)
            // At the end of the file skip() gives 0 forever, but reading says so.
            if (done > 0) left -= done else if (data.read() < 0) throw EOFException() else left--
        }
    }

    val out = ArrayList<TableType>()
    check(u16() == TABLE) { "not a resource table" }
    val tableHeader = u16()
    var left = u32() - tableHeader
    skip(tableHeader - 8)
    while (left >= 8) {
        val kind = u16()
        val header = u16()
        val size = u32()
        check(size in 8..left && header in 8..size) { "broken resource table" }
        left -= size
        if (kind != PACKAGE) {
            skip(size - 8)
            continue
        }
        check(header >= 284) { "broken resource table" }
        val app = u32()
        val name = CharArray(128) { u16().toChar() }.concatToString().substringBefore('\u0000')
        val typeNamesAt = u32()
        skip(12)
        // Parts of an app that are split off count their types from here.
        val offset = if (header >= 288) u32() else 0
        skip(header - if (header >= 288) 288 else 284)
        var at = header
        var types = emptyList<String>()
        while (at + 8 <= size) {
            val inner = u16()
            val innerHeader = u16()
            val innerSize = u32()
            check(innerSize in 8..(size - at)) { "broken resource table" }
            when {
                inner == POOL && at == typeNamesAt -> types = readPool(ByteArray(innerSize - 8).also(data::readFully), innerHeader)
                inner == TYPE_SPEC && innerSize >= 16 -> {
                    val type = u8()
                    skip(3)
                    out += TableType(app, name, type + offset, types.getOrElse(type - 1) { "" }, u32())
                    skip(innerSize - 16)
                }
                else -> skip(innerSize - 8)
            }
            at += innerSize
        }
        skip(size - at)
    }
    return out
}

/** The texts of a small string pool. [bytes] is everything after its first 8 bytes. */
private fun readPool(bytes: ByteArray, header: Int): List<String> {
    fun u8(at: Int) = bytes[at].toInt() and 0xff
    fun u16(at: Int) = u8(at) or (u8(at + 1) shl 8)
    fun u32(at: Int) = u16(at) or (u16(at + 2) shl 16)
    val utf8 = u32(8) and 0x100 != 0
    val start = u32(12) - 8
    return List(u32(0)) { i ->
        var at = start + u32(header - 8 + i * 4)
        if (utf8) {
            // Two lengths, in letters and in bytes. A long one takes two bytes.
            at += if (u8(at) and 0x80 != 0) 2 else 1
            val length = if (u8(at) and 0x80 != 0) ((u8(at) and 0x7f) shl 8) or u8(at + 1) else u8(at)
            at += if (u8(at) and 0x80 != 0) 2 else 1
            String(bytes, at, length)
        } else String(bytes, at + 2, u16(at) * 2, Charsets.UTF_16LE)
    }
}
