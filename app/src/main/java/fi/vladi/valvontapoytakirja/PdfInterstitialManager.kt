package fi.vladi.valvontapoytakirja

import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import fi.vladi.tarkastuspoytakirja.pdf.PdfCreationCounter

// Shared by UMP, banners and PDF interstitials. Fail closed while account status is unknown.
internal fun permitsCloudAds(preview: Boolean, paidOrCached: Boolean, known: Boolean, state: SubscriptionState): Boolean =
    !preview && !paidOrCached && known && state in setOf(SubscriptionState.FREE, SubscriptionState.EXPIRED, SubscriptionState.ON_HOLD, SubscriptionState.PAUSED)

internal fun pdfAdsAllowed(premium: PremiumController, consent: AdConsentManager?): Boolean =
    permitsCloudAds(BuildConfig.OFFLINE_PREVIEW, premium.active || premium.offlineActive, premium.adsStatusKnown,
        premium.subscriptionState) && consent?.canRequestAds == true && !consent.requestInProgress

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
        val due = PdfCreationCounter.takeOpportunity()
        if (loaded != null && SystemClock.elapsedRealtime() - loadedAt >= 55 * 60 * 1000L) loaded = null
        if (due && allowed() && online() && !showing && activity.hasWindowFocus() &&
            activity.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            val ad = loaded
            val reservation = ad?.let { BalancedInterstitialRate.reserve(activity) }
            if (ad != null && reservation != null) {
                loaded = null
                showing = true
                fun finish() {
                    BalancedInterstitialRate.release(reservation)
                    showing = false
                    preload()
                }
                try {
                    ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                        override fun onAdShowedFullScreenContent() {
                            BalancedInterstitialRate.displayed(activity, reservation)
                        }
                        override fun onAdDismissedFullScreenContent() = finish()
                        override fun onAdFailedToShowFullScreenContent(error: AdError) = finish()
                    }
                    ad.show(activity)
                } catch (_: Exception) { finish() }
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
    // Only on entry to the list, never on a background PDF callback or an ad load.
    LaunchedEffect(manager) { manager.onReportList() }
}
