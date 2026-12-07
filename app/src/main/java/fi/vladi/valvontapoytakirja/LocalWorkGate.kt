package fi.vladi.valvontapoytakirja

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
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
import kotlinx.coroutines.delay

internal fun hasValidatedWorkConnection(context: Context): Boolean = runCatching {
    val manager = context.getSystemService(ConnectivityManager::class.java)
    val caps = manager?.getNetworkCapabilities(manager.activeNetwork)
    caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true &&
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}.getOrDefault(false)

internal class LocalWorkGate(private val context: Context, private val premium: PremiumController) {
    private val internet = ValidatedWorkConnection()
    var allowed by mutableStateOf(refreshAllowed())
        private set

    private fun refreshAllowed(): Boolean =
        internet.permits(hasValidatedWorkConnection(context), SystemClock.elapsedRealtime()) || premium.localWorkEntitled()

    fun refresh() { allowed = refreshAllowed() }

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
internal fun rememberLocalWorkGate(premium: PremiumController): LocalWorkGate {
    val context = LocalContext.current
    val gate = remember(context, premium) { LocalWorkGate(context, premium) }
    LaunchedEffect(gate) {
        while (true) {
            gate.refresh()
            delay(1_000L)
        }
    }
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
            TextButton(onClick = {
                runCatching { context.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS)) }
            }) { Text(words.connection) }
        },
        confirmButton = { TextButton(onClick = { showPremium = false }) { Text(stringResource(R.string.back)) } }
    )
}
