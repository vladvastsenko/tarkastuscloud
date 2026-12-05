package fi.vladi.valvontapoytakirja

import fi.vladi.tarkastuspoytakirja.AppLanguage
import org.junit.Assert.*
import org.junit.Test

class AdsEligibilityTest {
    private fun allowed(
        preview: Boolean = false, checkout: Boolean = false, active: Boolean = false,
        guest: Boolean = false, sameAccount: Boolean = true, developerFree: Boolean? = null,
        known: Boolean = true, ready: Boolean = true, busy: Boolean = false,
        error: Boolean = false, state: SubscriptionState = SubscriptionState.FREE
    ) = permitsAdsForAccount(preview, checkout, active, guest, sameAccount, developerFree,
        known, ready, busy, error, state)

    @Test fun neverAskForAutomaticConsentForPremiumOrUnverifiedAccounts() {
        assertFalse(allowed(active = true))
        assertFalse(allowed(developerFree = false, known = false))
        assertFalse(allowed(known = false))
        assertFalse(allowed(sameAccount = false))
        assertFalse(allowed(busy = true))
        assertFalse(allowed(error = true))
        assertFalse(allowed(ready = false))
        assertFalse(allowed(checkout = true, guest = true))
        assertFalse(allowed(preview = true, guest = true))
        listOf(SubscriptionState.ACTIVE, SubscriptionState.CANCELLED, SubscriptionState.GRACE_PERIOD,
            SubscriptionState.PENDING, SubscriptionState.UNKNOWN).forEach {
            assertFalse(allowed(state = it))
        }
    }

    @Test fun eligibleFreeUsersStillReceiveConsentAndAds() {
        assertTrue(allowed(guest = true, known = false, ready = false, sameAccount = false))
        assertTrue(allowed(developerFree = true, known = false, ready = false))
        listOf(SubscriptionState.FREE, SubscriptionState.EXPIRED, SubscriptionState.ON_HOLD,
            SubscriptionState.PAUSED).forEach { assertTrue(allowed(state = it)) }
    }

    @Test fun unavailablePrivacyMessageCoversAllLanguages() {
        assertTrue(adPrivacyUnavailable.keys.containsAll(AppLanguage.supported))
        assertTrue(adPrivacyUnavailable.values.all(String::isNotBlank))
    }
}
