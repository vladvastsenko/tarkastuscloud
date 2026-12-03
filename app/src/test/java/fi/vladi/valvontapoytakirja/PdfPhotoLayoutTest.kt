package fi.vladi.valvontapoytakirja

import fi.vladi.tarkastuspoytakirja.model.PdfPhotoLayout
import fi.vladi.tarkastuspoytakirja.model.InspectionReport
import org.junit.Assert.assertEquals
import org.junit.Test

class PdfPhotoLayoutTest {
    @Test fun everyLayoutFitsAndRespectsCount() {
        for (count in PdfPhotoLayout.choices) {
            val layout = PdfPhotoLayout.forCount(count)
            assertEquals(count, layout.capacity)
            assertEquals(count, layout.nextCount(30, 0, 700f))
            assertEquals(0, layout.nextCount(30, count, 700f))
            assertEquals(0, layout.nextCount(30, 0, layout.cellHeight - 1f))
            assertEquals(1, layout.nextCount(30, count - 1, 700f))
        }
    }

    @Test fun oldReportsAndInvalidChoicesUseFourPhotos() {
        assertEquals(4, InspectionReport().photosPerPdfPage)
        assertEquals(4, PdfPhotoLayout.forCount(-1).capacity)
        assertEquals(4, PdfPhotoLayout.forCount(100).capacity)
    }
}
