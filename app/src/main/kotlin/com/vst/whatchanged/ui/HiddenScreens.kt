package com.vst.whatchanged.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vst.whatchanged.CLUE
import com.vst.whatchanged.HiddenApp
import com.vst.whatchanged.HiddenName
import com.vst.whatchanged.HiddenText
import com.vst.whatchanged.InList
import com.vst.whatchanged.LIST_PARTS
import com.vst.whatchanged.Listed
import com.vst.whatchanged.Place
import com.vst.whatchanged.R
import com.vst.whatchanged.breakable
import com.vst.whatchanged.kindWords
import com.vst.whatchanged.shortList

/** A row that opens another page. */
@Composable
internal fun NextRow(title: String, under: String?, line: Boolean = true, onClick: () -> Unit) = Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)) {
    if (line) HorizontalDivider(color = LineSoft)
    Row(Modifier.heightIn(min = 56.dp).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = text(16, 22, weight = FontWeight.Medium))
            under?.let { Text(it, style = text(13, 18, Muted), maxLines = 3, overflow = TextOverflow.Ellipsis) }
        }
        Symbol(R.drawable.ic_next, 16.dp, Muted)
    }
}

@Composable
private fun Small(title: String, under: String?, side: String? = null, lines: Int = Int.MAX_VALUE) = Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}) {
    HorizontalDivider(color = LineSoft)
    Row(Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = text(15, 22), maxLines = lines, overflow = TextOverflow.Ellipsis)
            under?.let { Text(breakable(it), style = text(12, 18, Muted)) }
        }
        side?.let { Text(it, style = text(14, 20, Amber, FontWeight.SemiBold)) }
    }
}

@Composable
internal fun HiddenTextRow(found: HiddenText, onOpen: (Place) -> Unit) =
    if (found.title == null) Small(found.text, found.name, lines = 8)
    else NextRow(found.title, "${found.apps.size} apps: ${shortList(found.apps)}") { onOpen(Place.Apps(found.title, found.name, found.apps)) }

@Composable
internal fun HiddenNameRow(found: HiddenName) = Small(breakable(found.name), kindWords(found.kind))

@Composable
private fun Rows(title: String, onBack: () -> Unit, content: LazyListScope.() -> Unit) {
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    Box(Modifier.fillMaxSize().padding(top = insets.calculateTopPadding()), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 560.dp).fillMaxSize()) {
            Column(Modifier.padding(horizontal = 20.dp).padding(top = 8.dp)) { BackHeader(title, onBack) }
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp, 12.dp, 20.dp, 24.dp + insets.calculateBottomPadding()), content = content)
        }
    }
}

private fun LazyListScope.head(title: String, count: Int) = item {
    Row(Modifier.padding(top = 20.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(title, Modifier.weight(1f).semantics { heading() }, style = text(14, 20, weight = FontWeight.SemiBold))
        Text("$count", style = text(13, 20, Muted))
    }
}

private fun LazyListScope.more(count: Int, onClick: () -> Unit) = item {
    HorizontalDivider(color = LineSoft)
    TextButton(onClick, Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(0.dp)) { Text("Show $count more", style = text(14, 20, Amber, FontWeight.Medium)) }
}

/** Everything that a search found inside one app. */
@Composable
fun HiddenScreen(app: HiddenApp, query: String, onOpen: (Place) -> Unit, onBack: () -> Unit) {
    var all by rememberSaveable { mutableStateOf(false) }
    Rows("${app.label}: “$query”", onBack) {
        item {
            Panel {
                Text("Found inside the app", style = text(14, 20, weight = FontWeight.SemiBold))
                Text("The feature behind it may be in use already, or never launch.", style = text(14, 20, Muted))
            }
        }
        if (app.texts.isNotEmpty()) {
            head("Texts", app.texts.size)
            items(app.texts) { HiddenTextRow(it, onOpen) }
        }
        if (app.names.isNotEmpty()) {
            head("Names of screens, pictures and colors", app.names.size)
            val shown = if (all || app.names.size <= 5) app.names else app.names.take(4)
            items(shown) { HiddenNameRow(it) }
            if (shown.size < app.names.size) more(app.names.size - shown.size) { all = true }
        }
    }
}

/** A list of apps inside the system, with what the update added or removed. Without an update it only says what is in it. */
@Composable
fun AppListScreen(title: String, name: String, list: List<Listed>, onBack: () -> Unit) {
    var all by rememberSaveable { mutableStateOf(false) }
    val changed = list.any { it.state != InList.STILL }
    Rows(title, onBack) {
        item {
            Panel {
                Text(if (changed) CLUE else "Found inside the system", style = text(14, 20, weight = FontWeight.SemiBold))
                val count = list.count { it.state != InList.REMOVED }
                Text(
                    (if (count == 0) "The update removed this list." else "A list of ${if (count == 1) "1 app" else "$count apps"} inside the system.") + " VST What Changed can't see what it is used for.",
                    style = text(14, 20, Muted),
                )
            }
        }
        for ((state, words) in LIST_PARTS) {
            val apps = list.filter { it.state == state }.sortedBy { it.name == null }
            if (apps.isEmpty()) continue
            head(if (changed) words else "In the list", apps.size)
            val shown = if (all || !changed || state != InList.STILL || apps.size <= 6) apps else apps.take(5)
            items(shown) { app -> Small(app.name ?: breakable(app.pkg), app.pkg.takeIf { app.name != null }, if (state == InList.NEW) "New" else if (state == InList.REMOVED) "Removed" else null) }
            if (shown.size < apps.size) more(apps.size - shown.size) { all = true }
        }
        if (name.isNotEmpty()) item { Text(breakable(name), Modifier.padding(top = 12.dp), style = text(12, 18, Muted)) }
    }
}
