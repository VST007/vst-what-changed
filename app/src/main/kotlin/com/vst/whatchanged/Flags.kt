package com.vst.whatchanged

/** One of Android's built-in feature switches. [on] is the built-in setting: Google can still switch it from a server. */
class Flag(val name: String, val on: Boolean, val fixed: Boolean, val description: String)

/** Reads aconfig_flags.pb, the list of feature switches that ships inside Android (protobuf, so no library is needed). */
fun readFlags(file: ByteArray): List<Flag> {
    val out = ArrayList<Flag>()
    fields(file, 0, file.size) { number, start, end, _ ->
        if (number == 1 && end > start) {
            val texts = HashMap<Int, String>()
            val numbers = HashMap<Int, Long>()
            fields(file, start, end) { n, s, e, value ->
                if (value != null) numbers[n] = value else if (n in 1..4) texts[n] = String(file, s, e - s)
            }
            if (texts[2] != null) out += Flag("${texts[1]}.${texts[2]}", numbers[6] == 1L, numbers[7] == 1L, texts[4].orEmpty())
        }
    }
    return out
}

/** Calls [each] with the field number and either where its bytes are, or its number. */
private fun fields(data: ByteArray, from: Int, to: Int, each: (Int, Int, Int, Long?) -> Unit) {
    var at = from
    fun number(): Long {
        var value = 0L
        var shift = 0
        while (true) {
            require(at < to && shift < 64) { "not a flag file" }
            val byte = data[at++].toInt()
            value = value or ((byte and 0x7f).toLong() shl shift)
            if (byte and 0x80 == 0) return value
            shift += 7
        }
    }
    while (at < to) {
        val key = number().toInt()
        when (key and 7) {
            0 -> each(key ushr 3, at, at, number())
            1 -> at += 8
            5 -> at += 4
            2 -> {
                val length = number()
                require(length in 0..(to - at).toLong()) { "not a flag file" }
                val start = at
                at += length.toInt()
                each(key ushr 3, start, at, null)
            }
            else -> error("not a flag file")
        }
    }
}
