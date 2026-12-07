package fi.vladi.valvontapoytakirja

import org.junit.Assert.*
import org.junit.Test

class OfflineWorkPolicyTest {
    @Test fun freeRequiresValidationAndAllowsOnlyABriefRecentHandoff() {
        val gate = ValidatedWorkConnection()
        assertFalse(gate.permits(false, 10))
        assertTrue(gate.permits(true, 20))
        assertTrue(gate.permits(false, 5_000))
        assertTrue(gate.permits(false, 5_000 + VALIDATED_HANDOFF_GRACE_MS - 1))
        assertFalse(gate.permits(false, 5_000 + VALIDATED_HANDOFF_GRACE_MS))
        assertTrue(gate.permits(true, 50_000))
        gate.reset()
        assertFalse(gate.permits(false, 50_001))
    }

    @Test fun proofIsAccountScopedAndMonotonicWithinOneBoot() {
        val proof = OfflineWorkProof("paid-account", 1_000_000, 900_000, 20_000, 4)
        assertFalse(proof.permits(null, OfflineWorkClock(900_000, 20_000, 4)))
        assertFalse(proof.permits("other", OfflineWorkClock(900_000, 20_000, 4)))
        assertTrue(proof.permits("paid-account", OfflineWorkClock(899_000, 119_999, 4)))
        assertFalse(proof.permits("paid-account", OfflineWorkClock(1, 120_000, 4)))
        assertFalse(proof.permits("paid-account", OfflineWorkClock(1_000_000, 20_000, 4)))
    }

    @Test fun normalRebootRetainsValidProofButRejectsRollbackAndExpiry() {
        val proof = OfflineWorkProof("paid", 2_000_000L, 1_000_000L, 50_000L, 9)
        assertTrue(proof.permits("paid", OfflineWorkClock(1_010_000L, 1L, 10)))
        assertFalse(proof.permits("paid", OfflineWorkClock(999_999L, 1L, 10)))
        assertFalse(proof.permits("paid", OfflineWorkClock(2_000_000L, 1L, 10)))
    }

    @Test fun shortDriveLeaseCannotBeExtendedByTheOfflineWorkProof() {
        val sub = VerifiedSubscription("paid", SubscriptionState.ACTIVE, 1_300_000,
            offlineExpiresAt = 2_000_000, verifiedAt = 1_000_000)
        assertFalse(sub.permitsPremium("paid", 1_300_001))
        assertFalse(permitsCloudLease(false, sub, "paid", 1_300_001, 50_000, 200_000))
        assertTrue(OfflineWorkProof("paid", sub.offlineExpiresAt, sub.verifiedAt, 0, 3)
            .permits("paid", OfflineWorkClock(1_300_001, 300_001, 3)))
    }

    @Test fun localGateCopyContainsAllTwentyFiveLocales() {
        val expected = "en fi ru et sv nb da it fr es de pl lt lv nl pt cs sk hu ro bg hr sl el uk".split(' ').toSet()
        assertEquals(expected, supportedOfflineWorkLanguages)
        assertEquals(25, expected.map { offlineWorkWords(it).title }.toSet().size)
        assertEquals("Нет подключения к интернету", offlineWorkWords("ru").title)
        assertEquals("Повторить проверку", offlineWorkWords("ru").retry)
        assertEquals("Узнать о Premium", offlineWorkWords("ru").learn)
        assertEquals(offlineWorkWords("pt"), offlineWorkWords("pt-PT"))
    }
}
