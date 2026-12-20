package fi.vladi.valvontapoytakirja

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import fi.vladi.tarkastuspoytakirja.model.InspectionReport
import fi.vladi.tarkastuspoytakirja.pdf.PdfCreationCounter
import fi.vladi.tarkastuspoytakirja.pdf.ReportPdfGenerator
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class InterstitialPlacementAndroidTest {
    @Test fun onlySuccessfulArchivesQualifyAtTheNextReportListEntry() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val report = CustomDocument(
            template = CustomTemplate(title = "Ad pacing QA"),
            siteText = "Local fixture",
            pdfLanguage = "en",
        )
        val store = CustomStore(context)
        PdfCreationCounter.setAdsAllowed(false)
        PdfCreationCounter.setAdsAllowed(true)
        try {
            val first = exportCustomPdf(context, store, report)
            assertFalse(PdfCreationCounter.takeOpportunity())
            val preview = ReportPdfGenerator.generate(context, InspectionReport(pdfLanguage = "en"))
            try {
                assertTrue(preview.length() > 0L)
                assertFalse(PdfCreationCounter.takeOpportunity())
            } finally { preview.delete() }
            val second = exportCustomPdf(context, store, report)
            assertNotEquals(first, second)
            assertTrue(PdfCreationCounter.takeOpportunity())
            assertFalse(PdfCreationCounter.takeOpportunity())
        } finally { PdfCreationCounter.setAdsAllowed(false) }
    }
}
