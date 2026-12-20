package com.vst.whatchanged

import org.json.JSONArray
import org.json.JSONObject
import java.nio.ByteBuffer
import java.util.Base64
import java.util.zip.CRC32

enum class Group(val title: String) { SYSTEM("System"), APPS("Apps"), UNINVITED("Uninvited"), CLUES("Clues") }

/**
 * One thing that changed. [seen] is only what can really be seen, in plain words.
 * [score] 0 means: list it, but never in the top 5. [personal] changes must be left out of everything shared.
 * [minor] ones belong in a closed "and 160 small ones" row: a beta rebuilds hundreds of apps without a new version.
 */
class Change(
    val group: Group,
    val title: String,
    val before: String? = null,
    val after: String? = null,
    val what: String? = null,
    val seen: List<String> = emptyList(),
    val label: String? = null,
    val score: Int = 0,
    val personal: Boolean = false,
    val pkg: String? = null,
    val minor: Boolean = false,
    /** For new texts: their names inside the app, in the same order as [seen]. Empty if the app hides them. */
    val names: List<String> = emptyList(),
    /** For a list of apps inside the system: all of them, with what is new or gone. */
    val list: List<Listed> = emptyList(),
) {
    /** The first thing that was seen. A text from an app gets quotes, our own words don't. */
    val first get() = seen.firstOrNull()?.let { if (list.isEmpty()) "“$it”" else it }
}

/**
 * [same] are the well-known system parts that did not change, [noNewTexts] the key apps without new texts.
 * [unread] are the key apps whose texts one of the snapshots doesn't have, so there may be more to find in them.
 * [missing] are the system parts the older snapshot doesn't have, so nobody can tell if they changed.
 */
class Comparison(
    val warnings: List<String>,
    val changes: List<Change>,
    val same: List<String> = emptyList(),
    val noNewTexts: List<String> = emptyList(),
    val missing: List<String> = emptyList(),
    val unread: List<String> = emptyList(),
) {
    /** At most five, best first, and never filled up with unimportant ones. */
    val top: List<Change> = run {
        val all = changes.filter { it.score > 0 }
        // Ordinary app updates share one line, so they don't push out everything else. Camera and launcher keep their own.
        val updates = all.filter { it.group == Group.APPS && it.before != null && it.after != null && it.pkg !in STARS }.sortedByDescending { it.score }
        val best = (if (updates.size < 2) all else all - updates.toSet() + together(updates)).sortedByDescending { it.score }
        // A big update must not show five clues and no security patch, so mix first and fill up after.
        val first = best.filter { it.group == Group.SYSTEM }.take(1)
        val rest = best - first.toSet()
        val mixed = first + rest.groupBy { it.group }
            .flatMap { (group, list) -> list.take(if (group == Group.APPS) 1 else 3) }.sortedByDescending { it.score }.take(5 - first.size)
        (mixed + (best - mixed.toSet()).take(5 - mixed.size)).sortedByDescending { it.score }
    }
    fun of(group: Group) = changes.filter { it.group == group }

    private fun together(updates: List<Change>): Change {
        val names = updates.map { it.title }
        val text = if (names.size == 2) "${names[0]} and ${names[1]}" else "${names[0]}, ${names[1]} and ${names.size - 2} more"
        return Change(Group.APPS, "${updates.size} system apps updated", seen = listOf(text), label = FROM_UPDATE, score = updates[0].score)
    }
}

const val FROM_UPDATE = "Came with the update"
const val MAYBE_STORE = "May be from a store"
const val CLUE = "Clue, not confirmed"

/** [textsNow] reads an app's texts from the phone, for apps whose texts were only saved as checksums. */
class Comparer(
    private val old: JSONObject,
    private val new: JSONObject,
    private val samePhone: Boolean = true,
    private val textsNow: (String) -> List<Pair<String, String>> = { emptyList() },
) {
    private val out = ArrayList<Change>()
    private val same = ArrayList<String>()
    private val missing = ArrayList<String>()
    private val noNewTexts = LinkedHashMap<String, String>()
    private val unread = LinkedHashSet<String>()
    private val oldApps = apps(old)
    private val newApps = apps(new)
    /** Parts of Android that Google updates by itself, such as "tethering", when both snapshots have them with another version. */
    private val googleParts = modules(old).let { a -> modules(new).filter { (name, version) -> name in a && a[name] != version }.keys }
    private val pixel = probe(new, "model").orEmpty().startsWith("Google")

    fun compare(): Comparison {
        system()
        systemApps()
        if (samePhone) uninvited()
        tiles()
        lists()
        switches()
        val warnings = ArrayList<String>()
        if (probe(old, "model") != probe(new, "model")) warnings += "These snapshots are from different phone models."
        if (probe(old, "region") != probe(new, "region")) warnings += "These snapshots are from different regions."
        val older = probe(old, "securityPatch")
        val newer = probe(new, "securityPatch")
        if (!samePhone && older != null && newer != null && older > newer) warnings += "The file is from a newer update than the one on this phone, so before and after are swapped."
        val withClues = out.filter { it.group == Group.CLUES }.mapTo(HashSet()) { it.pkg }
        return Comparison(warnings, out.sortedByDescending { it.score }, same, noNewTexts.filterKeys { it !in withClues }.values.toList(), missing, unread.toList())
    }

    // ---- System ----

    private fun system() {
        fun row(key: String, title: String, score: Int, still: String? = null, show: (String) -> String = { it }) {
            val b = probe(new, key) ?: return
            val a = probe(old, key)
            if (a == null) {
                missing += title
                return
            }
            if (a == b) {
                if (still != null) same += still.replace("#", show(a))
                return
            }
            val short = show(a) != show(b)
            out += Change(Group.SYSTEM, title, if (short) show(a) else a, if (short) show(b) else b, SYSTEM_PARTS[title], score = score)
        }
        val from = skin(old)
        val to = skin(new)
        if (from == null && to != null) missing += to.first
        if (from != null && to != null) {
            if (from == to) same += "${to.first} ${to.second}"
            else out += Change(
                Group.SYSTEM, to.first, if (from.first == to.first) from.second else "${from.first} ${from.second}", to.second,
                SYSTEM_PARTS[to.first] ?: SKIN, score = 90,
            )
        }
        // Betas only call themselves "DEV".
        row("android", "Android", 90, "Android #") { text -> text.substringBefore(" (API").takeIf { name -> name.any { it.isDigit() } } ?: "beta" }
        row("securityPatch", "Security patch", 70, "security patch")
        row("build", "Build", 0)
        kernel()
        row("gpuDriver", "GPU driver", 60, "GPU driver") { it.substringAfter(", ") }
        row("modem", "Modem", 40, "modem") { it.substringBefore(',') }
        row("bootloader", "Bootloader", 0)
        row("playSystem", "Google Play system update", 30)
        // Google can update single parts and keep the date.
        val play = probe(new, "playSystem")
        if (play != null && play == probe(old, "playSystem") && googleParts.isNotEmpty()) {
            val count = if (googleParts.size == 1) "1 part" else "${googleParts.size} parts"
            out += Change(
                Group.SYSTEM, "Google Play system update", play, "Same date, $count updated", SYSTEM_PARTS["Google Play system update"],
                listOf("By the update, or by Google Play since the last snapshot", googleParts.sorted().joinToString { words(it) }),
            )
        }
        row("webView", "WebView", 0) { it.substringAfter(' ') }
    }

    private fun kernel() {
        val b = probe(new, "kernel") ?: return
        val a = probe(old, "kernel")
        if (a == null) {
            missing += "Kernel"
            return
        }
        val details = listOfNotNull(probe(old, "kernelUname"), probe(new, "kernelUname"))
        if (a == b && details.distinct().size < 2) {
            same += "kernel ${a.substringBefore('-')}"
            return
        }
        val (from, to) = listOf(a, b).map { it.substringBefore('-') }
        out += Change(
            Group.SYSTEM, "Kernel", from, to, SYSTEM_PARTS["Kernel"],
            listOf(if (from == to) "Same kernel version, rebuilt for this update" else "New kernel version") +
                details.zip(listOf("Before", "After")) { text, name -> "$name: $text" },
            score = if (from == to) 10 else 65,
        )
    }

    // ---- Apps ----

    private fun systemApps() {
        for (pkg in (oldApps.keys + newApps.keys).sorted()) {
            val a = oldApps[pkg]?.takeIf { it.optBoolean("installed", true) }
            val b = newApps[pkg]?.takeIf { it.optBoolean("installed", true) }
            val app = b ?: a ?: continue
            if (!app.optBoolean("system") || pkg == "android") {
                if (pkg == "android" && a != null && b != null && clues(pkg, "Android itself", a, b) == 0) noNewTexts[pkg] = "Android itself"
                continue
            }
            val name = app.optString("label", pkg)
            val about = about(pkg) ?: "System component"
            val quiet = isOverlay(pkg)
            when {
                // Removed and then back is in Uninvited. In a file from someone else it is only their own choice.
                a == null && oldApps[pkg] != null -> Unit
                a == null -> out += Change(
                    Group.APPS, name, null, version(app), about, listOf("New system app"), source(app), if (quiet) 0 else if (pkg in KNOWN_APPS) 80 else 62, pkg = pkg, minor = quiet,
                )
                b == null -> if (newApps[pkg] == null) {
                    out += Change(Group.APPS, name, version(app), null, about, listOf("No longer on the phone"), MAYBE_STORE.takeIf { ofGoogle(app) }, if (quiet || ofGoogle(app)) 0 else 60, pkg = pkg, minor = quiet)
                }
                else -> {
                    val texts = clues(pkg, name, a, b)
                    if (texts == 0 && pkg in CLUE_APPS) noNewTexts[pkg] = name
                    updated(pkg, name, about, a, b, texts, quiet)
                }
            }
        }
    }

    private fun updated(pkg: String, name: String, about: String, a: JSONObject, b: JSONObject, texts: Int?, quiet: Boolean) {
        val newVersion = a.optLong("versionCode") != b.optLong("versionCode") || a.optString("versionName") != b.optString("versionName")
        fun differs(key: String) = a.has(key) && b.has(key) && a.getString(key) != b.getString(key)
        val code = differs("code")
        val resources = differs("resources")
        // The manifest alone says nothing a person would care about.
        if (!newVersion && !code && !resources) return
        val seen = ArrayList<String>()
        if (a.has("code") && b.has("code")) seen += when {
            code && resources -> "New code and new content"
            code -> "New code"
            resources -> "New content, same code"
            else -> "New version number, same code and content"
        }
        if (texts == 0 && code) seen += "No new texts. Probably fixes"
        if (texts != null && texts > 0) seen += if (texts == 1) "1 new text" else "$texts new texts"
        val grown = if (a.has("size") && b.has("size")) b.getLong("size") - a.getLong("size") else 0
        if (kotlin.math.abs(grown) > 1_000_000) seen += "%.1f MB %s".format(java.util.Locale.US, kotlin.math.abs(grown) / 1e6, if (grown > 0) "larger" else "smaller")
        val asks = added(a, b, "permissionsAsked").map { it.substringAfterLast('.') }.distinct()
        if (asks.isNotEmpty()) seen += "Newly asks for: " + shorten(asks)
        val screens = added(a, b, "screens")
        if (screens.isNotEmpty()) seen += if (screens.size == 1) "1 new screen" else "${screens.size} new screens"
        val store = b.optBoolean("updatedOutsideSystem")
        val score = when {
            quiet || store -> 0
            !newVersion -> 0
            pkg in STARS -> 50
            pkg in KNOWN_APPS -> 25
            else -> 12
        }
        // Some versions are just called "DEV", so then show the number behind it.
        val sameName = newVersion && version(a) == version(b)
        fun shown(app: JSONObject) = if (sameName) "${version(app)} (${app.optLong("versionCode")})" else version(app)
        out += Change(
            Group.APPS, name, shown(a), if (newVersion) shown(b) else "Same version, changed inside",
            about, seen, source(b), score, pkg = pkg, minor = quiet || (!newVersion && (texts ?: 0) == 0 && screens.isEmpty() && asks.isEmpty()),
        )
    }

    /** Lives inside a part that Google updated. On a Pixel those come with the system update. */
    private fun ofGoogle(app: JSONObject) = !pixel && part(app.optString("path")) in googleParts
    private fun part(path: String) = if (path.startsWith("/apex/")) partName(path.removePrefix("/apex/").substringBefore('/')) else null

    private fun source(app: JSONObject) = if (app.optBoolean("updatedOutsideSystem")) MAYBE_STORE else FROM_UPDATE
    private fun version(app: JSONObject) = app.optString("versionName").ifBlank { app.optLong("versionCode").toString() }

    // ---- Uninvited ----

    private fun uninvited() {
        for ((pkg, b) in newApps) {
            if (pkg.startsWith("com.vst.whatchanged")) continue
            val a = oldApps[pkg] ?: continue
            val name = b.optString("label", pkg)
            val personal = !b.optBoolean("system")
            fun add(title: String, score: Int, vararg seen: String) {
                out += Change(Group.UNINVITED, title, what = about(pkg), seen = seen.toList(), score = if (personal) 0 else score, personal = personal, pkg = pkg)
            }
            if (!a.optBoolean("installed", true) && b.optBoolean("installed", true)) {
                add("$name is back", 100, "It was removed before the update")
            }
            // 2 and 3 are switched off by a person. 4 is usually only Samsung's deep sleep.
            if (a.optInt("enabledSetting", 0) in 2..3 && b.optInt("enabledSetting", 0) in 0..1 && b.optBoolean("enabled")) {
                add("$name is switched on again", 100, "It was switched off before the update")
            }
            // Saving the snapshot wakes the file picker, so its permissions are our own doing.
            if (pkg.endsWith(".documentsui")) continue
            val on = added(a, b, "permissionsOn").map { permissionName(it.substringAfterLast('.')) }.distinct()
            if (on.isNotEmpty()) add("$name: permissions switched on", 55, on.joinToString(), "By the update, or by you since then")
        }
        val defaults = mapOf(
            "default.home" to "home screen", "default.browser" to "browser", "default.phone" to "phone app",
            "default.messages" to "messages app", "default.keyboard" to "keyboard",
        )
        for ((key, title) in defaults) {
            val a = probe(old, key)?.substringBefore('/') ?: continue
            val b = probe(new, key)?.substringBefore('/') ?: continue
            if (a != b) out += Change(
                Group.UNINVITED, "Your default $title changed", name(a), name(b),
                seen = listOf("Changed by the update, or by you since then"), score = 95,
                personal = listOf(a, b).any { newApps[it]?.optBoolean("system") != true },
            )
        }
    }

    private fun name(pkg: String) = (newApps[pkg] ?: oldApps[pkg])?.optString("label") ?: pkg

    // ---- Clues ----

    /** Adds the new texts of one app as clues. Returns how many there are, or null if nobody can tell. */
    private fun clues(pkg: String, name: String, a: JSONObject, b: JSONObject): Int? {
        // No texts at all in a key app means that they couldn't be read, and not that there are none.
        fun empty(json: JSONObject, app: JSONObject) = full(json, pkg).isNullOrEmpty() && hashes(app).isNullOrEmpty()
        if (empty(old, a) || empty(new, b)) {
            if (pkg in CLUE_APPS) unread += name
            return if (empty(old, a) && empty(new, b) && pkg !in CLUE_APPS && a.has("textHashes")) 0 else null
        }
        val now = full(new, pkg) ?: if (a.optString("textHashes") == b.optString("textHashes")) emptyList() else textsNow(pkg)
        val before = full(old, pkg)?.map { (n, t) -> crc(n) to crc(t) } ?: hashes(a) ?: return null
        val same = a.has("textHashes") && a.optString("textHashes") == b.optString("textHashes")
        if (same) return 0
        if (now.isEmpty()) return null
        val knownTexts = before.mapTo(HashSet()) { it.second }
        val knownNames = before.mapTo(HashSet()) { it.first }
        // Many Google apps hide the names of their texts, so all have the same one. Then only the text itself counts.
        val hidden = now.distinctBy { it.first }.size < now.size / 2
        val fresh = now.filter { (n, t) -> crc(t) !in knownTexts && (hidden || !isInternal(n)) && appList(t) == null }
            .map { (n, t) -> n to plain(t) }.distinctBy { it.second }
        val (reworded, added) = fresh.partition { (n, _) -> !hidden && crc(n) in knownNames }
        val store = b.optBoolean("updatedOutsideSystem") && a.optLong("versionCode") != b.optLong("versionCode")
        if (pkg !in CLUE_APPS) {
            val readable = added.filter { isReadable(it.second) }
            if (readable.isNotEmpty()) out += Change(
                Group.CLUES, "$name: new texts", what = about(pkg), seen = readable.map { it.second }, label = if (store) "$CLUE. $MAYBE_STORE" else CLUE, pkg = pkg,
                names = if (hidden) emptyList() else readable.map { it.first },
            )
            return readable.size
        }
        for ((topic, texts) in topics(added, hidden)) {
            val clear = texts.filter { isReadable(it.second) }
            val readable = clear.map { it.second }
            if (readable.isEmpty()) continue
            out += Change(
                Group.CLUES, if (topic == null) "$name: other new texts" else "$name: $topic",
                what = about(pkg), seen = readable, label = if (store) "$CLUE. $MAYBE_STORE" else CLUE,
                // Several texts about the same thing are a much better sign than one.
                score = if (topic == null || store) 0 else (45 + 5 * readable.count { !it.startsWith("Unable to") && !it.startsWith("Error") }).coerceAtMost(88), pkg = pkg,
                names = if (hidden) emptyList() else clear.map { it.first },
            )
        }
        val changed = reworded.filter { isReadable(it.second) }
        if (changed.isNotEmpty()) out += Change(Group.CLUES, "$name: reworded texts", what = about(pkg), seen = changed.map { it.second }, label = CLUE, pkg = pkg, names = changed.map { it.first })
        return added.count { isReadable(it.second) }
    }

    private fun tiles() {
        fun stock(json: JSONObject) = full(json, "com.android.systemui").orEmpty()
            .firstOrNull { it.first == "quick_settings_tiles_stock" }?.second?.split(',')?.map { it.trim() }?.toSet()
        val a = stock(old)
        val b = stock(new)
        if (a != null && b != null) for (tile in b - a) {
            out += Change(Group.CLUES, "New Quick Settings tile: ${words(tile)}", label = CLUE, score = 89, pkg = "com.android.systemui")
        }
        for ((pkg, app) in newApps) {
            val before = oldApps[pkg] ?: continue
            if (!app.optBoolean("system")) continue
            for (tile in added(before, app, "tiles")) {
                val title = words(tile.substringAfterLast('.').removeSuffix("Service").removeSuffix("Tile"))
                out += Change(Group.CLUES, "New Quick Settings tile in ${name(pkg)}: $title", label = CLUE, score = if (app.optBoolean("updatedOutsideSystem")) 0 else 75, pkg = pkg)
            }
        }
    }

    /** Lists of apps that the maker keeps inside the system, such as the ones that may do something special. */
    private fun lists() {
        for (pkg in CLUE_APPS) {
            val before = full(old, pkg).orEmpty()
            val now = full(new, pkg).orEmpty()
            // Without the texts nobody can tell what was in the list. Hidden names are all the same, so they can't be paired.
            if (before.isEmpty() || now.isEmpty() || listOf(before, now).any { all -> all.distinctBy { it.first }.size < all.size / 2 }) continue
            val (a, b) = listOf(before, now).map { all -> all.mapNotNull { (name, text) -> appList(text, 1)?.let { name to it } }.toMap() }
            val texts = before.toMap()
            val store = newApps[pkg]?.optBoolean("updatedOutsideSystem") == true
            for (name in (a.keys + b.keys).sorted()) {
                val from = a[name].orEmpty()
                val to = b[name].orEmpty()
                if (maxOf(from.size, to.size) < 3 || isLibrary(name) || from.toSet() == to.toSet()) continue
                fun app(full: String, state: InList) = Listed(full, listedName(full, (newApps[full] ?: oldApps[full])?.takeIf { it.optBoolean("system") }?.optString("label")), state)
                val added = (to - from.toSet()).map { app(it, InList.NEW) }
                val gone = (from - to.toSet()).map { app(it, InList.REMOVED) }
                val whole = name !in texts
                out += Change(
                    Group.CLUES, listTitle(name, probe(new, "model")), what = if (pkg == "android") "A list inside Android" else "A list inside ${name(pkg)}",
                    seen = listOfNotNull(
                        added.ifEmpty { null }?.let { (if (whole) "New list with ${it.size} apps: " else "Added: ") + shortList(it) },
                        gone.ifEmpty { null }?.let { (if (to.isEmpty()) "List removed, it had: " else "Removed: ") + shortList(it) },
                    ),
                    label = if (store) "$CLUE. $MAYBE_STORE" else CLUE, score = if (store) 0 else if (added.isEmpty()) 40 else 70, pkg = pkg,
                    names = listOf(name), list = added + gone + to.filter { it in from }.map { app(it, InList.STILL) },
                )
            }
        }
    }

    private fun switches() {
        val a = old.optJSONObject("flags") ?: return
        val b = new.optJSONObject("flags") ?: return
        if (a.length() == 0 || b.length() == 0) return
        fun line(name: String) = b.getJSONObject(name).optString("about").ifBlank { words(name.substringAfterLast('.')) }
        fun isOn(json: JSONObject, name: String) = json.getJSONObject(name).optBoolean("on")
        // Switches inside a part that Google updated say nothing about what the phone maker has planned.
        val (google, system) = b.keys().asSequence().toList().sorted().partition { !pixel && part(b.getJSONObject(it).optString("from")) in googleParts }
        for ((names, ofGoogle) in listOf(system to false, google to true)) {
            fun add(title: String, list: List<String>, score: Int) {
                if (list.isNotEmpty()) out += Change(
                    Group.CLUES, "$title${if (ofGoogle) " in Google's own parts" else ""}: ${list.size}", what = SWITCHES,
                    seen = list.map(::line).sortedBy { it.contains("fix", ignoreCase = true) }, label = if (ofGoogle) "$CLUE. May be from Google Play" else CLUE, score = if (ofGoogle) 0 else score,
                )
            }
            add("New feature switches", names.filter { !a.has(it) }, 35)
            add("Feature switches turned on", names.filter { a.has(it) && !isOn(a, it) && isOn(b, it) }, 36)
            add("Feature switches turned off", names.filter { a.has(it) && isOn(a, it) && !isOn(b, it) }, 0)
        }
    }

    // ---- Helpers ----

    /** "com.google.android.tethering" in the list is "com.android.tethering" as a folder. */
    private fun partName(name: String) = name.substringBefore('@').removePrefix("com.google.android.").removePrefix("com.android.")

    private fun modules(json: JSONObject): Map<String, Long> {
        val all = json.optJSONObject("modules") ?: return emptyMap()
        return all.keys().asSequence().filter { it.startsWith("com.google.android.") }.associate { partName(it) to all.optLong(it) }
    }

    private fun apps(json: JSONObject): Map<String, JSONObject> {
        val all = json.optJSONArray("apps") ?: JSONArray()
        return (0 until all.length()).mapNotNull(all::optJSONObject).associateBy { it.optString("package") }
    }

    /** The value, or null if the phone refused to give it. */
    private fun full(json: JSONObject, pkg: String): List<Pair<String, String>>? {
        val all = json.optJSONObject("texts")?.optJSONObject(pkg)?.optJSONArray("strings") ?: return null
        return (0 until all.length()).mapNotNull { i -> all.optJSONArray(i)?.let { it.optString(0) to it.optString(1) } }
    }

    private fun hashes(app: JSONObject): List<Pair<Long, Long>>? {
        if (!app.has("textHashes")) return null
        val bytes = ByteBuffer.wrap(runCatching { Base64.getDecoder().decode(app.getString("textHashes")) }.getOrNull() ?: return null)
        return List(bytes.remaining() / 8) { bytes.long.let { (it ushr 32) to (it and 0xffffffffL) } }
    }

    private fun crc(text: String) = CRC32().apply { update(text.toByteArray()) }.value

    private fun added(a: JSONObject, b: JSONObject, key: String): List<String> {
        if (!a.has(key) || !b.has(key)) return emptyList()
        fun list(json: JSONObject) = json.getJSONArray(key).let { all -> (0 until all.length()).map(all::getString) }
        return list(b) - list(a).toSet()
    }

    private fun shorten(list: List<String>) =
        list.take(4).joinToString { words(it) } + if (list.size > 4) " and ${list.size - 4} more" else ""
}

/** The words Android's own permission questions use, where the technical name says too little. */
internal fun permissionName(name: String) = when (name) {
    "BLUETOOTH_CONNECT", "BLUETOOTH_SCAN", "BLUETOOTH_ADVERTISE", "NEARBY_WIFI_DEVICES", "UWB_RANGING" -> "Nearby devices"
    "READ_MEDIA_IMAGES" -> "Photos"
    "READ_MEDIA_VIDEO" -> "Videos"
    "READ_MEDIA_AUDIO" -> "Music and audio"
    "READ_MEDIA_VISUAL_USER_SELECTED" -> "Photos you picked"
    "ACCESS_MEDIA_LOCATION" -> "Where photos were taken"
    "ACCESS_FINE_LOCATION" -> "Precise location"
    "ACCESS_COARSE_LOCATION" -> "Approximate location"
    "ACCESS_BACKGROUND_LOCATION" -> "Location all the time"
    "RECORD_AUDIO" -> "Microphone"
    "POST_NOTIFICATIONS" -> "Notifications"
    else -> words(name)
}

private const val SWITCHES =
    "Android's own list of feature switches. Google can also turn features on from a server, so this doesn't show what is live on your phone"

/** Groups new texts that belong together, using the first words of their names. Null holds the leftovers. */
internal fun topics(texts: List<Pair<String, String>>, hidden: Boolean): Map<String?, List<Pair<String, String>>> {
    if (hidden) return mapOf(null to texts)
    fun parts(name: String) = name.split('_').filter { it.isNotEmpty() }
    val pairs = texts.groupBy { parts(it.first).take(2).takeIf { p -> p.size == 2 } }
    val out = LinkedHashMap<String?, List<Pair<String, String>>>()
    val left = ArrayList<Pair<String, String>>()
    // "gamepad_left", "gamepad_right" and "gamepad_invert" are one feature: gamepad.
    val broad = pairs.filter { (key, list) -> key != null && list.size >= 2 }.keys.groupBy { it!![0] }.filterValues { it.size >= 3 }.keys
    for ((key, list) in pairs) when {
        key != null && key[0] in broad -> out.merge(words(key[0]), list) { a, b -> a + b }
        // "gesture_double_tap_sleep_summary" and "gesture_double_tap_sleep_title" are about "gesture double tap sleep". The title says it best.
        key != null && list.size >= 2 -> {
            val shared = list.map { parts(it.first) }.reduce { a, b -> a.zip(b).takeWhile { (x, y) -> x == y }.map { it.first } }
            out[words(shared.take(5).joinToString("_"))] = list.sortedBy { !it.first.endsWith("_title") }
        }
        else -> left += list
    }
    if (left.isNotEmpty()) out[null] = left
    return out
}

/** Texts people never see (written for assistants and search), or that belong to a common building block. */
internal fun isInternal(name: String) =
    name.startsWith("keywords_") || name.startsWith("config_") ||
        Regex("_(pre)?conditions?$|_purpose$|_purpose_|_invalid_|_behavior$").containsMatchIn(name) ||
        isLibrary(name)

private val LIBRARY = Regex("^(abc|mtrl|m3|m3c|material|exo|design|androidx|common_google_play_services|wifitrackerlib)_")

/** Belongs to a common building block that many apps contain. */
internal fun isLibrary(name: String) = LIBRARY.containsMatchIn(name)

/** Turns "{count, plural, =1 {# device} other {# devices}}" into "… devices", and "%1$s" into "…". */
internal fun plain(text: String): String {
    var t = text
    repeat(6) {
        val start = Regex("\\{\\s*\\w+\\s*,\\s*(plural|select|selectordinal)\\s*,").find(t) ?: return@repeat
        val end = closing(t, start.range.first) ?: return@repeat
        val other = Regex("\\bother\\s*\\{").findAll(t.substring(0, end), start.range.last).lastOrNull() ?: return@repeat
        val open = other.range.last
        val close = closing(t, open) ?: return@repeat
        t = t.substring(0, start.range.first) + t.substring(open + 1, close).replace('#', '…') + t.substring(end + 1)
    }
    return t.replace(Regex("%(\\d+\\$)?[sd]|\\{\\w+\\}|\\^\\d|<[^>]+>")) { if (it.value.startsWith("<")) "" else "…" }.replace(Regex("\\s+"), " ").trim()
}

/** Where the bracket that opens at [open] closes. */
private fun closing(text: String, open: Int): Int? {
    var depth = 0
    for (i in open until text.length) {
        if (text[i] == '{') depth++
        if (text[i] == '}' && --depth == 0) return i
    }
    return null
}

/** "wifi_hotspot" and "ScreenRecord" become "Wifi hotspot" and "Screen record". */
internal fun words(name: String) = name.replace(Regex("([a-z])([A-Z])"), "$1 $2").replace(Regex("[_.]+"), " ").trim()
    .lowercase().replaceFirstChar { it.uppercase() }

/** Leaves out internal labels such as "palm_detection", links and bare placeholders. */
internal fun isReadable(text: String): Boolean {
    val t = text.trim()
    return t.length >= 3 && t.any { it.isLetter() } && "://" !in t && '_' !in t && '{' !in t &&
        (' ' in t || (t[0].isUpperCase() && t.drop(1).all { it.isLowerCase() || it == '-' }))
}

internal fun isOverlay(pkg: String) = "overlay" in pkg || "auto_generated" in pkg || ".rro" in pkg
