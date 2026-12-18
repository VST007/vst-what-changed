package com.vst.whatchanged.ui

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import com.vst.whatchanged.MainViewModel
import com.vst.whatchanged.PhoneNow
import com.vst.whatchanged.Place
import com.vst.whatchanged.Report
import com.vst.whatchanged.canNotify
import com.vst.whatchanged.phoneName
import java.time.LocalDate

@Composable
fun AppRoot(model: MainViewModel) {
    val context = LocalContext.current
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> uri?.let(model::saveTo) }
    // Not every file app knows .json, so all files can be picked. The app checks what is inside.
    val opener = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(model::open) }
    val asker = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val openFile = { runCatching { opener.launch(arrayOf("*/*")) }.onFailure { model.message = "No file picker was found on this phone." }; Unit }
    val saveFile = {
        val name = "vst-snapshot-${phoneName()}-${LocalDate.now()}".replace(Regex("[^A-Za-z0-9-]+"), "-") + ".json"
        runCatching { saver.launch(name) }.onFailure { model.message = "No file picker was found on this phone." }
        Unit
    }
    LaunchedEffect(model.askToNotify) {
        if (model.askToNotify) {
            model.askToNotify = false
            if (!canNotify(context)) asker.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val back: () -> Unit = { if (model.places.isNotEmpty()) model.places.removeAt(model.places.lastIndex) }
    val busy = model.busy
    BackHandler(model.places.isNotEmpty() && busy == null, back)

    val menu: List<Pair<String, () -> Unit>> = listOf("Save as file" to saveFile, "Scan again" to model::scan, "Open a snapshot file" to openFile)

    @Composable
    fun Phone(phone: PhoneNow, report: Report?, onBack: (() -> Unit)?) = PhoneScreen(
        phone, report, onBack,
        // After an update the first page is about the changes, so the page without them is in the menu.
        menu = if (report == null) menu else listOf("Your phone now" to { model.places += Place.Now; Unit }) + menu,
        onSection = { section, change -> model.places += Place.Part(section, report, change) },
        onSurprise = { group, change -> if (report != null) model.places += Place.Surprises(report, group, change) },
        onShare = { model.places += Place.Share(report) },
    )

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
                    is Place.Surprises -> SurprisesScreen(place.report, place.group, place.open, back)
                    is Place.Share -> ShareScreen(model, phone, place.report, saveFile, back)
                    is Place.Part -> SectionScreen(place.section, phone, place.report, place.open, back)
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
            text = { Text(message, style = text(15, 22)) },
            containerColor = CardHigh,
        )
    }
}
