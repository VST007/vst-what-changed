package com.vst.whatchanged.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.vst.whatchanged.Change
import com.vst.whatchanged.Group
import com.vst.whatchanged.HITS_CHANGED
import com.vst.whatchanged.PhoneApp
import com.vst.whatchanged.PhoneNow
import com.vst.whatchanged.R
import com.vst.whatchanged.Report
import com.vst.whatchanged.breakable
import com.vst.whatchanged.counts
import com.vst.whatchanged.explain
import com.vst.whatchanged.niceDate
import com.vst.whatchanged.openAppSettings
import com.vst.whatchanged.opening
import com.vst.whatchanged.sizeWords
import com.vst.whatchanged.versionWords
import com.vst.whatchanged.whatIs

/** Everything about one system app. The permissions are only shown here, on the phone itself. */
@Composable
fun AppScreen(app: PhoneApp, phone: PhoneNow, report: Report?, onClue: (Change) -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val opening = remember(app) { opening(context, app.pkg) }
    Page(bottom = {
        if (opening != null) Row(Modifier.padding(top = 24.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuietButton("Open its settings", modifier = Modifier.weight(3f)) { openAppSettings(context, app.pkg) }
            if (opening.possible) QuietButton("Open app", modifier = Modifier.weight(2f)) { opening.open(context) }
        }
    }) {
        BackHeader(app.label, onBack)
        Text(whatIs(app.pkg) ?: "A part of the system. We have no words for it yet.", Modifier.padding(top = 8.dp), style = text(16, 24))
        explain(app.pkg)?.let { Text(it, Modifier.padding(top = 8.dp), style = text(14, 21, Muted)) }

        val changes = report?.result?.changes.orEmpty().filter { it.pkg == app.pkg }
        for (change in changes.filter { it.group == Group.APPS }) AppChange(change, report?.fromFile == true)
        val clues = changes.filter { it.group in SURPRISES && !it.minor }
        if (clues.isNotEmpty()) {
            Heading("Surprises")
            for (clue in clues) ClueRow(clue) { onClue(clue) }
        }

        Heading("About this app")
        Fact("Version", breakable(versionWords(app.version, phone.facts)))
        sizeWords(app.size)?.let { Fact("Size", it) }
        Fact("Can be opened", opening?.words ?: "No, it is no longer on the phone")
        Fact("Full name", app.pkg)

        Heading("Permissions")
        val may = app.permissions
        val technical = if (may.technical == 1) "1 technical one" else "${may.technical} technical ones"
        if (may.on.isEmpty() && may.off.isEmpty()) {
            Text(if (may.technical == 0) "None." else "Only $technical that Android doesn't ask you about.", style = text(14, 20, Muted))
        } else {
            Text(
                "What it may use, not what it did. Most system apps need some of these for their job. Saved on ${niceDate(phone.facts.createdAt, short = true)}.",
                Modifier.padding(bottom = 8.dp), style = text(13, 18, Muted),
            )
            for (name in may.on) Fact(name, "Allowed")
            for (name in may.off) Fact(name, "Not allowed", quiet = true)
            if (may.technical > 0) {
                HorizontalDivider(color = LineSoft)
                Text("And $technical that Android doesn't ask you about.", Modifier.padding(top = 12.dp), style = text(13, 18, Muted))
            }
        }
    }
}

@Composable
private fun Heading(title: String) = Text(title, Modifier.padding(top = 24.dp, bottom = 8.dp).semantics { heading() }, style = text(14, 20, weight = FontWeight.SemiBold))

@Composable
private fun Fact(name: String, value: String, quiet: Boolean = false) = Column(Modifier.semantics(mergeDescendants = true) {}) {
    HorizontalDivider(color = LineSoft)
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(name, style = text(14, 20, Muted))
        Text(value, Modifier.weight(1f), style = text(14, 20, if (quiet) Muted else Paper), textAlign = TextAlign.End)
    }
}

@Composable
private fun AppChange(change: Change, fromFile: Boolean) = Panel(Modifier.padding(top = 20.dp)) {
    Text(if (fromFile) "Changed since the file" else HITS_CHANGED, style = text(12, 18, Muted))
    val (before, after) = change.before to change.after
    val color = if (counts(change)) Amber else Paper
    val line = buildAnnotatedString {
        if (before != null && after != null && !after.startsWith("Same version")) append(breakable("$before  →  "))
        withStyle(SpanStyle(color = color, fontWeight = FontWeight.SemiBold)) {
            append(if (change.minor) "Small changes inside" else if (before == null) "New, version ${breakable(after.orEmpty())}" else breakable(after.orEmpty()))
        }
    }
    Text(line, style = text(16, 22, Muted))
    val words = (change.seen + change.label.orEmpty()).filter { it.isNotBlank() }
    if (words.isNotEmpty()) Text(words.joinToString(" ") { if (it.last() in ".!?”") it else "$it." }, style = text(14, 20, Muted))
}

@Composable
private fun ClueRow(change: Change, onClick: () -> Unit) = Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)) {
    HorizontalDivider(color = LineSoft)
    Row(Modifier.heightIn(min = 60.dp).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(change.title, style = text(16, 22, weight = FontWeight.Medium))
            (change.label ?: change.seen.firstOrNull())?.let { Text(it, style = text(13, 18, Muted), maxLines = 2, overflow = TextOverflow.Ellipsis) }
        }
        Symbol(R.drawable.ic_next, 16.dp, Muted)
    }
}
