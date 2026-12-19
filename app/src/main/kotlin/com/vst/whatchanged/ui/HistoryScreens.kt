package com.vst.whatchanged.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vst.whatchanged.Change
import com.vst.whatchanged.Group
import com.vst.whatchanged.Kept
import com.vst.whatchanged.MainViewModel
import com.vst.whatchanged.R
import com.vst.whatchanged.Section
import com.vst.whatchanged.androidName
import com.vst.whatchanged.closingLine
import com.vst.whatchanged.headline
import com.vst.whatchanged.niceDate
import com.vst.whatchanged.of
import com.vst.whatchanged.phoneThen
import com.vst.whatchanged.summary
import com.vst.whatchanged.thenLine

/** The result of this update is the one on the first page. */
private fun MainViewModel.isLatest(kept: Kept) = result?.takeIf { !it.fromFile }?.let {
    it.from.incremental == kept.report.from.incremental && it.to.incremental == kept.report.to.incremental
} == true

@Composable
fun HistoryScreen(model: MainViewModel, onLatest: () -> Unit, onOlder: (Kept) -> Unit, onBack: () -> Unit) = Page {
    val all by produceState<List<Kept>?>(null) { value = model.history() }
    BackHeader("Update history", onBack)
    val list = all ?: return@Page
    if (list.isEmpty()) {
        Box(Modifier.padding(top = 24.dp).width(196.dp)) { AppSquares(140) }
        Text("No updates yet", Modifier.padding(top = 24.dp), style = text(16, 22, weight = FontWeight.SemiBold))
        Text("After each system update, its result stays here.", Modifier.padding(top = 4.dp), style = text(15, 22, Muted))
        return@Page
    }
    Text(if (list.size == 1) "1 update on this phone" else "${list.size} updates on this phone, newest first", Modifier.padding(top = 8.dp, bottom = 12.dp), style = text(14, 20, Muted))
    for (kept in list) {
        val latest = model.isLatest(kept)
        HorizontalDivider(color = LineSoft)
        Row(
            Modifier.fillMaxWidth().clickable(role = Role.Button) { if (latest) onLatest() else onOlder(kept) }.heightIn(min = 84.dp).padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Builds(kept.report)
                Text(headline(kept.report), style = text(14, 20))
                Text(niceDate(kept.seenAt) + if (latest) ", on the phone now" else "", style = text(13, 18, Muted))
            }
            Symbol(R.drawable.ic_next, 16.dp, Muted)
        }
    }
    HorizontalDivider(color = LineSoft)
    Text("Kept on this phone only. If you remove the app, the history goes with it.", Modifier.padding(top = 14.dp), style = text(13, 18, Muted))
}

/** Only what was kept from that time. Without sharing, because the list of all apps of that time is gone. */
@Composable
fun OlderScreen(kept: Kept, onSection: (Section, Change?) -> Unit, onSurprise: (Group, Change?) -> Unit, onBack: () -> Unit) {
    val report = kept.report
    val then = remember(kept) { phoneThen(report) }
    Page(bottom = { Text(closingLine(report), Modifier.padding(top = 18.dp), style = text(14, 21, Muted)) }) {
        BackHeader("Older update", onBack)
        Title(niceDate(kept.seenAt), 28, 36, Modifier.padding(top = 8.dp))
        Builds(report)
        summary(report)?.let { Text(it, Modifier.padding(top = 10.dp), style = text(15, 22)) }
        val system = listOfNotNull(report.to.skin, androidName(report.to)).joinToString()
        Text("$system. ${thenLine(report)}", Modifier.padding(top = 8.dp), style = text(13, 18, Muted))
        Panel(Modifier.padding(top = 16.dp)) {
            Text("This is how the phone was then. Only what changed was kept, so the rest isn't listed here.", style = text(14, 20, Muted))
        }
        for (warning in report.result.warnings) Panel(Modifier.padding(top = 14.dp)) { Text(warning, style = text(14, 20)) }
        Column(Modifier.padding(top = 16.dp)) {
            Surprises(report, onSection, onSurprise)
            for (section in Section.entries) SectionPreview(section, then, report, enabled = report.of(section).isNotEmpty()) { onSection(section, null) }
        }
    }
}
