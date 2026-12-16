package fi.vladi.valvontapoytakirja.cloud

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import fi.vladi.tarkastuspoytakirja.ReportGroupPicker
import fi.vladi.tarkastuspoytakirja.model.ReportCollection
import fi.vladi.tarkastuspoytakirja.model.ReportCollection.SiteKey
import fi.vladi.valvontapoytakirja.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun ScopedBackupDialog(onDismiss: () -> Unit, onSave: (SiteKey) -> Unit) {
    val context = LocalContext.current
    val groups by produceState<Map<SiteKey, List<fi.vladi.tarkastuspoytakirja.model.InspectionReport>>?>(null, context) {
        value = withContext(Dispatchers.IO) {
            ReportCollection.groups(fi.vladi.tarkastuspoytakirja.data.ReportRepository(context).listReports())
        }
    }
    var customer by rememberSaveable { mutableStateOf<String?>(null) }
    var site by rememberSaveable { mutableStateOf<String?>(null) }
    val selected = customer?.let { c -> site?.let { s -> SiteKey(c, s) } }
    val rows = selected?.let { groups?.get(it) }.orEmpty()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.backup_group_action)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (groups?.isEmpty() == true) Text(stringResource(R.string.backup_group_empty))
                ReportGroupPicker(groups.orEmpty(), customer, site, enabled = groups != null,
                    onCustomer = { if (customer != it) { customer = it; site = null } },
                    onSite = { site = it })
                if (rows.isNotEmpty()) Text(stringResource(R.string.backup_group_report_count, rows.size))
            }
        },
        confirmButton = {
            TextButton(onClick = { selected?.let(onSave) }, enabled = selected != null && rows.isNotEmpty(),
                modifier = Modifier.testTag("scoped-backup-confirm")) {
                Text(stringResource(R.string.backup_group_save))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } }
    )
}
