package fi.vladi.tarkastuspoytakirja.pdf

import android.os.SystemClock

/**
 * Tracks completed saves while Free interstitials are eligible. No persisted ad
 * opportunity and no late show when an editor or preview remains open.
 */
object PdfCreationCounter {
    private const val ACTIONS = 2
    private const val MAX_WAIT_MS = 60_000L
    private var completedActions = 0
    private var armedAt: Long? = null
    private var adsAllowed = false

    @Synchronized
    fun setAdsAllowed(allowed: Boolean) {
        adsAllowed = allowed
        if (!allowed) {
            armedAt = null
            completedActions = 0
        }
    }

    /** Called exactly once after a successful archive save, not after rendering. */
    @Synchronized
    fun recordSuccess() {
        if (!adsAllowed) return
        if (++completedActions >= ACTIONS) {
            completedActions = 0
            armedAt = SystemClock.elapsedRealtime()
        }
    }

    @Synchronized
    fun takeOpportunity(): Boolean {
        val candidate = armedAt ?: return false
        armedAt = null
        completedActions = 0
        return adsAllowed && SystemClock.elapsedRealtime() - candidate in 0L..MAX_WAIT_MS
    }
}
