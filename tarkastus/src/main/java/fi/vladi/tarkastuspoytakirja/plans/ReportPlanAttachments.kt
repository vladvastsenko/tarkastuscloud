package fi.vladi.tarkastuspoytakirja.plans

import fi.vladi.tarkastuspoytakirja.SuiteCard as Card
import fi.vladi.tarkastuspoytakirja.SuiteOutlinedButton as OutlinedButton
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
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
    pins: List<NumberedPlanPin> = emptyList(),
    requestedAdd: Int = 0,
    onChange: (List<ReportPlanPage>) -> Unit
) {
    var handledAddRequest by remember(reportId) { mutableStateOf(0) }
    key(siteId, reportId, root) {
        val context = LocalContext.current
        val requestWork = fi.vladi.tarkastuspoytakirja.LocalRequestWork.current
        val labels = planLabels(AppLanguage.selected(context))
        val editLabels = planEditLabels(AppLanguage.selected(context))
        val cardLabels = planCardLabels(AppLanguage.selected(context))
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
        LaunchedEffect(requestedAdd) {
            if (requestedAdd > handledAddRequest) {
                handledAddRequest = requestedAdd
                if (!busy && pendingUri == null) {
                    choose = true
                    failed = false
                }
            }
        }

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
                runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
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

        // Render each attached page directly in the report, not as a filename list.
        pages.forEach { attachment ->
            key(attachment.snapshotName) {
                var retry by remember { mutableIntStateOf(0) }
                val image by key(attachment.annotatedSnapshotName, retry) {
                    produceState<Result<Bitmap>?>(null, reportId, root, attachment.snapshotName) {
                        value = withContext(Dispatchers.IO) {
                            runCatching { checkNotNull(PlanPinStore.loadDisplay(context, reportId, attachment, root, maxSide = 1000)) }
                        }
                    }
                }
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${attachment.title} · ${attachment.page + 1}", style = MaterialTheme.typography.titleSmall)
                        val bitmap = image?.getOrNull()
                        if (bitmap != null) {
                            // Give the image an explicit measured slot. An aspectRatio modifier
                            // can choose an oversized dimension when width and height constraints conflict.
                            BoxWithConstraints(Modifier.fillMaxWidth()) {
                                val previewHeight = minOf(
                                    maxWidth * (bitmap.height.toFloat() / bitmap.width), 320.dp
                                ).coerceAtLeast(1.dp)
                                Image(bitmap.asImageBitmap(), contentDescription = cardLabels.open,
                                    modifier = Modifier.fillMaxWidth().height(previewHeight)
                                        .clipToBounds()
                                        .clickable(enabled = !busy) { attachedPreview = attachment.snapshotName },
                                    contentScale = ContentScale.Fit)
                            }
                        } else if (image == null) {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                        } else {
                            Text(labels.error, color = MaterialTheme.colorScheme.error)
                            TextButton(onClick = { retry++ },
                                enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                                Text(labels.refresh)
                            }
                        }
                        // Keep the label and text entry on an opaque surface below the image.
                        Text(cardLabels.commentField, style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface)
                        OutlinedTextField(value = attachment.comment,
                            onValueChange = { comment ->
                                if (requestWork()) latestChange(latestPages.map {
                                    if (it.snapshotName == attachment.snapshotName) it.copy(comment = comment) else it
                                })
                            },
                            minLines = 2,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surface,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                                disabledContainerColor = MaterialTheme.colorScheme.surface
                            ),
                            enabled = !busy, modifier = Modifier.fillMaxWidth()
                                .semantics { contentDescription = cardLabels.commentField })
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(onClick = { if (requestWork()) editingPage = attachment.snapshotName },
                                enabled = !busy && bitmap != null, modifier = Modifier.weight(1f)) {
                                Text(cardLabels.edit)
                            }
                            if (!busy) DeleteReportIconButton {
                                if (requestWork()) latestChange(latestPages.filterNot { it.snapshotName == attachment.snapshotName })
                            }
                        }
                    }
                }
            }
        }
        OutlinedButton(onClick = { if (requestWork()) { choose = true; failed = false } }, enabled = !busy && pendingUri == null,
            modifier = Modifier.fillMaxWidth()) { Text(labels.add) }
        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (failed) Text(labels.error, color = MaterialTheme.colorScheme.error)

        if (choose) AlertDialog(
            onDismissRequest = { choose = false },
            title = { Text(labels.add) },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    OutlinedButton(onClick = {
                        if (!requestWork()) return@OutlinedButton
                        choose = false
                        try { picker.launch(arrayOf("application/pdf", "image/jpeg", "image/png")) }
                        catch (_: Exception) { failed = true }
                    }, modifier = Modifier.fillMaxWidth()) { Text("PDF / JPG / PNG") }
                    OutlinedButton(onClick = {
                        if (!requestWork()) return@OutlinedButton
                        choose = false
                        try { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                        catch (_: Exception) { failed = true }
                    }, modifier = Modifier.fillMaxWidth()) { Text(editLabels.gallery) }
                    OutlinedButton(onClick = {
                        if (!requestWork()) return@OutlinedButton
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
                    if (!requestWork()) return@TextButton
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
                    if (!busy && latestPages.none { it.snapshotName == name } && requestWork()) {
                        busy = true
                        failed = false
                        scope.launch {
                            try {
                                val (attachment, totalPages) = withContext(Dispatchers.IO) {
                                    val count = SitePlanStore.pages(plan)
                                    val bitmap = SitePlanStore.render(plan, page)
                                    try {
                                        PlanPinStore.savePage(context, reportId, plan, page, bitmap, root)
                                            .copy(standalone = standalone) to count
                                    } finally { bitmap.recycle() }
                                }
                                val next = (latestPages + attachment).distinctBy { it.snapshotName }
                                latestChange(next)
                                // Return to the card for a single page or when all pages were attached.
                                // Keep the remaining pages available in a newly imported multi-page PDF.
                                if (!standalone || next.count { it.snapshotName.substringBefore('_') == plan.id } >= totalPages) {
                                    preview = null
                                    if (standalone) temporary = null
                                }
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
                    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp)) {
                        TextButton(onClick = { attachedPreview = null }) { Text("← " + labels.back) }
                        Text("${attachment.title} · ${attachment.page + 1}", style = MaterialTheme.typography.titleMedium)
                        OutlinedButton(onClick = {
                            if (!requestWork()) return@OutlinedButton
                            attachedPreview = null
                            editingPage = attachment.snapshotName
                        }, enabled = image?.isSuccess == true, modifier = Modifier.fillMaxWidth()) {
                            Text(cardLabels.edit)
                        }
                        if (attachment.annotationName() != null) TextButton(onClick = {
                            if (requestWork()) latestChange(latestPages.map {
                                if (it.snapshotName == attachment.snapshotName) it.copy(annotatedSnapshotName = "") else it
                            })
                        }) { Text(editLabels.reset) }
                        val bitmap = image?.getOrNull()
                        if (bitmap != null) key(attachment.snapshotName) {
                            PlanPinCanvas(bitmap, pins.filter { it.pin.snapshotName == attachment.snapshotName }, Modifier.weight(1f), null)
                        }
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
            if (original?.isFile == true && display != null) {
                val target = remember(reportId, attachment.snapshotName, attachment.annotatedSnapshotName) {
                    PlanPinStore.annotationTarget(context, reportId, attachment, root)
                }
                Dialog(onDismissRequest = { editingPage = null },
                    properties = DialogProperties(usePlatformDefaultWidth = false)) {
                    Surface(Modifier.fillMaxSize()) {
                        PhotoMarkupEditor(
                            photo = ReportPhoto(id = attachment.snapshotName, filePath = original.absolutePath,
                                annotatedPath = display.absolutePath),
                            onCancel = { editingPage = null },
                            outputFileOverride = target,
                            titleOverride = cardLabels.edit,
                            clearSavedMarkup = true,
                            controlsAboveImage = true,
                            onSaveOriginal = {
                                latestChange(latestPages.map { page ->
                                    if (page.snapshotName == attachment.snapshotName) page.copy(annotatedSnapshotName = "") else page
                                })
                                editingPage = null
                            },
                            hintOverride = editLabels.hint,
                            onSave = {
                                latestChange(latestPages.map { page ->
                                    if (page.snapshotName == attachment.snapshotName)
                                        page.copy(annotatedSnapshotName = target.name) else page
                                })
                                editingPage = null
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
