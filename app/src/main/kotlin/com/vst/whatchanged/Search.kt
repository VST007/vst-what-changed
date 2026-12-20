package com.vst.whatchanged

import java.util.Locale

/** What opens after a tap on something that was found. */
sealed interface Found {
    class App(val pkg: String) : Found
    /** A change in its own list. */
    class Changed(val change: Change) : Found
    /** A part of the system that is not an app, by its [title]. */
    class Part(val title: String) : Found
}

/** [side] is the version or the value on the right, and amber when [hot]. */
class Hit(val title: String, val line: String?, val side: String, val hot: Boolean, val found: Found)

class Hits(val title: String, val list: List<Hit>)

const val HITS_CHANGED = "Changed in the last update"

private fun String.low() = lowercase(Locale.ROOT)

/** System apps, changes and clues that hold every word of [query]. Each thing is there only once: what changed is not repeated below. */
fun search(query: String, phone: PhoneNow, report: Report?): List<Hits> {
    val words = query.low().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return emptyList()
    fun fits(vararg texts: String?): Boolean {
        val all = texts.filterNotNull().joinToString("\n").low()
        return words.all { it in all }
    }
    /** A name that starts with the words is what people look for, so it comes first. */
    fun rank(title: String) = title.low().let { name -> if (name.startsWith(words[0])) 0 else if (" ${words[0]}" in name) 1 else if (words[0] in name) 2 else 3 }
    val known = phone.apps.associateBy { it.pkg }

    val changes = report?.result?.changes.orEmpty()
    val listed = changes.filter { it.group == Group.SYSTEM || (it.group == Group.APPS && counts(it)) }
    val changed = listed.filter { fits(it.title, it.what, it.pkg, it.before, it.after, shortValue(it.title, it.after.orEmpty())) }.sortedBy { rank(it.title) }.map { change ->
        val app = change.pkg?.takeIf { it in known && change.after != null }
        Hit(
            change.title, change.pkg?.let(::whatIs) ?: change.what ?: change.pkg, changeSide(change), counts(change),
            if (app != null) Found.App(app) else Found.Changed(change),
        )
    }
    fun surprises(group: Group) = changes.filter { it.group == group && !it.minor }.mapNotNull { change ->
        // The text that holds the words says more than the title.
        if (change.list.isNotEmpty()) {
            val apps = change.list.joinToString("\n") { "${it.name.orEmpty()} ${it.pkg}" }
            if (!fits(change.title, change.what, apps)) return@mapNotNull null
            return@mapNotNull Hit(change.title, (change.label ?: CLUE) + change.first?.let { ": $it" }.orEmpty(), "", false, Found.Changed(change))
        }
        val i = (change.seen.indices).firstOrNull { i -> fits(change.seen[i], change.names.getOrNull(i)) }
        if (i == null && !fits(change.title, change.what, change.pkg, change.seen.joinToString("\n"))) return@mapNotNull null
        val text = change.seen.getOrNull(i ?: 0)
        val line = if (group == Group.CLUES) (change.label ?: CLUE) + text?.let { ": “$it”" }.orEmpty() else text
        Hit(change.title, line, "", false, Found.Changed(change))
    }
    val done = listed.mapTo(HashSet()) { if (it.group == Group.APPS) it.pkg else it.title }
    val system = phone.details.filter { it.title !in done && fits(it.title, aboutDetail(it.title), it.value, shortValue(it.title, it.value)) }
        .map { Hit(it.title, aboutDetail(it.title), shortValue(it.title, it.value), false, Found.Part(it.title)) }
    val apps = sorted(phone.apps.filter { it.pkg !in done && fits(it.label, whatIs(it.pkg), it.pkg, it.version) }).sortedBy { rank(it.label) }
        .map { app -> Hit(app.label, whatIs(app.pkg) ?: app.pkg.takeIf { it != app.label }, app.version, false, Found.App(app.pkg)) }
    return listOf(
        Hits(if (report?.fromFile == true) "Changed since the file" else HITS_CHANGED, changed),
        Hits(Group.UNINVITED.title, surprises(Group.UNINVITED)), Hits(Group.CLUES.title, surprises(Group.CLUES)),
        Hits("The system", system), Hits("System apps", apps),
    ).filter { it.list.isNotEmpty() }
}

private fun changeSide(change: Change): String {
    val after = change.after ?: return "Removed"
    return when {
        change.group == Group.APPS && change.before == null -> "New"
        change.group == Group.APPS && after.startsWith("Same version") -> "Changed inside"
        change.before == after -> "Rebuilt"
        change.title == "Security patch" -> niceDate(after, short = true)
        else -> shortValue(change.title, after)
    }
}
