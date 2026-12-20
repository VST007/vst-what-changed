package com.vst.whatchanged

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.io.File

/**
 * One line on the share picture. [after] is cut into parts, and the parts marked true are what is new.
 * [tag] is the honest label. A [sentence] is words instead of versions. [counted] lines add up to the number of amber squares.
 */
class ShareRow(
    val title: String, val tag: String?, val before: String?, val after: List<Pair<String, Boolean>>, val sentence: Boolean = false, val counted: Boolean = false,
)

const val SHARE_ROWS = 6

/** The best changes for the picture, without anything personal. At most [SHARE_ROWS], and never filled up with unimportant ones. */
fun shareRows(report: Report): List<ShareRow> {
    val open = report.result.changes.filter { !it.personal && it.score > 0 && !it.minor }
    val ordinary = open.filter { it.group == Group.APPS && it.before != null && it.after != null && it.pkg !in STARS }
    // A line without an app stands for all the ordinary ones together, so it is made again below when there is no room for each.
    val top = report.result.top.filter { !it.personal && (it.group != Group.APPS || it.pkg != null) } - ordinary.toSet()
    val best = top + open.filter { it !in top && it !in ordinary && (it.group == Group.SYSTEM || it.group == Group.APPS) }
    // The apps of the amber squares. Some kept their version number and only changed inside, but the number has to add up.
    val amber = report.changedApps()
    val apps = report.result.of(Group.APPS).filter { it.pkg in amber && !it.personal }
    val main = best.take(SHARE_ROWS).takeIf { it.containsAll(apps) } ?: best.take(SHARE_ROWS - 1)
    val rest = apps - main.toSet()
    val room = SHARE_ROWS - main.size
    // A small update has room for every app. A big one gets the shared line "33 more system apps changed".
    val single = if (rest.size <= room) rest else if (ordinary.size < room) ordinary else emptyList()
    val shown = main.sortedByDescending { it.score } + single
    val together = rest - single.toSet()
    val rows = shown.map { shareRow(it, it in apps) }
    if (together.isEmpty()) return rows
    val names = together.map { it.title }
    val words = if (names.size == 2) names.joinToString(" and ") else "${names[0]}, ${names[1]} and ${names.size - 2} more"
    val more = if (rows.any { it.counted }) "more " else ""
    return rows + ShareRow("${names.size} ${more}system apps changed", null, null, listOf(words to false), sentence = true, counted = true)
}

/** The phone as it is, for people who have nothing to compare yet. */
fun phoneRows(phone: PhoneNow): List<ShareRow> {
    fun row(title: String, value: String) = ShareRow(title, null, null, listOf(value to false))
    val build = if (phone.facts.samsung) phone.facts.incremental else buildName(phone.facts)
    return listOf(row("Build", build)) + listOf("Security patch", "Kernel", "GPU driver").mapNotNull { title ->
        phone.details.firstOrNull { it.title == title }?.let { row(title, shortValue(title, it.value)) }
    }
}

private fun shareRow(change: Change, counted: Boolean): ShareRow {
    val (title, line) = topLine(change)
    val tag = when (change.group) {
        Group.CLUES -> change.label ?: CLUE
        // The app can't always tell who did it, and then the picture must not blame the update.
        Group.UNINVITED -> if (change.seen.any { "or by you" in it }) "By the update or by hand" else "Uninvited"
        else -> null
    }
    val before = change.before
    val after = change.after
    fun words(text: String) = ShareRow(title, tag, null, if (text.isEmpty()) emptyList() else listOf(text to false), sentence = true, counted = counted)
    return when {
        // The label is in the corner, so it isn't said twice. Switches have their number in the title, and tiles their name.
        change.group == Group.CLUES -> words(change.seen.firstOrNull()?.takeIf { "switches" !in change.title }?.let { "“$it”" }.orEmpty())
        before == null && after != null && change.group == Group.APPS -> ShareRow(title, "New system app", null, listOf(after to true), counted = counted)
        before != null && after == null -> ShareRow(title, "Removed", null, listOf(before to false))
        before == null || after == null -> words(line)
        // The same words as on the page, see [keyRows].
        change.group == Group.APPS && after.startsWith("Same version") ->
            ShareRow(title, tag, null, (if (before.any { it.isDigit() }) listOf("${shortVersion(before)}, " to false) else emptyList()) + ("changed inside" to true), counted = counted)
        change.title == "Kernel" && before == after -> ShareRow("Kernel", null, before, listOf("$after, " to false, "rebuilt" to true))
        change.title == "Security patch" -> ShareRow(title, null, niceDate(before, short = true), newWords(niceDate(before, short = true), niceDate(after, short = true)))
        else -> {
            val (a, b) = if (change.group == Group.APPS) shortVersions(before, after) else shortValue(change.title, before) to shortValue(change.title, after)
            if (a == b) ShareRow(title, tag, null, listOf("$b, " to false, "changed" to true), counted = counted)
            else ShareRow(title, tag, a, b.splitAt(differsFrom(a, b)).filter { it.first.isNotEmpty() }, counted = counted)
        }
    }
}

private fun String.splitAt(index: Int) = listOf(take(index) to false, drop(index) to true)

/** "5 Nov 2026" to "5 Dec 2026": only "Dec" is new. */
private fun newWords(before: String, after: String): List<Pair<String, Boolean>> {
    val a = before.split(' ')
    return after.split(' ').let { b -> b.mapIndexed { i, word -> (if (i < b.lastIndex) "$word " else word) to (a.getOrNull(i) != word) } }
}

/** "SM-S938B" next to "Galaxy S25 Ultra", or null when the name is the model already. */
fun modelCode(facts: Facts, name: String) = facts.model.substringAfter(' ').takeIf { it.isNotBlank() && !it.equals(name, true) && !name.endsWith(it, true) && !it.endsWith(name, true) }

/** "what-changed-Galaxy-S25-Ultra-ZL1" */
fun shareName(report: Report, phone: String = phoneName()) = fileName("what-changed-$phone-${buildNames(report.from, report.to).second}")

/** "my-phone-Galaxy-S25-Ultra-ZL1" */
fun shareName(now: PhoneNow, phone: String = phoneName()) = fileName("my-phone-$phone-${buildName(now.facts)}")

private fun fileName(text: String) = text.replace("+", "-Plus").replace(Regex("[^A-Za-z0-9.]+"), "-").take(90).trim('-', '.')

// ---- Handing it over ----

private fun shareFile(context: Context, name: String): File {
    val folder = File(context.cacheDir, "share").apply { mkdirs() }
    // An app that was shared with may still be reading the last one, so only older ones go.
    folder.listFiles().orEmpty().filter { System.currentTimeMillis() - it.lastModified() > 86_400_000 }.forEach { it.delete() }
    return File(folder, name)
}

private fun send(context: Context, file: File, type: String) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.share", file)
    val intent = Intent(Intent.ACTION_SEND).setType(type).putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    // This is what shows the small preview, and lets it be read.
    intent.clipData = ClipData.newRawUri(null, uri)
    context.startActivity(Intent.createChooser(intent, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

private fun Bitmap.writeTo(out: java.io.OutputStream) = check(compress(Bitmap.CompressFormat.PNG, 100, out)) { "could not write the picture" }

fun sendPicture(context: Context, picture: Bitmap, name: String) {
    val file = shareFile(context, name)
    file.outputStream().use { picture.writeTo(it) }
    send(context, file, "image/png")
}

fun sendReport(context: Context, html: String, name: String) {
    val file = shareFile(context, name)
    file.writeText(html)
    send(context, file, "text/html")
}

fun savePicture(context: Context, picture: Bitmap, name: String) {
    val files = context.contentResolver
    val values = ContentValues().apply {
        put(MediaStore.Images.Media.DISPLAY_NAME, name)
        put(MediaStore.Images.Media.MIME_TYPE, "image/png")
        put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/VST What Changed")
        put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    val uri = checkNotNull(files.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)) { "no place in the gallery" }
    try {
        checkNotNull(files.openOutputStream(uri)).use { picture.writeTo(it) }
        files.update(uri, ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }, null, null)
    } catch (e: Exception) {
        files.delete(uri, null, null)
        throw e
    }
}
