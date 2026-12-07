package fi.vladi.valvontapoytakirja

import fi.vladi.tarkastuspoytakirja.pdf.PdfPhotoQuality
import fi.vladi.tarkastuspoytakirja.pdf.PdfRasterSize
import fi.vladi.tarkastuspoytakirja.pdf.pdfPhotoRasterSize
import org.junit.Assert.*
import org.junit.Test

class PdfPhotoQualityTest {
    @Test fun physicalPhotoSlotDeterminesResolutionNotReportCount() {
        val standard = PdfPhotoQuality.STANDARD
        assertEquals(PdfRasterSize(900, 600), pdfPhotoRasterSize(2100, 1400, 180f, 120f, standard))
        assertEquals(PdfRasterSize(1350, 900), pdfPhotoRasterSize(2100, 1400, 270f, 180f, standard))
        assertEquals(PdfRasterSize(2100, 1400), pdfPhotoRasterSize(2100, 1400, 540f, 360f, standard))
        assertEquals(PdfRasterSize(600, 900), pdfPhotoRasterSize(1400, 2100, 120f, 180f, standard))
    }
    @Test fun neverUpscalesOrReducesHighAndMarkedImages() {
        assertEquals(PdfRasterSize(480, 320), pdfPhotoRasterSize(480, 320, 180f, 120f, PdfPhotoQuality.STANDARD))
        val previous = PdfRasterSize(2100, 1400)
        assertEquals(previous, pdfPhotoRasterSize(2100, 1400, 180f, 120f, PdfPhotoQuality.HIGH))
        assertEquals(previous, pdfPhotoRasterSize(2100, 1400, 180f, 120f, PdfPhotoQuality.STANDARD, preserveDetail = true))
    }
}
