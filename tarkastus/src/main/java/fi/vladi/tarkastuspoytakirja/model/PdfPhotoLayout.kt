package fi.vladi.tarkastuspoytakirja.model

/** Layout limit counts photographs, not plan pages. Older reports retain the four-photo default. */
data class PdfPhotoLayout(val columns: Int, val rows: Int, val cellHeight: Float) {
    val capacity: Int get() = columns * rows

    fun nextCount(remaining: Int, alreadyOnPage: Int, availableHeight: Float): Int {
        val fittingRows = kotlin.math.floor((availableHeight + 8f) / (cellHeight + 8f))
            .toInt().coerceIn(0, rows)
        return minOf(remaining, (capacity - alreadyOnPage).coerceAtLeast(0), fittingRows * columns)
    }

    companion object {
        val choices = listOf(1, 2, 4, 6, 9, 12)
        fun forCount(count: Int): PdfPhotoLayout = when (count) {
            1 -> PdfPhotoLayout(1, 1, 608f)
            2 -> PdfPhotoLayout(1, 2, 300f)
            6 -> PdfPhotoLayout(2, 3, 197f)
            9 -> PdfPhotoLayout(3, 3, 197f)
            12 -> PdfPhotoLayout(3, 4, 146f)
            else -> PdfPhotoLayout(2, 2, 300f)
        }
    }
}
