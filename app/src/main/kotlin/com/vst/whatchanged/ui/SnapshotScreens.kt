package com.vst.whatchanged.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vst.whatchanged.Busy

@Composable
fun StartScreen(onSave: () -> Unit, onOpenFile: () -> Unit) {
    Box(Modifier.fillMaxSize()) {
        Mosaic(Modifier.fillMaxWidth().height(540.dp))
        Box(
            Modifier.fillMaxWidth().height(546.dp)
                .background(Brush.verticalGradient(0f to Ink.copy(alpha = .35f), .45f to Ink.copy(alpha = .1f), .96f to Ink)),
        )
        Page(side = 24.dp, bottom = {
            Title("VST What Changed", 36, 42)
            Text("See what a system update changed on your phone.", Modifier.padding(top = 16.dp), style = text(18, 26))
            Text(
                "Save a snapshot before you update. After it, the app compares by itself and shows you the result.",
                Modifier.padding(top = 16.dp), style = text(15, 22, Muted),
            )
            Text(
                "The app sees the list of your apps, but never looks inside your own ones. It has no internet access, no ads and no tracking.",
                Modifier.padding(top = 16.dp, bottom = 24.dp), style = text(15, 22, Muted),
            )
            MainButton("Save a snapshot", onClick = onSave)
            TextButton(onOpenFile, Modifier.fillMaxWidth().padding(top = 4.dp).heightIn(min = 48.dp)) {
                Text("Already updated? Open a snapshot file", style = text(15, 22, Muted, FontWeight.Medium), textAlign = TextAlign.Center)
            }
        }) {}
    }
}

/** Not in the design: the half minute while the app looks into every system app. */
@Composable
fun BusyScreen(busy: Busy) = Page {
    Title(busy.title, 28, 36, Modifier.padding(top = 64.dp))
    val counted = Regex("(\\d+) of (\\d+)").find(busy.step)?.destructured?.let { (done, all) -> done.toInt() to all.toInt() }
    Text(
        if (counted != null) "Looking inside ${counted.second} system apps" else busy.step.ifEmpty { "One moment…" },
        Modifier.padding(top = 4.dp, bottom = 24.dp).semantics { liveRegion = LiveRegionMode.Polite }, style = text(15, 22, Muted),
    )
    if (counted != null) AppSquares(counted.second, counted.first)
}
