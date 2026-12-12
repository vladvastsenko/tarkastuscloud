package fi.vladi.valvontapoytakirja
import org.junit.Assert.*
import org.junit.Test
class PremiumAccessTest {
    @Test fun driveRequiresFreshLiveWindowEvenWhenLocalReceiptIsValid() {
        assertTrue(permitsDriveWindow(false, true, 100, 200))
        assertFalse(permitsDriveWindow(true, true, 100, 200))
        assertFalse(permitsDriveWindow(false, false, 100, 200))
        assertFalse(permitsDriveWindow(false, true, 200, 200))
        assertFalse(permitsDriveWindow(false, true, 100, 0))
    }
    @Test fun everyLanguageHasEveryState() {
        for (lang in listOf("en","fi","ru","sv","nb","da","et","lv","lt","fr","es","it","de","pl")) {
            assertEquals(9, SubscriptionState.values().map { subscriptionLabel(lang,it) }.toSet().size)
        }
    }
}

class DeveloperAccessTest {
    @Test fun onlyExplicitPrivateDebugModeNeverAlongsideCheckout() {
        for (debug in listOf(false,true)) for (preview in listOf(false,true))
            for (checkout in listOf(false,true)) for (privateBuild in listOf(false,true)) {
                assertEquals(debug && privateBuild && !preview && !checkout,
                    permitsDeveloperTest(debug, privateBuild, preview, checkout))
            }
    }
}
