package com.vst.whatchanged

import android.content.Context
import java.util.Base64

/**
 * One file with everything that changed, for a phone or a computer, without internet. Some viewers on phones don't run scripts,
 * so all of it is plain HTML that folds by itself. The script only adds the search.
 */
fun htmlReport(context: Context, phone: PhoneNow, report: Report): String {
    val font = context.resources.openRawResource(R.font.space_grotesk).use { Base64.getEncoder().encodeToString(it.readBytes()) }
    val page = context.assets.open("report.html").use { String(it.readBytes()) }
    val name = phoneName()
    // The body last: nothing inside it is looked at again.
    return page.replace("{{FONT}}", font).replace("{{TITLE}}", safe("$name: what changed")).replace("{{BODY}}", reportBody(phone, report, name))
}

/** App names and texts come from other apps, so none of them may become a part of the page. */
internal fun safe(text: String) = buildString {
    for (c in text) when (c) {
        '&' -> append("&amp;"); '<' -> append("&lt;"); '>' -> append("&gt;"); '"' -> append("&quot;"); '\'' -> append("&#39;")
        else -> if (c >= ' ' || c == '\n') append(c)
    }
}

/** A long version or build name, which may break after its own separators. */
private fun long(text: String) = safe(breakable(text)).replace("\u200B", "<wbr>")

internal fun reportBody(phone: PhoneNow, report: Report, name: String): String = buildString {
    val changes = report.result.changes.filter { !it.personal }
    val ids = changes.withIndex().associate { (i, change) -> change to "c$i" }
    val (from, to) = buildNames(report.from, report.to)
    val long = if (from.length + to.length > 14) " long" else ""

    append("<header><div class=\"mark\">$LOGO<b>VST What Changed</b></div>")
    append("<div class=\"phone\">${safe(name)}${modelCode(report.to, name)?.let { " <span>${safe(it)}</span>" }.orEmpty()}</div></header>\n")
    append("<h1 class=\"builds$long\"><span>${safe(from)}</span> <i>→</i> ${safe(to)}</h1>\n")
    append("<p class=\"lead\">${safe(headline(report))}</p>")
    summary(report)?.let { append("<p>${safe(it)}</p>") }
    append("<p class=\"dim\">${safe(listOfNotNull(phone.facts.skin, androidName(phone.facts)).joinToString())}. ")
    val (before, after) = snapshotDates(report.from, report.to)
    append("Before: ${safe(before)}. After: ${safe(after)}.")
    if (report.fromFile) append(" Compared with a snapshot file.")
    append("</p>\n")
    for (warning in report.result.warnings) append("<p class=\"warn\">${safe(warning)}</p>\n")

    // One square for each system app. The amber ones lead to their change.
    val amber = report.changedApps()
    val byApp = changes.filter { it.group == Group.APPS }.associateBy { it.pkg }
    append("<div class=\"squares\" role=\"img\" aria-label=\"${phone.apps.size} system apps\">")
    for (app in phone.apps) {
        val title = safe("${app.label} ${app.version}")
        if (app.pkg in amber) append("<a href=\"#${ids[byApp[app.pkg]]}\" title=\"$title\"></a>") else append("<s title=\"$title\"></s>")
    }
    append("</div>\n<p class=\"dim\">${safe(squaresLine(phone, report))}</p>\n")
    append("<div class=\"tools\" hidden><input type=\"search\" id=\"q\" placeholder=\"Search apps, versions and texts\" aria-label=\"Search\"><button id=\"all\">Open all</button></div>\n")

    for (group in listOf(Group.SYSTEM, Group.APPS, Group.UNINVITED, Group.CLUES)) {
        if (group == Group.UNINVITED && report.fromFile) continue
        val (small, big) = changes.filter { it.group == group }.partition { it.minor }
        append("<section><h2>${group.title} <span>${big.count(::counts)}</span></h2>\n")
        when (group) {
            Group.UNINVITED -> append("<p class=\"dim\">Things that were switched on or came back, by the update or by a person since then.</p>\n")
            Group.CLUES -> append("<p class=\"dim\">New texts and switches inside the system and its apps. Clues, not confirmed: the feature behind them may never launch.</p>\n")
            else -> Unit
        }
        if (big.isEmpty()) append("<p class=\"none\">Nothing found.</p>\n")
        // The number above is about the update, so store updates come after it, as in the app.
        val (store, update) = big.partition { group == Group.APPS && !counts(it) }
        for (change in update) change(change, ids.getValue(change))
        if (small.isNotEmpty()) {
            append("<details class=\"row\"><summary><b>${small.size} ${if (small.size == 1) "app" else "apps"} with small changes inside</b><span class=\"dim\">Mostly just rebuilt for the update</span></summary><div>")
            append("<p>${safe(smallNames(small))}</p></div></details>\n")
        }
        if (store.isNotEmpty()) append("<h3>$MAYBE_STORE <span>${store.size}</span></h3>\n<p class=\"dim\">These were updated outside the system update.</p>\n")
        for (change in store) change(change, ids.getValue(change))
        if (group == Group.SYSTEM && report.result.missing.isNotEmpty()) {
            append("<p class=\"dim\">${safe(missingWords(report).replaceFirstChar { it.uppercase() })}: ${safe(report.result.missing.joinToString())}.</p>\n")
        }
        append("</section>\n")
    }

    append("<section><h2>The phone now</h2>\n<details class=\"row\"><summary><b>System</b><span class=\"dim\">${phone.details.size} parts</span></summary><div><table>")
    for (detail in phone.details) append("<tr><td>${safe(detail.title)}</td><td class=\"v\">${long(if (detail.title == "Security patch") niceDate(detail.value) else detail.value)}</td></tr>")
    append("</table></div></details>\n")
    for (section in Section.entries) {
        val apps = sorted(phone.apps.filter { sectionOf(it.pkg) == section })
        if (apps.isEmpty()) continue
        append("<details class=\"row\"><summary><b>${safe(section.title)}</b><span class=\"dim\">${appCount(apps.size)}</span></summary><div><table>")
        for (app in apps) append("<tr><td>${safe(app.label)}<small>${safe(app.pkg)}</small></td><td class=\"v\">${long(app.version)}</td></tr>")
        append("</table></div></details>\n")
    }
    append("</section>\n<footer><p>${safe(closingLine(report))}</p><p>Made on the phone by VST What Changed. The person's own apps are left out.</p></footer>\n")
}

private fun StringBuilder.change(change: Change, id: String) {
    val before = change.before
    val after = change.after
    append("<details class=\"row\" id=\"$id\"><summary><b>${safe(change.title)}</b>")
    val line = when {
        change.title == "Kernel" && before == after && after != null -> "${safe(after)}, <em>rebuilt</em>"
        before != null && after != null -> {
            val (a, b) = if (change.title == "Security patch") niceDate(before, short = true) to niceDate(after, short = true) else before to after
            val same = if (change.title == "Security patch") 0 else differsFrom(a, b)
            "${long(a)} <i>→</i> ${long(b.take(same))}<em>${long(b.drop(same))}</em>"
        }
        after != null && change.group == Group.APPS -> "<em>New, ${safe(after)}</em>"
        before != null && change.group == Group.APPS -> "Removed, was ${safe(before)}"
        change.group == Group.CLUES && change.seen.size > 1 -> "${change.seen.size} lines"
        else -> ""
    }
    append("<span class=\"v\">$line</span></summary><div>")
    change.what?.let { append("<p class=\"dim\">${safe(it)}</p>") }
    if (change.seen.isNotEmpty()) {
        append("<ul>")
        for ((i, seen) in change.seen.withIndex()) append("<li>${safe(seen)}${change.names.getOrNull(i)?.let { "<small>${safe(it)}</small>" }.orEmpty()}</li>")
        append("</ul>")
    }
    val last = listOfNotNull(change.label, change.pkg)
    if (last.isNotEmpty()) append("<p class=\"tag\">${last.joinToString(" · ") { safe(it) }}</p>")
    append("</div></details>\n")
}

private val LOGO = buildString {
    append("<svg viewBox=\"0 0 25 25\" width=\"24\" height=\"24\" aria-hidden=\"true\">")
    for (row in 0..2) for (column in 0..2) if (row != 0 || column != 2) append("<rect x=\"${1 + column * 8}\" y=\"${2 + row * 8}\" width=\"6\" height=\"6\" rx=\"1.5\" fill=\"#A7ABB3\"/>")
    append("<rect x=\"18.5\" y=\".5\" width=\"6\" height=\"6\" rx=\"1.5\" fill=\"#F2B84B\"/></svg>")
}
