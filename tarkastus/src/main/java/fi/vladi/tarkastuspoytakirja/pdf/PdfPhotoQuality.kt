package fi.vladi.tarkastuspoytakirja.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import java.util.Locale
import kotlin.math.ceil

/** Export preferences only: report models, original images and PDF layout stay unchanged. */
enum class PdfPhotoQuality {
    ORDINARY, HIGH;

    /** Six pixels per PDF point (432 dpi). Keep originals at or below that density. */
    fun rasterSize(width: Int, height: Int, slotWidthPt: Float, slotHeightPt: Float): Pair<Int, Int> {
        if (this == HIGH || width <= 0 || height <= 0 ||
            !slotWidthPt.isFinite() || !slotHeightPt.isFinite() || slotWidthPt <= 0f || slotHeightPt <= 0f)
            return width to height
        val scale = minOf(1.0, maxOf(slotWidthPt * 6.0 / width, slotHeightPt * 6.0 / height))
        return ceil(width * scale).toInt().coerceIn(1, width) to ceil(height * scale).toInt().coerceIn(1, height)
    }

    /**
     * Reuse the exact existing destination rectangles and colors. Never JPEG-recompress images:
     * limit only oversized photographic rasters before the platform writes the PDF image object.
     * Preserve raster markup, non-photographic PNGs and alpha; plans/signatures call their old paths.
     */
    fun drawPhoto(canvas: Canvas, bitmap: Bitmap, destination: RectF, paint: Paint, sourcePath: String, scaledPagePhotos: MutableList<Bitmap>, hasMarkup: Boolean = false) {
        val ext = sourcePath.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val marked = sourcePath.substringAfterLast('/').startsWith("marked_", ignoreCase = true)
        drawRaster(canvas, bitmap, destination, paint, scaledPagePhotos,
            preserveDetail = hasMarkup || marked || (ext != "jpg" && ext != "jpeg") || bitmap.hasAlpha())
    }

    /** For fields known to contain only photographs, irrespective of their storage suffix. */
    fun drawRaster(canvas: Canvas, bitmap: Bitmap, destination: RectF, paint: Paint,
        scaledPagePhotos: MutableList<Bitmap>, preserveDetail: Boolean = false) {
        val (w, h) = if (preserveDetail) bitmap.width to bitmap.height
            else rasterSize(bitmap.width, bitmap.height, destination.width(), destination.height())
        val drawn = if (w == bitmap.width && h == bitmap.height) bitmap else Bitmap.createScaledBitmap(bitmap, w, h, true)
        // Keep a new raster alive until finishPage() closes Android's recording canvas.
        if (drawn !== bitmap) scaledPagePhotos.add(drawn)
        canvas.drawBitmap(drawn, null, destination, paint)
    }

    companion object {
        private const val PREFS = "cloud_pdf_export_options"
        private const val KEY = "photo_quality"

        fun selected(context: Context): PdfPhotoQuality =
            if (context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "") == HIGH.name) HIGH else ORDINARY

        fun save(context: Context, setting: PdfPhotoQuality) {
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, setting.name).apply()
        }
    }
}
