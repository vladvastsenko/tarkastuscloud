package fi.vladi.valvontapoytakirja

import fi.vladi.tarkastuspoytakirja.model.PdfPhotoLayout
import fi.vladi.tarkastuspoytakirja.model.InspectionReport
import org.junit.Assert.*
import org.junit.Test

class PdfPhotoLayoutTest {
    @Test fun fullPageUsesAllAvailableHeightAndRespectsCount() {
        for (height in listOf(731f, 737f)) for (count in PdfPhotoLayout.choices) {
            val layout = PdfPhotoLayout.forCount(count)
            assertEquals(count, layout.capacity)
            val batch = requireNotNull(layout.nextBatch(30, 0, height, height))
            assertEquals(count, batch.count)
            assertEquals(height, batch.cellHeight * layout.rows + PdfPhotoLayout.GAP * (layout.rows - 1), 0.01f)
            assertNull(layout.nextBatch(30, count, height, height))
            assertNull(layout.nextBatch(30, 0, layout.minimumCellHeight(height) - 1f, height))
            assertEquals(1, layout.nextBatch(30, count - 1, height, height)?.count)
            assertEquals(batch.cellHeight, requireNotNull(layout.nextBatch(1, 0, height, height)).cellHeight, 0.01f)
        }
    }

    @Test fun partialPagesKeepCompleteRowsAndNeverOverflow() {
        val height = 731f
        for (count in PdfPhotoLayout.choices) for (available in 0..731) {
            val layout = PdfPhotoLayout.forCount(count)
            val batch = layout.nextBatch(30, 0, available.toFloat(), height) ?: continue
            assertTrue(batch.count in 1..count)
            val rows = (batch.count + layout.columns - 1) / layout.columns
            assertTrue(rows * batch.cellHeight + (rows - 1) * PdfPhotoLayout.GAP <= available + 0.01f)
            assertTrue(batch.cellHeight <= layout.maxCellHeight(height) + 0.01f)
        }
    }

    @Test fun everyLayoutFitsAfterCategoryHeadingOnFreshPage() {
        for (count in PdfPhotoLayout.choices) {
            val layout = PdfPhotoLayout.forCount(count)
            assertNotNull(layout.nextBatch(30, 0, 731f - 40f, 731f))
        }
    }

    @Test fun oldReportsAndInvalidChoicesUseFourPhotos() {
        assertEquals(4, InspectionReport().photosPerPdfPage)
        assertEquals(4, PdfPhotoLayout.forCount(-1).capacity)
        assertEquals(4, PdfPhotoLayout.forCount(100).capacity)
    }
}
