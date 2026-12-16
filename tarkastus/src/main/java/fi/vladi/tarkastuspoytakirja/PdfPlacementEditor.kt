package fi.vladi.tarkastuspoytakirja

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import fi.vladi.tarkastuspoytakirja.model.PdfDetail
import fi.vladi.tarkastuspoytakirja.model.PdfPages
import fi.vladi.tarkastuspoytakirja.model.PdfPlacementSettings

@Composable
fun PdfPlacementButton(
    value: PdfPlacementSettings?,
    defaultValue: PdfPlacementSettings? = null,
    isReport: Boolean = false,
    enabled: Boolean = true,
    onSave: (PdfPlacementSettings?) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    val title = stringResource(if (isReport) R.string.pdf_placement_report else R.string.pdf_placement_defaults)
    OutlinedButton(
        onClick = { open = true },
        modifier = Modifier.fillMaxWidth().testTag("pdf-placement-button"),
        enabled = enabled
    ) { Text(title) }

    if (open) {
        var draft by remember { mutableStateOf(value) }
        var detail by remember { mutableStateOf(PdfDetail.INSPECTOR) }
        val visibleLayout = draft ?: defaultValue ?: PdfPlacementSettings()
        val placement = visibleLayout[detail]
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(title) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (isReport) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.pdf_placement_inherit), Modifier.weight(1f))
                            Switch(checked = draft == null, onCheckedChange = { inherit ->
                                draft = if (inherit) null else visibleLayout
                            }, modifier = Modifier.testTag("pdf-placement-inherit"))
                        }
                    }
                    val editable = !isReport || draft != null
                    PlacementChoice(detail.label(), PdfDetail.entries.map { it to it.label() },
                        enabled = true, tag = "pdf-placement-field") { detail = it }
                    val custom = visibleLayout.details.containsKey(detail)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.pdf_placement_customize), Modifier.weight(1f))
                        Switch(custom, {
                            draft = if (it) visibleLayout.with(detail, placement) else visibleLayout.without(detail)
                        }, enabled = editable, modifier = Modifier.testTag("pdf-placement-customize"))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.pdf_placement_show), Modifier.weight(1f))
                        Switch(placement.visible, {
                            draft = visibleLayout.with(detail, placement.copy(visible = it))
                        }, enabled = editable && custom, modifier = Modifier.testTag("pdf-placement-show"))
                    }
                    val left = stringResource(R.string.pdf_placement_left)
                    val right = stringResource(R.string.pdf_placement_right)
                    PlacementChoice(if (placement.right) right else left, listOf(false to left, true to right),
                        enabled = editable && custom && placement.visible, tag = "pdf-placement-horizontal") {
                        draft = visibleLayout.with(detail, placement.copy(right = it))
                    }
                    val top = stringResource(R.string.pdf_placement_top)
                    val bottom = stringResource(R.string.pdf_placement_bottom)
                    PlacementChoice(if (placement.top) top else bottom, listOf(true to top, false to bottom),
                        enabled = editable && custom && placement.visible, tag = "pdf-placement-vertical") {
                        draft = visibleLayout.with(detail, placement.copy(top = it))
                    }
                    PlacementChoice(placement.pages.label(), PdfPages.entries.map { it to it.label() },
                        enabled = editable && custom && placement.visible, tag = "pdf-placement-pages") {
                        draft = visibleLayout.with(detail, placement.copy(pages = it))
                    }
                    if (!isReport && draft != null) {
                        TextButton(onClick = { draft = null }) { Text(stringResource(R.string.pdf_placement_reset)) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { open = false; onSave(draft) }, modifier = Modifier.testTag("pdf-placement-save")) {
                    Text(stringResource(R.string.pdf_placement_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { open = false }) { Text(stringResource(R.string.pdf_placement_cancel)) }
            }
        )
    }
}

@Composable
private fun PdfDetail.label() = stringResource(when (this) {
    PdfDetail.INSPECTOR -> R.string.settings_inspector
    PdfDetail.CERTIFICATE -> R.string.settings_cert
    PdfDetail.PHONE -> R.string.settings_phone
    PdfDetail.EMAIL -> R.string.settings_email
    PdfDetail.LOGO -> R.string.settings_logo
    PdfDetail.SIGNATURE -> R.string.settings_signature
    PdfDetail.HEADER -> R.string.settings_header
    PdfDetail.FOOTER -> R.string.settings_footer
})

@Composable
private fun PdfPages.label() = stringResource(when (this) {
    PdfPages.FIRST -> R.string.pdf_placement_first
    PdfPages.LAST -> R.string.pdf_placement_last
    PdfPages.ALL -> R.string.pdf_placement_all
})

@Composable
private fun <T> PlacementChoice(value: String, choices: List<Pair<T, String>>, enabled: Boolean,
    tag: String, onChange: (T) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth().testTag(tag),
            enabled = enabled) { Text(value + " ▾") }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            choices.forEach { (key, label) ->
                DropdownMenuItem(text = { Text(label) }, onClick = { expanded = false; onChange(key) })
            }
        }
    }
}
