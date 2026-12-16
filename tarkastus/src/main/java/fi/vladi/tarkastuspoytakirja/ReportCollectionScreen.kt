package fi.vladi.tarkastuspoytakirja

import fi.vladi.tarkastuspoytakirja.SuiteCard as Card
import fi.vladi.tarkastuspoytakirja.SuiteOutlinedButton as OutlinedButton
import fi.vladi.tarkastuspoytakirja.SuiteButton as Button
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import fi.vladi.tarkastuspoytakirja.model.InspectionReport
import fi.vladi.tarkastuspoytakirja.model.ReportCollection
import fi.vladi.tarkastuspoytakirja.model.ReportTypes

@Composable
internal fun ReportCollectionScreen(reports: List<InspectionReport>, busy: Boolean,
    onBack: () -> Unit, onCreate: (List<InspectionReport>) -> Unit) {
    val language = AppLanguage.selected(LocalContext.current)
    val l = reportCollectionLabels(language)
    val groups = remember(reports) { ReportCollection.groups(reports) }
    var customer by rememberSaveable { mutableStateOf<String?>(null) }
    var site by rememberSaveable { mutableStateOf<String?>(null) }
    var selected by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    val selectedSite = customer?.let { customerKey -> site?.let { ReportCollection.SiteKey(customerKey, it) } }
    val candidates = selectedSite?.let { groups[it] }.orEmpty()
    val chosen = ReportCollection.orderedSelection(candidates, selected)
    fun choose(ids: List<String>) {
        selected = ArrayList(ReportCollection.replaceSelection(selected, candidates, ids))
    }
    fun move(id: String, delta: Int) {
        val ordered = chosen.map { it.id }.toMutableList()
        val index = ordered.indexOf(id)
        val target = index + delta
        if (index >= 0 && target in ordered.indices) { ordered.add(target, ordered.removeAt(index)); choose(ordered) }
    }
    BackHandler { if (!busy) onBack() }
    SuiteCloudPage(spacing = 10.dp) {
        OutlinedButton(onClick = onBack, enabled = !busy) { Text(l.back) }
        Text(l.bundle, style = MaterialTheme.typography.headlineSmall)
        Text(l.currentData, style = MaterialTheme.typography.bodySmall)
        ReportGroupPicker(groups, customer, site, enabled = !busy,
            onCustomer = { if (customer != it) { customer = it; site = null } },
            onSite = { site = it })
        if (candidates.isNotEmpty()) {
            Text(l.selectReports, style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { choose(candidates.map { it.id }) }, enabled = !busy) { Text(l.all) }
                TextButton(onClick = { choose(emptyList()) }, enabled = !busy) { Text(l.clear) }
            }
            val ordered = chosen + candidates.filter { it.id !in selected }
            ordered.forEach { report -> key(report.id) {
                val index = chosen.indexOfFirst { it.id == report.id }
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            Modifier.weight(1f).heightIn(min = 48.dp)
                                .testTag("report-collection-choice-${report.id}")
                                .toggleable(value = index >= 0, enabled = !busy, role = Role.Checkbox,
                                    onValueChange = { checked ->
                                        val ids = chosen.map { it.id }
                                        choose(if (checked) ids + report.id else ids.filterNot { it == report.id })
                                    }).padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Checkbox(checked = index >= 0, enabled = !busy, onCheckedChange = null)
                            Column(Modifier.weight(1f)) {
                                Text((if (index >= 0) "${index + 1}. " else "") + ReportTypes.title(report, language))
                                Text(report.inspectionDate, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        if (index >= 0) {
                            TextButton(onClick = { move(report.id, -1) }, enabled = !busy && index > 0) { Text("↑") }
                            TextButton(onClick = { move(report.id, 1) }, enabled = !busy && index < chosen.lastIndex) { Text("↓") }
                        }
                    }
                }
            } }
            Button(onClick = { if (!busy && chosen.isNotEmpty()) onCreate(chosen) },
                enabled = !busy && chosen.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
                Text(l.create + " (${chosen.size})")
            }
        }
        OutlinedButton(onClick = onBack, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(l.back) }
    }
}
