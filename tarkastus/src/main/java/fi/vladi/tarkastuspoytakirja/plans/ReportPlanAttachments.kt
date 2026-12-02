package fi.vladi.tarkastuspoytakirja.plans

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import fi.vladi.tarkastuspoytakirja.PhotoMarkupEditor
import fi.vladi.tarkastuspoytakirja.model.ReportPhoto
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.core.content.FileProvider
import java.io.File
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
        val editLabels = planEditLabels(AppLanguage.selected(context))
        val scope = rememberCoroutineScope()
        val plans by produceState<List<SitePlan>>(emptyList(), siteId) {
            value = withContext(Dispatchers.IO) { SitePlanStore.list(context, siteId) }
        }
        val latestPages by rememberUpdatedState(pages)
        val latestChange by rememberUpdatedState(onChange)
        var choose by remember { mutableStateOf(false) }
        var preview by remember { mutableStateOf<SitePlan?>(null) }
        var attachedPreview by remember { mutableStateOf<String?>(null) }
        var editingPage by remember { mutableStateOf<String?>(null) }
        var busy by remember { mutableStateOf(false) }
        var failed by remember { mutableStateOf(false) }

        var temporary by remember { mutableStateOf<SitePlan?>(null) }
        var pendingUri by rememberSaveable { mutableStateOf<String?>(null) }
        var cameraPath by rememberSaveable { mutableStateOf<String?>(null) }
        var title by rememberSaveable { mutableStateOf("") }

        // A temporary source is removed after page selection or cancellation.
        // Only confirmed page snapshots enter the report storage and ZIP/Drive.
        DisposableEffect(temporary?.file) {
            val file = temporary?.file
            onDispose { file?.delete() }
        }

        fun clearPending() {
            pendingUri?.let { value ->
                runCatching { context.contentResolver.releasePersistableUriPermission(Uri.parse(value), android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            }
            pendingUri = null
            cameraPath?.let { File(it).delete() }
            cameraPath = null
        }
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) {
                pendingUri = uri.toString()
                title = SitePlanStore.suggestedTitle(context, uri).ifBlank { labels.plans }
            }
        }
        val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) {
                runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                pendingUri = uri.toString()
                title = SitePlanStore.suggestedTitle(context, uri).ifBlank { labels.plans }
            }
        }
        val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
            val file = cameraPath?.let(::File)
            if (success && file?.isFile == true) {
                pendingUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file).toString()
                title = labels.plans
            } else clearPending()
        }

        OutlinedButton(onClick = { choose = true; failed = false }, enabled = !busy && pendingUri == null,
            modifier = Modifier.fillMaxWidth()) { Text(labels.add) }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (failed) Text(labels.error, color = MaterialTheme.colorScheme.error)

        // No heading, placeholder or PDF content until at least one plan page is attached.
        if (pages.isNotEmpty()) {
            Text(labels.plans, style = MaterialTheme.typography.titleMedium)
            pages.forEach { attachment ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { attachedPreview = attachment.snapshotName }, modifier = Modifier.weight(1f),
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
                    OutlinedButton(onClick = {
                        choose = false
                        try { picker.launch(arrayOf("application/pdf", "image/jpeg", "image/png")) }
                        catch (_: Exception) { failed = true }
                    }, modifier = Modifier.fillMaxWidth()) { Text("PDF / JPG / PNG") }
                    OutlinedButton(onClick = {
                        choose = false
                        try { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                        catch (_: Exception) { failed = true }
                    }, modifier = Modifier.fillMaxWidth()) { Text(editLabels.gallery) }
                    OutlinedButton(onClick = {
                        choose = false
                        try {
                            val file = File.createTempFile("report_plan_camera_", ".jpg", context.cacheDir)
                            cameraPath = file.path
                            camera.launch(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file))
                        } catch (_: Exception) { clearPending(); failed = true }
                    }, modifier = Modifier.fillMaxWidth()) { Text(labels.camera) }
                    if (plans.isNotEmpty()) {
                        HorizontalDivider(Modifier.padding(vertical = 8.dp))
                        Text(labels.plans, style = MaterialTheme.typography.titleSmall)
                        plans.forEach { plan ->
                            TextButton(onClick = { choose = false; preview = plan }, modifier = Modifier.fillMaxWidth()) {
                                Text(plan.title)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { choose = false }) { Text(labels.back) } }
        )
        if (pendingUri != null) AlertDialog(
            onDismissRequest = { if (!busy) clearPending() },
            title = { Text(labels.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title, { title = it }, singleLine = true,
                        enabled = !busy, modifier = Modifier.fillMaxWidth())
                    if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (failed) Text(labels.error, color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                TextButton(enabled = !busy && title.isNotBlank(), onClick = {
                    val uri = Uri.parse(pendingUri!!)
                    val name = title
                    busy = true; failed = false
                    scope.launch {
                        try {
                            val imported = withContext(Dispatchers.IO) { SitePlanStore.importTemporaryPlan(context, uri, name) }
                            temporary = imported
                            preview = imported
                            clearPending()
                        } catch (cancelled: CancellationException) { throw cancelled }
                        catch (_: Exception) { failed = true }
                        finally { busy = false }
                    }
                }) { Text(labels.save) }
            },
            dismissButton = { TextButton(enabled = !busy, onClick = { clearPending() }) { Text(labels.back) } }
        )
        preview?.let { plan ->
            val standalone = temporary?.file == plan.file
            PlanViewer(
                plan,
                onBack = {
                    if (!busy) {
                        preview = null
                        temporary = null
                    }
                },
                onChoosePage = { page ->
                    val name = PlanPinStore.snapshotName(plan, page)
                    if (!busy && latestPages.none { it.snapshotName == name }) {
                        busy = true
                        failed = false
                        scope.launch {
                            try {
                                val attachment = withContext(Dispatchers.IO) {
                                    val bitmap = SitePlanStore.render(plan, page)
                                    try { PlanPinStore.savePage(context, reportId, plan, page, bitmap, root).copy(standalone = standalone) }
                                    finally { bitmap.recycle() }
                                }
                                latestChange((latestPages + attachment).distinctBy { it.snapshotName })
                                // Keep a newly imported multi-page document open to attach more pages.
                                if (!standalone) preview = null
                            } catch (cancelled: CancellationException) { throw cancelled }
                            catch (_: Exception) { failed = true; preview = null; temporary = null }
                            finally { busy = false }
                        }
                    }
                },
                choosingEnabled = !busy,
                chosenPages = pages.filter { it.snapshotName.substringBefore('_') == plan.id }.map { it.page }.toSet()
            )
        }
        attachedPreview?.let { name -> pages.firstOrNull { it.snapshotName == name } }?.let { attachment ->
            val image by produceState<Result<Bitmap>?>(null, attachment, reportId, root) {
                value = null
                value = withContext(Dispatchers.IO) {
                    runCatching { checkNotNull(PlanPinStore.loadDisplay(context, reportId, attachment, root)) }
                }
            }
            Dialog(onDismissRequest = { attachedPreview = null }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.fillMaxSize().padding(12.dp)) {
                        TextButton(onClick = { attachedPreview = null }) { Text("← " + labels.back) }
                        Text("${attachment.title} · ${attachment.page + 1}", style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(onClick = {
                            attachedPreview = null
                            editingPage = attachment.snapshotName
                        }, enabled = image?.isSuccess == true, modifier = Modifier.fillMaxWidth()) {
                            Text(editLabels.draw)
                        }
                        if (attachment.annotationName() != null) TextButton(onClick = {
                            latestChange(latestPages.map {
                                if (it.snapshotName == attachment.snapshotName) it.copy(annotatedSnapshotName = "") else it
                            })
                        }) { Text(editLabels.reset) }
                        val bitmap = image?.getOrNull()
                        if (bitmap != null) PlanPinCanvas(bitmap, emptyList(), Modifier.weight(1f), null)
                        else Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            if (image?.isFailure == true) Text(labels.error) else CircularProgressIndicator()
                        }
                    }
                }
            }
        }
        editingPage?.let { name -> pages.firstOrNull { it.snapshotName == name } }?.let { attachment ->
            val original = PlanPinStore.file(context, reportId, attachment.snapshotName, root)
            val display = PlanPinStore.displayFile(context, reportId, attachment, root)
            if (original != null && display != null) {
                val target = remember(reportId, attachment.snapshotName, attachment.annotatedSnapshotName) {
                    PlanPinStore.annotationTarget(context, reportId, attachment, root)
                }
                Dialog(onDismissRequest = { editingPage = null; attachedPreview = attachment.snapshotName },
                    properties = DialogProperties(usePlatformDefaultWidth = false)) {
                    Surface(Modifier.fillMaxSize()) {
                        PhotoMarkupEditor(
                            photo = ReportPhoto(id = attachment.snapshotName, filePath = original.absolutePath,
                                annotatedPath = display.absolutePath),
                            onCancel = { editingPage = null; attachedPreview = attachment.snapshotName },
                            outputFileOverride = target,
                            titleOverride = editLabels.draw,
                            hintOverride = editLabels.hint,
                            onSave = {
                                latestChange(latestPages.map { page ->
                                    if (page.snapshotName == attachment.snapshotName)
                                        page.copy(annotatedSnapshotName = target.name) else page
                                })
                                editingPage = null
                                attachedPreview = attachment.snapshotName
                            }
                        )
                    }
                }
            } else {
                LaunchedEffect(attachment) { editingPage = null; failed = true }
            }
        }
    }
}
