package fi.vladi.valvontapoytakirja

import fi.vladi.tarkastuspoytakirja.pdf.PdfCreationCounter
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], manifest = Config.NONE)
class PdfCreationCounterTest {
    @Before fun init() {
        PdfCreationCounter.setAdsAllowed(false)
        PdfCreationCounter.setAdsAllowed(true)
    }
    @After fun cleanup() { PdfCreationCounter.setAdsAllowed(false) }

    @Test fun requiresTwoCompletedSavesAndConsumesAtTheList() {
        assertFalse(PdfCreationCounter.takeOpportunity())
        PdfCreationCounter.recordSuccess()
        assertFalse(PdfCreationCounter.takeOpportunity())
        PdfCreationCounter.recordSuccess()
        assertTrue(PdfCreationCounter.takeOpportunity())
        assertFalse(PdfCreationCounter.takeOpportunity())
        PdfCreationCounter.recordSuccess()
        assertFalse(PdfCreationCounter.takeOpportunity())
    }

    @Test fun losingEligibilityClearsPendingAndDoesNotCountLaterIneligibleActions() {
        repeat(2) { PdfCreationCounter.recordSuccess() }
        PdfCreationCounter.setAdsAllowed(false)
        repeat(2) { PdfCreationCounter.recordSuccess() }
        PdfCreationCounter.setAdsAllowed(true)
        assertFalse(PdfCreationCounter.takeOpportunity())
        PdfCreationCounter.recordSuccess()
        assertFalse(PdfCreationCounter.takeOpportunity())
    }

    @Test fun staleOpportunityIsNotShownAfterReviewingAPdf() {
        repeat(2) { PdfCreationCounter.recordSuccess() }
        ShadowSystemClock.advanceBy(Duration.ofMillis(60_001L))
        assertFalse(PdfCreationCounter.takeOpportunity())
        PdfCreationCounter.recordSuccess()
        assertFalse(PdfCreationCounter.takeOpportunity())
    }

    @Test fun showingCannotLeaveOneExtraCompletedActionBanked() {
        repeat(3) { PdfCreationCounter.recordSuccess() }
        assertTrue(PdfCreationCounter.takeOpportunity())
        PdfCreationCounter.recordSuccess()
        assertFalse(PdfCreationCounter.takeOpportunity())
    }
}
