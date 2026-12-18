package com.vst.whatchanged

import java.io.File
import java.nio.ByteBuffer
import java.util.Base64
import java.util.zip.CRC32
import java.util.zip.ZipFile

/** Short checksums of what is inside an app, so a change shows even when the version number stays the same. */
class Fingerprint(val size: Long, val code: String, val resources: String, val manifest: String)

/** Uses the checksums an APK already lists for each file in it, so nothing has to be unpacked. */
fun fingerprint(apks: List<File>): Fingerprint {
    val sums = List(3) { CRC32() }
    for (apk in apks.sortedBy { it.name }) ZipFile(apk).use { zip ->
        for (entry in zip.entries().asSequence().sortedBy { it.name }) {
            val part = partOf(entry.name) ?: continue
            sums[part].update("${entry.name}:${entry.crc}:${entry.size}\n".toByteArray())
        }
    }
    val (code, resources, manifest) = sums.map { "%08x".format(it.value) }
    return Fingerprint(apks.sumOf { it.length() }, code, resources, manifest)
}

/** 0 = code, 1 = resources, 2 = manifest (holds the version, so it changes with every release), null = signature. */
private fun partOf(name: String): Int? = when {
    name.startsWith("META-INF/") || name == "stamp-cert-sha256" -> null
    name == "AndroidManifest.xml" -> 2
    name.startsWith("lib/") || name.startsWith("assets/dexopt/") || (name.endsWith(".dex") && '/' !in name) -> 0
    else -> 1
}

/**
 * Texts as 8 bytes each: checksum of the name, then of the text. Enough to tell later which texts are new and
 * which were reworded, in a fraction of the space. Sorted, so the same texts always give the same result.
 */
fun hashTexts(texts: List<Pair<String, String>>): String {
    val all = texts.map { (name, text) -> (crc(name) shl 32) or crc(text) }.sorted()
    val bytes = ByteBuffer.allocate(all.size * 8)
    all.forEach { bytes.putLong(it) }
    return Base64.getEncoder().withoutPadding().encodeToString(bytes.array())
}

private fun crc(text: String): Long = CRC32().apply { update(text.toByteArray()) }.value
