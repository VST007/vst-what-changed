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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vst.whatchanged.Found
import com.vst.whatchanged.HiddenApp
import com.vst.whatchanged.Hit
import com.vst.whatchanged.PhoneNow
import com.vst.whatchanged.Place
import com.vst.whatchanged.R
import com.vst.whatchanged.Report
import com.vst.whatchanged.breakable
import com.vst.whatchanged.findHidden
import com.vst.whatchanged.hiddenCount
import com.vst.whatchanged.search
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun SearchScreen(phone: PhoneNow, report: Report?, hidden: List<HiddenApp>?, onHidden: (Place) -> Unit, onFound: (Found) -> Unit, onBack: () -> Unit) {
    // Both are kept, so coming back from a page shows the same list again, without the keyboard on top of it.
    var query by rememberSaveable { mutableStateOf("") }
    var started by rememberSaveable { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    LaunchedEffect(Unit) {
        if (!started) focus.requestFocus()
        started = true
    }
    val found = remember(query, phone, report) { search(query, phone, report) }
    // There are many thousands, so this waits for a short break in the typing and stays off the screen's thread. Null means: still looking.
    val inside by produceState<Pair<String, List<HiddenApp>>?>(null, query, hidden) {
        if (hidden != null) {
            delay(150)
            value = query to withContext(Dispatchers.Default) { findHidden(query, hidden) }
        }
    }
    val looking = inside?.first != query
    val hits = if (query.isBlank()) emptyList() else inside?.second.orEmpty()
    val list = rememberLazyListState()
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    Box(Modifier.fillMaxSize().padding(top = insets.calculateTopPadding()), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 560.dp).fillMaxSize()) {
            Row(Modifier.padding(horizontal = 20.dp).padding(top = 8.dp).fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onBack, Modifier.offset(x = (-14).dp).size(48.dp)) { Symbol(R.drawable.ic_back, 22.dp, Paper, label = "Back") }
                Row(
                    Modifier.weight(1f).offset(x = (-6).dp).clip(RoundedCornerShape(24.dp)).background(CardHigh).heightIn(min = 48.dp).padding(start = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Symbol(R.drawable.ic_search, 18.dp, Muted)
                    BasicTextField(
                        query, { query = it; list.requestScrollToItem(0) }, Modifier.weight(1f).focusRequester(focus).semantics { contentDescription = "Search field" },
                        textStyle = text(16, 22), singleLine = true, cursorBrush = SolidColor(Amber),
                        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                        decorationBox = { field ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (query.isEmpty()) Text("Apps, changes, hidden texts", style = text(16, 22, Muted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                field()
                            }
                        },
                    )
                    // Always takes its place, so the text doesn't move.
                    Box(Modifier.size(48.dp)) {
                        if (query.isNotEmpty()) IconButton({ query = ""; focus.requestFocus() }, Modifier.size(48.dp)) { Symbol(R.drawable.ic_close, 16.dp, Muted, label = "Clear") }
                    }
                }
            }
            LazyColumn(
                Modifier.fillMaxSize(), list,
                // The bottom includes the keyboard while it is open.
                contentPadding = PaddingValues(20.dp, 4.dp, 20.dp, 24.dp + insets.calculateBottomPadding()),
            ) {
                if (query.isBlank()) item {
                    val changed = if (report == null) "the parts of the system" else "the parts of the system, what changed"
                    val apps = hidden?.let { " of ${it.size} key apps, such as Settings" }.orEmpty()
                    Text("Search in ${phone.apps.size} system apps, $changed, and the hidden texts$apps.", Modifier.padding(top = 16.dp), style = text(15, 22, Muted))
                } else if (found.isEmpty() && hits.isEmpty()) item {
                    if (looking) Text("Looking inside the apps…", Modifier.padding(top = 16.dp), style = text(15, 22, Muted)) else {
                    Text("Nothing found.", Modifier.padding(top = 16.dp), style = text(15, 22))
                    Text("Only system apps are listed here, not the apps you installed yourself.", Modifier.padding(top = 4.dp), style = text(14, 20, Muted))
                    }
                }
                for (group in found) {
                    item {
                        Row(Modifier.padding(top = 20.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(group.title, Modifier.weight(1f).semantics { heading() }, style = text(14, 20, weight = FontWeight.SemiBold))
                            Text("${group.list.size}", style = text(13, 20, Muted))
                        }
                    }
                    items(group.list) { hit -> HitRow(hit) { onFound(hit.found) } }
                }
                if (hits.isNotEmpty()) item {
                    Row(Modifier.padding(top = 20.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Hidden texts", Modifier.weight(1f).semantics { heading() }, style = text(14, 20, weight = FontWeight.SemiBold))
                        Text(if (hits.size == 1) "1 app" else "${hits.size} apps", style = text(13, 20, Muted))
                    }
                    Panel {
                        Text("Found inside the apps", style = text(14, 20, weight = FontWeight.SemiBold))
                        Text("It may be in use already, or never launch.", style = text(14, 20, Muted))
                    }
                }
                for (app in hits) item {
                    Column(Modifier.padding(top = 16.dp)) {
                        NextRow(app.label, hiddenCount(app), line = false) { onHidden(Place.Hidden(app, query.trim())) }
                        app.texts.take(2).forEach { HiddenTextRow(it, onHidden) }
                        app.names.take(2 - app.texts.take(2).size).forEach { HiddenNameRow(it) }
                    }
                }
            }
        }
    }
}

@Composable
private fun HitRow(hit: Hit, onClick: () -> Unit) = Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)) {
    HorizontalDivider(color = LineSoft)
    Row(Modifier.heightIn(min = 60.dp).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(hit.title, style = text(16, 22, weight = FontWeight.Medium), maxLines = 2, overflow = TextOverflow.Ellipsis)
            hit.line?.let { Text(it, style = text(13, 18, Muted), maxLines = 3, overflow = TextOverflow.Ellipsis) }
        }
        if (hit.side.isNotEmpty()) Text(
            breakable(hit.side), Modifier.widthIn(max = 130.dp), style = text(14, 20, if (hit.hot) Amber else Muted, if (hit.hot) FontWeight.SemiBold else FontWeight.Normal),
            textAlign = TextAlign.End, maxLines = 3, overflow = TextOverflow.Ellipsis,
        )
        Symbol(R.drawable.ic_next, 16.dp, Muted)
    }
}
