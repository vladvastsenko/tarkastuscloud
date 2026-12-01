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
    private val key = "saved_pdfs_since_ad_v2"

    @Before fun reset() {
        PdfCreationCounter.setAdsAllowed(false)
        prefs.edit().clear().commit()
        PdfCreationCounter.setAdsAllowed(true)
    }
    @After fun cleanup() { PdfCreationCounter.setAdsAllowed(false) }

    @Test fun twentiethAndFortiethAreSingleOpportunities() {
        repeat(2) {
            repeat(19) { PdfCreationCounter.recordSuccess(context); assertFalse(PdfCreationCounter.takeOpportunity(context)) }
            PdfCreationCounter.recordSuccess(context)
            assertTrue(PdfCreationCounter.takeOpportunity(context))
            assertFalse(PdfCreationCounter.takeOpportunity(context))
        }
        assertEquals(0L, prefs.getLong(key, -1L))
    }

    @Test fun persistedCountIsUsedAndPremiumCreatesNoDebt() {
        prefs.edit().putLong(key, 19L).commit()
        PdfCreationCounter.setAdsAllowed(false)
        PdfCreationCounter.recordSuccess(context)
        assertEquals(0L, prefs.getLong(key, -1L))
        PdfCreationCounter.setAdsAllowed(true)
        assertFalse(PdfCreationCounter.takeOpportunity(context))
        repeat(19) { PdfCreationCounter.recordSuccess(context); assertFalse(PdfCreationCounter.takeOpportunity(context)) }
        PdfCreationCounter.recordSuccess(context)
        assertTrue(PdfCreationCounter.takeOpportunity(context))
    }

    @Test fun revokingConsentClearsPendingOpportunity() {
        repeat(20) { PdfCreationCounter.recordSuccess(context) }
        PdfCreationCounter.setAdsAllowed(false)
        PdfCreationCounter.setAdsAllowed(true)
        assertFalse(PdfCreationCounter.takeOpportunity(context))
    }

    @Test fun delayedDisplayNeverShortensNextInterval() {
        repeat(37) { PdfCreationCounter.recordSuccess(context) }
        assertTrue(PdfCreationCounter.takeOpportunity(context))
        repeat(19) { PdfCreationCounter.recordSuccess(context); assertFalse(PdfCreationCounter.takeOpportunity(context)) }
        PdfCreationCounter.recordSuccess(context)
        assertTrue(PdfCreationCounter.takeOpportunity(context))
    }

    @Test fun oldPreviewInclusiveCounterCannotTriggerEarlyAd() {
        prefs.edit().putLong("successful_pdfs", 19L).commit()
        repeat(19) { PdfCreationCounter.recordSuccess(context); assertFalse(PdfCreationCounter.takeOpportunity(context)) }
        PdfCreationCounter.recordSuccess(context)
        assertTrue(PdfCreationCounter.takeOpportunity(context))
    }
}
