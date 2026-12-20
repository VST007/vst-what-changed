package com.vst.whatchanged

/** "One UI 9.5" is older than "One UI 10". Null when there is nothing to compare. */
private fun order(before: String?, after: String?): Int? {
    fun numbers(text: String?) = text?.let { Regex("\\d+").findAll(it).map { n -> n.value.toLongOrNull() ?: 0 }.toList() }?.ifEmpty { null }
    val a = numbers(before) ?: return null
    val b = numbers(after) ?: return null
    return (0 until maxOf(a.size, b.size)).map { b.getOrElse(it) { 0 }.compareTo(a.getOrElse(it) { 0 }) }.firstOrNull { it != 0 } ?: 0
}

/**
 * What kind of update it was, in one sentence and by fixed rules, so it also works for old results.
 * The numbers are the same as in [headline]. Null for two different phones, because that is no update.
 */
fun summary(report: Report): String? {
    val (from, to) = report.from to report.to
    if (from.model != to.model) return null
    val result = report.result
    val skin = if (from.skinName == to.skinName) order(from.skin, to.skin) else null
    val android = order(from.android, to.android)
    val patch = order(from.patch, to.patch)
    val beta = to.android.isNotEmpty() && to.android.none { it.isDigit() }
    val finished = !beta && to.android.isNotEmpty() && from.android.isNotEmpty() && from.android.none { it.isDigit() }

    val apps = result.of(Group.APPS).filter { it.label == FROM_UPDATE && !it.minor }
    val fresh = apps.count { it.before == null }
    val removed = result.of(Group.APPS).count { it.after == null && counts(it) }
    val small = result.of(Group.APPS).count { it.minor }
    val store = result.of(Group.APPS).count { it.label == MAYBE_STORE && !it.minor }
    val clues = result.of(Group.CLUES)
    val clear = clues.any { it.score > 0 }
    val system = result.of(Group.SYSTEM).filter { it.title != "Build" }.map { it.title }.toSet()
    val newVersion = (skin ?: 0) > 0 || (android ?: 0) > 0 || finished || (from.skin != null && to.skin != null && from.skinName != to.skinName)

    val parts = ArrayList<String>()
    if ((skin ?: 0) > 0 || (from.skin != null && to.skin != null && from.skinName != to.skinName)) parts += "a new ${to.skinName} version"
    if ((android ?: 0) > 0 || finished) parts += "a new Android version"
    if ((patch ?: 0) > 0) parts += "new security patch"
    // What else is new inside, only as long as the sentence stays short.
    result.of(Group.SYSTEM).filter { it.score > 0 && it.before != it.after }.forEach {
        if (parts.size < 2 && it.title in setOf("Kernel", "GPU driver", "Modem")) parts += "new " + if (it.title == "GPU driver") it.title else it.title.lowercase()
    }
    if (apps.isNotEmpty()) {
        val updated = apps.all { it.before != null && it.after?.startsWith("Same version") != true }
        parts += (if (apps.size == 1) "1 system app " else "${apps.size} system apps ") + (if (updated) "updated" else if (fresh == apps.size) "added" else "changed") +
            if (fresh in 1 until apps.size) " ($fresh new)" else ""
    }
    if (removed > 0) parts += if (removed == 1) "1 system app removed" else "$removed system apps removed"
    if (small >= 20) parts += "small changes inside $small ${if (apps.isEmpty()) "" else "other "}apps"
    when {
        clear -> parts += "clues to new features spotted"
        clues.isNotEmpty() -> parts += "only small clues to new features"
        // Only when the texts could be compared, and a new app could be a new feature too.
        result.noNewTexts.isNotEmpty() && fresh == 0 -> parts += "no new features spotted" +
            (result.unread.singleOrNull()?.let { ", but $it couldn't be compared" } ?: if (result.unread.isEmpty()) "" else ", but some key apps couldn't be compared")
    }

    val touched = system.isNotEmpty() || apps.isNotEmpty() || removed > 0
    val kind = when {
        (skin ?: 0) < 0 || (android ?: 0) < 0 || (patch ?: 0) < 0 && !newVersion && !beta -> "a step back to an older version"
        beta && from.incremental != to.incremental -> if (from.android.any { it.isDigit() }) "a move to the Android beta" else "another step of the Android beta"
        newVersion -> "a bigger update"
        oneUiBeta(to) && from.incremental != to.incremental -> if (oneUiBeta(from)) "another step of the One UI beta" else "a move to the One UI beta"
        oneUiBeta(from) -> "the step from the beta to the finished One UI"
        !touched && clues.isEmpty() ->
            return if (store > 0) "Looks like only store updates: ${if (store == 1) "1 app" else "$store apps"}, and no important changes in the system."
            else "Looks like a very small update, with nothing important that the app can see."
        clear || fresh > 0 -> "more than just fixes"
        (patch ?: 0) > 0 -> "mostly fixes"
        apps.size > 5 -> "mostly app updates"
        else -> "a small update"
    }
    return "Looks like $kind" + (if (parts.isEmpty()) "" else ": " + parts.joinToString()) + "."
}
