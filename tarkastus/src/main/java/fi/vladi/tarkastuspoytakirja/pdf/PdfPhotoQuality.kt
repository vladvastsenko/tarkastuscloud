package fi.vladi.tarkastuspoytakirja.pdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import kotlin.math.ceil

enum class PdfPhotoQuality { STANDARD, HIGH }

data class PdfRasterSize(val width: Int, val height: Int)

/** A PDF point is 1/72 inch. The normal profile keeps 360 pixels/inch in the fitted slot. */
fun pdfPhotoRasterSize(width: Int, height: Int, renderedWidthPt: Float, renderedHeightPt: Float,
    quality: PdfPhotoQuality, preserveDetail: Boolean = false): PdfRasterSize {
    require(width > 0 && height > 0)
    require(renderedWidthPt.isFinite() && renderedHeightPt.isFinite() && renderedWidthPt > 0f && renderedHeightPt > 0f)
    if (quality == PdfPhotoQuality.HIGH || preserveDetail) return PdfRasterSize(width, height)
    val pixelsPerPoint = 360.0 / 72.0
    val scale = maxOf(ceil(renderedWidthPt * pixelsPerPoint) / width,
        ceil(renderedHeightPt * pixelsPerPoint) / height).coerceAtMost(1.0)
    return PdfRasterSize(ceil(width * scale - 1e-8).toInt().coerceIn(1, width),
        ceil(height * scale - 1e-8).toInt().coerceIn(1, height))
}

/** Keep the exact existing layout; only replace surplus raster samples in the PDF image. */
fun Canvas.drawPdfPhoto(bitmap: Bitmap, destination: RectF, paint: Paint, quality: PdfPhotoQuality,
    untilPageFinished: MutableList<Bitmap>, preserveDetail: Boolean = false) {
    val size = pdfPhotoRasterSize(bitmap.width, bitmap.height, destination.width(), destination.height(), quality, preserveDetail)
    val embedded = if (size.width == bitmap.width && size.height == bitmap.height) bitmap
        else Bitmap.createScaledBitmap(bitmap, size.width, size.height, true)
    if (embedded !== bitmap) untilPageFinished += embedded
    drawBitmap(embedded, null, destination, paint)
}
