package fi.vladi.valvontapoytakirja

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import fi.vladi.tarkastuspoytakirja.AppLanguage
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner

internal fun hasValidatedWorkConnection(context: Context): Boolean = runCatching {
    val manager = context.getSystemService(ConnectivityManager::class.java)
    val caps = manager?.getNetworkCapabilities(manager.activeNetwork)
    caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true &&
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}.getOrDefault(false)

internal class LocalWorkGate(private val context: Context, private val premium: PremiumController,
    private val trialLocalWorkNow: () -> Boolean) {
    private val internet = ValidatedWorkConnection()
    private val manager = context.getSystemService(ConnectivityManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private var started = false
    private var registered = false
    private val expireGrace = Runnable { refresh() }
    private val networkChange = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) { if (started) refresh() }
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) { if (started) refresh() }
        override fun onLost(network: Network) { if (started) refresh() }
    }
    var validated by mutableStateOf(hasValidatedWorkConnection(context))
        private set
    var allowed by mutableStateOf(permitsTrialLocalWork(internet.permits(validated, SystemClock.elapsedRealtime()), premium.localWorkEntitled(), trialLocalWorkNow(), false))
        private set

    fun start() {
        if (started) return
        started = true
        registered = manager != null && runCatching { manager.registerDefaultNetworkCallback(networkChange, main) }.isSuccess
        refresh()
    }

    fun stop() {
        if (registered) runCatching { manager?.unregisterNetworkCallback(networkChange) }
        registered = false
        started = false
        main.removeCallbacks(expireGrace)
        internet.reset()
    }

    fun refresh() {
        validated = hasValidatedWorkConnection(context)
        val now = SystemClock.elapsedRealtime()
        allowed = permitsTrialLocalWork(internet.permits(validated, now), premium.localWorkEntitled(), trialLocalWorkNow(), false)
        main.removeCallbacks(expireGrace)
        if (started) internet.graceRemaining(now)?.let { main.postDelayed(expireGrace, it) }
    }

    fun request(): Boolean {
        if (fi.vladi.tarkastuspoytakirja.AcceptedLocalEdit.completing()) return true
        refresh()
        if (!allowed) {
            Toast.makeText(context, offlineWorkWords(AppLanguage.selected(context)).title, Toast.LENGTH_SHORT).show()
        }
        return allowed
    }
}

@Composable
internal fun rememberLocalWorkGate(premium: PremiumController, trial: PremiumTrial, cloudTrial: TrialCloudController): LocalWorkGate {
    val context = LocalContext.current
    val gate = remember(context, premium, trial, cloudTrial) { LocalWorkGate(context, premium) {
        !isDeveloperTestAccount() && (trial.activeNow() || cloudTrial.localNow())
    } }
    DisposableEffect(context, gate) {
        val lifecycle = (context as? LifecycleOwner)?.lifecycle
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> gate.start()
                Lifecycle.Event.ON_STOP -> gate.stop()
                else -> Unit
            }
        }
        if (lifecycle == null) gate.start() else lifecycle.addObserver(observer)
        onDispose {
            lifecycle?.removeObserver(observer)
            gate.stop()
        }
    }
    // PremiumController already observes account/lease changes and checks its expiry.
    LaunchedEffect(gate, premium.offlineActive, premium.active, premium.uid, trial.status.active, cloudTrial.localActive) { gate.refresh() }
    return gate
}

@Composable
internal fun OfflineWorkNotice(retry: () -> Unit) {
    val context = LocalContext.current
    val words = offlineWorkWords(AppLanguage.selected(context))
    var showPremium by remember { mutableStateOf(false) }
    Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
            Text(words.title, style = MaterialTheme.typography.titleSmall)
            Text(words.note, style = MaterialTheme.typography.bodySmall)
            Row(Modifier.fillMaxWidth()) {
                TextButton(onClick = retry, modifier = Modifier.weight(1f)) { Text(words.retry) }
                TextButton(onClick = { showPremium = true }, modifier = Modifier.weight(1f)) { Text(words.learn) }
            }
        }
    }
    if (showPremium) AlertDialog(
        onDismissRequest = { showPremium = false },
        title = { Text("Premium") },
        text = { Text(words.benefit) },
        dismissButton = {
            Column {
                TextButton(onClick = {
                    runCatching { context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS)) }
                }) { Text(words.connection) }
                TextButton(onClick = {
                    val url = Uri.Builder().scheme("https").authority("play.google.com")
                        .appendPath("store").appendPath("account").appendPath("subscriptions")
                        .appendQueryParameter("sku", PREMIUM_PRODUCT)
                        .appendQueryParameter("package", context.packageName).build()
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url)) }
                }) { Text(stringResource(R.string.subscription_manage)) }
            }
        },
        confirmButton = { TextButton(onClick = { showPremium = false }) { Text(stringResource(R.string.back)) } }
    )
}
