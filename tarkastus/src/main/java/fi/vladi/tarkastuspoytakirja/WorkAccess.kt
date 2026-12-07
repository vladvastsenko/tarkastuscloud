package fi.vladi.tarkastuspoytakirja

import androidx.compose.runtime.staticCompositionLocalOf

/** Installed app supplies validated connectivity/verified Premium. The library's own preview
 * and standalone component tests retain their existing behavior without a host gate. */
val LocalRequestWork = staticCompositionLocalOf<() -> Boolean> { { true } }
val LocalWorkAvailable = staticCompositionLocalOf { true }

/** A debounced field may commit its already accepted edit just after connectivity changes. */
object AcceptedLocalEdit {
    private val current = ThreadLocal<Boolean>()
    fun completing(): Boolean = current.get() == true
    internal fun complete(action: () -> Unit) {
        val previous = current.get()
        current.set(true)
        try { action() } finally { if (previous == null) current.remove() else current.set(previous) }
    }
}
