package com.vst.whatchanged.ui

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vst.whatchanged.BuildConfig
import com.vst.whatchanged.Change
import com.vst.whatchanged.Facts
import com.vst.whatchanged.Found
import com.vst.whatchanged.Group
import com.vst.whatchanged.MainViewModel
import com.vst.whatchanged.Message
import com.vst.whatchanged.PhoneNow
import com.vst.whatchanged.Place
import com.vst.whatchanged.Report
import com.vst.whatchanged.Section
import com.vst.whatchanged.breakable
import com.vst.whatchanged.buildName
import com.vst.whatchanged.buildNames
import com.vst.whatchanged.canNotify
import com.vst.whatchanged.openUpdatePage
import com.vst.whatchanged.phoneName
import com.vst.whatchanged.phoneThen
import com.vst.whatchanged.sectionOf
import com.vst.whatchanged.snapshotDates
import com.vst.whatchanged.snapshotName

@Composable
fun AppRoot(model: MainViewModel) {
    val context = LocalContext.current
    // Which snapshot goes into the file that is being picked. Null is this phone now.
    var savingOlder by rememberSaveable { mutableStateOf<String?>(null) }
    var updates by remember { mutableStateOf(false) }
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { model.saveTo(it, savingOlder) }
    }
    // Not every file app knows .json, so all files can be picked. The app checks what is inside.
    val opener = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(model::open) }
    val asker = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val openFile = { runCatching { opener.launch(arrayOf("*/*")) }.onFailure { model.message = Message("No file picker was found on this phone.") }; Unit }
    fun save(facts: Facts, build: String, older: String?) {
        savingOlder = older
        runCatching { saver.launch(snapshotName(phoneName(), build, facts.createdAt) + ".json") }.onFailure { model.message = Message("No file picker was found on this phone.") }
    }
    val saveFile = { model.askWhatToSave { model.phone?.facts?.let { save(it, buildName(it), null) } } }
    LaunchedEffect(model.askToNotify) {
        if (model.askToNotify) {
            model.askToNotify = false
            if (!canNotify(context)) asker.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val back: () -> Unit = { if (model.places.isNotEmpty()) model.places.removeAt(model.places.lastIndex) }
    val busy = model.busy
    BackHandler(model.places.isNotEmpty() && busy == null, back)

    val menu: List<Pair<String, () -> Unit>> = listOf(
        "Update history" to { model.places += Place.History; Unit },
        "Save as file" to saveFile, "Scan again" to model::scan, "Open a snapshot file" to openFile, "Check for updates" to { updates = true })

    @Composable
    fun Phone(phone: PhoneNow, report: Report?, onBack: (() -> Unit)?) = PhoneScreen(
        phone, report, onBack,
        // After an update the first page is about the changes, so the page without them is in the menu.
        menu = if (report == null) menu else listOf("Your phone now" to { model.places += Place.Now; Unit }) + menu,
        onSection = { section, change -> model.places += Place.Part(section, report, change) },
        onSurprise = { group, change -> if (report != null) model.places += surprise(report, group, change) },
        onSearch = { model.places += Place.Search(report) }, onShare = { model.places += Place.Share(report) },
        // Only on the first page, never on top of an opened file or an older look at the phone.
        news = model.news.takeIf { onBack == null }, onNews = { open -> model.newsDone(); if (open) openUpdatePage(context) },
    )

    val searching = model.places.any { it is Place.Search }
    LaunchedEffect(searching, model.phone) { model.loadHidden(searching) }

    val pages = rememberSaveableStateHolder()
    Box(Modifier.fillMaxSize().background(Ink)) {
        val place = model.places.lastOrNull()
        val phone = model.phone
        when {
            busy != null -> BusyScreen(busy)
            !model.ready -> Unit
            phone == null -> StartScreen(model::scan, openFile)
            // Back shows a page where it was left, also when it was scrolled.
            else -> pages.SaveableStateProvider(if (place == null) 0 else System.identityHashCode(place)) {
                when (place) {
                    is Place.Surprises -> SurprisesScreen(place.report, place.group, place.open, place.older, { model.places += listPlace(it) }, back)
                    is Place.Share -> ShareScreen(model, phone, place.report, back)
                    is Place.Part -> {
                        val shown = remember(phone, place) { if (place.older && place.report != null) phoneThen(place.report) else phone }
                        SectionScreen(place.section, shown, place.report, place.open, place.show, place.older, { model.places += Place.App(it, place.report) }, back)
                    }
                    is Place.Search -> SearchScreen(phone, place.report, model.hidden, { model.places += it }, { found -> placeOf(found, phone, place.report)?.let { model.places += it } }, back)
                    is Place.Hidden -> HiddenScreen(place.app, place.query, { model.places += it }, back)
                    is Place.Apps -> AppListScreen(place.title, place.name, place.list, back)
                    is Place.App -> AppScreen(place.app, phone, place.report, { clue -> if (place.report != null) model.places += surprise(place.report, clue.group, clue) }, back)
                    Place.History -> HistoryScreen(model, { model.result?.let { model.places += Place.Result(it) } }, { model.places += Place.Older(it) }, back)
                    is Place.Older -> {
                        val report = place.kept.report
                        OlderScreen(
                            place.kept, { section, change -> model.places += Place.Part(section, report, change, older = true) },
                            { group, change -> model.places += surprise(report, group, change, older = true) }, back,
                        )
                    }
                    is Place.Result -> Phone(phone, place.report, back)
                    Place.Now -> Phone(phone, null, back)
                    null -> Phone(phone, model.result, null)
                }
            }
        }
    }

    model.message?.let { message ->
        AlertDialog(
            onDismissRequest = { model.message = null },
            confirmButton = { TextButton({ model.message = null }) { Text("OK", style = text(15, 22, Amber, FontWeight.Medium)) } },
            dismissButton = if (!message.page) null else {
                { TextButton({ model.message = null; openUpdatePage(context) }) { Text("Open the page", style = text(15, 22, Amber, FontWeight.Medium)) } }
            },
            text = { Text(message.text, style = text(15, 22)) },
            containerColor = CardHigh,
        )
    }
    model.saveChoice?.let { choice ->
        val close = { model.saveChoice = null }
        val (before, now) = buildNames(choice.older.facts, choice.now)
        val (beforeDay, nowDay) = snapshotDates(choice.older.facts, choice.now)
        Window("Save as file", close) {
            Text("Which snapshot? Your own apps are never in the file.", Modifier.padding(bottom = 12.dp), style = text(15, 22, Muted))
            Choice("This phone now", "$now, $nowDay") { close(); save(choice.now, now, null) }
            Choice("Before the update", "$before, $beforeDay") { close(); save(choice.older.facts, before, choice.older.name) }
            HorizontalDivider(Modifier.padding(bottom = 16.dp), color = LineSoft)
            QuietButton("Cancel", onClick = close)
        }
    }
    if (updates) Window("Check for updates", { updates = false }) {
        Text(
            "This app has no internet permission, because your privacy matters. So it can't look for updates by itself. See if there is a new version on our page.",
            style = text(15, 22),
        )
        Text("You have ${BuildConfig.VERSION_NAME}", Modifier.padding(top = 12.dp, bottom = 20.dp), style = text(15, 22, weight = FontWeight.Medium))
        MainButton("Open the page") { updates = false; openUpdatePage(context) }
        QuietButton("Close", modifier = Modifier.padding(top = 10.dp)) { updates = false }
        Text("Opens in your browser.", Modifier.fillMaxWidth().padding(top = 12.dp), style = text(13, 18, Muted), textAlign = TextAlign.Center)
    }
}

/** A list of apps has a page of its own, everything else opens in its group. */
private fun surprise(report: Report, group: Group, change: Change?, older: Boolean = false): Place =
    if (change != null && change.list.isNotEmpty()) listPlace(change) else Place.Surprises(report, group, change, older)

private fun listPlace(change: Change) = Place.Apps(change.title, change.names.firstOrNull().orEmpty(), change.list)

/** The page for something that was found: the same ones that the lists open. */
private fun placeOf(found: Found, phone: PhoneNow, report: Report?): Place? = when (found) {
    is Found.App -> phone.apps.firstOrNull { it.pkg == found.pkg }?.let { Place.App(it, report) }
    is Found.Part -> Place.Part(if (found.title == "Modem") Section.NETWORK else Section.HOOD, report, null, show = found.title)
    is Found.Changed -> if (report == null) null else if (found.change.group in SURPRISES) surprise(report, found.change.group, found.change)
    else Place.Part(sectionOf(found.change), report, found.change)
}

@Composable
private fun Choice(title: String, line: String, onClick: () -> Unit) = Column {
    HorizontalDivider(color = LineSoft)
    Column(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 64.dp).padding(vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
    ) {
        Text(title, style = text(16, 22, weight = FontWeight.Medium))
        Text(breakable(line), style = text(13, 18, Muted))
    }
}
