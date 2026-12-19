package com.vst.whatchanged

import org.json.JSONObject
import java.io.File
import java.time.OffsetDateTime
import java.util.zip.CRC32

/** A result that was kept. [seenAt] is when this update was first looked at, also after a later "Scan again". */
class Kept(val report: Report, val seenAt: String)

/** The phone's own results, one file for each update. Results of opened files never come here. */
class History(private val folder: File) {
    private fun file(report: Report): File {
        val (from, to) = report.from.incremental to report.to.incremental
        fun clean(text: String) = text.replace(Regex("[^A-Za-z0-9.-]+"), "-").take(60)
        // The checksum tells two builds apart whose names only differ in what was cleaned away.
        val sum = CRC32().apply { update("$from\n$to".toByteArray()) }.value
        return File(folder, "${clean(from)}_${clean(to)}_${sum.toString(16)}.json")
    }

    /** "Scan again" takes the place of the same update. With [replace] off, one that is there already stays as it is. */
    fun keep(report: Report, replace: Boolean = true) {
        if (report.fromFile || report.from.incremental == report.to.incremental) return
        val file = file(report)
        val before = read(file)
        if (before != null && !replace) return
        folder.mkdirs()
        writeSafely(file, JSONObject().put("seenAt", before?.seenAt ?: report.to.createdAt).put("report", report.toJson()))
    }

    /** Newest first. A broken file is left out. */
    fun all(): List<Kept> = folder.listFiles().orEmpty().filter { it.name.endsWith(".json") }.mapNotNull(::read)
        .sortedByDescending { runCatching { OffsetDateTime.parse(it.seenAt).toEpochSecond() }.getOrDefault(0) }

    private fun read(file: File): Kept? = runCatching {
        JSONObject(file.readText()).let { Kept(Report.from(it.getJSONObject("report")), it.getString("seenAt")) }
    }.getOrNull()
}

/** Written next to it first, so something that breaks off can't damage a good file. */
internal fun writeSafely(file: File, json: JSONObject) {
    val fresh = File(file.path + ".tmp")
    fresh.writeText(json.toString())
    check(fresh.renameTo(file)) { "could not keep ${file.name}" }
}

/** One snapshot is 5 MB or more. The newest ones stay, and the first of them is the "before" of the next comparison. */
internal fun tooOld(older: List<File>, keep: Int = 4): List<File> = older.sortedByDescending { it.lastModified() }.drop(keep)
