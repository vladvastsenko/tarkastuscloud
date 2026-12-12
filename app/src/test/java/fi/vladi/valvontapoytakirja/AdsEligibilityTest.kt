package fi.vladi.valvontapoytakirja

import fi.vladi.tarkastuspoytakirja.AppLanguage
import org.junit.Assert.*
import org.junit.Test

class AdsEligibilityTest {
    @Test fun neverShowAdsForPaidOrUnverifiedPlayState() {
        assertFalse(permitsCloudAds(false, true, true, SubscriptionState.FREE))
        assertFalse(permitsCloudAds(false, false, false, SubscriptionState.FREE))
        assertFalse(permitsCloudAds(true, false, true, SubscriptionState.FREE))
        listOf(SubscriptionState.ACTIVE, SubscriptionState.CANCELLED, SubscriptionState.GRACE_PERIOD,
            SubscriptionState.PENDING, SubscriptionState.UNKNOWN).forEach {
            assertFalse(permitsCloudAds(false, false, true, it))
        }
    }

    @Test fun eligibleKnownFreeUsersCanReceiveAds() {
        listOf(SubscriptionState.FREE, SubscriptionState.EXPIRED, SubscriptionState.ON_HOLD,
            SubscriptionState.PAUSED).forEach { assertTrue(permitsCloudAds(false, false, true, it)) }
    }

    @Test fun unavailablePrivacyMessageCoversAllLanguages() {
        assertTrue(adPrivacyUnavailable.keys.containsAll(AppLanguage.supported))
        assertTrue(adPrivacyUnavailable.values.all(String::isNotBlank))
    }
}
