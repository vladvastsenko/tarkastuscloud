package fi.vladi.tarkastuspoytakirja.model

/** Photo grid geometry in PDF points; plan pages do not count toward the limit. */
data class PdfPhotoLayout(val columns: Int, val rows: Int) {
    val capacity: Int get() = columns * rows

    data class Batch(val count: Int, val cellHeight: Float)

    fun maxCellHeight(fullPageHeight: Float): Float =
        (fullPageHeight - GAP * (rows - 1)) / rows

    // A partly occupied page may use the remaining space, but not squeeze
    // photographs into a tiny strip just to avoid a page break.
    fun minimumCellHeight(fullPageHeight: Float): Float = maxCellHeight(fullPageHeight) * 0.8f

    fun nextBatch(remaining: Int, alreadyOnPage: Int, availableHeight: Float, fullPageHeight: Float): Batch? {
        val countLimit = minOf(remaining, (capacity - alreadyOnPage).coerceAtLeast(0))
        if (countLimit <= 0 || availableHeight <= 0f || fullPageHeight <= GAP * (rows - 1)) return null
        val fittingRows = kotlin.math.floor((availableHeight + GAP) / (minimumCellHeight(fullPageHeight) + GAP))
            .toInt().coerceIn(0, rows)
        val count = minOf(countLimit, fittingRows * columns)
        if (count == 0) return null
        val actualRows = (count + columns - 1) / columns
        val height = minOf(maxCellHeight(fullPageHeight), (availableHeight - GAP * (actualRows - 1)) / actualRows)
        return Batch(count, height)
    }

    companion object {
        const val GAP = 6f
        const val PHOTO_MARGIN = 24f
        val choices = listOf(1, 2, 4, 6, 9, 12)
        fun forCount(count: Int): PdfPhotoLayout = when (count) {
            1 -> PdfPhotoLayout(1, 1)
            2 -> PdfPhotoLayout(1, 2)
            6 -> PdfPhotoLayout(2, 3)
            9 -> PdfPhotoLayout(3, 3)
            12 -> PdfPhotoLayout(3, 4)
            else -> PdfPhotoLayout(2, 2)
        }
    }
}
