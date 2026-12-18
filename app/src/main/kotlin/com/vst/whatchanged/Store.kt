package com.vst.whatchanged

import android.content.Context
import android.net.Uri
import android.os.Build
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import java.time.Duration
import java.time.OffsetDateTime

/** A problem that can be shown to the person as it is. */
class Notice(message: String) : Exception(message)

/**
 * All files of the app. One snapshot per system build, so a scan after an update never overwrites the "before".
 * Everything slow runs under one lock, because the screen and the job after a restart can both want to scan.
 */
class Store(private val context: Context) {
    private val snapshots = File(context.filesDir, "snapshots").apply { mkdirs() }
    private val current = File(snapshots, Build.VERSION.INCREMENTAL.replace(Regex("[^A-Za-z0-9.-]+"), "-") + ".json")
    private val phoneFile = File(context.filesDir, "phone.json")
    private val ownResult = File(context.filesDir, "result.json")
    private val fileResult = File(context.filesDir, "result-from-file.json")

    private fun before(): File? = snapshots.listFiles().orEmpty().filter { it.name.endsWith(".json") && it != current }.maxByOrNull { it.lastModified() }

    /** The system was updated and nobody has looked at it yet. */
    fun updateWaiting() = before() != null && (!current.exists() || result() == null)

    fun hasSnapshot() = current.exists()

    /** The result stays as it was right after the update, also when the snapshot is refreshed later. */
    fun result(): Report? = read(ownResult)
    fun resultFromFile(): Report? = read(fileResult)

    private fun read(file: File): Report? = runCatching { Report.from(JSONObject(file.readText())) }.getOrNull()
        ?.takeIf { it.to.incremental == Build.VERSION.INCREMENTAL }

    /** What "your phone now" shows. Made from the snapshot again when an older version of the app wrote it. */
    fun phone(): PhoneNow? {
        if (!current.exists()) return null
        runCatching { PhoneNow.from(JSONObject(phoneFile.readText())) }.getOrNull()?.takeIf { it.facts.incremental == Build.VERSION.INCREMENTAL }?.let { return it }
        return runCatching { PhoneNow.ofSnapshot(JSONObject(current.readText())).also { write(phoneFile, it.toJson()) } }.getOrNull()
    }

    /** Looks at the update, unless that is already done: then null. Uses the snapshot of this build if there is one. */
    fun lookAtUpdate(progress: (String) -> Unit): Report? = synchronized(LOCK) {
        if (!updateWaiting()) return null
        val now = if (current.exists()) JSONObject(current.readText()) else snapshot(progress)
        compare(now, progress)
    }

    /** A new snapshot of this build. With [compare] also a new result, if there is a "before". */
    fun scan(compare: Boolean, progress: (String) -> Unit) = synchronized(LOCK) {
        val now = snapshot(progress)
        if (compare) compare(now, progress)
    }

    /** Keeps the snapshot fresh, so that the next result is about the update and not about the weeks before it. */
    fun refreshIfOlderThan(age: Duration): Boolean {
        val facts = phone()?.facts ?: return false
        val made = runCatching { OffsetDateTime.parse(facts.createdAt) }.getOrNull()
        if (made != null && Duration.between(made, OffsetDateTime.now()) < age) return false
        scan(compare = false) {}
        return true
    }

    private fun snapshot(progress: (String) -> Unit): JSONObject {
        val json = Scanner(context, progress).scan().json
        write(current, json)
        write(phoneFile, PhoneNow.ofSnapshot(json).toJson())
        return json
    }

    private fun compare(now: JSONObject, progress: (String) -> Unit): Report? {
        val before = before() ?: return null
        progress("Comparing…")
        return report(JSONObject(before.readText()), now, fromFile = false).also { write(ownResult, it.toJson()) }
    }

    private fun report(old: JSONObject, now: JSONObject, fromFile: Boolean): Report {
        val scanner = Scanner(context) {}
        val result = Comparer(old, now, samePhone = !fromFile) { pkg -> runCatching { scanner.readStrings(pkg) }.getOrDefault(emptyList()) }.compare()
        return Report(Facts.ofSnapshot(old), Facts.ofSnapshot(now), result, fromFile)
    }

    /** Written next to it first, so something that breaks off can't damage a good file. */
    private fun write(file: File, json: JSONObject) {
        val fresh = File(file.path + ".tmp")
        fresh.writeText(json.toString())
        check(fresh.renameTo(file)) { "could not keep ${file.name}" }
    }

    // ---- Files the person saves and opens ----

    fun saveTo(target: Uri) = synchronized(LOCK) {
        val json = withoutPersonal(JSONObject(current.readText()))
        checkNotNull(context.contentResolver.openOutputStream(target, "wt")).use { it.write(json.toString().toByteArray()) }
    }

    /** Compares a "before" file with this phone. The file can come from anyone, so nothing in it is trusted. */
    fun open(source: Uri, progress: (String) -> Unit): Report = synchronized(LOCK) {
        progress("Reading the file…")
        val bytes = checkNotNull(context.contentResolver.openInputStream(source)).use { it.readAtMost(MAX_FILE) }
            ?: throw Notice("This file is too big to be a snapshot.")
        val old = runCatching { JSONObject(String(bytes)) }.getOrNull()?.takeIf { it.optString("format") == "vst-what-changed-snapshot" }
            ?: throw Notice("This isn't a snapshot file from VST What Changed.")
        if (old.optInt("formatVersion") > FORMAT_VERSION) throw Notice("This file was made by a newer version of the app. Update the app first.")
        if (Facts.ofSnapshot(old).incremental == Build.VERSION.INCREMENTAL) {
            throw Notice("This file is from the same system version that is on this phone now, so there is nothing to compare.")
        }
        val now = if (current.exists()) JSONObject(current.readText()) else snapshot(progress)
        progress("Comparing…")
        report(old, now, fromFile = true).also { write(fileResult, it.toJson()) }
    }

    private fun InputStream.readAtMost(limit: Int): ByteArray? = readNBytes(limit + 1).takeIf { it.size <= limit }

    private companion object {
        val LOCK = Any()
        const val MAX_FILE = 60_000_000
    }
}
