package fi.vladi.valvontapoytakirja

import fi.vladi.tarkastuspoytakirja.SuiteOutlinedButton as OutlinedButton
import fi.vladi.tarkastuspoytakirja.SuiteButton as Button
import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

/**
 * Optional device-local lock independent of Play Billing.
 * BiometricPrompt does not store biometric data.
 */
internal object BiometricLock {
    private const val PREFS = "tarkastus_biometric"
    private const val AUTHENTICATORS = BiometricManager.Authenticators.BIOMETRIC_STRONG

    private const val ENABLED = "device_lock_enabled"
    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    fun enabled(context: Context): Boolean {
        val storage = prefs(context)
        if (storage.contains(ENABLED)) return storage.getBoolean(ENABLED, false)
        // Do not accidentally disable a lock already enabled in the retired account flow.
        val existingLock = storage.all.any { (key, value) -> key.endsWith("_enabled") && value == true }
        return existingLock
    }
    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(ENABLED, enabled).commit()
    }
    fun available(context: Context) =
        BiometricManager.from(context).canAuthenticate(AUTHENTICATORS) ==
            BiometricManager.BIOMETRIC_SUCCESS

    fun prompt(context: Context, onSuccess: () -> Unit, onFailure: () -> Unit) {
        val activity = context as? androidx.fragment.app.FragmentActivity
        if (activity == null || !available(context)) {
            onFailure()
            return
        }
        val prompt = BiometricPrompt(activity, ContextCompat.getMainExecutor(context),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onFailure()
                }
            })
        prompt.authenticate(BiometricPrompt.PromptInfo.Builder()
            .setTitle(context.getString(R.string.app_name))
            .setSubtitle(context.getString(R.string.bio_verify))
            .setNegativeButtonText(context.getString(R.string.bio_cancel))
            .setAllowedAuthenticators(AUTHENTICATORS)
            .build())
    }
}

@Composable
internal fun BiometricSettingsControl() {
    val context = LocalContext.current
    var enabled by remember(context) { mutableStateOf(BiometricLock.enabled(context)) }
    var status by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(androidx.compose.ui.res.stringResource(R.string.bio_title))
        Text(androidx.compose.ui.res.stringResource(R.string.bio_description))
        androidx.compose.foundation.layout.Row(modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween) {
            Text(if (enabled) context.getString(R.string.bio_enabled) else context.getString(R.string.bio_disabled))
            Switch(checked = enabled, onCheckedChange = { requested ->
                if (!requested) {
                    BiometricLock.setEnabled(context, false)
                    enabled = false
                    status = ""
                } else if (!BiometricLock.available(context)) {
                    status = context.getString(R.string.bio_unavailable)
                } else {
                    BiometricLock.prompt(context, {
                        BiometricLock.setEnabled(context, true)
                        enabled = true
                        status = ""
                    }, { status = context.getString(R.string.bio_not_confirmed) })
                }
            })
        }
        if (status.isNotEmpty()) Text(status)
    }
}

@Composable
internal fun BiometricSessionGate(onUnlocked: @Composable () -> Unit) {
    val context = LocalContext.current
    var unlocked by remember(context) { mutableStateOf(!BiometricLock.enabled(context)) }
    var error by remember(context) { mutableStateOf("") }
    fun unlock() {
        if (BiometricLock.available(context)) BiometricLock.prompt(context, {
            unlocked = true
            error = ""
        }, { error = context.getString(R.string.bio_cancelled) })
        else error = context.getString(R.string.bio_unavailable)
    }
    LaunchedEffect(context) { if (!unlocked) unlock() }
    if (unlocked) onUnlocked()
    else Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(context.getString(R.string.bio_title))
        if (error.isNotEmpty()) Text(error)
        Button(onClick = ::unlock) { Text(context.getString(R.string.bio_unlock)) }
    }
}
