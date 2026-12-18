package com.vst.whatchanged.ui

import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vst.whatchanged.MainViewModel
import com.vst.whatchanged.PhoneNow
import com.vst.whatchanged.R
import com.vst.whatchanged.Report
import com.vst.whatchanged.shareName

@Composable
fun ShareScreen(model: MainViewModel, phone: PhoneNow, report: Report?, onSaveFile: () -> Unit, onBack: () -> Unit) = Page {
    val picture by produceState<Bitmap?>(null, phone, report) { value = model.picture(phone, report) }
    val name = remember(phone, report) { if (report == null) shareName(phone) else shareName(report) }
    BackHeader("Share", onBack)
    val shape = RoundedCornerShape(14.dp)
    Box(Modifier.padding(top = 12.dp).fillMaxWidth().aspectRatio(16 / 9f).clip(shape).background(Ink).border(1.dp, Line, shape)) {
        picture?.let { bitmap ->
            val image = remember(bitmap) { bitmap.asImageBitmap() }
            Image(image, "The picture that will be shared", Modifier.fillMaxSize(), filterQuality = FilterQuality.Medium)
        }
    }
    Text(if (report == null) "Your phone as it is now. Your own apps are never in the picture." else "Your own apps are never in the picture or the report.", Modifier.padding(top = 14.dp, bottom = 20.dp), style = text(15, 22, Muted))
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        MainButton("Share picture", R.drawable.ic_share) { picture?.let { model.sharePicture(it, name) } }
        QuietButton("Save to Gallery", R.drawable.ic_save) { picture?.let { model.savePicture(it, name) } }
    }
    Text("For the curious", Modifier.padding(top = 32.dp, bottom = 8.dp).semantics { heading() }, style = text(14, 20, weight = FontWeight.SemiBold))
    if (report != null) FileRow(R.drawable.ic_code, "HTML report", "Every change in one file, works offline") { model.shareReport(phone, report) }
    FileRow(R.drawable.ic_file, "“Before” file", "Lets others with this phone model compare", onSaveFile)
}

@Composable
private fun FileRow(@DrawableRes icon: Int, title: String, line: String, onClick: () -> Unit) = Column {
    HorizontalDivider(color = LineSoft)
    Row(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 64.dp).padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Symbol(icon, 20.dp, Muted)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = text(16, 22, weight = FontWeight.Medium))
            Text(line, style = text(13, 18, Muted))
        }
    }
}
