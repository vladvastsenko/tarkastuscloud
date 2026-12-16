package fi.vladi.tarkastuspoytakirja

import androidx.compose.foundation.layout.*
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import fi.vladi.tarkastuspoytakirja.model.InspectionReport
import fi.vladi.tarkastuspoytakirja.model.ReportCollection.SiteKey

/** Browsing changes only the view. Report files and IDs are never rewritten. */
@Composable
fun ReportGroupPicker(
    groups: Map<SiteKey, List<InspectionReport>>,
    customer: String?,
    site: String?,
    enabled: Boolean,
    onCustomer: (String?) -> Unit,
    onSite: (String?) -> Unit
) {
    val labels = reportCollectionLabels(AppLanguage.selected(LocalContext.current))
    val noCustomer = stringResource(R.string.report_group_no_customer)
    val noSite = stringResource(R.string.report_group_no_site)
    val all = stringResource(R.string.report_group_all)
    val byCustomer = groups.entries.groupBy { it.key.customer }
    val customerLabels = byCustomer.mapValues { (_, entries) ->
        entries.collectNames { it.customerName }.firstOrNull() ?: noCustomer
    }
    val selectedCustomer = byCustomer[customer].orEmpty()
    val customerItems = byCustomer.keys.map { key -> key to customerLabels.getValue(key) }
        .sortAndDisambiguate()
    val siteItems = selectedCustomer.map { (key, rows) ->
        val label = rows.asSequence().map { listOf(it.siteName, it.siteAddress).filter(String::isNotBlank).distinct().joinToString(" · ") }
            .firstOrNull(String::isNotBlank) ?: noSite
        Pair(key.site, label)
    }.sortAndDisambiguate()
    val selectedDisplay = customerItems.firstOrNull { it.first == customer }?.second
    val currentSiteDisplay = siteItems.firstOrNull { it.first == site }?.second
    ReportGroupChoice(
        text = selectedDisplay ?: (labels.customer + " · " + all),
        options = listOf(null to (labels.customer + " · " + all)) + customerItems,
        enabled = enabled && customerItems.isNotEmpty(), tag = "report-group-customer", onChange = onCustomer
    )
    if (customer != null) {
        ReportGroupChoice(
            text = currentSiteDisplay ?: (labels.site + " · " + all),
            options = listOf(null to (labels.site + " · " + all)) + siteItems,
            enabled = enabled && siteItems.isNotEmpty(), tag = "report-group-site", onChange = onSite
        )
    }
}

private fun List<Map.Entry<SiteKey, List<InspectionReport>>>.collectNames(value: (InspectionReport) -> String) =
    asSequence().flatMap { it.value.asSequence() }.map(value).filter(String::isNotBlank)

private fun List<Pair<String, String>>.sortAndDisambiguate(): List<Pair<String, String>> {
    val counts = groupingBy { it.second.trim().lowercase(java.util.Locale.ROOT) }.eachCount()
    val sorted = sortedWith(compareBy<Pair<String, String>> { it.second.lowercase(java.util.Locale.ROOT) }.thenBy { it.first })
    val next = mutableMapOf<String, Int>()
    return sorted.map { (key, label) ->
        val lookup = label.trim().lowercase(java.util.Locale.ROOT)
        key to if (counts.getValue(lookup) == 1) label else {
            val index = (next[lookup] ?: 0) + 1
            next[lookup] = index
            "$label · $index"
        }
    }
}

@Composable
private fun ReportGroupChoice(
    text: String, options: List<Pair<String?, String>>, enabled: Boolean,
    tag: String, onChange: (String?) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    Box {
        SuiteOutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth().testTag(tag), enabled = enabled) {
            Text("$text ▾")
        }
        DropdownMenu(open, onDismissRequest = { open = false }) {
            options.forEach { (key, label) -> DropdownMenuItem(
                text = { Text(label) }, modifier = Modifier.testTag("$tag-option-${key ?: "all"}"), onClick = { open = false; onChange(key) }
            ) }
        }
    }
}
