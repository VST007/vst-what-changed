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
class Notice(message: String, val page: Boolean = false) : Exception(message)

/** The two snapshots that can be saved as a file. [name] is the file of the older one. */
class Older(val name: String, val facts: Facts)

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
    private val history = History(File(context.filesDir, "results"))

    private fun older(): List<File> = snapshots.listFiles().orEmpty().filter { it.name.endsWith(".json") && it != current }
    private fun before(): File? = older().maxByOrNull { it.lastModified() }

    /** The snapshot from before the update, or null when there is none. Opens the whole file, so not for the main thread. */
    fun olderSnapshot(): Older? = before()?.let { file -> runCatching { Older(file.name, Facts.ofSnapshot(JSONObject(file.readText()))) }.getOrNull() }

    /** Version 1.0-beta1 kept only the last result. It moves into the history before anything can take its place. */
    fun keepLastResult() = synchronized(LOCK) {
        runCatching { Report.from(JSONObject(ownResult.readText())) }.getOrNull()?.let { history.keep(it, replace = false) }
        Unit
    }

    /** The results of this phone's own updates, newest first. */
    fun history(): List<Kept> = history.all()

    /** The system was updated and nobody has looked at it yet. */
    fun updateWaiting() = before() != null && (!current.exists() || result() == null)

    fun hasSnapshot() = current.exists()

    /** The result stays as it was right after the update, also when the snapshot is refreshed later. */
    fun result(): Report? = read(ownResult)
    fun resultFromFile(): Report? = read(fileResult)

    private fun read(file: File): Report? = runCatching { Report.from(JSONObject(file.readText())) }.getOrNull()
        ?.takeIf { it.to.incremental == Build.VERSION.INCREMENTAL }

    /** What "your phone now" shows. Made from the snapshot again when an older version of the app wrote it. */
    fun phone(): PhoneNow? = readPhone()?.takeIf { it.apps.size >= 20 }

    private fun readPhone(): PhoneNow? {
        if (!current.exists()) return null
        runCatching { PhoneNow.from(JSONObject(phoneFile.readText())) }.getOrNull()?.takeIf { it.facts.incremental == Build.VERSION.INCREMENTAL }?.let { return it }
        return runCatching { PhoneNow.ofSnapshot(JSONObject(current.readText())).also { writeSafely(phoneFile, it.toJson()) } }.getOrNull()
    }

    /** The texts and names inside the key apps of this build. Opens the whole snapshot, so not for the main thread. */
    fun hidden(): List<HiddenApp> = if (!current.exists()) emptyList() else runCatching { hiddenTexts(JSONObject(current.readText())) }.getOrDefault(emptyList())

    /** Looks at the update, unless that is already done: then null. Uses the snapshot of this build if there is one. */
    fun lookAtUpdate(progress: (String) -> Unit): Report? = synchronized(LOCK) {
        if (!updateWaiting()) return null
        compare(currentOrNew(progress), progress)
    }

    /** The snapshot of this build, or a new one when there is none or it has no app list. */
    private fun currentOrNew(progress: (String) -> Unit) = usable(current) ?: snapshot(progress)

    private fun usable(file: File): JSONObject? =
        if (!file.exists()) null else runCatching { JSONObject(file.readText()) }.getOrNull()?.takeIf { hasAppList(it.optJSONArray("apps")) }

    /** A new snapshot of this build. With [compare] also a new result, if there is a "before". */
    fun scan(compare: Boolean, progress: (String) -> Unit) = synchronized(LOCK) {
        val now = snapshot(progress)
        if (compare) compare(now, progress)
    }

    /** An older version of the app made the snapshot of this build, and couldn't read as much. */
    fun scanOutdated() = phone()?.let { it.scan < SCAN } ?: false

    /** Keeps the snapshot fresh, so that the next result is about the update and not about the weeks before it. */
    fun refreshIfOlderThan(age: Duration): Boolean {
        val facts = phone()?.facts ?: return false
        val made = runCatching { OffsetDateTime.parse(facts.createdAt) }.getOrNull()
        if (made != null && !scanOutdated() && Duration.between(made, OffsetDateTime.now()) < age) return false
        scan(compare = false) {}
        return true
    }

    private fun snapshot(progress: (String) -> Unit): JSONObject {
        val json = Scanner(context, progress).scan().json
        writeSafely(current, json)
        writeSafely(phoneFile, PhoneNow.ofSnapshot(json).toJson())
        return json
    }

    private fun compare(now: JSONObject, progress: (String) -> Unit): Report? {
        val before = older().sortedByDescending { it.lastModified() }.firstNotNullOfOrNull(::usable) ?: return null
        progress("Comparing…")
        keepLastResult()
        return report(before, now, fromFile = false).also {
            history.keep(it)
            writeSafely(ownResult, it.toJson())
            tooOld(older()).forEach(File::delete)
        }
    }

    private fun report(old: JSONObject, now: JSONObject, fromFile: Boolean): Report {
        val scanner = Scanner(context) {}
        val result = Comparer(old, now, samePhone = !fromFile) { pkg -> runCatching { scanner.readStrings(pkg) }.getOrDefault(emptyList()) }.compare()
        return Report(Facts.ofSnapshot(old), Facts.ofSnapshot(now), result, fromFile)
    }

    // ---- Files the person saves and opens ----

    /** The snapshot of this build, or the [older] one. That one is only read: its date decides which one is the "before". */
    fun saveTo(target: Uri, older: String?) = synchronized(LOCK) {
        val file = if (older == null) current else older().firstOrNull { it.name == older } ?: throw Notice("The older snapshot is no longer there.")
        val json = withoutPersonal(JSONObject(file.readText()))
        checkNotNull(context.contentResolver.openOutputStream(target, "wt")).use { it.write(json.toString().toByteArray()) }
    }

    /** Compares a "before" file with this phone, and tells if a newer app made it. The file can come from anyone, so nothing in it is trusted. */
    fun open(source: Uri, progress: (String) -> Unit): Pair<Report, Boolean> = synchronized(LOCK) {
        progress("Reading the file…")
        val bytes = checkNotNull(context.contentResolver.openInputStream(source)).use { it.readAtMost(MAX_FILE) }
            ?: throw Notice("This file is too big to be a snapshot.")
        val old = runCatching { JSONObject(String(bytes)) }.getOrNull()?.takeIf { it.optString("format") == "vst-what-changed-snapshot" }
            ?: throw Notice("This isn't a snapshot file from VST What Changed.")
        if (old.optInt("formatVersion") > FORMAT_VERSION) throw Notice("This file was made by a newer version of the app. Update the app first.", page = true)
        if (Facts.ofSnapshot(old).incremental == Build.VERSION.INCREMENTAL) {
            throw Notice("This file is from the same system version that is on this phone now, so there is nothing to compare.")
        }
        if (!hasAppList(old.optJSONArray("apps"))) throw Notice("This file has no list of system apps, so it can't be compared.")
        val now = currentOrNew(progress)
        progress("Comparing…")
        report(old, now, fromFile = true).also { writeSafely(fileResult, it.toJson()) } to madeByNewer(old.optString("createdBy"), BuildConfig.VERSION_NAME)
    }

    private fun InputStream.readAtMost(limit: Int): ByteArray? = readNBytes(limit + 1).takeIf { it.size <= limit }

    private companion object {
        val LOCK = Any()
        const val MAX_FILE = 60_000_000
    }
}
