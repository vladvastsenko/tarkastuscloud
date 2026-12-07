package fi.vladi.valvontapoytakirja

import org.junit.Assert.*
import org.junit.Test

class TrialPolicyTest {
    private val t0 = TrialTime(2_000_000_000L, 7_000L, 41)
    private fun after(delta: Long) = t0.copy(wall = t0.wall + delta, elapsed = t0.elapsed + delta)
    private val started = TrialRecord.start(t0)

    @Test fun activeForExactlySevenDays() {
        assertEquals(TRIAL_DURATION_MS, started.remaining(t0))
        assertEquals(1L, started.remaining(after(TRIAL_DURATION_MS - 1)))
        assertEquals(0L, started.remaining(after(TRIAL_DURATION_MS)))
    }

    @Test fun sameBootWallRollbackCannotExtendTrial() {
        assertEquals(0L, started.remaining(after(TRIAL_DURATION_MS).copy(wall = t0.wall - 500_000)))
    }

    @Test fun rebootDoesNotRestartTheTrial() {
        val delta = 2L * 24 * 60 * 60 * 1000
        val reboot = after(delta).copy(boot = 42, elapsed = 5000)
        val checkpointed = started.copy(checkpoint = reboot.wall, checkpointBoot = reboot.boot, checkpointElapsed = reboot.elapsed)
        assertEquals(TRIAL_DURATION_MS - delta, checkpointed.remaining(reboot))
        assertEquals(TRIAL_DURATION_MS - delta - 1000, checkpointed.remaining(reboot.copy(elapsed = 6000)))
        assertEquals(0L, checkpointed.remaining(t0.copy(boot = 43)))
    }

    @Test fun expiryOfferNeverReopensAfterContinuingFree() {
        val expired = TrialStatus(started = true)
        assertTrue(expired.needsOffer)
        assertFalse(expired.copy(dismissed = true).needsOffer)
        assertFalse(TrialStatus().needsOffer)
        assertFalse(TrialStatus(started = true, remainingMillis = 1).needsOffer)
        assertEquals(7, TrialStatus(true, TRIAL_DURATION_MS).daysRemaining)
    }

    @Test fun malformedStoredStateFailsClosed() {
        assertEquals(0L, started.copy(started = -1).remaining(t0))
        assertEquals(0L, started.copy(checkpoint = 10).remaining(t0))
    }
}
