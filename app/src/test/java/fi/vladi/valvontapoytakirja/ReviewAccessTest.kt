package fi.vladi.valvontapoytakirja

import org.junit.Assert.*
import org.junit.Test
import java.security.MessageDigest

class ReviewAccessTest {
    @Test fun onlyProductionCheckoutWithoutPreviewOrDeveloperFlags() {
        for (production in listOf(false, true)) for (debug in listOf(false, true))
            for (preview in listOf(false, true)) for (checkout in listOf(false, true))
                for (developer in listOf(false, true)) {
                    assertEquals(production && !debug && !preview && checkout && !developer,
                        permitsReviewAccess(production, debug, preview, checkout, developer))
                }
    }

    @Test fun reusableCodeRequiresExactDigest() {
        val sample = "TestOnly0123456789abcdefghijk_-X"
        val digest = MessageDigest.getInstance("SHA-256").digest(sample.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
        assertEquals(32, sample.length)
        assertTrue(validReviewCode(sample, digest))
        assertTrue(validReviewCode(sample, digest))
        assertTrue(validReviewCode(" " + sample + "\n", digest))
        assertFalse(validReviewCode(sample.dropLast(1) + "Y", digest))
        assertFalse(validReviewCode("", digest))
        assertFalse(validReviewCode("x".repeat(129), digest))
        assertFalse(validReviewCode(sample, "0".repeat(64)))
        assertFalse(validReviewCode(sample, "invalid"))
    }
}
