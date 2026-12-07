package fi.vladi.valvontapoytakirja

import android.content.Context
import android.os.SystemClock
import android.widget.Toast
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.delay

/** The local no-account trial is deliberately not consulted here. Only a verified
 * Firebase account + authoritative reply can enable Cloud sync. */
internal class TrialCloudController(private val context: Context) {
    private val cache = OfflineWorkStore(context, "cloud_trial_local_work")
    private val offers = context.getSharedPreferences("cloud_server_trial_upsell", Context.MODE_PRIVATE)
    private var uid: String? = null
    private var live: VerifiedTrial? = null
    private var deadline = 0L
    private var generation = 0
    var cloudActive by mutableStateOf(false)
        private set
    var localActive by mutableStateOf(false)
        private set
    var expiryOffer by mutableStateOf(false)
        private set
    var busy by mutableStateOf(false)
        private set

    fun accountChanged(newUid: String?) {
        if (newUid == uid) return
        if (uid != null) cache.clear()
        generation++
        busy = false
        uid = newUid
        live = null
        deadline = 0
        PremiumAccess.clearTrial()
        tick()
        refresh()
    }

    private fun currentAccount(): String? {
        if (!BuildConfig.PREMIUM_TRIAL_SERVER_ENABLED || BuildConfig.OFFLINE_PREVIEW || isDeveloperTestAccount()) return null
        return FirebaseAuth.getInstance().currentUser?.uid?.takeIf { it == uid }
    }

    private fun currentCloud(account: String?): Boolean =
        permitsVerifiedTrialLease(live, account, System.currentTimeMillis(), SystemClock.elapsedRealtime(), deadline)

    fun localNow(): Boolean {
        val account = currentAccount() ?: return false
        return currentCloud(account) || cache.permits(account)
    }

    fun tick() {
        cloudActive = currentCloud(currentAccount())
        localActive = localNow()
        val accountHash = currentAccount()?.let(::premiumAccountHash)
        expiryOffer = accountHash != null && !localActive && !offers.getBoolean("dismissed_"+accountHash,false) &&
            (offers.getLong("expires_"+accountHash, Long.MAX_VALUE) <= System.currentTimeMillis())
    }

    fun dismissOffer() {
        val accountHash = currentAccount()?.let(::premiumAccountHash) ?: return
        offers.edit().putBoolean("dismissed_"+accountHash,true).apply()
        expiryOffer = false
    }

    fun refresh() { request("status", null) }

    fun start(localTrialEndsAt: Long) { request("start", localTrialEndsAt) }

    private fun request(action: String, localTrialEndsAt: Long?) {
        val account = currentAccount() ?: return
        if (busy) return
        if (!hasValidatedWorkConnection(context)) {
            if (action == "start") Toast.makeText(context, offlineWorkWords(fi.vladi.tarkastuspoytakirja.AppLanguage.selected(context)).title,
                Toast.LENGTH_SHORT).show()
            return
        }
        val checkedAt = SystemClock.elapsedRealtime()
        val epoch = generation
        busy = true
        val args = mutableMapOf<String, Any>("trialAction" to action)
        localTrialEndsAt?.let { args["localTrialEndsAt"] = it }
        FirebaseFunctions.getInstance("europe-west1").getHttpsCallable("verifyPremium").call(args)
            .addOnCompleteListener { task ->
                if (epoch != generation || account != currentAccount()) return@addOnCompleteListener
                busy = false
                if (task.isSuccessful) {
                    val data = task.result.data as? Map<*, *>
                    val verified = readVerifiedTrial(account, data, System.currentTimeMillis())
                    if (verified != null) {
                        live = verified
                        deadline = checkedAt + (verified.expiresAt - verified.verifiedAt).coerceIn(0L, 300_000L)
                        cache.updateTrial(verified, checkedAt)
                        offers.edit().putLong("expires_"+premiumAccountHash(account),verified.offlineExpiresAt).apply()
                        PremiumAccess.updateTrial(live, deadline)
                    } else if (data?.get("source") == "trial" && data["uid"] == account && data["eligible"] == false) {
                        if (data["used"] == true) offers.edit().putLong("expires_"+premiumAccountHash(account),System.currentTimeMillis()).apply()
                        cache.clear()
                        live = null
                        PremiumAccess.clearTrial()
                    }
                    tick()
                }
                if (action == "start" && !cloudActive) Toast.makeText(context, context.getString(R.string.auth_failed), Toast.LENGTH_LONG).show()
            }
    }

    fun dispose() { generation++; busy = false; PremiumAccess.clearTrial() }
}

@Composable
internal fun rememberTrialCloudController(): TrialCloudController {
    val context = LocalContext.current
    val trial = remember(context) { TrialCloudController(context.applicationContext) }
    if (!BuildConfig.OFFLINE_PREVIEW && BuildConfig.PREMIUM_TRIAL_SERVER_ENABLED) {
        DisposableEffect(trial) {
            val auth = FirebaseAuth.getInstance()
            val listener = FirebaseAuth.AuthStateListener { trial.accountChanged(it.currentUser?.uid) }
            auth.addAuthStateListener(listener)
            onDispose { auth.removeAuthStateListener(listener); trial.dispose() }
        }
        LaunchedEffect(trial) {
            while (true) { trial.tick(); delay(1_000L) }
        }
        LaunchedEffect(trial) {
            while (true) { trial.refresh(); delay(60_000L) }
        }
    }
    return trial
}
