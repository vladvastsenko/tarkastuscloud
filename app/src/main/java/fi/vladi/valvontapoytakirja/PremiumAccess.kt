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
    private var revision = 0L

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
    fun canUseDrive(): Boolean = reviewActive || developerPremium() || hasPlayDriveLease()
    fun hasPlayDriveLease(): Boolean =
        permitsDriveWindow(BuildConfig.OFFLINE_PREVIEW, BuildConfig.PREMIUM_CHECKOUT_ENABLED, SystemClock.elapsedRealtime(), onlineUntil)
    fun requireCloud() { check(canUseDrive()) { "Premium required" } }

    // One explicitly authorized transfer may finish on the staging/checksum path even
    // if time elapses or a refresh is temporarily unavailable; definitive revocation stops it.
    @Synchronized fun beginTransfer(): Long { requireCloud(); return revision }
    @Synchronized fun requireTransfer(grant: Long) { check(grant == revision) { "Premium no longer active" } }
}
