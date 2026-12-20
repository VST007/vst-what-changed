package com.vst.whatchanged

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.OffsetDateTime
import java.util.Locale
import kotlin.math.roundToLong

/** [size] is in bytes, and 0 when the app could not be opened. [permissions] are only for this phone's own screen, never for a shared file. */
class PhoneApp(val pkg: String, val label: String, val version: String, val size: Long = 0, val permissions: Permissions = Permissions())

/** A part of the system that is not an app. [title] is the same as in a [Change] about it. */
class Detail(val title: String, val value: String)

/** The phone as it is now: what "your phone now" shows, taken from the big snapshot so the page opens at once. */
class PhoneNow(val facts: Facts, val details: List<Detail>, val apps: List<PhoneApp>, /** The [SCAN] that made it. */ val scan: Int = SCAN) {
    fun toJson(): JSONObject = JSONObject().put("version", VERSION).put("scan", scan).put("facts", facts.toJson())
        .put("details", JSONArray().also { all -> details.forEach { all.put(JSONArray().put(it.title).put(it.value)) } })
        .put("apps", JSONArray().also { all -> apps.forEach { all.put(it.toJson()) } })

    companion object {
        /** Raise it when something is added here, so the page is made again from the snapshot. */
        private const val VERSION = 4

        fun from(json: JSONObject): PhoneNow? {
            if (json.optInt("version") != VERSION) return null
            fun rows(key: String) = json.getJSONArray(key).let { all -> List(all.length()) { all.getJSONArray(it) } }
            return PhoneNow(
                Facts.from(json.getJSONObject("facts")),
                rows("details").map { Detail(it.getString(0), it.getString(1)) },
                rows("apps").map(::app), json.optInt("scan"),
            )
        }

        private fun PhoneApp.toJson() = JSONArray().put(pkg).put(label).put(version).put(size)
            .put(JSONArray(permissions.on)).put(JSONArray(permissions.off)).put(permissions.technical)

        private fun app(row: JSONArray) = PhoneApp(
            row.getString(0), row.getString(1), row.getString(2), row.getLong(3), Permissions(row.getJSONArray(4).strings(), row.getJSONArray(5).strings(), row.getInt(6)),
        )

        private fun JSONArray?.strings() = if (this == null) emptyList() else List(length()) { getString(it) }

        fun ofSnapshot(snapshot: JSONObject): PhoneNow {
            val details = ArrayList<Detail>()
            fun add(title: String, key: String, show: (String) -> String = { it }) {
                probe(snapshot, key)?.takeIf { it != "unknown" }?.let { details += Detail(title, show(it)) }
            }
            skin(snapshot)?.let { (name, version) -> details += Detail(name, version) }
            add("Android", "android") { it.substringBefore(" (API") }
            add("Security patch", "securityPatch")
            add("Kernel", "kernel")
            add("GPU driver", "gpuDriver") { it.substringAfter(", ") }
            add("Modem", "modem") { it.substringBefore(',') }
            add("Build", "build")
            add("Bootloader", "bootloader")
            add("Google Play system update", "playSystem")
            add("WebView", "webView") { it.substringAfter(' ') }
            val all = snapshot.optJSONArray("apps") ?: JSONArray()
            val apps = (0 until all.length()).mapNotNull { all.optJSONObject(it) }.filter { it.optBoolean("system") && it.optBoolean("installed", true) }
                .map {
                    PhoneApp(
                        it.optString("package"), it.optString("label"), namedVersion(it.optString("versionName"), it.optLong("versionCode")), it.optLong("size"),
                        permissions(it.optJSONArray("permissionsAsked").strings(), it.optJSONArray("permissionsOn").strings()),
                    )
                }
            return PhoneNow(Facts.ofSnapshot(snapshot), details, apps, snapshot.optInt("scan"))
        }
    }
}

internal fun probe(snapshot: JSONObject, key: String): String? = snapshot.optJSONObject("probes")?.optJSONObject(key)
    ?.takeIf { it.optBoolean("ok") }?.optString("value")?.ifBlank { null }

/** Name and version of what the brand puts on top of Android, such as "ColorOS" and "17". Null when nobody can tell. */
fun skin(snapshot: JSONObject): Pair<String, String>? {
    (probe(snapshot, "oneUiProperty") ?: probe(snapshot, "oneUiSem"))?.let { return "One UI" to it.substringBefore(" (raw") }
    val brand = probe(snapshot, "model").orEmpty().substringBefore(' ').lowercase()
    val oplus = when (brand) { "oneplus" -> "OxygenOS"; "realme" -> "realme UI"; else -> "ColorOS" }
    val names = listOf(
        "ro.mi.os.version.name" to "HyperOS", "ro.miui.ui.version.name" to "MIUI",
        "ro.build.version.oplusrom.display" to oplus, "ro.build.version.oplusrom" to oplus, "ro.build.version.opporom" to oplus,
        "ro.build.version.magic" to "MagicOS", "ro.build.version.emui" to "EMUI",
    )
    for ((key, name) in names) {
        val number = probe(snapshot, key)?.let { Regex("\\d+(\\.\\d+)*").find(it)?.value } ?: continue
        return name to number.replace(Regex("(\\.0)+$"), "")
    }
    // vivo writes the name itself, such as "OriginOS 6".
    return probe(snapshot, "ro.vivo.os.build.display.id")?.let { Regex("([A-Za-z]+ ?OS) (\\d[\\d.]*)").find(it) }?.destructured?.let { (name, number) -> name to number }
}

/** Betas call many versions just "DEV". The number behind it is more useful, unless it is only the Android level, such as 37. */
internal fun namedVersion(name: String, code: Long) = when {
    name.isBlank() -> code.toString()
    name.none { it.isDigit() } && code >= 1000 -> "$name ($code)"
    else -> name
}

/** "Android 17". Early betas only call themselves "DEV". */
fun androidName(facts: Facts) = if (facts.android.any { it.isDigit() }) "Android ${facts.android}" else "Android beta"

/** The part of a long driver name that tells two versions apart: "r54p1" (Mali), "V@0842.6" (Adreno) or "24.2@6603887" (PowerVR). */
internal fun shortDriver(value: String) =
    Regex("r\\d+p\\d+").find(value)?.value ?: Regex("V@\\d[\\d.]*\\d").find(value)?.value ?: Regex("\\d+\\.\\d+@\\d+").find(value)?.value ?: value

/** How the first page writes a value of a [Detail]. The whole text is one tap away. */
internal fun shortValue(title: String, value: String) = when (title) {
    "Kernel" -> value.substringBefore('-')
    "GPU driver" -> shortDriver(value)
    "Security patch" -> niceDate(value)
    else -> value
}

/** "RELEASE-7.02.05.123-260101-01021234-R" is "7.02.05.123" for people. Short versions stay as they are. */
internal fun shortVersion(version: String) =
    if (version.length <= 20) version else Regex("^(?:[A-Za-z]+[-_])?(\\d+(?:\\.\\d+){2,})[-_ (]").find(version)?.groupValues?.get(1) ?: version

/** Both short, unless the part that changed would be lost. */
internal fun shortVersions(before: String, after: String) = (shortVersion(before) to shortVersion(after)).takeIf { it.first != it.second } ?: (before to after)

// ---- The page ----

/** One line under the name of a group. [before] is only there when the version changed, and [hot] means the update changed it. */
class KeyRow(val name: String, val before: String?, val value: String, val hot: Boolean)

fun sectionOf(change: Change): Section = when {
    change.group == Group.APPS -> sectionOf(change.pkg)
    change.title == "Modem" -> Section.NETWORK
    else -> Section.HOOD
}

/** System and app changes of one group. The surprises have their own place. */
fun Report.of(section: Section) = result.changes.filter { (it.group == Group.SYSTEM || it.group == Group.APPS) && sectionOf(it) == section }

/** What the amber numbers count: everything that is listed as changed by the update, so the number always matches the list. */
fun counts(change: Change) = !change.minor && change.label != MAYBE_STORE

/** The apps whose squares are amber. */
fun Report.changedApps(): Set<String> = result.of(Group.APPS).filter { counts(it) && it.after != null }.mapNotNullTo(HashSet()) { it.pkg }

/** "22 of 407 system apps changed, in amber." */
fun squaresLine(phone: PhoneNow, report: Report): String {
    val all = phone.apps.size
    val amber = report.changedApps()
    val changed = phone.apps.count { it.pkg in amber }
    val removed = report.result.of(Group.APPS).count { counts(it) && it.after == null }
    val first = when {
        changed == 0 -> "None of the $all system apps got a new version."
        // Shorter, so that both fit on one line.
        removed > 0 -> "$changed of $all apps changed, in amber."
        else -> "$changed of $all system apps changed, in amber."
    }
    return first + if (removed == 0) "" else " $removed removed."
}

/** "407 system apps, saved today. One square each." */
fun savedLine(phone: PhoneNow, today: LocalDate = LocalDate.now()): String {
    val day = runCatching { OffsetDateTime.parse(phone.facts.createdAt).toLocalDate() }.getOrNull()
    val saved = when (day) { null -> ""; today -> ", saved today"; today.minusDays(1) -> ", saved yesterday"; else -> ", saved ${niceDate(day.toString())}" }
    return "${phone.apps.size} system apps$saved. One square each."
}

/** The word on the right of a group's name, and if it is amber. */
fun sideLine(section: Section, phone: PhoneNow, report: Report?): Pair<String, Boolean> {
    if (report != null) {
        val changes = report.of(section)
        val count = changes.count(::counts)
        return when {
            count > 0 -> "$count changed" to true
            changes.any { it.minor } -> "Small changes" to false
            changes.any { it.label == MAYBE_STORE } -> "Store updates" to false
            else -> "No changes" to false
        }
    }
    return if (section == Section.HOOD) "" to false else appCount(phone.apps.count { sectionOf(it.pkg) == section }) to false
}

fun appCount(count: Int) = if (count == 1) "1 app" else "$count apps"

fun keyRows(section: Section, phone: PhoneNow, report: Report?): List<KeyRow> {
    val changes = report?.result?.changes.orEmpty()
    fun app(name: String, choices: List<String>): KeyRow? {
        val app = choices.firstNotNullOfOrNull { pkg -> phone.apps.firstOrNull { it.pkg == pkg } } ?: return null
        val change = changes.firstOrNull { it.group == Group.APPS && it.pkg == app.pkg && !it.minor }
            // Some brands write words such as "R-initial" here, which say nothing on the first page.
            ?: return if (app.version.any { it.isDigit() }) KeyRow(name, null, shortVersion(app.version), false) else null
        val after = change.after ?: app.version
        return when {
            change.before == null -> KeyRow(name, null, "${shortVersion(after)}, new", counts(change))
            after.startsWith("Same version") -> KeyRow(name, null, if (change.before.any { it.isDigit() }) "${shortVersion(change.before)}, changed inside" else "Changed inside", counts(change))
            else -> shortVersions(change.before, after).let { (a, b) -> KeyRow(name, a, b, counts(change)) }
        }
    }
    fun detail(title: String): KeyRow? {
        val change = changes.firstOrNull { it.group == Group.SYSTEM && it.title == title }
        if (change?.before == null || change.after == null) return phone.details.firstOrNull { it.title == title }?.let {
            KeyRow(title, if (report != null && title in report.result.missing) missingWords(report) else null, shortValue(title, it.value), false)
        }
        if (title == "Security patch") return KeyRow(title, niceDate(change.before, short = true), niceDate(change.after, short = true), true)
        val (a, b) = shortValue(title, change.before) to shortValue(title, change.after)
        return if (a == b) KeyRow(title, null, if (title == "Kernel") "$b, rebuilt" else "$b, changed", true) else KeyRow(title, a, b, true)
    }
    return when (section) {
        Section.HOME -> listOf(app("Home screen", HOME_SCREENS), app("Status bar and panel", listOf("com.android.systemui")), app("Settings", listOf("com.android.settings")))
        Section.MEDIA -> listOf(app("Camera", CAMERAS), app("Gallery", GALLERIES))
        Section.NETWORK -> listOf(detail("Modem"), app("Wi-Fi", WIFI), app("Bluetooth", BLUETOOTH))
        // Android and the skin are at the top of the page, so they only need a line here when they are new.
        Section.HOOD -> phone.details.map { it.title }.filter { title -> title == "Android" || title == phone.facts.skinName }
            .map(::detail).filter { it?.hot == true } + listOf(detail("Security patch"), detail("Kernel"), detail("GPU driver"))
        Section.OTHER -> emptyList()
    }.filterNotNull()
}

/** The changes nobody asked for or expected: they stay above the groups. Which ones and in what order is decided in [Comparison.top]. */
fun Report.surprises() = result.top.filter { it.group == Group.UNINVITED || it.group == Group.CLUES || (it.group == Group.APPS && it.pkg != null && (it.before == null || it.after == null)) }

/** The apps with their own line on the first page also come first in their group. */
private val LEADING = HOME_SCREENS + listOf("com.android.systemui", "com.android.settings") + CAMERAS + GALLERIES + WIFI + BLUETOOTH

/** After those the apps we know, then the rest, and last the ones that only hold colours and settings for others. */
fun sorted(apps: List<PhoneApp>): List<PhoneApp> {
    fun rank(app: PhoneApp) = when {
        app.pkg in LEADING -> LEADING.indexOf(app.pkg)
        isOverlay(app.pkg) -> 1003
        about(app.pkg) == null -> 1002
        app.label == app.pkg -> 1001
        else -> 1000
    }
    return apps.sortedWith(compareBy<PhoneApp>({ rank(it) }, { it.label == it.pkg }, { it.label.lowercase() }, { it.pkg }))
}

/** "17, same as Android", because many parts of the system only repeat that number. */
fun versionWords(version: String, facts: Facts) = if (version == facts.android && version.any { it.isDigit() }) "$version, same as Android" else version

/** "214 MB", or null when the app could not be opened. Counted like the storage in Settings, with 1000. */
fun sizeWords(bytes: Long): String? = when {
    bytes <= 0 -> null
    bytes < 100_000 -> "${(bytes / 1000).coerceAtLeast(1)} kB"
    bytes < 10_000_000 -> String.format(Locale.US, "%.1f MB", bytes / 1e6)
    bytes < 999_500_000 -> "${(bytes / 1e6).roundToLong()} MB"
    else -> String.format(Locale.US, "%.2f GB", bytes / 1e9)
}

/**
 * What an older result still knows about the phone of that time: only what changed. Everything on the page of an older update
 * comes from here, so nothing of the phone as it is now can look as if it belonged to that update.
 */
fun phoneThen(report: Report) = PhoneNow(
    report.to,
    report.result.of(Group.SYSTEM).mapNotNull { change -> change.after?.let { Detail(change.title, it) } },
    report.result.of(Group.APPS).mapNotNull { change -> if (change.pkg == null || change.after == null) null else PhoneApp(change.pkg, change.title, change.after) },
)

/** "9 of 478 system apps changed. 1 removed." for an older update. */
fun thenLine(report: Report): String {
    val changed = report.changedApps().size
    val removed = report.result.of(Group.APPS).count { counts(it) && it.after == null }
    val all = report.to.systemApps
    val first = when {
        changed == 0 -> "No system app got a new version."
        all >= changed && all > 1 -> "$changed of $all system apps changed."
        else -> if (changed == 1) "1 system app changed." else "$changed system apps changed."
    }
    return first + if (removed == 0) "" else " $removed removed."
}

/** One line about a part of the system that is not an app. */
fun aboutDetail(title: String): String? = SYSTEM_PARTS[title]

internal val SYSTEM_PARTS = mapOf(
    "One UI" to "Samsung's look and features on top of Android",
    "Android" to "The system itself, made by Google",
    "Security patch" to "Monthly security fixes from Google and the phone maker",
    "Build" to "The phone maker's name for this exact software version",
    "Kernel" to "The core of Android, between the apps and the hardware",
    "GPU driver" to "Runs games and animations on the graphics chip",
    "Modem" to "Mobile signal, calls and data",
    "Bootloader" to "Starts the phone",
    "Google Play system update" to "Parts of Android that Google updates by itself",
    "WebView" to "Shows web pages inside apps",
)
internal const val SKIN = "The phone maker's look and features on top of Android"
