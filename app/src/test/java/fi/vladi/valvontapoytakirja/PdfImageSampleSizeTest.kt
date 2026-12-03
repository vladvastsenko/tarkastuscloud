package fi.vladi.valvontapoytakirja
import fi.vladi.tarkastuspoytakirja.pdf.pdfImageSampleSize
import org.junit.Assert.*
import org.junit.Test
class PdfImageSampleSizeTest {
    @Test fun boundedDecodePreservesSmallImages() {
        assertEquals(1, pdfImageSampleSize(2200, 1000, 2200))
        assertEquals(2, pdfImageSampleSize(4000, 3000, 2200))
        assertEquals(4, pdfImageSampleSize(9000, 6000, 2500))
        assertEquals(8, pdfImageSampleSize(16000, 12000, 2200))
    }
}
