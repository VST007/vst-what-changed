package com.vst.whatchanged.ui

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.vst.whatchanged.Change
import com.vst.whatchanged.Group
import com.vst.whatchanged.R
import com.vst.whatchanged.Report
import com.vst.whatchanged.breakable
import com.vst.whatchanged.bulletin
import com.vst.whatchanged.differsFrom
import com.vst.whatchanged.kernelDetails
import com.vst.whatchanged.niceDate
import com.vst.whatchanged.openAppSettings
import com.vst.whatchanged.openBulletin
import com.vst.whatchanged.patchSpan
import com.vst.whatchanged.shortDriver
import com.vst.whatchanged.unreadLine

// ---- The surprises: uninvited changes and clues ----

val SURPRISES = listOf(Group.UNINVITED, Group.CLUES)

private fun count(report: Report, group: Group) =
    if (report.fromFile && group == Group.UNINVITED) "–" else report.result.of(group).count { !it.minor }.toString()

@Composable
private fun Groups(report: Report, selected: Group, modifier: Modifier = Modifier, onSelect: (Group) -> Unit) {
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Card).padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (group in SURPRISES) {
            val on = group == selected
            Column(
                Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(if (on) CardHigh else Card)
                    .selectable(on, role = Role.Tab) { onSelect(group) }.heightIn(min = 68.dp).padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(count(report, group), style = title(22, 28, if (on) Amber else Paper))
                Text(group.title, style = text(13, 18, if (on) Paper else Muted), maxLines = 1)
            }
        }
    }
}

private sealed interface Item {
    class Heading(val title: String, val text: String?, val line: Boolean = false) : Item
    class Row(val change: Change) : Item
    class Note(val title: String, val text: String) : Item
}

private fun items(report: Report, group: Group): List<Item> = buildList {
    val result = report.result
    val shown = result.of(group).filter { !it.minor }
    fun rows(list: List<Change>) = list.forEach { add(Item.Row(it)) }
    when (group) {
        Group.UNINVITED -> if (report.fromFile) {
            add(Item.Heading("Not compared", "This is about your own choices, so it needs a snapshot that was made on this phone and stayed in the app."))
        } else {
            rows(shown)
            if (shown.isEmpty()) add(Item.Heading("Nothing found", "No app came back, and no permission or default app was changed."))
        }
        else -> {
            if (shown.isNotEmpty()) add(Item.Note("Clue, not confirmed", "These are new inside the system and its apps. The feature behind them may never launch."))
            rows(shown)
            if (result.noNewTexts.isNotEmpty()) add(Item.Heading("No new texts", result.noNewTexts.joinToString(), line = shown.isNotEmpty()))
            else if (shown.isEmpty() && result.unread.isEmpty()) add(Item.Heading("Nothing found", "No new texts inside the apps."))
            unreadLine(report)?.let { add(Item.Heading("Not compared", it, line = shown.isNotEmpty() || result.noNewTexts.isNotEmpty())) }
        }
    }
}

@Composable
fun SurprisesScreen(report: Report, start: Group, opened: Change?, older: Boolean, onList: (Change) -> Unit, onBack: () -> Unit) {
    var group by remember(report) { mutableStateOf(start) }
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    Box(Modifier.fillMaxSize().padding(top = insets.calculateTopPadding()), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 560.dp).fillMaxSize()) {
            Column(Modifier.padding(horizontal = 20.dp).padding(top = 8.dp)) {
                BackHeader("Surprises", onBack)
                Groups(report, group, Modifier.padding(top = 8.dp, bottom = 4.dp)) { group = it }
            }
            key(group) {
                val list = remember { items(report, group) }
                val first = opened?.takeIf { it.group == group } ?: list.firstNotNullOfOrNull { (it as? Item.Row)?.change?.takeIf { change -> change.list.isEmpty() } }
                var open by remember { mutableStateOf(first) }
                // Also shows the heading above the row that was tapped.
                val index = if (opened == null || opened.group != group) 0 else (list.indexOfFirst { it is Item.Row && it.change === opened } - 1).coerceAtLeast(0)
                LazyColumn(
                    Modifier.fillMaxSize(), rememberLazyListState(index),
                    contentPadding = PaddingValues(20.dp, 12.dp, 20.dp, 24.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()),
                ) {
                    itemsIndexed(list) { _, item ->
                        when (item) {
                            is Item.Heading -> Column {
                                if (item.line) HorizontalDivider(color = LineSoft)
                                Text(item.title, Modifier.padding(top = 16.dp).semantics { heading() }, style = text(14, 20, weight = FontWeight.SemiBold))
                                item.text?.let { Text(it, Modifier.padding(top = 2.dp), style = text(13, 18, Muted)) }
                                Box(Modifier.padding(bottom = 8.dp))
                            }
                            is Item.Note -> Panel(Modifier.padding(top = 4.dp, bottom = 12.dp)) {
                                Text(item.title, style = text(14, 20, weight = FontWeight.SemiBold))
                                Text(item.text, style = text(14, 20, Muted))
                            }
                            is Item.Row -> {
                                val change = item.change
                                if (change.list.isNotEmpty()) NextRow(change.title, change.first) { onList(change) } else
                                Foldable(change.title, secondLine(change), open === change, { open = if (open === change) null else change }) { Details(change, settings = !older) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun Foldable(title: String, line: AnnotatedString?, open: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) = Column {
    val turn by animateFloatAsState(if (open) 180f else 0f, label = "arrow")
    HorizontalDivider(color = LineSoft)
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).semantics { stateDescription = if (open) "Open" else "Closed" }
            .heightIn(min = 60.dp).padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = text(16, 22, weight = FontWeight.Medium))
            if (line != null) Text(line, style = text(14, 20, Muted), maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Symbol(R.drawable.ic_chevron, 18.dp, Muted, Modifier.rotate(turn))
    }
    AnimatedVisibility(open) { Box(Modifier.padding(top = 2.dp, bottom = 12.dp)) { content() } }
}

@Composable
internal fun Panel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) = Column(
    modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Card).padding(horizontal = 14.dp, vertical = 12.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp), content = content,
)

internal fun secondLine(change: Change): AnnotatedString? {
    val before = change.before
    val after = change.after
    return when {
        change.group == Group.CLUES -> AnnotatedString(
            when {
                // Feature switches and tiles have no app and no texts.
                change.seen.isEmpty() || "switches" in change.title -> change.label.orEmpty()
                change.seen.size == 1 -> "1 text"
                else -> "${change.seen.size} texts"
            },
        )
        change.title == "Kernel" && before == after -> AnnotatedString("Same version, rebuilt")
        before == null && after == null -> change.seen.firstOrNull()?.let(::AnnotatedString)
        before == null -> AnnotatedString("New, version $after")
        after == null -> AnnotatedString("Was version $before")
        ' ' in after && change.group == Group.APPS && "Same version" in after -> AnnotatedString(after)
        // The same short names as in the result. The full ones are inside.
        change.title == "Build" && Build.MANUFACTURER.equals("samsung", ignoreCase = true) -> arrow(before.takeLast(3), after.takeLast(3))
        change.title == "GPU driver" && shortDriver(before) != shortDriver(after) -> arrow(shortDriver(before), shortDriver(after))
        change.title == "Security patch" -> arrow(niceDate(before, short = true), niceDate(after, short = true))
        else -> arrow(before, after)
    }
}

/** "8.2.28.21 → 8.2.28.23", with the part that is new in bright letters. */
private fun arrow(before: String, after: String) = buildAnnotatedString {
    val from = differsFrom(before, after)
    append(breakable("$before  →  ${after.take(from)}"))
    withStyle(SpanStyle(color = Paper, fontWeight = FontWeight.SemiBold)) { append(breakable(after.drop(from))) }
}

@Composable
internal fun Details(change: Change, settings: Boolean = true, onMore: (() -> Unit)? = null) {
    val context = LocalContext.current
    if (change.group == Group.CLUES) return Clues(change)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Panel {
            // The full name tells more about an app we have no words for.
            Part("What it is", if (change.what == null || change.what == "System component") listOfNotNull("System component", change.pkg).joinToString("\n") else change.what)
            when (change.title) {
                "Kernel" -> {
                    Part("What we can see", change.seen.firstOrNull().orEmpty())
                    val raw = listOf("Before: ", "After: ").map { start -> change.seen.firstOrNull { it.startsWith(start) }?.removePrefix(start) }
                    val (old, new) = raw.map { it?.let(::kernelDetails) }
                    Table(
                        Triple("Version", change.before, change.after), Triple("Build id", old?.first, new?.first), Triple("Built", old?.second, new?.second),
                    )
                }
                "Security patch" -> {
                    Part("What we can see", "The patch level moved from ${patchSpan(change.before.orEmpty(), change.after.orEmpty())}.")
                    TextButton({ openBulletin(context) }, contentPadding = PaddingValues(0.dp)) {
                        Text(bulletin().first, Modifier.padding(end = 8.dp), style = text(14, 20, Amber, FontWeight.Medium))
                        Symbol(R.drawable.ic_link, 16.dp, Amber)
                    }
                }
                else -> {
                    if (change.seen.isNotEmpty()) Part("What we can see", change.seen.joinToString("\n"))
                    // Long names are cut off in the row above, so they are shown in full here.
                    if (change.group == Group.SYSTEM) { Part("Before", breakable(change.before.orEmpty())); Part("After", breakable(change.after.orEmpty())) }
                }
            }
        }
        if (onMore != null) QuietButton("More about this app", onClick = onMore)
        // For an older update this would show the app as it is today.
        if (settings && change.group == Group.UNINVITED && change.pkg != null) QuietButton("Open its settings") { openAppSettings(context, change.pkg) }
    }
}

@Composable
private fun Clues(change: Change) = Column {
    var all by remember { mutableStateOf(false) }
    change.what?.let { Text(it, Modifier.padding(bottom = 10.dp), style = text(13, 18, Muted)) }
    val shown = if (all || change.seen.size <= 5) change.seen else change.seen.take(4)
    for ((i, line) in shown.withIndex()) {
        HorizontalDivider(color = LineSoft)
        Column(Modifier.padding(vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(line, style = text(15, 22), maxLines = if (shown.size < change.seen.size) 3 else Int.MAX_VALUE, overflow = TextOverflow.Ellipsis)
            change.names.getOrNull(i)?.let { Text(it, style = text(12, 18, Muted)) }
        }
    }
    if (shown.size < change.seen.size) {
        HorizontalDivider(color = LineSoft)
        TextButton({ all = true }, Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(0.dp)) {
            Text("Show ${change.seen.size - shown.size} more", style = text(14, 20, Amber, FontWeight.Medium))
        }
    }
}

@Composable
private fun Part(name: String, value: String) = Column(Modifier.padding(bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Text(name, style = text(12, 18, Muted))
    Text(value, style = text(14, 20))
}

@Composable
private fun Table(vararg rows: Triple<String, String?, String?>) = Column {
    @Composable
    fun line(name: String, before: String, after: String, head: Boolean = false) = Row(
        Modifier.fillMaxWidth().padding(vertical = if (head) 3.dp else 6.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val size = if (head) text(12, 18, Muted) else text(14, 20, Muted)
        Text(name, Modifier.weight(26f), style = size)
        Text(before, Modifier.weight(37f), style = size)
        Text(after, Modifier.weight(37f), style = if (head) size else text(14, 20))
    }
    line("", "Before", "After", head = true)
    for ((name, before, after) in rows) if (before != null || after != null) {
        HorizontalDivider(color = LineSoft)
        line(name, before ?: "Unknown", after ?: "Unknown")
    }
}
