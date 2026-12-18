package com.vst.whatchanged

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import kotlin.math.ceil

/** Draws the 16:9 picture for videos and posts. Always the same size and fonts, whatever the phone's own settings are. */
class SharePicture(private val context: Context) {
    private val grotesk: Typeface = context.resources.getFont(R.font.space_grotesk)
    private val inter: Typeface = context.resources.getFont(R.font.inter)
    private lateinit var canvas: Canvas

    private fun paint(font: Typeface, size: Float, color: Int, weight: Int) = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        typeface = font
        fontVariationSettings = "'wght' $weight"
        // In Space Grotesk this would also change how a 1 looks.
        if (font === inter) fontFeatureSettings = "tnum"
        textSize = size
        this.color = color
    }

    private fun inter(size: Float, color: Int = PAPER, weight: Int = 400) = paint(inter, size, color, weight)
    private fun grotesk(size: Float, color: Int = PAPER, weight: Int = 500) = paint(grotesk, size, color, weight)

    /** One line of text, in the middle of a line that starts at [top]. Returns where it ends. */
    private fun line(text: String, x: Float, top: Float, height: Float, paint: TextPaint, width: Float = Float.MAX_VALUE): Float {
        val shown = if (paint.measureText(text) <= width) text else TextUtils.ellipsize(text, paint, width, TextUtils.TruncateAt.END).toString()
        canvas.drawText(shown, x, top + height / 2 - (paint.ascent() + paint.descent()) / 2, paint)
        return x + paint.measureText(shown)
    }

    private fun lineRight(text: String, right: Float, top: Float, height: Float, paint: TextPaint): Float {
        val x = right - paint.measureText(text)
        line(text, x, top, height, paint)
        return x
    }

    /** Smaller letters until it fits, but never smaller than [min]. */
    private fun TextPaint.fit(text: String, width: Float, min: Float): TextPaint {
        while (measureText(text) > width && textSize > min) textSize -= 1
        return this
    }

    private fun arrow(x: Float, middle: Float, size: Float, stroke: Float) {
        val unit = size / 24
        val path = Path().apply {
            moveTo(x + 4 * unit, middle); lineTo(x + 20 * unit, middle)
            moveTo(x + 14 * unit, middle - 6 * unit); lineTo(x + 20 * unit, middle); lineTo(x + 14 * unit, middle + 6 * unit)
        }
        canvas.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE; color = MUTED; strokeWidth = stroke * unit; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND
        })
    }

    private fun square(x: Float, y: Float, size: Float, color: Int) =
        canvas.drawRoundRect(x, y, x + size, y + size, size / 4, size / 4, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })

    private fun wrapped(text: String, paint: TextPaint, width: Float, lines: Int, spacing: Float = 1.15f) =
        StaticLayout.Builder.obtain(text, 0, text.length, paint, width.toInt()).setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END)
            .setLineSpacing(0f, spacing).setIncludePad(false).setBreakStrategy(Layout.BREAK_STRATEGY_SIMPLE).build()

    private fun StaticLayout.drawAt(x: Float, y: Float) {
        canvas.save()
        canvas.translate(x, y)
        draw(canvas)
        canvas.restore()
    }

    /** What changed, or without a [report] the phone as it is now. */
    fun draw(phone: PhoneNow, report: Report?): Bitmap {
        val picture = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        canvas = Canvas(picture)
        canvas.drawColor(INK)
        val facts = report?.to ?: phone.facts
        header(facts)
        if (report == null) now(phone) else left(phone, report)
        right(if (report == null) phoneRows(phone) else shareRows(report), report)
        val day = niceDate(facts.createdAt, short = true)
        if (report == null) {
            line("The phone as it is, $day", LEFT, FOOT, 36f, inter(28f, MUTED))
            return picture
        }
        line(if (report.fromFile) "Compared with a snapshot file, $day" else "Compared on the phone, $day", LEFT, FOOT, 36f, inter(28f, MUTED))
        lineRight("Some changes are hidden from apps", RIGHT, FOOT, 36f, inter(28f, MUTED))
        return picture
    }

    private fun header(facts: Facts) {
        val unit = 46 / 25f
        for (row in 0..2) for (column in 0..2) if (row != 0 || column != 2) square(LEFT + (1 + column * 8) * unit, TOP + 1 + (2 + row * 8) * unit, 6 * unit, MUTED)
        square(LEFT + 18.5f * unit, TOP + 1 + .5f * unit, 6 * unit, AMBER)
        line("VST What Changed", LEFT + 66, TOP, 48f, grotesk(38f, weight = 600))
        val name = phoneName()
        val code = modelCode(facts, name)
        val end = if (code == null) RIGHT else lineRight(code, RIGHT, TOP, 48f, inter(34f, MUTED)) - 10
        lineRight(name, end, TOP, 48f, inter(34f, weight = 500))
    }

    private fun left(phone: PhoneNow, report: Report) {
        val (from, to) = buildNames(report.from, report.to)
        val big = grotesk(168f, weight = 600).apply { letterSpacing = -4 / 168f }
        // "ZK4" and "ZL1" side by side, long build names below each other.
        val stacked = big.apply { fit(if (from.length > to.length) from + from else to + to, COLUMN - 130, 96f) }.measureText(from + to) > COLUMN - 130
        val headline = headline(report)
        val system = listOfNotNull(phone.facts.skin, androidName(phone.facts)).joinToString()
        val namesHeight = if (stacked) 148f else 176f

        val grid = Grid(phone.apps.size)
        val height = namesHeight + 12 + 48 + 40 + 44 + grid.height + 20 + 40
        var y = BODY + (BODY_HEIGHT - height) / 2
        if (stacked) {
            // With digits of equal width the 1 in a long name like "261120" is easier to read.
            val paint = grotesk(72f, MUTED, 600).apply { fontFeatureSettings = "tnum"; fit(if (from.length > to.length) from else to, COLUMN - 76, 34f) }
            line(from, LEFT, y, 70f, paint, COLUMN)
            arrow(LEFT - 4, y + 78 + 35, 56f, 2f)
            line(to, LEFT + 70, y + 78, 70f, TextPaint(paint).apply { color = PAPER }, COLUMN - 70)
        } else {
            val end = line(from, LEFT, y, 176f, TextPaint(big).apply { color = MUTED })
            val start = lineRight(to, LEFT + COLUMN, y, 176f, TextPaint(big).apply { color = PAPER })
            arrow((end + start) / 2 - 46, y + 88, 92f, 1.8f)
        }
        y += namesHeight + 12
        line(headline, LEFT, y, 48f, inter(36f).fit(headline, COLUMN, 26f), COLUMN)
        y += 48
        line(system, LEFT, y, 40f, inter(30f, MUTED), COLUMN)
        y += 40 + 44

        val amber = report.changedApps()
        // Amber comes from the same list as on the page, so the number below always matches what can be counted.
        grid.draw(phone, y, amber)
        y += grid.height + 20
        val changed = phone.apps.count { it.pkg in amber }
        val end = line("${phone.apps.size} system apps, ", LEFT, y, 40f, inter(30f, MUTED))
        line(if (changed == 0) "none changed" else "$changed changed", end, y, 40f, if (changed == 0) inter(30f, MUTED) else inter(30f, AMBER, 600))
    }

    /** One square for each system app, as big as there is room for. */
    private inner class Grid(apps: Int) {
        private val count = apps.coerceAtLeast(1)
        private val step: Float = generateSequence(22f) { it - .5f }.first { ceil(count / columns(it).toFloat()) * it <= 340f }
        val height = ceil(count / columns(step).toFloat()) * step - step * .27f

        private fun columns(step: Float) = ((COLUMN + step * .27f) / step).toInt()

        fun draw(phone: PhoneNow, y: Float, amber: Set<String>) {
            val columns = columns(step)
            for ((i, app) in phone.apps.withIndex()) square(LEFT + i % columns * step, y + i / columns * step, step * .73f, if (app.pkg in amber) AMBER else LINE)
        }
    }

    private fun now(phone: PhoneNow) {
        val android = androidName(phone.facts)
        val big = phone.facts.skin ?: android
        val small = android.takeIf { it != big }
        val grid = Grid(phone.apps.size)
        var y = BODY + (BODY_HEIGHT - (150 + (if (small == null) 0 else 56) + 44 + grid.height + 20 + 40)) / 2
        line(big, LEFT, y, 150f, grotesk(150f, weight = 600).apply { letterSpacing = -4 / 168f }.fit(big, COLUMN, 72f), COLUMN)
        y += 150
        if (small != null) {
            line(small, LEFT, y + 8, 48f, inter(36f, MUTED), COLUMN)
            y += 56
        }
        y += 44
        grid.draw(phone, y, emptySet())
        line("${phone.apps.size} system apps", LEFT, y + grid.height + 20, 40f, inter(30f, MUTED))
    }

    private inner class Block(val height: Float, val draw: (Float) -> Unit)

    private fun right(rows: List<ShareRow>, report: Report?) {
        val x = LEFT + COLUMN + 112
        val width = RIGHT - x
        val fitting = rows.map { it to block(it, x, width) }.toMutableList()
        // Lines about apps go last, because they add up to the number under the squares.
        while (fitting.sumOf { it.second.height.toDouble() } > BODY_HEIGHT) fitting.removeAt(fitting.indexOfLast { !it.first.counted }.takeIf { it >= 0 } ?: fitting.lastIndex)
        val blocks = fitting.map { it.second }
        if (report != null && blocks.isEmpty()) {
            val words = wrapped(closingLine(report), inter(34f, MUTED), width, 8, 1.3f)
            return words.drawAt(x, BODY + (BODY_HEIGHT - words.height) / 2)
        }
        var y = BODY + (BODY_HEIGHT - blocks.sumOf { it.height.toDouble() }.toFloat()) / 2
        for (block in blocks) {
            canvas.drawRect(x, y, RIGHT, y + 2, Paint().apply { color = LINE_SOFT })
            block.draw(y + 2 + 15)
            y += block.height
        }
    }

    private fun block(row: ShareRow, x: Float, width: Float): Block {
        val tag = inter(26f, MUTED)
        val tagWidth = row.tag?.let { tag.measureText(it) + 32 } ?: 0f
        fun title(y: Float) {
            line(row.title, x, y, 36f, inter(30f, weight = if (row.sentence) 500 else 400), width - tagWidth)
            row.tag?.let { lineRight(it, RIGHT, y, 36f, tag) }
        }
        val after = row.after.joinToString("") { it.first }
        if (row.sentence) {
            if (after.isEmpty()) return Block(2f + 15 + 36 + 14, ::title)
            val words = wrapped(after, inter(30f, MUTED), width, 2)
            return Block(2f + 15 + 36 + 6 + words.height + 14) { y -> title(y); words.drawAt(x, y + 42) }
        }
        val gap = if (row.before == null) 0f else 70f
        val all = row.before.orEmpty() + after
        val value = grotesk(40f, MUTED).fit(all, width - gap, 30f)
        fun after(start: Float, y: Float, paint: TextPaint) {
            var at = start
            for ((part, new) in row.after) at = line(part, at, y, 48f, TextPaint(paint).apply { color = if (new) AMBER else PAPER }, RIGHT - at)
        }
        // Too long for one line matters only for two values. A single one is cut at the end.
        if (row.before == null || value.measureText(all) <= width - gap) return Block(2f + 15 + 36 + 4 + 48 + 14) { y ->
            title(y)
            val start = if (row.before == null) x else {
                val end = line(row.before, x, y + 40, 48f, value)
                arrow(end + 20, y + 64, 30f, 2f)
                end + gap
            }
            after(start, y + 40, value)
        }
        // Modem names are long, so each gets its own line.
        val small = grotesk(32f, MUTED).fit(if (after.length > row.before.orEmpty().length) after else row.before.orEmpty(), width - 46, 24f)
        return Block(2f + 15 + 36 + 4 + 40 + 48 + 10) { y ->
            title(y)
            line(row.before.orEmpty(), x, y + 40, 40f, small, width)
            arrow(x - 2, y + 80 + 24, 30f, 2f)
            after(x + 46, y + 80, small)
        }
    }

    private companion object {
        const val WIDTH = 1920
        const val HEIGHT = 1080
        const val LEFT = 88f
        const val RIGHT = WIDTH - 88f
        const val TOP = 72f
        const val FOOT = HEIGHT - 64f - 36f
        const val BODY = TOP + 48 + 20
        const val BODY_HEIGHT = FOOT - 20 - BODY
        const val COLUMN = 748f

        // The colours of ui/Theme.kt.
        const val INK = 0xFF0E1014.toInt()
        const val LINE = 0xFF3A404A.toInt()
        const val LINE_SOFT = 0x803A404A.toInt()
        const val PAPER = 0xFFEEEBE4.toInt()
        const val MUTED = 0xFFA7ABB3.toInt()
        const val AMBER = 0xFFF2B84B.toInt()
    }
}
