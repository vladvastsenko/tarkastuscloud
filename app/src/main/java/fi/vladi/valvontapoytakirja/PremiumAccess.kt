package fi.vladi.valvontapoytakirja

import android.os.SystemClock

internal fun permitsDeveloperTest(debug: Boolean, privateBuild: Boolean, preview: Boolean, checkout: Boolean): Boolean =
    debug && privateBuild && !preview && !checkout

internal fun isDeveloperTestAccount(): Boolean = permitsDeveloperTest(BuildConfig.DEBUG, BuildConfig.CLOUD_DEVELOPER_TEST,
    BuildConfig.OFFLINE_PREVIEW, BuildConfig.PREMIUM_CHECKOUT_ENABLED)

internal fun permitsDriveWindow(preview: Boolean, checkout: Boolean, elapsedNow: Long, deadline: Long): Boolean =
    !preview && checkout && elapsedNow >= 0L && elapsedNow < deadline

internal const val CLOUD_DRIVE_LEASE_MS = 10L * 60L * 1000L

internal object PremiumAccess {
    @Volatile private var onlineUntil = 0L
    @Volatile private var developerFree = false
    @Volatile private var reviewActive = false
    @Volatile private var localTrial: PremiumTrial? = null
    private var revision = 0L

    @Synchronized fun attachTrial(trial: PremiumTrial) {
        if (!isDeveloperTestAccount()) localTrial = trial
    }

    @Synchronized fun detachTrial(trial: PremiumTrial) {
        if (localTrial === trial) localTrial = null
    }

    fun localTrialActive(): Boolean = localTrial?.activeNow() == true
    private fun persistentDriveAccess(): Boolean = reviewActive || developerPremium() || hasPlayDriveLease()

    @Synchronized fun setDeveloperFree(free: Boolean) {
        if (isDeveloperTestAccount() && free != developerFree) {
            developerFree = free
            revision++
        }
    }
    @Synchronized fun setReviewActive(active: Boolean) {
        val granted = active && reviewAccessEnabled()
        if (granted != reviewActive) {
            reviewActive = granted
            revision++
        }
    }
    fun developerPremium(): Boolean = isDeveloperTestAccount() && !developerFree
    fun clear() { onlineUntil = 0L }
    @Synchronized fun revoke() { clear(); if (!reviewActive) revision++ }
    fun acceptOnlineCheck() { onlineUntil = SystemClock.elapsedRealtime() + CLOUD_DRIVE_LEASE_MS }
    fun canUseDrive(): Boolean = persistentDriveAccess() || localTrialActive()
    fun hasPlayDriveLease(): Boolean =
        permitsDriveWindow(BuildConfig.OFFLINE_PREVIEW, BuildConfig.PREMIUM_CHECKOUT_ENABLED, SystemClock.elapsedRealtime(), onlineUntil)
    fun requireCloud() { check(canUseDrive()) { "Premium required" } }

    // One explicitly authorized transfer may finish on the staging/checksum path even
    // if time elapses or a refresh is temporarily unavailable; definitive revocation stops it.
    data class TransferGrant(val revision: Long, val trial: PremiumTrial?)

    @Synchronized fun beginTransfer(): TransferGrant {
        if (persistentDriveAccess()) return TransferGrant(revision, null)
        val trial = localTrial?.takeIf { it.activeNow() } ?: error("Premium required")
        return TransferGrant(revision, trial)
    }

    @Synchronized fun requireTransfer(grant: TransferGrant) {
        // A negative Play response must not revoke a separate valid installation trial.
        // Trial-only transfers may not commit a backup/restore after expiry.
        val authorized = if (grant.trial == null) grant.revision == revision
            else localTrial === grant.trial && grant.trial.activeNow()
        check(authorized) { "Premium no longer active" }
    }
}
