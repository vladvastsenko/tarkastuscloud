package fi.vladi.tarkastuspoytakirja.plans

import android.graphics.Bitmap
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import fi.vladi.tarkastuspoytakirja.AppLanguage
import fi.vladi.tarkastuspoytakirja.DeleteReportIconButton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Viewing the library never attaches anything. Only confirming a selected page does. */
@Composable
fun ReportPlanAttachments(
    siteId: String,
    reportId: String,
    pages: List<ReportPlanPage>,
    root: String = "tarkastus_reports",
    onChange: (List<ReportPlanPage>) -> Unit
) {
    key(siteId, reportId) {
        val context = LocalContext.current
        val labels = planLabels(AppLanguage.selected(context))
        val scope = rememberCoroutineScope()
        val plans by produceState<List<SitePlan>>(emptyList(), siteId) {
            value = withContext(Dispatchers.IO) { SitePlanStore.list(context, siteId) }
        }
        val latestPages by rememberUpdatedState(pages)
        val latestChange by rememberUpdatedState(onChange)
        var choose by remember { mutableStateOf(false) }
        var preview by remember { mutableStateOf<SitePlan?>(null) }
        var attachedPreview by remember { mutableStateOf<ReportPlanPage?>(null) }
        var busy by remember { mutableStateOf(false) }
        var failed by remember { mutableStateOf(false) }

        if (plans.isNotEmpty()) {
            OutlinedButton(onClick = { choose = true; failed = false }, enabled = !busy,
                modifier = Modifier.fillMaxWidth()) { Text(labels.add) }
        }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (failed) Text(labels.error, color = MaterialTheme.colorScheme.error)

        // No heading, placeholder or PDF content until at least one plan page is attached.
        if (pages.isNotEmpty()) {
            Text(labels.plans, style = MaterialTheme.typography.titleMedium)
            pages.forEach { attachment ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { attachedPreview = attachment }, modifier = Modifier.weight(1f),
                        enabled = !busy) {
                        Text("${attachment.title} · ${attachment.page + 1}")
                    }
                    if (!busy) DeleteReportIconButton {
                        latestChange(latestPages.filterNot { it.snapshotName == attachment.snapshotName })
                    }
                }
            }
        }
        if (choose) AlertDialog(
            onDismissRequest = { choose = false },
            title = { Text(labels.add) },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    plans.forEach { plan ->
                        TextButton(onClick = { choose = false; preview = plan }, modifier = Modifier.fillMaxWidth()) {
                            Text(plan.title)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { choose = false }) { Text(labels.back) } }
        )
        preview?.let { plan ->
            PlanViewer(plan, onBack = { preview = null }, onChoosePage = { page ->
                preview = null
                val name = PlanPinStore.snapshotName(plan, page)
                if (latestPages.none { it.snapshotName == name }) {
                    busy = true
                    scope.launch {
                        try {
                            val attachment = withContext(Dispatchers.IO) {
                                val bitmap = SitePlanStore.render(plan, page)
                                try { PlanPinStore.savePage(context, reportId, plan, page, bitmap, root) }
                                finally { bitmap.recycle() }
                            }
                            latestChange((latestPages + attachment).distinctBy { it.snapshotName })
                        } catch (cancelled: CancellationException) { throw cancelled }
                        catch (_: Exception) { failed = true }
                        finally { busy = false }
                    }
                }
            })
        }
        attachedPreview?.let { attachment ->
            val image by produceState<Result<Bitmap>?>(null, attachment, reportId, root) {
                value = withContext(Dispatchers.IO) {
                    runCatching { checkNotNull(PlanPinStore.load(context, reportId, attachment.snapshotName, root)) }
                }
            }
            Dialog(onDismissRequest = { attachedPreview = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxSize().padding(12.dp)) {
                        TextButton(onClick = { attachedPreview = null }) { Text("← " + labels.back) }
                        Text("${attachment.title} · ${attachment.page + 1}", style = MaterialTheme.typography.titleMedium)
                        val bitmap = image?.getOrNull()
                        if (bitmap != null) PlanPinCanvas(bitmap, emptyList(), Modifier.weight(1f), null)
                        else Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            if (image?.isFailure == true) Text(labels.error) else CircularProgressIndicator()
                        }
                    }
                }
            }
        }
    }
}
