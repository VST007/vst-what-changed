package com.vst.whatchanged.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.vst.whatchanged.Change
import com.vst.whatchanged.FROM_UPDATE
import com.vst.whatchanged.Group
import com.vst.whatchanged.KeyRow
import com.vst.whatchanged.MAYBE_STORE
import com.vst.whatchanged.PhoneApp
import com.vst.whatchanged.PhoneNow
import com.vst.whatchanged.R
import com.vst.whatchanged.Report
import com.vst.whatchanged.Section
import com.vst.whatchanged.aboutDetail
import com.vst.whatchanged.androidName
import com.vst.whatchanged.breakable
import com.vst.whatchanged.buildNames
import com.vst.whatchanged.canNotify
import com.vst.whatchanged.changedApps
import com.vst.whatchanged.closingLine
import com.vst.whatchanged.keyRows
import com.vst.whatchanged.missingWords
import com.vst.whatchanged.niceDate
import com.vst.whatchanged.of
import com.vst.whatchanged.openNotificationSettings
import com.vst.whatchanged.openSoftwareUpdate
import com.vst.whatchanged.phoneName
import com.vst.whatchanged.savedLine
import com.vst.whatchanged.sectionOf
import com.vst.whatchanged.sideLine
import com.vst.whatchanged.smallNames
import com.vst.whatchanged.sorted
import com.vst.whatchanged.squaresLine
import com.vst.whatchanged.summary
import com.vst.whatchanged.surprises
import com.vst.whatchanged.topLine
import com.vst.whatchanged.whatIs

/** Your phone now. With a [report] it is the same page after an update: what changed is amber, and the surprises come first. */
@Composable
fun PhoneScreen(
    phone: PhoneNow, report: Report?, onBack: (() -> Unit)?, menu: List<Pair<String, () -> Unit>>,
    onSection: (Section, Change?) -> Unit, onSurprise: (Group, Change?) -> Unit, onSearch: () -> Unit, onShare: () -> Unit, news: String?, onNews: (Boolean) -> Unit,
) = Page(bottom = {
    if (news != null) NewsLine(news, onNews)
    if (report == null) ReadyCard() else {
        Text(closingLine(report), Modifier.padding(top = 18.dp, bottom = 18.dp), style = text(14, 21, Muted))
        MainButton("Share", R.drawable.ic_share, onShare)
    }
}) {
    when {
        onBack == null -> AppHeader(menu, onSearch, onShare)
        report == null -> BackHeader("Your phone now", onBack, onShare)
        report.fromFile -> BackHeader("Compared with a file", onBack, onShare)
        else -> BackHeader("Latest update", onBack, onShare)
    }
    Title(phoneName(), 28, 36, Modifier.padding(top = 8.dp))
    if (report == null) {
        Text(listOfNotNull(phone.facts.skin, androidName(phone.facts)).joinToString(), Modifier.padding(top = 2.dp), style = text(18, 26))
    } else {
        Builds(report)
        summary(report)?.let { Text(it, Modifier.padding(top = 10.dp), style = text(15, 22)) }
    }
    val amber = remember(report) { report?.changedApps().orEmpty() }
    AppStrip(phone.apps.map { it.pkg in amber }, Modifier.padding(top = 18.dp))
    Text(if (report == null) savedLine(phone) else squaresLine(phone, report), Modifier.padding(top = 8.dp), style = text(13, 18, Muted))
    if (report != null && report.fromFile && onBack == null) Text("Compared with a snapshot file", Modifier.padding(top = 2.dp), style = text(13, 18, Muted))
    for (warning in report?.result?.warnings.orEmpty()) Panel(Modifier.padding(top = 14.dp)) { Text(warning, style = text(14, 20)) }

    Column(Modifier.padding(top = 16.dp)) {
        if (report != null) Surprises(report, onSection, onSurprise)
        for (section in Section.entries) SectionPreview(section, phone, report) { onSection(section, null) }
    }
}

/** One calm line about new versions of the app. It goes away after a tap, or with the cross. */
@Composable
private fun NewsLine(line: String, onDone: (Boolean) -> Unit) = Row(
    Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Card), verticalAlignment = Alignment.CenterVertically,
) {
    Column(
        Modifier.weight(1f).clickable(role = Role.Button) { onDone(true) }.padding(start = 14.dp, top = 12.dp, bottom = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(line, style = text(14, 20, Muted))
        Text("Open our page", style = text(13, 18, Amber, FontWeight.Medium))
    }
    IconButton({ onDone(false) }, Modifier.size(48.dp)) { Symbol(R.drawable.ic_close, 16.dp, Muted, label = "Dismiss") }
}

/** "ZK4 → ZL1". Long names go below each other. */
@Composable
internal fun Builds(report: Report) {
    val (from, to) = buildNames(report.from, report.to)
    val spoken = Modifier.padding(top = 2.dp).semantics(mergeDescendants = true) { contentDescription = "$from to $to" }
    if (from.length + to.length <= 24) {
        Row(spoken, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(from, style = text(18, 26, Muted))
            Symbol(R.drawable.ic_arrow, 13.dp, Muted)
            Text(to, style = text(18, 26))
        }
    } else {
        Column(spoken) {
            Text(breakable(from), style = text(16, 24, Muted))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Symbol(R.drawable.ic_arrow, 13.dp, Muted)
                Text(breakable(to), style = text(16, 24))
            }
        }
    }
}

@Composable
internal fun Surprises(report: Report, onSection: (Section, Change?) -> Unit, onSurprise: (Group, Change?) -> Unit) {
    val shown = report.surprises()
    for (change in shown) {
        val (title, line) = topLine(change)
        HorizontalDivider(color = LineSoft)
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button) { if (change.group in SURPRISES) onSurprise(change.group, change) else onSection(sectionOf(change), change) }
                .heightIn(min = 60.dp).padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = text(16, 22, weight = FontWeight.Medium))
                val words = if (change.group == Group.UNINVITED) "Uninvited. $line" else line
                if (words.isNotEmpty()) Text(words, style = text(13, 18, Muted), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Symbol(R.drawable.ic_next, 16.dp, Muted)
        }
    }
    val all = SURPRISES.sumOf { group -> report.result.of(group).count { !it.minor } }
    val more = all - shown.count { it.group in SURPRISES }
    if (more > 0) {
        HorizontalDivider(color = LineSoft)
        TextButton({ onSurprise(shown.firstOrNull { it.group in SURPRISES }?.group ?: Group.CLUES, null) }, Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(0.dp)) {
            Text(if (more < all) "See $more more" else if (all == 1) "See 1 small clue" else "See $all small clues", style = text(14, 20, Amber, FontWeight.Medium))
        }
    }
}

@Composable
internal fun SectionPreview(section: Section, phone: PhoneNow, report: Report?, enabled: Boolean = true, onClick: () -> Unit) = Column(
    Modifier.fillMaxWidth().clickable(enabled, role = Role.Button, onClick = onClick),
) {
    val (side, hot) = sideLine(section, phone, report)
    val rows = remember(phone, report) { keyRows(section, phone, report) }
    HorizontalDivider(color = LineSoft)
    Row(Modifier.fillMaxWidth().padding(top = 2.dp).heightIn(min = 44.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(section.title, Modifier.weight(1f).semantics { heading() }, style = text(16, 22, weight = FontWeight.SemiBold))
        Text(side, style = text(13, 18, if (hot) Amber else Muted))
        if (enabled) Symbol(R.drawable.ic_next, 16.dp, Muted)
    }
    for (row in rows) KeyLine(row)
    Box(Modifier.padding(bottom = 10.dp))
}

@Composable
private fun KeyLine(row: KeyRow) {
    val color = if (row.hot) Amber else Paper
    val weight = if (row.hot) FontWeight.SemiBold else FontWeight.Normal
    val before = row.before
    if (before != null && row.name.length + before.length + row.value.length > 38) {
        // Modem names are long, so both get the whole width below the name.
        return Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Text(row.name, style = text(14, 20, Muted), maxLines = 1)
            Text(breakable(before), Modifier.fillMaxWidth().padding(top = 4.dp), style = text(13, 20, Muted), textAlign = TextAlign.End)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                Symbol(R.drawable.ic_arrow, 13.dp, Muted, label = "to")
                Text(breakable(row.value), style = text(13, 20, color, weight), textAlign = TextAlign.End)
            }
        }
    }
    if (before == null && row.name.length + row.value.length > 42) {
        // Some driver names can't be made shorter, so they get the width below the name.
        return Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
            Text(row.name, style = text(14, 20, Muted), maxLines = 1)
            Text(breakable(row.value), Modifier.fillMaxWidth(), style = text(13, 20, color, weight), textAlign = TextAlign.End)
        }
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 28.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(row.name, style = text(14, 20, Muted), maxLines = 1)
        if (before == null) {
            Text(row.value, Modifier.weight(1f), style = text(14, 20, color, weight), textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis)
        } else {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                Text(before, style = text(14, 20, Muted), maxLines = 1)
                Symbol(R.drawable.ic_arrow, 13.dp, Muted, label = "to")
                Text(row.value, style = text(14, 20, color, weight), maxLines = 1)
            }
        }
    }
}

@Composable
private fun ReadyCard() {
    val context = LocalContext.current
    var notify by remember { mutableStateOf(canNotify(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { notify = canNotify(context) }
    Row(
        Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Card).padding(start = 16.dp, top = 12.dp, end = 12.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("Ready for your next update", style = text(15, 22, weight = FontWeight.SemiBold))
            Text(if (notify) "The result comes by itself." else "Open this app after it to see the result.", style = text(13, 18, Muted))
            if (!notify) Text(
                "Get a notification instead",
                Modifier.clickable(role = Role.Button) { openNotificationSettings(context) }.padding(vertical = 8.dp), style = text(13, 18, Amber, FontWeight.Medium),
            )
        }
        Button(
            { openSoftwareUpdate(context) }, Modifier.heightIn(min = 44.dp), shape = RoundedCornerShape(22.dp), contentPadding = PaddingValues(horizontal = 20.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = OnAmber),
        ) { Text("Update", style = text(15, 20, OnAmber, FontWeight.Medium)) }
    }
}

// ---- One group opened ----

private sealed interface Entry {
    class Heading(val title: String, val text: String? = null, val side: String? = null) : Entry
    class Row(val change: Change) : Entry
    class Small(val changes: List<Change>) : Entry
    /** With an [app] it opens its page. */
    class Plain(val title: String, val what: String?, val value: String, val app: PhoneApp? = null) : Entry
    class More(val count: Int) : Entry
    class Note(val text: String) : Entry
}

private const val FIRST = 9

/** Says what the numbers at the right edge are. */
private const val VERSION = "Version"

private fun lines(section: Section, phone: PhoneNow, report: Report?, all: Boolean): List<Entry> = buildList {
    val changes = report?.of(section).orEmpty()
    if (changes.isNotEmpty()) {
        val (system, apps) = changes.partition { it.group == Group.SYSTEM }
        val (small, big) = apps.partition { it.minor }
        val (store, there) = big.partition { it.label == MAYBE_STORE }
        val (removed, update) = there.partition { it.after == null }
        if (section != Section.HOOD && (system.isNotEmpty() || update.isNotEmpty() || small.isNotEmpty())) add(Entry.Heading(FROM_UPDATE))
        (system + update).forEach { add(Entry.Row(it)) }
        if (small.isNotEmpty()) add(Entry.Small(small))
        if (removed.isNotEmpty()) add(Entry.Heading("No longer on the phone"))
        removed.forEach { add(Entry.Row(it)) }
        if (store.isNotEmpty()) add(Entry.Heading(MAYBE_STORE, "These were updated outside the system update."))
        store.forEach { add(Entry.Row(it)) }
    }
    val done = changes.mapNotNullTo(HashSet()) { if (it.group == Group.APPS) it.pkg else it.title }
    val unknown = report?.result?.missing.orEmpty()
    val (missing, details) = phone.details.filter { (if (it.title == "Modem") Section.NETWORK else Section.HOOD) == section && it.title !in done }
        .map { Entry.Plain(it.title, aboutDetail(it.title), if (it.title == "Security patch") niceDate(it.value) else it.value) }.partition { it.title in unknown }
    if (report != null && missing.isNotEmpty()) {
        add(Entry.Heading(missingWords(report).replaceFirstChar { it.uppercase() }, "The older snapshot doesn't have these, so nobody can tell if they changed."))
        addAll(missing)
    }
    val apps = sorted(phone.apps.filter { sectionOf(it.pkg) == section && it.pkg !in done })
        // For an app we have no words for, its full name says more than "System component".
        .map { Entry.Plain(it.label, whatIs(it.pkg) ?: it.pkg.takeIf { pkg -> pkg != it.label }, it.version, it) }
    val rest = details + apps
    if (report != null && rest.isNotEmpty()) add(Entry.Heading("Not changed", side = VERSION.takeIf { section != Section.HOOD }))
    val cut = !all && section != Section.HOOD && rest.size > FIRST + 1
    addAll(if (cut) rest.take(FIRST) else rest)
    if (cut) add(Entry.More(rest.size - FIRST))
    if (section == Section.NETWORK) add(Entry.Note("Wi-Fi and Bluetooth show the version of their software. The chips' own firmware is hidden from apps."))
}

@Composable
fun SectionScreen(section: Section, phone: PhoneNow, report: Report?, opened: Change?, show: String?, older: Boolean, onApp: (PhoneApp) -> Unit, onBack: () -> Unit) {
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    var all by rememberSaveable { mutableStateOf(false) }
    val list = remember(all, phone) { lines(section, phone, report, all) }
    var open by remember { mutableStateOf(opened) }
    val start = if (opened == null && show == null) 0
    else (list.indexOfFirst { (it is Entry.Row && it.change === opened) || (show != null && it is Entry.Plain && it.app == null && it.title == show) } - 1).coerceAtLeast(0)
    Box(Modifier.fillMaxSize().padding(top = insets.calculateTopPadding()), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 560.dp).fillMaxSize()) {
            Column(Modifier.padding(horizontal = 20.dp).padding(top = 8.dp)) {
                BackHeader(section.title, onBack)
                val apps = phone.apps.count { sectionOf(it.pkg) == section }
                val words = listOfNotNull(
                    if (section == Section.HOOD || older) null else if (apps == 1) "1 system app" else "$apps system apps",
                    report?.let { sideLine(section, phone, it).first.replaceFirstChar(Char::lowercase) },
                ).joinToString()
                if (words.isNotEmpty()) Row(Modifier.padding(top = 8.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(words.replaceFirstChar { it.uppercase() }, Modifier.weight(1f), style = text(14, 20, Muted))
                    if (report == null && section != Section.HOOD) Text(VERSION, style = text(13, 20, Muted))
                }
            }
            LazyColumn(
                Modifier.fillMaxSize(), rememberLazyListState(start),
                contentPadding = PaddingValues(20.dp, 8.dp, 20.dp, 24.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
            ) {
                items(list) { line ->
                    when (line) {
                        is Entry.Heading -> Column(Modifier.padding(top = 12.dp, bottom = 8.dp)) {
                            Row {
                                Text(line.title, Modifier.weight(1f).semantics { heading() }, style = text(14, 20, weight = FontWeight.SemiBold))
                                line.side?.let { Text(it, style = text(13, 20, Muted)) }
                            }
                            line.text?.let { Text(it, Modifier.padding(top = 2.dp), style = text(13, 18, Muted)) }
                        }
                        is Entry.Row -> {
                            val change = line.change
                            Foldable(change.title, secondLine(change), open === change, { open = if (open === change) null else change }) {
                                // An app that is gone has no page, and an older update says nothing about the app of today.
                                val app = if (older || change.group != Group.APPS) null else phone.apps.firstOrNull { it.pkg == change.pkg }
                                Details(change, settings = !older, onMore = app?.let { { onApp(it) } })
                            }
                        }
                        is Entry.Small -> {
                            var shown by remember { mutableStateOf(false) }
                            val title = if (line.changes.size == 1) "1 app with small changes inside" else "${line.changes.size} apps with small changes inside"
                            Foldable(title, AnnotatedString("Mostly just rebuilt for the update"), shown, { shown = !shown }) {
                                Panel { Text(smallNames(line.changes), style = text(14, 22, Muted)) }
                            }
                        }
                        is Entry.Plain -> PlainRow(line, line.app?.let { { onApp(it) } })
                        is Entry.More -> Column {
                            HorizontalDivider(color = LineSoft)
                            TextButton({ all = true }, Modifier.fillMaxWidth().heightIn(min = 48.dp), contentPadding = PaddingValues(0.dp)) {
                                Text("Show ${line.count} more", Modifier.fillMaxWidth(), style = text(14, 20, Amber, FontWeight.Medium))
                            }
                        }
                        is Entry.Note -> Column {
                            HorizontalDivider(color = LineSoft)
                            Text(line.text, Modifier.padding(top = 14.dp), style = text(13, 18, Muted))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlainRow(line: Entry.Plain, onClick: (() -> Unit)?) = Column(
    if (onClick == null) Modifier.semantics(mergeDescendants = true) {} else Modifier.clickable(role = Role.Button, onClick = onClick),
) {
    HorizontalDivider(color = LineSoft)
    // A long driver or build name gets the whole width below its title, and is never cut off.
    if (line.value.length > 24) return@Column Column(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(line.title, style = text(16, 22, weight = FontWeight.Medium))
        line.what?.let { Text(it, style = text(13, 18, Muted)) }
        Text(breakable(line.value), Modifier.padding(top = 4.dp), style = text(14, 20, Muted))
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 62.dp).padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(line.title, style = text(16, 22, weight = FontWeight.Medium), maxLines = 2, overflow = TextOverflow.Ellipsis)
            line.what?.let { Text(it, style = text(13, 18, Muted), maxLines = 3, overflow = TextOverflow.Ellipsis) }
        }
        Text(breakable(line.value), Modifier.widthIn(max = 150.dp), style = text(14, 20, Muted), textAlign = TextAlign.End, maxLines = 4, overflow = TextOverflow.Ellipsis)
    }
}
