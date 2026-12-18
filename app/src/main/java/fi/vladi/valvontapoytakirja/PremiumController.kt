package fi.vladi.valvontapoytakirja

import android.app.Activity
import android.content.Context
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.android.billingclient.api.*
import kotlinx.coroutines.delay
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec

internal fun validPlaySignature(publicKey: String, data: String, signature: String): Boolean = runCatching {
    val decoder = java.util.Base64.getDecoder()
    val key = KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(decoder.decode(publicKey)))
    Signature.getInstance("SHA1withRSA").apply { initVerify(key); update(data.toByteArray(Charsets.UTF_8)) }
        .verify(decoder.decode(signature))
}.getOrDefault(false)

internal class PremiumController(private val app: Context, private val offlineWork: OfflineWorkStore) {
    private val reviewStore = ReviewAccessStore(app)
    val reviewAvailable: Boolean get() = reviewAccessEnabled()
    var reviewActive by mutableStateOf(reviewStore.active())
        private set
    private var playActive by mutableStateOf(PremiumAccess.developerPremium())
    private var playOfflineActive by mutableStateOf(BuildConfig.PREMIUM_CHECKOUT_ENABLED && offlineWork.permits())
    private var playAdsStatusKnown by mutableStateOf(!BuildConfig.PREMIUM_CHECKOUT_ENABLED)
    val paidActive: Boolean get() = !BuildConfig.DEBUG && BuildConfig.PREMIUM_CHECKOUT_ENABLED &&
        (playActive || playOfflineActive)
    val active: Boolean get() = reviewActive || playActive
    val offlineActive: Boolean get() = reviewActive || playOfflineActive
    val adsStatusKnown: Boolean get() = reviewActive || playAdsStatusKnown

    init { PremiumAccess.setReviewActive(reviewActive) }

    fun activateReview(code: String): Boolean {
        if (!reviewStore.activate(code)) return false
        PremiumAccess.setReviewActive(true)
        reviewActive = true
        return true
    }

    fun deactivateReview(): Boolean {
        if (!reviewStore.deactivate()) return false
        PremiumAccess.setReviewActive(false)
        reviewActive = false
        tick()
        refresh()
        return true
    }
    var error by mutableStateOf(false)
        private set
    var subscriptionState by mutableStateOf(if (playActive) SubscriptionState.ACTIVE else SubscriptionState.FREE)
        private set
    var simulatedState by mutableStateOf(SubscriptionState.FREE)
        private set
    var busy by mutableStateOf(false)
        private set
    var ready by mutableStateOf(false)
        private set
    var details by mutableStateOf<ProductDetails?>(null)
        private set
    var offer by mutableStateOf<ProductDetails.SubscriptionOfferDetails?>(null)
        private set
    private var billing: PremiumBilling? = null
    private var disposed = false
    private var refreshAgain = false
    private var connecting = false

    fun simulate(state: SubscriptionState) {
        if (!BuildConfig.DEBUG || !BuildConfig.OFFLINE_PREVIEW) return
        simulatedState = state
        subscriptionState = state
        playActive = state in setOf(SubscriptionState.ACTIVE, SubscriptionState.CANCELLED, SubscriptionState.GRACE_PERIOD)
    }

    fun setDeveloperFree(free: Boolean) {
        if (!isDeveloperTestAccount()) return
        PremiumAccess.setDeveloperFree(free)
        tick()
    }

    fun localWorkEntitled(): Boolean = if (reviewActive) true else if (isDeveloperTestAccount()) PremiumAccess.developerPremium()
        else if (BuildConfig.OFFLINE_PREVIEW) active else BuildConfig.PREMIUM_CHECKOUT_ENABLED && offlineWork.permits()

    fun tick() {
        if (isDeveloperTestAccount()) {
            playActive = PremiumAccess.developerPremium()
            playAdsStatusKnown = true
            subscriptionState = if (playActive) SubscriptionState.ACTIVE else SubscriptionState.FREE
        } else if (BuildConfig.PREMIUM_CHECKOUT_ENABLED) {
            playOfflineActive = offlineWork.permits()
            if (!playOfflineActive || !hasValidatedWorkConnection(app) || !PremiumAccess.hasPlayDriveLease()) {
                playActive = false
                PremiumAccess.clear()
            }
        }
    }

    fun start() {
        tick()
        if (!BuildConfig.PREMIUM_CHECKOUT_ENABLED || billing != null) return
        billing = PremiumBilling(app) { result, _ ->
            if (!disposed) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK ||
                    result.responseCode == BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED) refresh()
                else error = result.responseCode != BillingClient.BillingResponseCode.USER_CANCELED
            }
        }
        refresh()
    }

    fun refresh() {
        tick()
        val client = billing ?: return
        if (disposed || !hasValidatedWorkConnection(app)) return
        if (!ready) {
            if (connecting) return
            connecting = true
            client.connect {
                if (disposed) return@connect
                connecting = false
                ready = it.responseCode == BillingClient.BillingResponseCode.OK
                error = !ready
                if (ready) refresh()
            }
            return
        }
        if (busy) { refreshAgain = true; return }
        busy = true
        error = false
        client.queryOffer { result, details, offer ->
            if (!disposed && result.responseCode == BillingClient.BillingResponseCode.OK) {
                this.details = details
                this.offer = offer
            }
        }
        client.queryPurchases { result, purchases ->
            if (disposed) return@queryPurchases
            if (result.responseCode != BillingClient.BillingResponseCode.OK || !hasValidatedWorkConnection(app)) {
                liveUnavailable()
                finishRefresh()
                return@queryPurchases
            }
            val valid = purchases.filter { purchase ->
                PREMIUM_PRODUCT in purchase.products && purchase.purchaseToken.isNotBlank() &&
                    validPlaySignature(BuildConfig.CLOUD_PLAY_LICENSE_KEY, purchase.originalJson, purchase.signature)
            }
            val purchased = valid.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED && !it.isSuspended }
            val acknowledged = purchased.firstOrNull { it.isAcknowledged }
            val unacknowledged = purchased.firstOrNull()
            when {
                acknowledged != null -> {
                    acceptActive()
                    finishRefresh()
                }
                unacknowledged != null -> client.acknowledge(unacknowledged) {
                    if (disposed) return@acknowledge
                    if (it.responseCode == BillingClient.BillingResponseCode.OK && hasValidatedWorkConnection(app)) acceptActive()
                    else liveUnavailable()
                    finishRefresh()
                }
                purchases.isNotEmpty() && valid.size != purchases.size -> {
                    // A completed, invalid result never extends or preserves a paid receipt.
                    deny(SubscriptionState.UNKNOWN, showAds = false)
                    error = true
                    finishRefresh()
                }
                else -> {
                    val pending = valid.any { it.purchaseState == Purchase.PurchaseState.PENDING }
                    val suspended = valid.any { it.isSuspended }
                    deny(if (pending) SubscriptionState.PENDING else if(suspended) SubscriptionState.ON_HOLD else SubscriptionState.FREE, !pending)
                    finishRefresh()
                }
            }
        }
    }

    private fun acceptActive() {
        offlineWork.acceptActivePlayCheck()
        playOfflineActive = offlineWork.permits()
        playActive = true
        playAdsStatusKnown = true
        subscriptionState = SubscriptionState.ACTIVE
        PremiumAccess.acceptOnlineCheck()
    }

    private fun deny(state: SubscriptionState, showAds: Boolean) {
        offlineWork.clear()
        playOfflineActive = false
        playActive = false
        playAdsStatusKnown = showAds
        subscriptionState = state
        PremiumAccess.revoke()
    }

    private fun liveUnavailable() {
        playActive = false
        playAdsStatusKnown = false
        subscriptionState = SubscriptionState.UNKNOWN
        PremiumAccess.clear()
        error = true
    }

    private fun finishRefresh() {
        busy = false
        if (refreshAgain) {
            refreshAgain = false
            refresh()
        }
    }

    fun buy(activity: Activity) {
        if (!BuildConfig.PREMIUM_CHECKOUT_ENABLED || active || busy || !ready ||
            subscriptionState == SubscriptionState.PENDING || !hasValidatedWorkConnection(app)) return
        val d = details ?: return
        val o = offer ?: return
        val result = billing?.launchPurchase(activity,d,o)?.responseCode
        if (result == BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED) refresh()
        else error = result != BillingClient.BillingResponseCode.OK && result != BillingClient.BillingResponseCode.USER_CANCELED
    }

    fun close() { disposed = true; PremiumAccess.setReviewActive(false); PremiumAccess.clear(); billing?.close(); billing = null }
}

@Composable
internal fun rememberPremiumController(): PremiumController {
    val context = LocalContext.current
    val controller = remember(context) { PremiumController(context.applicationContext, OfflineWorkStore(context)) }
    DisposableEffect(context, controller) {
        controller.start()
        val lifecycle = (context as? LifecycleOwner)?.lifecycle
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) controller.refresh() }
        lifecycle?.addObserver(observer)
        onDispose { lifecycle?.removeObserver(observer); controller.close() }
    }
    LaunchedEffect(controller) { while (true) { delay(1000); controller.tick() } }
    LaunchedEffect(controller) { while (true) { delay(60_000); controller.refresh() } }
    return controller
}
