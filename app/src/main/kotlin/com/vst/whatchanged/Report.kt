package com.vst.whatchanged

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The few facts about a snapshot that the screens show, so they don't have to open the whole file. */
class Facts(
    val model: String,
    val build: String,
    val incremental: String,
    val android: String,
    val oneUi: String?,
    val patch: String?,
    val kernel: String?,
    val createdAt: String,
    val systemApps: Int,
    /** "One UI 9.0" or "ColorOS 17", or null when the phone doesn't say. */
    val skin: String? = oneUi?.let { "One UI $it" },
) {
    val samsung get() = model.startsWith("samsung", ignoreCase = true)
    val skinName get() = skin?.substringBeforeLast(' ')

    fun toJson(): JSONObject = JSONObject().put("model", model).put("build", build).put("incremental", incremental).put("android", android)
        .put("oneUi", oneUi).put("patch", patch).put("kernel", kernel).put("createdAt", createdAt).put("systemApps", systemApps).put("skin", skin)

    companion object {
        fun from(json: JSONObject) = Facts(
            json.optString("model"), json.optString("build"), json.optString("incremental"), json.optString("android"),
            json.text("oneUi"), json.text("patch"), json.text("kernel"), json.optString("createdAt"), json.optInt("systemApps"),
            json.text("skin") ?: json.text("oneUi")?.let { "One UI $it" },
        )

        fun ofSnapshot(snapshot: JSONObject): Facts {
            fun probe(key: String) = snapshot.optJSONObject("probes")?.optJSONObject(key)?.takeIf { it.optBoolean("ok") }?.text("value")
            val apps = snapshot.optJSONArray("apps") ?: JSONArray()
            return Facts(
                model = probe("model").orEmpty(),
                build = probe("build").orEmpty(),
                incremental = probe("incremental").orEmpty(),
                android = probe("android").orEmpty().substringBefore(" (API"),
                oneUi = (probe("oneUiProperty") ?: probe("oneUiSem"))?.substringBefore(" (raw"),
                patch = probe("securityPatch"),
                kernel = probe("kernel")?.substringBefore('-'),
                createdAt = snapshot.optString("createdAt"),
                systemApps = (0 until apps.length()).count { i -> apps.optJSONObject(i)?.let { it.optBoolean("system") && it.optBoolean("installed", true) } == true },
                skin = skin(snapshot)?.let { (name, version) -> "$name $version" },
            )
        }
    }
}

private fun JSONObject.text(key: String): String? = if (isNull(key)) null else optString(key).ifBlank { null }

/** A finished comparison with everything the result screens need. */
class Report(val from: Facts, val to: Facts, val result: Comparison, val fromFile: Boolean) {
    fun toJson(): JSONObject = JSONObject().put("from", from.toJson()).put("to", to.toJson()).put("fromFile", fromFile)
        .put("warnings", JSONArray(result.warnings)).put("same", JSONArray(result.same)).put("noNewTexts", JSONArray(result.noNewTexts))
        .put("missing", JSONArray(result.missing)).put("unread", JSONArray(result.unread))
        .put("changes", JSONArray().also { all ->
            for (c in result.changes) all.put(
                JSONObject().put("group", c.group.name).put("title", c.title).put("before", c.before).put("after", c.after).put("what", c.what)
                    .put("seen", JSONArray(c.seen)).put("label", c.label).put("score", c.score).put("personal", c.personal).put("pkg", c.pkg)
                    .put("minor", c.minor).put("names", JSONArray(c.names))
                    .put("list", JSONArray(c.list.map { JSONArray().put(it.pkg).put(it.name ?: "").put(it.state.name) })),
            )
        })

    companion object {
        fun from(json: JSONObject): Report {
            fun JSONObject.list(key: String) = getJSONArray(key).let { all -> List(all.length()) { all.getString(it) } }
            val changes = json.getJSONArray("changes").let { all -> List(all.length()) { all.getJSONObject(it) } }.map { c ->
                Change(
                    Group.valueOf(c.getString("group")), c.getString("title"), c.text("before"), c.text("after"), c.text("what"), c.list("seen"),
                    c.text("label"), c.getInt("score"), c.getBoolean("personal"), c.text("pkg"), c.getBoolean("minor"), c.list("names"),
                    c.optJSONArray("list")?.let { all -> List(all.length()) { all.getJSONArray(it) } }.orEmpty().map { Listed(it.getString(0), it.getString(1).ifEmpty { null }, InList.valueOf(it.getString(2))) },
                )
            }
            return Report(
                Facts.from(json.getJSONObject("from")), Facts.from(json.getJSONObject("to")),
                Comparison(json.list("warnings"), changes, json.list("same"), json.list("noNewTexts"), if (json.has("missing")) json.list("missing") else emptyList(), if (json.has("unread")) json.list("unread") else emptyList()), json.getBoolean("fromFile"),
            )
        }
    }
}

// ---- What a saved file may hold ----

private val SHARED_FACTS = setOf(
    "model", "android", "build", "incremental", "fingerprint", "securityPatch", "kernel", "kernelUname", "gpuDriver", "modem", "bootloader",
    "playSystem", "webView", "oneUiSem", "oneUiProperty", "region",
) + Scanner.SKIN_PROPERTIES

/** Takes out the person's own apps and choices. A file is only ever compared by system parts, so nothing useful is lost. */
fun withoutPersonal(snapshot: JSONObject): JSONObject {
    val out = JSONObject()
    for (key in listOf("format", "formatVersion", "createdAt", "createdBy", "scan", "texts", "modules", "flags", "files", "resources", "features")) {
        if (snapshot.has(key)) out.put(key, snapshot.get(key))
    }
    val probes = snapshot.optJSONObject("probes") ?: JSONObject()
    out.put("probes", JSONObject().also { kept -> for (key in SHARED_FACTS) if (probes.has(key)) kept.put(key, probes.get(key)) })
    val apps = snapshot.optJSONArray("apps") ?: JSONArray()
    out.put("apps", JSONArray().also { kept ->
        for (i in 0 until apps.length()) {
            val app = apps.optJSONObject(i)?.takeIf { it.optBoolean("system") } ?: continue
            val copy = JSONObject()
            for (key in app.keys()) if (key !in setOf("permissionsOn", "enabled", "enabledSetting", "installer")) copy.put(key, app.get(key))
            kept.put(copy)
        }
    })
    return out
}

// ---- Words for the screens ----

/** "vst-snapshot-Galaxy-S25-Ultra-ZL1-2026-12-19", so nobody has to guess which snapshot a file holds. */
fun snapshotName(phone: String, build: String, createdAt: String) =
    "vst-snapshot-$phone-$build-${date(createdAt) ?: ""}".replace("+", "-Plus").replace(Regex("[^A-Za-z0-9-]+"), "-").trim('-')

/** Lets long names break after their own separators, instead of anywhere in the middle of a word. */
fun breakable(text: String) = text.replace(Regex("(?<=[_/,:@)])(?=[^\\s\u200B])"), "\u200B")

/** "ZK4" and "ZL1" on Samsung, the build name elsewhere. */
fun buildNames(from: Facts, to: Facts): Pair<String, String> {
    if (from.samsung && to.samsung) {
        for (length in listOf(3, 5)) {
            val a = from.incremental.takeLast(length)
            val b = to.incremental.takeLast(length)
            if (a != b) return a to b
        }
        return from.incremental to to.incremental
    }
    val names = buildName(from) to buildName(to)
    return if (names.first != names.second) names else from.incremental to to.incremental
}

/** Some phones put a lot around the real build name, such as "name-userdebug 15 AE3A.240806.043 12960925 dev-keys" or "PHONE_17.0.2.301(EX01)". */
fun buildName(facts: Facts) = if (facts.samsung) facts.incremental.takeLast(3)
// Xiaomi's other name is Google's, and stays the same over several updates.
else Regex("^(OS|V)\\d+(\\.\\d+)+\\.[A-Z]{5,}$").find(facts.incremental)?.value ?: Regex("[A-Z0-9]{4}\\.\\d{6}\\.\\d{3}[A-Z0-9.]*").find(facts.build)?.value
    ?: Regex("_(\\d+(\\.\\d+){3})").find(facts.build)?.groupValues?.get(1) ?: facts.build

/** Samsung's test builds have a Z where finished ones count their versions: "S000BXXU7ZZLF", but "S000BXXU7CZLC". */
fun oneUiBeta(facts: Facts) = facts.samsung && Regex("[A-Z]{2}[US][0-9A-Z]Z[A-Z][A-L][0-9A-Z]$").containsMatchIn(facts.incremental)

/** The days of both snapshots, with the time when it was the same day. */
fun snapshotDates(from: Facts, to: Facts): Pair<String, String> {
    val (a, b) = from.createdAt to to.createdAt
    val days = niceDate(a, short = true) to niceDate(b, short = true)
    if (days.first != days.second) return days
    fun time(text: String) = runCatching { OffsetDateTime.parse(text).format(DateTimeFormatter.ofPattern(" HH:mm", Locale.US)) }.getOrDefault("")
    return days.first + time(a) to days.second + time(b)
}

/** The names of apps that were only rebuilt: first the ones people know, then the internal ones. */
fun smallNames(changes: List<Change>) = changes.map { it.title }.distinct().partition { '.' !in it }.let { (known, internal) -> known + internal }.joinToString()

/** "Security update, 4 system apps" */
fun headline(report: Report): String {
    val from = report.from
    val to = report.to
    val lead = when {
        from.skin != null && to.skin != null && from.skin != to.skin -> "${from.skin} to ${if (from.skinName == to.skinName) to.skin.substringAfterLast(' ') else to.skin}"
        // A beta only calls itself "DEV", so nobody can tell which beta it is.
        to.android.isNotEmpty() && to.android.none { it.isDigit() } && from.incremental != to.incremental -> "Android beta update"
        from.android != to.android -> "${androidName(from)} to ${to.android}"
        oneUiBeta(to) && from.incremental != to.incremental -> "One UI beta update"
        from.patch != null && to.patch != null && from.patch != to.patch -> "Security update"
        else -> null
    }
    val count = report.result.of(Group.APPS).count { it.label == FROM_UPDATE && !it.minor }
    val apps = if (count == 1) "1 system app" else "$count system apps"
    return when {
        lead != null && count > 0 -> "$lead, $apps"
        lead != null -> lead
        count > 0 -> "$apps changed"
        report.result.changes.any { it.score > 0 } -> "A small update"
        else -> "No important changes found"
    }
}

/** For a value that the older snapshot doesn't have. It may have changed or not. */
fun missingWords(report: Report) = if (report.fromFile) "not in the file" else "not saved before"

/** "The texts of System UI couldn't be compared, so there may be more.", or null when all key apps were compared. */
fun unreadLine(report: Report): String? {
    val names = report.result.unread.ifEmpty { return null }
    val list = if (names.size > 3) "${names.size} key apps" else if (names.size == 1) names[0] else "${names.dropLast(1).joinToString()} and ${names.last()}"
    return "The texts of $list couldn't be compared, so there may be more."
}

/** "Still One UI 9.0 and Android 17", or null when both are new. */
fun stillLine(report: Report): String? {
    val from = report.from
    val to = report.to
    val still = listOfNotNull(
        to.skin?.takeIf { it == from.skin },
        to.android.takeIf { it == from.android && it.isNotEmpty() }?.let { "Android $it" },
    )
    return if (still.isEmpty()) null else "Still " + still.joinToString(" and ")
}

/** The calm and honest last words of the result. */
fun closingLine(report: Report): String {
    val result = report.result
    val parts = ArrayList<String>()
    val apps = result.of(Group.APPS).filter { !it.minor }
    if (apps.none { it.before == null || it.after == null }) {
        parts += if (!report.fromFile && result.of(Group.UNINVITED).isEmpty()) "No app was added, removed or switched back on." else "No system app was added or removed."
    }
    if (result.of(Group.CLUES).isEmpty() && result.noNewTexts.isNotEmpty()) parts += "No new texts in the ${result.noNewTexts.size} key apps checked."
    unreadLine(report)?.let { parts += it }
    parts += "Some changes are hidden from apps, such as a new look or features switched on later."
    return parts.joinToString(" ")
}

/** Title and second line of one of the top changes. */
fun topLine(change: Change): Pair<String, String> = when {
    change.title == "Kernel" && change.before == change.after -> "Kernel rebuilt" to "Same version, ${change.after}"
    change.title == "Security patch" && change.before != null && change.after != null -> change.title to patchSpan(change.before, change.after)
    // The first new text says more than the title, which is made from names inside the app. Switches have their number in the title.
    change.group == Group.CLUES -> change.title to (change.label ?: CLUE) + (change.first?.takeIf { "switches" !in change.title }?.let { ": $it" } ?: "")
    change.before != null && change.after != null -> change.title to "${change.before} to ${change.after}"
    change.group == Group.APPS && change.pkg != null -> change.title to if (change.after == null) "Removed" else "New system app"
    else -> change.title to change.seen.firstOrNull().orEmpty()
}

private fun date(text: String) = runCatching { LocalDate.parse(text) }.getOrNull()
    ?: runCatching { OffsetDateTime.parse(text).toLocalDate() }.getOrNull()

private fun LocalDate.show(pattern: String) = format(DateTimeFormatter.ofPattern(pattern, Locale.US))

/** "2026-11-05" becomes "5 November 2026", or "5 Nov 2026" when [short]. Anything else stays as it is. */
fun niceDate(text: String, short: Boolean = false) = date(text)?.show(if (short) "d MMM yyyy" else "d MMMM yyyy") ?: text

/** "November to December 2026" */
fun patchSpan(before: String, after: String): String {
    val a = date(before) ?: return "$before to $after"
    val b = date(after) ?: return "$before to $after"
    return when {
        a.year == b.year && a.month == b.month -> "${a.show("d MMM")} to ${b.show("d MMM yyyy")}"
        a.year == b.year -> "${a.show("MMMM")} to ${b.show("MMMM yyyy")}"
        else -> "${a.show("MMMM yyyy")} to ${b.show("MMMM yyyy")}"
    }
}

/** Where a new version starts to differ, at a dot: 2 for "2.9.1" and "2.8.4". */
fun differsFrom(before: String, after: String): Int {
    val same = before.commonPrefixWith(after)
    if (same.length == after.length) return 0
    return same.lastIndexOf('.') + 1
}

/** Build id and date from a kernel's own description, such as "6.6.1-android15-8-ab123-4k #1 SMP Tue Nov 3 10:00:00 UTC 2026". */
fun kernelDetails(text: String): Pair<String?, String?> {
    val id = Regex("-(ab[A-Za-z0-9]+)").find(text)?.groupValues?.get(1)
    val built = Regex("(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec) +(\\d{1,2}) [\\d:]+ \\S+ (\\d{4})").find(text)
        ?.destructured?.let { (month, day, year) -> "$day $month $year" }
    return id to built
}
