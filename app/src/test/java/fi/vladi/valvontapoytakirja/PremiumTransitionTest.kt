package fi.vladi.valvontapoytakirja
import org.junit.Assert.*
import org.junit.Test
class PremiumTransitionTest {
    @Test fun playPurchaseSignatureRejectsTamperWrongKeyAndEmptyInput() {
        val generator = java.security.KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }
        val pair = generator.generateKeyPair()
        val key = java.util.Base64.getEncoder().encodeToString(pair.public.encoded)
        val otherKey = java.util.Base64.getEncoder().encodeToString(generator.generateKeyPair().public.encoded)
        val receipt = """{"productId":"tarkastus_cloud_premium","purchaseToken":"synthetic"}"""
        val signature = java.security.Signature.getInstance("SHA1withRSA").apply {
            initSign(pair.private)
            update(receipt.toByteArray(Charsets.UTF_8))
        }.sign().let(java.util.Base64.getEncoder()::encodeToString)
        assertTrue(validPlaySignature(key, receipt, signature))
        assertFalse(validPlaySignature(key, receipt + " ", signature))
        assertFalse(validPlaySignature(otherKey, receipt, signature))
        assertFalse(validPlaySignature("", receipt, signature))
    }

    @Test fun transitionsAndAccountSwitch() {
        val uid = "owner"
        val states = listOf(SubscriptionState.FREE, SubscriptionState.PENDING, SubscriptionState.ACTIVE,
            SubscriptionState.CANCELLED, SubscriptionState.EXPIRED, SubscriptionState.ACTIVE, SubscriptionState.ON_HOLD)
        assertEquals(listOf(false,false,true,true,false,true,false),
            states.map { VerifiedSubscription(uid,it,200).permitsPremium(uid,100) })
        val active = VerifiedSubscription(uid,SubscriptionState.ACTIVE,200)
        assertFalse(active.permitsPremium("another",100))
        assertFalse(active.permitsPremium(uid,200))
    }
}
