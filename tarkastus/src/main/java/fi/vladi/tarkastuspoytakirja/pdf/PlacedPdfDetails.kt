package fi.vladi.tarkastuspoytakirja.pdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import fi.vladi.tarkastuspoytakirja.model.PdfDetail
import fi.vladi.tarkastuspoytakirja.model.PdfPlacement
import fi.vladi.tarkastuspoytakirja.model.PdfPlacementSettings
import fi.vladi.tarkastuspoytakirja.model.SignatureStroke

/** Independent two-column bands; the body never overlaps either band or page numbering. */
internal class PlacedPdfDetails(
    layout: PdfPlacementSettings,
    text: Map<PdfDetail, String>,
    logo: Bitmap?,
    signature: Bitmap?,
    private val strokes: List<SignatureStroke>,
    private val topStart: Float
) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.DKGRAY; textSize = 9f }
    private val imagePaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK; strokeWidth = 1.4f; strokeCap = Paint.Cap.ROUND
    }

    private data class Entry(
        val key: PdfDetail, val position: PdfPlacement, val lines: List<String>,
        val bitmap: Bitmap?, val width: Float, val height: Float
    )
    private val entries = PdfDetail.entries.mapNotNull { detail ->
        val position = layout.details[detail] ?: return@mapNotNull null
        if (!position.visible) return@mapNotNull null
        val bitmap = when (detail) {
            PdfDetail.LOGO -> logo
            PdfDetail.SIGNATURE -> signature
            else -> null
        }
        if (bitmap != null) {
            val scale = minOf(COLUMN / bitmap.width, IMAGE_HEIGHT / bitmap.height)
            Entry(detail, position, emptyList(), bitmap, bitmap.width * scale, bitmap.height * scale)
        } else if (detail == PdfDetail.SIGNATURE && strokes.any { it.points.isNotEmpty() }) {
            Entry(detail, position, emptyList(), null, 154f, 46f)
        } else {
            val value = text[detail].orEmpty().trim()
            if (value.isBlank()) return@mapNotNull null
            val lines = wrap(value)
            Entry(detail, position, lines, null, COLUMN, lines.size * LINE)
        }
    }

    private fun wrap(value: String): List<String> {
        val lines = mutableListOf<String>()
        for (paragraph in value.lines()) {
            var rest = paragraph.trim()
            while (rest.isNotEmpty()) {
                val max = paint.breakText(rest, true, COLUMN, null).coerceAtLeast(1)
                val limit = if (max == rest.length) max else rest.take(max).lastIndexOf(' ').takeIf { it > 0 } ?: max
                lines += rest.take(limit)
                rest = rest.drop(limit).trimStart()
                if (lines.size == MAX_LINES + 1) {
                    val last = lines[MAX_LINES - 1]
                    lines[MAX_LINES - 1] = last.take(paint.breakText(last, true, COLUMN - paint.measureText("…"), null)) + "…"
                    return lines.take(MAX_LINES)
                }
            }
        }
        return lines
    }

    // Before pagination completes either end of the report can be a single page.
    // Always leave room for every entry; page scoping never changes photo/text pagination.
    fun reserve(top: Boolean): Float = listOf(false, true).maxOf { right ->
        entries.filter { it.position.top == top && it.position.right == right }
            .sumOf { (it.height + GAP).toDouble() }.toFloat()
    }

    fun draw(canvas: Canvas, first: Boolean, last: Boolean) {
        val visible = entries.filter { it.position.pages.shows(first, last) }
        for (top in listOf(true, false)) for (right in listOf(false, true)) {
            val items = visible.filter { it.position.top == top && it.position.right == right }
            val total = items.sumOf { (it.height + GAP).toDouble() }.toFloat()
            var y = if (top) topStart else BOTTOM - total
            for (entry in items) {
                val x = if (right) RIGHT - entry.width else LEFT
                val bitmap = entry.bitmap
                if (bitmap != null) {
                    canvas.drawBitmap(bitmap, null, RectF(x, y, x + entry.width, y + entry.height), imagePaint)
                } else if (entry.key == PdfDetail.SIGNATURE) {
                    strokes.forEach { stroke ->
                        val points = stroke.points
                        fun px(i: Int) = x + points[i].x.coerceIn(0f, 1f) * entry.width
                        fun py(i: Int) = y + points[i].y.coerceIn(0f, 1f) * entry.height
                        if (points.size == 1) canvas.drawCircle(px(0), py(0), 0.9f, strokePaint)
                        for (i in 1 until points.size) canvas.drawLine(px(i - 1), py(i - 1), px(i), py(i), strokePaint)
                    }
                } else {
                    entry.lines.forEachIndexed { index, line ->
                        canvas.drawText(line, if (right) RIGHT - paint.measureText(line) else LEFT,
                            y + 9f + index * LINE, paint)
                    }
                }
                y += entry.height + GAP
            }
        }
    }

    private companion object {
        const val LEFT = 42f
        const val RIGHT = 553f
        const val BOTTOM = 802f
        const val COLUMN = 245f
        const val IMAGE_HEIGHT = 53f
        const val LINE = 11f
        const val GAP = 5f
        const val MAX_LINES = 4
    }
}
