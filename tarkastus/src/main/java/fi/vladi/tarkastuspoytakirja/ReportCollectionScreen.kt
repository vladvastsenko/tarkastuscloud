package fi.vladi.tarkastuspoytakirja

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
    val groups = remember(reports) { reports.groupBy(ReportCollection::key) }
    var selectedSite by remember { mutableStateOf<ReportCollection.SiteKey?>(null) }
    var expanded by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(emptyList<String>()) }
    val candidates = selectedSite?.let { groups[it] }.orEmpty()
    val chosen = selected.mapNotNull { id -> candidates.firstOrNull { it.id == id } }
    fun siteLabel(report: InspectionReport): String =
        listOf(report.customerName, report.siteName, report.siteAddress).filter { it.isNotBlank() }
            .distinct().joinToString(" · ").ifBlank { ReportTypes.title(report, language) + " · " + report.inspectionDate }
    fun move(id: String, delta: Int) {
        val index = selected.indexOf(id)
        val target = index + delta
        if (index >= 0 && target in selected.indices) selected = selected.toMutableList().apply { add(target, removeAt(index)) }
    }
    BackHandler { if (!busy) onBack() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedButton(onClick = onBack, enabled = !busy) { Text(l.back) }
        Text(l.bundle, style = MaterialTheme.typography.headlineSmall)
        Text(l.currentData, style = MaterialTheme.typography.bodySmall)
        Text(l.customer + " / " + l.site)
        Box {
            OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth(), enabled = !busy) {
                Text(candidates.firstOrNull()?.let(::siteLabel) ?: (l.site + " ▾"))
            }
            DropdownMenu(expanded, { expanded = false }) {
                groups.forEach { (key, items) ->
                    DropdownMenuItem(text = { Text(siteLabel(items.first())) }, onClick = {
                        expanded = false; selectedSite = key; selected = emptyList()
                    })
                }
            }
        }
        if (candidates.isNotEmpty()) {
            Text(l.selectReports, style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { selected = candidates.map { it.id } }, enabled = !busy) { Text(l.all) }
                TextButton(onClick = { selected = emptyList() }, enabled = !busy) { Text(l.clear) }
            }
            val ordered = chosen + candidates.filter { it.id !in selected }
            ordered.forEach { report -> key(report.id) {
                val index = selected.indexOf(report.id)
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = index >= 0, enabled = !busy, onCheckedChange = { checked ->
                            selected = if (checked) (selected + report.id).distinct() else selected.filterNot { it == report.id }
                        })
                        Column(Modifier.weight(1f)) {
                            Text((if (index >= 0) "${index + 1}. " else "") + ReportTypes.title(report, language))
                            Text(report.inspectionDate, style = MaterialTheme.typography.bodySmall)
                        }
                        if (index >= 0) {
                            TextButton(onClick = { move(report.id, -1) }, enabled = !busy && index > 0) { Text("↑") }
                            TextButton(onClick = { move(report.id, 1) }, enabled = !busy && index < selected.lastIndex) { Text("↓") }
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
