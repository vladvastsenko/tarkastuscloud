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
internal class OfflineWorkStore(context: Context, clockOverride: (() -> OfflineWorkClock)? = null) {
    private val preferences = context.applicationContext.getSharedPreferences("cloud_play_local_work", Context.MODE_PRIVATE)
    private val boot = runCatching { Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT) }.getOrDefault(-1)
    private val customClock = clockOverride
    private var proof: OfflineWorkProof? = read()

    fun clear() {
        proof = null
        preferences.edit().remove("proof").commit()
    }

    /** Called only after an online Play query returns an active signature-verified purchase. */
    fun acceptActivePlayCheck() {
        val now = clock()
        if (now.wall <= 0L || now.wall > Long.MAX_VALUE - PLAY_OFFLINE_WINDOW_MS) return
        persist(OfflineWorkProof(PLAY_OWNER, now.wall + PLAY_OFFLINE_WINDOW_MS, now.wall, now.elapsed, now.boot))
    }

    fun permits(): Boolean {
        val current = proof ?: return false
        if (current.owner != PLAY_OWNER) return false
        val now = clock()
        val time = current.trustedTime(now) ?: return false
        val forward = time.coerceAtMost(current.expiresAt)
        if (forward > current.checkpointWall &&
            (current.boot != now.boot || forward >= current.expiresAt || forward - current.checkpointWall >= 60_000L)) {
            persist(current.copy(checkpointWall = forward, checkpointElapsed = now.elapsed, boot = now.boot))
        }
        return current.permits(PLAY_OWNER, now)
    }

    private fun clock() = customClock?.invoke() ?: OfflineWorkClock(System.currentTimeMillis(), SystemClock.elapsedRealtime(), boot)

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
        val alias = KEY_ALIAS
        val key = keys.getKey(alias, null) as? SecretKey ?: run {
            check(create)
            KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, "AndroidKeyStore").apply {
                init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY).build())
            }.generateKey()
        }
        Mac.getInstance("HmacSHA256").apply { init(key) }.doFinal(payload.toByteArray(Charsets.UTF_8))
    }

    private companion object {
        const val KEY_ALIAS = "tarkastus_cloud_play_local_work_v1"
        const val PLAY_OWNER = "5a65f3f7430263ab08e369f3ad7abb13223557efd5fcc236e0ea2b8a1627b5ca1"
        val keyLock = Any()
    }
}

internal const val PLAY_OFFLINE_WINDOW_MS = 7L * 24L * 60L * 60L * 1000L
