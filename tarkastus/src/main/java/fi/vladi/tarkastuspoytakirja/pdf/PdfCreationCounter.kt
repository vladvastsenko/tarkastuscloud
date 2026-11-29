package fi.vladi.tarkastuspoytakirja.pdf

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * One installation-wide counter shared by all PDF generators, including previews.
 * Persist only successful creations. An ad opportunity is deliberately session-only:
 * skipped opportunities never become advertising debt after a restart.
 */
object PdfCreationCounter {
    private const val PREFS = "pdf_creation_counter"
    private const val KEY = "successful_pdfs"
    private val opportunity = MutableStateFlow(false)
    val pending: StateFlow<Boolean> = opportunity
    private var adsAllowed = false

    @Synchronized
    fun setAdsAllowed(allowed: Boolean) {
        adsAllowed = allowed
        if (!allowed) opportunity.value = false
    }

    @Synchronized
    fun recordSuccess(context: Context) {
        // A storage error must not turn a successfully generated PDF into a failed export.
        try {
            val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val previous = prefs.getLong(KEY, 0L).coerceAtLeast(0L)
            val next = if (previous == Long.MAX_VALUE) 1L else previous + 1L
            if (!prefs.edit().putLong(KEY, next).commit()) {
                Log.w("PdfCreationCounter", "Could not persist PDF count")
                return
            }
            if (next % 5L == 0L && adsAllowed) opportunity.value = true
        } catch (error: Exception) {
            Log.w("PdfCreationCounter", "Could not record PDF creation", error)
        }
    }

    @Synchronized
    fun takeOpportunity(): Boolean {
        val due = opportunity.value
        opportunity.value = false
        return due && adsAllowed
    }
}
