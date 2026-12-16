package fi.vladi.tarkastuspoytakirja.plans

import fi.vladi.tarkastuspoytakirja.SuiteOutlinedButton as OutlinedButton
import fi.vladi.tarkastuspoytakirja.SuiteButton as Button
import android.net.Uri
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import fi.vladi.tarkastuspoytakirja.AppLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CancellationException
import java.io.File

@Composable
fun SitePlanButton(siteId: String, editable: Boolean = true) {
    if (!SitePlanStore.validSite(siteId)) return
    val context = LocalContext.current
    val labels = planLabels(AppLanguage.selected(context))
    var open by rememberSaveable(siteId) { mutableStateOf(false) }
    OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) { Text(labels.plans) }
    if (open) SitePlanLibrary(siteId, editable, onBack = { open = false })
}

@Composable
private fun SitePlanLibrary(siteId: String, editable: Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    val requestWork = fi.vladi.tarkastuspoytakirja.LocalRequestWork.current
    val labels = planLabels(AppLanguage.selected(context))
    val scope = rememberCoroutineScope()
    var plans by remember(siteId) { mutableStateOf<List<SitePlan>>(emptyList()) }
    var selected by remember { mutableStateOf<SitePlan?>(null) }
    var pendingUri by rememberSaveable { mutableStateOf<String?>(null) }
    var title by rememberSaveable { mutableStateOf("") }
    var cameraPath by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var refresh by remember { mutableStateOf(0) }
    LaunchedEffect(siteId, refresh) { plans = withContext(Dispatchers.IO) { SitePlanStore.list(context, siteId) } }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            pendingUri = uri.toString()
            title = SitePlanStore.suggestedTitle(context, uri)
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
            title = ""
        } else { file?.delete(); cameraPath = null }
    }
    fun clearPending() {
        pendingUri?.let { value -> runCatching { context.contentResolver.releasePersistableUriPermission(Uri.parse(value), android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION) } }
        pendingUri = null
        cameraPath?.let { File(it).delete() }
        cameraPath = null
    }
    Dialog(onDismissRequest = { if (!busy) { clearPending(); onBack() } },
        properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { clearPending(); onBack() }, enabled = !busy) { Text("← " + labels.back) }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { refresh++ }, enabled = !busy) { Text(labels.refresh) }
                }
                Text(labels.plans, style = MaterialTheme.typography.headlineSmall)
                if (editable) {
                    Button(onClick = { if (requestWork()) picker.launch(arrayOf("application/pdf", "image/jpeg", "image/png")) },
                        enabled = !busy && pendingUri == null, modifier = Modifier.fillMaxWidth()) { Text(labels.add) }
                    OutlinedButton(onClick = {
                        if (requestWork()) gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }, enabled = !busy && pendingUri == null, modifier = Modifier.fillMaxWidth()) {
                        Text(planEditLabels(AppLanguage.selected(context)).gallery)
                    }
                    OutlinedButton(onClick = {
                        if (!requestWork()) return@OutlinedButton
                        try {
                            val file = File.createTempFile("plan_camera_", ".jpg", context.cacheDir)
                            cameraPath = file.path
                            camera.launch(FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file))
                        } catch (_: Exception) { clearPending(); failed = true }
                    }, enabled = !busy && pendingUri == null, modifier = Modifier.fillMaxWidth()) { Text(labels.camera) }
                }
                if (pendingUri != null) {
                    OutlinedTextField(title, { title = it }, label = { Text(labels.name) },
                        enabled = !busy, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row {
                        Button(enabled = !busy && title.isNotBlank(), onClick = {
                            if (!requestWork()) return@Button
                            val uri = Uri.parse(pendingUri!!)
                            val name = title
                            busy = true; failed = false
                            scope.launch {
                                try {
                                    withContext(Dispatchers.IO) { SitePlanStore.importPlan(context, siteId, uri, name) }
                                    clearPending(); refresh++
                                } catch (cancelled: CancellationException) { throw cancelled }
                                catch (_: Exception) { failed = true }
                                finally { busy = false }
                            }
                        }) { Text(labels.save) }
                        TextButton(onClick = { clearPending() }, enabled = !busy) { Text(labels.back) }
                    }
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (failed) Text(labels.error, color = MaterialTheme.colorScheme.error)
                if (plans.isEmpty()) Text(labels.empty)
                plans.forEach { plan ->
                    OutlinedButton(onClick = { selected = plan }, modifier = Modifier.fillMaxWidth(), enabled = !busy) {
                        Text(plan.title + if (plan.pdf) " · PDF" else " · " + plan.file.extension.uppercase())
                    }
                }
            }
        }
    }
    selected?.let { PlanViewer(it, onBack = { selected = null }) }
}

@Composable
fun PlanViewer(
    plan: SitePlan,
    onBack: () -> Unit,
    onChoosePage: ((Int) -> Unit)? = null,
    choosingEnabled: Boolean = true,
    chosenPages: Set<Int> = emptySet()
) {
    val context = LocalContext.current
    val labels = planLabels(AppLanguage.selected(context))
    var page by remember(plan.id) { mutableStateOf(0) }
    val pages by produceState(0, plan.file) { value = withContext(Dispatchers.IO) { runCatching { SitePlanStore.pages(plan) }.getOrDefault(-1) } }
    val result by produceState<Result<Bitmap>?>(null, plan.file, page) {
        value = null
        value = withContext(Dispatchers.IO) { runCatching { SitePlanStore.render(plan, page) } }
    }
    Dialog(onDismissRequest = onBack, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onBack) { Text("← " + labels.back) }
                    Text(plan.title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                }
                if (pages > 1) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { page-- }, enabled = page > 0) { Text("‹") }
                    Text("${page + 1} / $pages")
                    TextButton(onClick = { page++ }, enabled = page < pages - 1) { Text("›") }
                }
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    val bitmap = result?.getOrNull()
                    val reserve = if (onChoosePage != null) 72.dp else 0.dp
                    val available = (maxHeight - reserve).coerceAtLeast(1.dp)
                    val fittedHeight = bitmap?.let {
                        minOf(maxWidth * (it.height.toFloat() / it.width), available)
                    } ?: available
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.fillMaxWidth().height(fittedHeight).clipToBounds(), contentAlignment = Alignment.Center) {
                            if (bitmap != null) key(plan.id, page) {
                                var scale by remember { mutableStateOf(1f) }
                                var pan by remember { mutableStateOf(Offset.Zero) }
                                val transform = rememberTransformableState { zoom, move, _ ->
                                    scale = (scale * zoom).coerceIn(1f, 6f)
                                    pan = if (scale == 1f) Offset.Zero else pan + move
                                }
                                Image(bitmap.asImageBitmap(), contentDescription = plan.title,
                                    modifier = Modifier.fillMaxSize().transformable(transform).graphicsLayer {
                                        scaleX = scale; scaleY = scale; translationX = pan.x; translationY = pan.y
                                    }, contentScale = ContentScale.Fit)
                            } else if (result?.isFailure == true || pages < 0) Text(labels.error)
                            else CircularProgressIndicator()
                        }
                        if (onChoosePage != null) {
                            Button(onClick = { onChoosePage(page) },
                                enabled = choosingEnabled && result?.isSuccess == true && page in 0 until pages && page !in chosenPages,
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp).testTag("report-plan-attach-page")) {
                                Text(if (page in chosenPages) "✓ " + labels.add else labels.add)
                            }
                            if (!choosingEnabled) LinearProgressIndicator(Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
    }
}
