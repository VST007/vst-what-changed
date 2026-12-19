package com.vst.whatchanged.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.vst.whatchanged.BuildConfig
import com.vst.whatchanged.R

fun text(size: Int, line: Int, color: Color = Paper, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = Inter, fontSize = size.sp, lineHeight = line.sp, color = color, fontWeight = weight, fontFeatureSettings = "tnum")

fun title(size: Int, line: Int, color: Color = Paper) =
    TextStyle(fontFamily = SpaceGrotesk, fontSize = size.sp, lineHeight = line.sp, color = color, fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum")

@Composable
fun Title(value: String, size: Int, line: Int, modifier: Modifier = Modifier) = Text(value, modifier.semantics { heading() }, style = title(size, line))

@Composable
fun Symbol(@DrawableRes id: Int, size: Dp, tint: Color, modifier: Modifier = Modifier, label: String? = null) =
    Icon(painterResource(id), label, modifier.size(size), tint = tint)

@Composable
fun MainButton(label: String, @DrawableRes icon: Int? = null, onClick: () -> Unit) = Button(
    onClick, Modifier.fillMaxWidth().heightIn(min = 56.dp), shape = RoundedCornerShape(28.dp),
    colors = ButtonDefaults.buttonColors(containerColor = Amber, contentColor = OnAmber),
) {
    if (icon != null) Symbol(icon, 18.dp, OnAmber)
    Text(label, Modifier.padding(start = if (icon != null) 10.dp else 0.dp), style = text(16, 22, OnAmber, FontWeight.Medium))
}

@Composable
fun QuietButton(label: String, @DrawableRes icon: Int? = null, modifier: Modifier = Modifier, onClick: () -> Unit) = OutlinedButton(
    onClick, modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(24.dp), border = BorderStroke(1.dp, Line),
    contentPadding = PaddingValues(horizontal = 20.dp),
) {
    if (icon != null) Symbol(icon, 18.dp, Paper, Modifier.padding(end = 0.dp))
    Text(label, Modifier.padding(start = if (icon != null) 10.dp else 0.dp), style = text(16, 22, weight = FontWeight.Medium))
}

/** A small window in the style of the app. */
@Composable
fun Window(title: String?, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) = Dialog(onClose) {
    Column(Modifier.widthIn(max = 420.dp).fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(CardHigh).verticalScroll(rememberScrollState()).padding(24.dp)) {
        if (title != null) Title(title, 22, 28, Modifier.padding(bottom = 12.dp))
        content()
    }
}

/** A page that scrolls when it has to, with [bottom] at the lower edge when there is room. Wide screens get a centred column. */
@Composable
fun Page(side: Dp = 20.dp, bottom: @Composable ColumnScope.() -> Unit = {}, top: @Composable ColumnScope.() -> Unit) {
    Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.TopCenter) {
        BoxWithConstraints(Modifier.widthIn(max = 560.dp).fillMaxSize()) {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(horizontal = side).padding(top = 8.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(Modifier.fillMaxWidth(), content = top)
                Column(Modifier.fillMaxWidth(), content = bottom)
            }
        }
    }
}

@Composable
private fun ShareIcon(onClick: () -> Unit) = IconButton(onClick, Modifier.offset(x = 14.dp).size(48.dp)) { Symbol(R.drawable.ic_share, 20.dp, Paper, label = "Share") }

@Composable
private fun SearchIcon(onClick: () -> Unit) = IconButton(onClick, Modifier.offset(x = 14.dp).size(48.dp)) { Symbol(R.drawable.ic_search, 20.dp, Paper, label = "Search") }

/** The small mark with the app's name, search, sharing, and the menu. */
@Composable
fun AppHeader(menu: List<Pair<String, () -> Unit>>, onSearch: () -> Unit, onShare: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(48.dp), verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(R.drawable.ic_logo), null, Modifier.size(20.dp))
        Text("What Changed", Modifier.weight(1f).padding(start = 10.dp), style = text(14, 20, Muted), maxLines = 1)
        SearchIcon(onSearch)
        ShareIcon(onShare)
        Box(Modifier.offset(x = 14.dp)) {
            var open by remember { mutableStateOf(false) }
            IconButton({ open = true }, Modifier.size(48.dp)) { Symbol(R.drawable.ic_more, 20.dp, Muted, label = "More") }
            DropdownMenu(open, { open = false }, shape = RoundedCornerShape(14.dp)) {
                for ((label, action) in menu) DropdownMenuItem({ Text(label, style = text(15, 22)) }, { open = false; action() })
                // Says which build is on the phone.
                Text("Version ${BuildConfig.VERSION_NAME}", Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 10.dp), style = text(13, 18, Muted))
            }
        }
    }
}

@Composable
fun BackHeader(label: String, onBack: () -> Unit, onShare: (() -> Unit)? = null) {
    // Names of apps can need a second line.
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onBack, Modifier.offset(x = (-14).dp).size(48.dp)) { Symbol(R.drawable.ic_back, 22.dp, Paper, label = "Back") }
        Title(label, 22, 28, Modifier.weight(1f).offset(x = (-10).dp))
        if (onShare != null) ShareIcon(onShare)
    }
}

// ---- The squares ----

private val PATTERN = listOf("o.o....o.", "o....o.o.", "...o.oA..", ".o.o....o", ".oA...o.o", "....o.o..", "..o.o..A.", "o.o....o.", "o....o.o.", "...o.o...", ".o.o....o")

private fun DrawScope.square(x: Float, y: Float, size: Float, radius: Float, color: Color) =
    drawRoundRect(color, Offset(x, y), Size(size, size), CornerRadius(radius))

/** The big squares behind the start screen. Each stands for an app, and the amber ones changed. */
@Composable
fun Mosaic(modifier: Modifier) = Canvas(modifier) {
    val step = size.width.coerceAtMost(480.dp.toPx()) / 390 * 44
    val columns = (size.width / step).toInt() + 2
    val left = (size.width - (columns * step - step * 12 / 44)) / 2
    for ((row, line) in PATTERN.withIndex()) for (column in 0 until columns) {
        val color = when (line[column % line.length]) { 'o' -> Line; 'A' -> if (column < line.length) Amber else Line; else -> Square }
        square(left + column * step, row * step, step * 32 / 44, step * 8 / 44, color)
    }
}

/** One small square for each system app. While scanning, the ones that are [done] are lighter and the newest is amber. */
@Composable
fun AppSquares(count: Int, done: Int = count, label: String? = null) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = ((maxWidth + 3.dp) / 10.dp).toInt().coerceAtLeast(1)
        val rows = (count + columns - 1) / columns
        Canvas(
            Modifier.fillMaxWidth().height((rows * 10 - 3).coerceAtLeast(0).dp)
                .then(if (label == null) Modifier else Modifier.semantics { contentDescription = label }),
        ) {
            val step = 10.dp.toPx()
            for (i in 0 until count) {
                val color = if (i >= done) Square else if (done < count && i == done - 1) Amber else Line
                square(i % columns * step, i / columns * step, 7.dp.toPx(), 2.dp.toPx(), color)
            }
        }
    }
}

/** The same squares as a thin strip over the full width: one for each system app, amber when it changed. */
@Composable
fun AppStrip(changed: List<Boolean>, modifier: Modifier = Modifier) = BoxWithConstraints(modifier.fillMaxWidth()) {
    val columns = ((maxWidth + 1.5.dp) / 5.dp).toInt().coerceAtLeast(1)
    val step = (maxWidth + 1.5.dp) / columns
    val rows = (changed.size + columns - 1) / columns
    Canvas(Modifier.fillMaxWidth().height((step * rows - 1.5.dp).coerceAtLeast(0.dp))) {
        for ((i, amber) in changed.withIndex()) {
            square(i % columns * step.toPx(), i / columns * step.toPx(), 3.5.dp.toPx(), 1.dp.toPx(), if (amber) Amber else Line)
        }
    }
}
