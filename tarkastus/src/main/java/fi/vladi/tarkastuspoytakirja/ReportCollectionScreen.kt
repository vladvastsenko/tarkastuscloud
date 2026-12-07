package fi.vladi.tarkastuspoytakirja

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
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
import fi.vladi.tarkastuspoytakirja.pdf.PdfPhotoQuality
import fi.vladi.tarkastuspoytakirja.pdf.PdfPhotoQualityChoice

@Composable
internal fun ReportCollectionScreen(reports: List<InspectionReport>, busy: Boolean,
    photoQuality: PdfPhotoQuality, onPhotoQuality: (PdfPhotoQuality) -> Unit,
    onBack: () -> Unit, onCreate: (List<InspectionReport>) -> Unit) {
    val language = AppLanguage.selected(LocalContext.current)
    val l = reportCollectionLabels(language)
    val groups = remember(reports) { ReportCollection.groups(reports) }
    var selectedSite by remember { mutableStateOf<ReportCollection.SiteKey?>(null) }
    var expanded by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(emptyList<String>()) }
    val candidates = selectedSite?.let { groups[it] }.orEmpty()
    val chosen = ReportCollection.orderedSelection(candidates, selected)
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
                Text(candidates.firstOrNull()?.let { siteLabel(it) + " (${candidates.size})" } ?: (l.site + " ▾"))
            }
            DropdownMenu(expanded, { expanded = false }) {
                groups.forEach { (key, items) ->
                    DropdownMenuItem(text = { Text(siteLabel(items.first()) + " (${items.size})") }, onClick = {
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
                        Row(
                            Modifier.weight(1f).heightIn(min = 48.dp)
                                .testTag("report-collection-choice-${report.id}")
                                .toggleable(value = index >= 0, enabled = !busy, role = Role.Checkbox,
                                    onValueChange = { checked ->
                                        selected = if (checked) (selected + report.id).distinct()
                                            else selected.filterNot { it == report.id }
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
                            TextButton(onClick = { move(report.id, 1) }, enabled = !busy && index < selected.lastIndex) { Text("↓") }
                        }
                    }
                }
            } }
            PdfPhotoQualityChoice(photoQuality, !busy, onPhotoQuality)
            Button(onClick = { if (!busy && chosen.isNotEmpty()) onCreate(chosen) },
                enabled = !busy && chosen.isNotEmpty(), modifier = Modifier.fillMaxWidth()) {
                Text(l.create + " (${chosen.size})")
            }
        }
        OutlinedButton(onClick = onBack, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(l.back) }
    }
}
