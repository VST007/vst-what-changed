package com.vst.whatchanged

import org.json.JSONObject

/** A text inside an app and its [name] there. [title] and [apps] are only set when the text is a list of apps. */
class HiddenText(val text: String, val name: String, val title: String? = null, val apps: List<Listed> = emptyList()) {
    internal val hay = (if (title == null) "$text\n${apart(name)}" else "$title\n${apart(name)}\n" + apps.joinToString("\n") { "${it.name.orEmpty()} ${apart(it.pkg)}" }).lowercase()
}

/** Only a name, such as that of a layout or a picture. Shows things that have no text. */
class HiddenName(val name: String, val kind: String) {
    internal val hay = apart(name).lowercase()
}

/** All texts and names of one key app, or the ones that were found in it. */
class HiddenApp(val pkg: String, val label: String, val texts: List<HiddenText>, val names: List<HiddenName>)

/** "vision_ai_mode" and "visionAiMode" become "vision ai mode", so words can be found where they start. */
private fun apart(name: String) = buildString(name.length + 8) {
    for ((i, c) in name.withIndex()) {
        if (c.isUpperCase() && i > 0 && name[i - 1].isLowerCase()) append(' ')
        append(if (c.isLetterOrDigit()) c else ' ')
    }
}

/** Everything that can be searched in a snapshot of this phone. */
fun hiddenTexts(snapshot: JSONObject): List<HiddenApp> {
    val all = snapshot.optJSONArray("apps")
    val labels = (0 until (all?.length() ?: 0)).mapNotNull { all?.optJSONObject(it) }.filter { it.optBoolean("system") }.associate { it.optString("package") to it.optString("label") }
    val model = probe(snapshot, "model")
    val texts = snapshot.optJSONObject("texts") ?: return emptyList()
    return texts.keys().asSequence().map { pkg ->
        val strings = texts.optJSONObject(pkg)?.optJSONArray("strings")
        val found = (0 until (strings?.length() ?: 0)).mapNotNull { strings?.optJSONArray(it) }.filter { !isLibrary(it.optString(0)) }.mapNotNull { row ->
            val (name, text) = row.optString(0) to row.optString(1)
            val list = appList(text)
            if (list != null) HiddenText(text, name, listTitle(name, model), list.map { Listed(it, listedName(it, labels[it])) })
            else plain(text).takeIf { shown -> shown.any { it.isLetter() } }?.let { HiddenText(it, name) }
        }
        val names = ArrayList<HiddenName>()
        snapshot.optJSONObject("resources")?.optJSONObject(pkg)?.let { kinds ->
            for (kind in kinds.keys()) if (kind != "attr" && kind != "style") kinds.optJSONArray(kind)?.let { list ->
                for (i in 0 until list.length()) list.optString(i).substringBefore('=').takeIf { '$' !in it && !isLibrary(it) }?.let { names += HiddenName(it, kind) }
            }
        }
        HiddenApp(pkg, if (pkg == "android") "Android itself" else labels[pkg] ?: pkg, found.distinctBy { it.text }.toList(), names.distinctBy { it.name })
    }.filter { it.texts.isNotEmpty() || it.names.isNotEmpty() }.sortedBy { it.label }.toList()
}

/** Is there a word in [hay] that starts with [word]? Two letters, such as "ai", have to be the whole word. */
private fun hasWord(hay: String, word: String): Boolean {
    var at = hay.indexOf(word)
    while (at >= 0) {
        val end = at + word.length
        if ((at == 0 || !hay[at - 1].isLetterOrDigit()) && (word.length > 2 || end == hay.length || !hay[end].isLetterOrDigit())) return true
        at = hay.indexOf(word, at + 1)
    }
    return false
}

/** What holds every word of [query], per app. The apps with the most texts come first. */
fun findHidden(query: String, apps: List<HiddenApp>): List<HiddenApp> {
    val whole = query.lowercase().replace('_', ' ').split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (whole.sumOf { it.length } < 2) return emptyList()
    val phrase = whole.joinToString(" ")
    fun fits(hay: String) = whole.all { hasWord(hay, it) }
    return apps.map { app ->
        HiddenApp(
            app.pkg, app.label,
            // Lists of apps and texts with the same words next to each other say the most.
            app.texts.filter { fits(it.hay) }.sortedBy { if (it.title != null && fits(it.title.lowercase())) 0 else if (it.title != null) 1 else if (phrase in it.text.lowercase()) 2 else if (phrase in it.hay) 3 else 4 },
            app.names.filter { fits(it.hay) }.sortedBy { phrase !in it.hay },
        )
    }.filter { it.texts.isNotEmpty() || it.names.isNotEmpty() }.sortedWith(compareBy({ -it.texts.size }, { -it.names.size }))
}

/** "17 texts, 19 names" */
fun hiddenCount(app: HiddenApp) = listOfNotNull(
    app.texts.size.takeIf { it > 0 }?.let { if (it == 1) "1 text" else "$it texts" }, app.names.size.takeIf { it > 0 }?.let { if (it == 1) "1 name" else "$it names" },
).joinToString()

/** What a name belongs to, in words where there are some. */
fun kindWords(kind: String) = "Name of " + when (kind) {
    "layout" -> "a screen part"
    "drawable", "mipmap" -> "a picture"
    "color" -> "a color"
    "raw" -> "a file, such as a sound or animation"
    "anim", "animator", "interpolator", "transition" -> "an animation"
    "bool", "integer" -> "a setting"
    "dimen", "fraction" -> "a size"
    else -> "a part ($kind)"
}
