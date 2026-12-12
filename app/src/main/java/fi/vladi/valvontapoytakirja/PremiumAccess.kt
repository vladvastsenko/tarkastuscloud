package fi.vladi.valvontapoytakirja

import android.os.SystemClock

internal fun permitsDeveloperTest(debug: Boolean, privateBuild: Boolean, preview: Boolean, checkout: Boolean): Boolean =
    debug && privateBuild && !preview && !checkout

internal fun isDeveloperTestAccount(): Boolean = permitsDeveloperTest(BuildConfig.DEBUG, BuildConfig.CLOUD_DEVELOPER_TEST,
    BuildConfig.OFFLINE_PREVIEW, BuildConfig.PREMIUM_CHECKOUT_ENABLED)

internal fun permitsDriveWindow(preview: Boolean, checkout: Boolean, elapsedNow: Long, deadline: Long): Boolean =
    !preview && checkout && elapsedNow >= 0L && elapsedNow < deadline

internal object PremiumAccess {
    @Volatile private var onlineUntil = 0L
    @Volatile private var developerFree = false
    fun setDeveloperFree(free: Boolean) { if (isDeveloperTestAccount()) developerFree = free }
    fun developerPremium(): Boolean = isDeveloperTestAccount() && !developerFree
    fun clear() { onlineUntil = 0L }
    fun acceptOnlineCheck() { onlineUntil = SystemClock.elapsedRealtime() + 120_000L }
    fun canUseDrive(): Boolean = developerPremium() ||
        permitsDriveWindow(BuildConfig.OFFLINE_PREVIEW, BuildConfig.PREMIUM_CHECKOUT_ENABLED, SystemClock.elapsedRealtime(), onlineUntil)
    fun requireCloud() { check(canUseDrive()) { "Premium required" } }
}
