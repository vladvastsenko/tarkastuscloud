package fi.vladi.valvontapoytakirja

import fi.vladi.tarkastuspoytakirja.SuiteButton as Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource

@Composable
internal fun PremiumTrialOffer(onBuy: () -> Unit, onFree: () -> Unit, purchaseAvailable: Boolean) {
    AlertDialog(
        onDismissRequest = onFree,
        title = { Text(stringResource(R.string.trial_expired)) },
        text = { Text(stringResource(R.string.trial_end_explanation)) },
        confirmButton = {
            Button(onClick = onBuy, enabled = purchaseAvailable) { Text(stringResource(R.string.trial_buy)) }
        },
        dismissButton = { TextButton(onClick = onFree) { Text(stringResource(R.string.trial_continue_free)) } }
    )
}
