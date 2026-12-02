package fi.vladi.valvontapoytakirja

import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.firebase.auth.FirebaseAuth
import fi.vladi.tarkastuspoytakirja.pdf.PdfCreationCounter

// Shared by UMP, banners and PDF interstitials. Fail closed while account status is unknown.
internal fun permitsAdsForAccount(
    preview: Boolean, checkout: Boolean, active: Boolean, guest: Boolean,
    sameAccount: Boolean, developerFree: Boolean?, known: Boolean, ready: Boolean,
    busy: Boolean, error: Boolean, state: SubscriptionState
): Boolean {
    if (preview || checkout || active) return false
    if (guest) return true
    if (!sameAccount) return false
    if (developerFree != null) return developerFree
    return known && ready && !busy && !error &&
        state in setOf(SubscriptionState.FREE, SubscriptionState.EXPIRED,
            SubscriptionState.ON_HOLD, SubscriptionState.PAUSED)
}

internal fun adsAccountEligible(premium: PremiumController, checkout: Boolean): Boolean {
    if (BuildConfig.OFFLINE_PREVIEW || checkout) return false
    val user = FirebaseAuth.getInstance().currentUser
    return permitsAdsForAccount(false, checkout, premium.active, user == null,
        premium.uid == user?.uid,
        if (isDeveloperTestAccount()) !PremiumAccess.developerPremium() else null,
        premium.adsStatusKnown, premium.ready, premium.busy, premium.error, premium.subscriptionState)
}

internal fun pdfAdsAllowed(premium: PremiumController, consent: AdConsentManager?, checkout: Boolean): Boolean =
    adsAccountEligible(premium, checkout) && consent?.canRequestAds == true && !consent.requestInProgress

/** All SDK operations are on the main thread. Loading an ad never triggers its display. */
internal class PdfInterstitialManager(
    private val activity: ComponentActivity,
    private val allowedNow: () -> Boolean
) {
    private var enabled = false
    private var disposed = false
    private var loading = false
    private var showing = false
    private var generation = 0
    private var loaded: InterstitialAd? = null
    private var loadedAt = 0L

    private fun online(): Boolean = try {
        val cm = activity.getSystemService(ConnectivityManager::class.java)
        val capabilities = cm?.getNetworkCapabilities(cm.activeNetwork)
        capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    } catch (_: Exception) { false }

    private fun allowed(): Boolean = !disposed && enabled && allowedNow() &&
        !activity.isFinishing && !activity.isDestroyed

    fun updateAllowed(value: Boolean) {
        if (disposed || enabled == value) return
        enabled = value
        PdfCreationCounter.setAdsAllowed(value)
        if (!value) {
            generation++
            loading = false
            loaded = null
        } else preload()
    }

    private fun preload() {
        if (!allowed() || !online() || loading || showing || loaded != null) return
        loading = true
        val epoch = ++generation
        try {
            MobileAds.initialize(activity) {
                activity.runOnUiThread {
                    if (epoch != generation || !allowed() || !online()) {
                        if (epoch == generation) loading = false
                        return@runOnUiThread
                    }
                    try {
                        InterstitialAd.load(activity, BuildConfig.PDF_INTERSTITIAL_ID,
                            AdRequest.Builder().build(), object : InterstitialAdLoadCallback() {
                                override fun onAdLoaded(ad: InterstitialAd) {
                                    if (epoch != generation) return
                                    loading = false
                                    if (allowed()) {
                                        loaded = ad
                                        loadedAt = SystemClock.elapsedRealtime()
                                    }
                                }
                                override fun onAdFailedToLoad(error: LoadAdError) {
                                    if (epoch == generation) loading = false
                                }
                            })
                    } catch (_: Exception) { if (epoch == generation) loading = false }
                }
            }
        } catch (_: Exception) { loading = false }
    }

    // Only the report-list composable calls this. Never show in an editor or from an SDK callback.
    fun onReportList() {
        val due = PdfCreationCounter.takeOpportunity(activity)
        if (loaded != null && SystemClock.elapsedRealtime() - loadedAt >= 55 * 60 * 1000L) loaded = null
        if (due && allowed() && online() && !showing &&
            activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            val ad = loaded
            if (ad != null) {
                loaded = null
                showing = true
                ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                    override fun onAdDismissedFullScreenContent() { showing = false; preload() }
                    override fun onAdFailedToShowFullScreenContent(error: AdError) { showing = false; preload() }
                }
                try { ad.show(activity) } catch (_: Exception) { showing = false; preload() }
                return
            }
        }
        // No network / consent / loaded ad: skip this opportunity, do not interrupt later.
        preload()
    }

    fun close() {
        disposed = true
        generation++
        loaded = null
        loading = false
        PdfCreationCounter.setAdsAllowed(false)
    }
}

@Composable
internal fun PdfInterstitialReportList(manager: PdfInterstitialManager) {
    val pending by PdfCreationCounter.pending.collectAsState()
    LaunchedEffect(manager, pending) { manager.onReportList() }
}
