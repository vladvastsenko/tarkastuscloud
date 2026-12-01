package fi.vladi.tarkastuspoytakirja.pdf

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * One installation-wide counter shared by all successful PDF archive saves.
 * Previews are excluded. The v2 key intentionally starts a new cycle because
 * the legacy count included previews and used a shorter advertising interval.
 * A pending opportunity is session-only and never accumulates advertising debt.
 */
object PdfCreationCounter {
    private const val PREFS = "pdf_creation_counter"
    internal const val KEY = "saved_pdfs_since_ad_v2"
    private const val INTERVAL = 20L
    private val opportunity = MutableStateFlow(false)
    val pending: StateFlow<Boolean> = opportunity
    private var adsAllowed = false

    @Synchronized
    fun setAdsAllowed(allowed: Boolean) {
        adsAllowed = allowed
        if (!allowed) opportunity.value = false
    }

    /** Called exactly once after a successful archive save, not after rendering. */
    @Synchronized
    fun recordSuccess(context: Context) {
        try {
            val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val previous = prefs.getLong(KEY, 0L).coerceIn(0L, INTERVAL - 1L)
            val next = previous + 1L
            val due = next >= INTERVAL
            if (!prefs.edit().putLong(KEY, if (due) 0L else next).commit()) {
                Log.w("PdfCreationCounter", "Could not persist PDF save count")
                return
            }
            if (due && adsAllowed) opportunity.value = true
        } catch (error: Exception) {
            Log.w("PdfCreationCounter", "Could not record PDF save", error)
        }
    }

    /** Reset at consumption too: a late show must not shorten the next interval. */
    @Synchronized
    fun takeOpportunity(context: Context): Boolean {
        val due = opportunity.value
        opportunity.value = false
        if (!due || !adsAllowed) return false
        return try {
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putLong(KEY, 0L).commit()
        } catch (error: Exception) {
            Log.w("PdfCreationCounter", "Could not reset advertising interval", error)
            false
        }
    }
}
