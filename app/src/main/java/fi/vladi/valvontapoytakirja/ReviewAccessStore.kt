package fi.vladi.valvontapoytakirja

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey

// This is a separate, reusable app-review entitlement, not a Play purchase.
// Only a digest of a random review credential is shipped; the credential itself
// is never persisted. A device-bound proof survives restarts, not backup/restore.
internal fun permitsReviewAccess(production: Boolean, debug: Boolean, preview: Boolean,
    checkout: Boolean, developerTest: Boolean): Boolean =
    production && !debug && !preview && checkout && !developerTest

internal fun reviewAccessEnabled(): Boolean = permitsReviewAccess(BuildConfig.PLAY_REVIEW_ENABLED,
    BuildConfig.DEBUG, BuildConfig.OFFLINE_PREVIEW, BuildConfig.PREMIUM_CHECKOUT_ENABLED,
    BuildConfig.CLOUD_DEVELOPER_TEST)

internal fun validReviewCode(code: String, expectedDigest: String): Boolean {
    if (code.length > 128 || !expectedDigest.matches(Regex("[a-f0-9]{64}"))) return false
    val token = code.trim()
    if (token.length != 32 || !token.matches(Regex("[A-Za-z0-9_-]{32}"))) return false
    val bytes = MessageDigest.getInstance("SHA-256").digest(token.toByteArray(Charsets.UTF_8))
    val expected = expectedDigest.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    return MessageDigest.isEqual(bytes, expected)
}

internal class ReviewAccessStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("cloud_play_review_access_v1", Context.MODE_PRIVATE)

    fun active(): Boolean = reviewAccessEnabled() && runCatching {
        val saved = preferences.getString("proof", null) ?: return@runCatching false
        MessageDigest.isEqual(Base64.decode(saved, Base64.NO_WRAP), signature(create = false))
    }.getOrDefault(false)

    fun activate(code: String): Boolean {
        if (!reviewAccessEnabled() || !validReviewCode(code, REVIEW_DIGEST)) return false
        return runCatching {
            val proof = Base64.encodeToString(signature(create = true), Base64.NO_WRAP)
            preferences.edit().putString("proof", proof).commit() && active()
        }.getOrDefault(false)
    }

    fun deactivate(): Boolean {
        // Either removing the proof or deleting its signing key invalidates the grant.
        runCatching { preferences.edit().remove("proof").commit() }
        runCatching {
            synchronized(keyLock) {
                KeyStore.getInstance("AndroidKeyStore").apply { load(null); deleteEntry(KEY_ALIAS) }
            }
        }
        return !active()
    }

    private fun signature(create: Boolean): ByteArray = synchronized(keyLock) {
        val keys = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val key = keys.getKey(KEY_ALIAS, null) as? SecretKey ?: run {
            check(create)
            KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, "AndroidKeyStore").apply {
                init(KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY).build())
            }.generateKey()
        }
        // Rotating the credential digest invalidates previously stored proofs.
        Mac.getInstance("HmacSHA256").apply { init(key) }
            .doFinal(("tarkastus-cloud-play-review-v1:" + REVIEW_DIGEST).toByteArray(Charsets.UTF_8))
    }

    private companion object {
        const val KEY_ALIAS = "tarkastus_cloud_play_review_v1"
        const val REVIEW_DIGEST = "23b69d38a9f006b6305f876cdf414b26198242a6c5d243df8cfcec2c7d43062a"
        val keyLock = Any()
    }
}
