package fi.vladi.valvontapoytakirja

import org.junit.Assert.*
import org.junit.Test

class VerifiedTrialTest {
    private val now = 1760000000000L
    private fun payload() = mapOf("uid" to "identity", "source" to "trial", "state" to "TRIAL", "eligible" to true,
        "offlineExpiresAt" to now + TRIAL_DURATION_MS, "verifiedAt" to now, "expiresAt" to now + 300_000L)

    @Test fun leaseRequiresServerTrialModeAnExactUidAndBothTimeBounds() {
        val trial = requireNotNull(readVerifiedTrial("identity", payload(), now))
        assertTrue(permitsVerifiedTrialLease(trial, "identity", now, 0, 300_000))
        assertFalse(permitsVerifiedTrialLease(trial, "identity", now, 300_000, 300_000))
        assertFalse(permitsVerifiedTrialLease(trial, "different", now, 0, 300_000))
        assertFalse(permitsVerifiedTrialLease(trial, "identity", now + TRIAL_DURATION_MS, 0, Long.MAX_VALUE))
        assertNull(readVerifiedTrial("identity", payload().minus("verifiedAt"), now))
        assertNull(readVerifiedTrial("identity", payload() + ("state" to "ACTIVE"), now))
        assertNull(readVerifiedTrial("identity", payload() + ("eligible" to false), now))
        assertNull(readVerifiedTrial("identity", payload() + ("offlineExpiresAt" to now + TRIAL_DURATION_MS + 1), now))
    }

    @Test fun localTrialCannotBeUsedAsAVerifiedCloudLease() {
        assertTrue(TrialRecord.start(TrialTime(now, 0, 1)).remaining(TrialTime(now, 0, 1)) > 0L)
        assertFalse(permitsVerifiedTrialLease(null, "identity", now, 0, Long.MAX_VALUE))
    }

    @Test fun flightModeAllowsATrialButNotAFreeSession() {
        assertFalse(permitsTrialLocalWork(false, false, false, false))
        assertTrue(permitsTrialLocalWork(false, false, true, false))
        assertTrue(permitsTrialLocalWork(false, false, false, true))
        assertTrue(permitsTrialLocalWork(false, true, false, false))
    }
}
