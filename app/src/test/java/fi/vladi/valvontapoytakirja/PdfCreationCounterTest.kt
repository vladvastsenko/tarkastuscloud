package fi.vladi.valvontapoytakirja

import android.content.Context
import fi.vladi.tarkastuspoytakirja.pdf.PdfCreationCounter
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], application = android.app.Application::class)
class PdfCreationCounterTest {
    private val context: Context get() = RuntimeEnvironment.getApplication()
    private val prefs get() = context.getSharedPreferences("pdf_creation_counter", Context.MODE_PRIVATE)

    @Before fun reset() {
        PdfCreationCounter.setAdsAllowed(false)
        prefs.edit().clear().commit()
        PdfCreationCounter.setAdsAllowed(true)
    }
    @After fun cleanup() { PdfCreationCounter.setAdsAllowed(false) }

    @Test fun fifthAndTenthAreSingleOpportunities() {
        repeat(4) { PdfCreationCounter.recordSuccess(context); assertFalse(PdfCreationCounter.takeOpportunity()) }
        PdfCreationCounter.recordSuccess(context)
        assertTrue(PdfCreationCounter.takeOpportunity())
        assertFalse(PdfCreationCounter.takeOpportunity())
        repeat(5) { PdfCreationCounter.recordSuccess(context) }
        assertTrue(PdfCreationCounter.takeOpportunity())
        assertEquals(10L, prefs.getLong("successful_pdfs", 0L))
    }

    @Test fun persistedCountIsUsedAndPremiumCreatesNoDebt() {
        prefs.edit().putLong("successful_pdfs", 4L).commit()
        PdfCreationCounter.setAdsAllowed(false)
        PdfCreationCounter.recordSuccess(context)
        assertEquals(5L, prefs.getLong("successful_pdfs", 0L))
        PdfCreationCounter.setAdsAllowed(true)
        assertFalse(PdfCreationCounter.takeOpportunity())
        repeat(5) { PdfCreationCounter.recordSuccess(context) }
        assertTrue(PdfCreationCounter.takeOpportunity())
    }

    @Test fun revokingConsentClearsPendingOpportunity() {
        repeat(5) { PdfCreationCounter.recordSuccess(context) }
        PdfCreationCounter.setAdsAllowed(false)
        PdfCreationCounter.setAdsAllowed(true)
        assertFalse(PdfCreationCounter.takeOpportunity())
    }
}
