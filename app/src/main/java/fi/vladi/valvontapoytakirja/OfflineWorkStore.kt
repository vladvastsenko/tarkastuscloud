package fi.vladi.valvontapoytakirja

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey

/** Paid local work only. This cache is not a Drive lease, does not contain a purchase token,
 * and is outside the app's filesDir backup/restore. Cache failure fails closed. */
internal class OfflineWorkStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences("cloud_paid_local_work", Context.MODE_PRIVATE)
    private val boot = runCatching { Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT) }.getOrDefault(-1)
    private var proof: OfflineWorkProof? = read()

    fun clear() {
        proof = null
        preferences.edit().remove("proof").apply()
    }

    fun update(subscription: VerifiedSubscription, requestElapsed: Long) {
        val now = clock()
        if (!subscription.permitsPremium(subscription.uid, now.wall)) {
            clear()
            return
        }
        // Old servers return the five-minute live lease only. Never persist one using device
        // wall time as if it were the verifier's trusted receipt.
        if (subscription.verifiedAt <= 0L || subscription.offlineExpiresAt <= subscription.verifiedAt ||
            requestElapsed > now.elapsed) return
        val accepted = OfflineWorkProof(premiumAccountHash(subscription.uid), subscription.offlineExpiresAt,
            subscription.verifiedAt, requestElapsed, now.boot)
        persist(accepted)
    }

    fun permits(uid: String?): Boolean {
        val current = proof ?: return false
        val owner = uid?.let(::premiumAccountHash) ?: return false
        if (owner != current.owner) return false
        val now = clock()
        val time = current.trustedTime(now) ?: return false
        val forward = time.coerceAtMost(current.expiresAt)
        if (forward > current.checkpointWall &&
            (current.boot != now.boot || forward >= current.expiresAt || forward - current.checkpointWall >= 60_000L)) {
            persist(current.copy(checkpointWall = forward, checkpointElapsed = now.elapsed, boot = now.boot))
        }
        return current.permits(owner, now)
    }

    private fun clock() = OfflineWorkClock(System.currentTimeMillis(), SystemClock.elapsedRealtime(), boot)

    private fun read(): OfflineWorkProof? = runCatching {
        val input = preferences.getString("proof", null) ?: return null
        val parts = input.split('|')
        require(parts.size == 6 && parts[0].matches(Regex("[a-f0-9]{64}")))
        val expected = signature(parts.take(5).joinToString("|"), create = false)
        val actual = Base64.decode(parts[5], Base64.NO_WRAP)
        require(MessageDigest.isEqual(expected, actual))
        OfflineWorkProof(parts[0], parts[1].toLong(), parts[2].toLong(), parts[3].toLong(), parts[4].toInt())
    }.getOrNull()

    private fun persist(value: OfflineWorkProof) {
        val payload = listOf(value.owner, value.expiresAt, value.checkpointWall, value.checkpointElapsed, value.boot).joinToString("|")
        proof = value
        runCatching {
            val mac = Base64.encodeToString(signature(payload, create = true), Base64.NO_WRAP)
            check(preferences.edit().putString("proof", "$payload|$mac").commit())
        }
    }

    private fun signature(payload: String, create: Boolean): ByteArray = synchronized(keyLock) {
        val keys = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val key = keys.getKey(KEY_ALIAS, null) as? SecretKey ?: run {
            check(create)
            KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, "AndroidKeyStore").apply {
                init(KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY).build())
            }.generateKey()
        }
        Mac.getInstance("HmacSHA256").apply { init(key) }.doFinal(payload.toByteArray(Charsets.UTF_8))
    }

    private companion object {
        const val KEY_ALIAS = "tarkastus_cloud_local_work_v1"
        val keyLock = Any()
    }
}
