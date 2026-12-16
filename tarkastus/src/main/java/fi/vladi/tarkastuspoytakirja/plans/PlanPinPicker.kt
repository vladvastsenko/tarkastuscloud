package fi.vladi.tarkastuspoytakirja.plans

import fi.vladi.tarkastuspoytakirja.SuiteOutlinedButton as OutlinedButton
import fi.vladi.tarkastuspoytakirja.SuiteButton as Button
import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import fi.vladi.tarkastuspoytakirja.AppLanguage
import fi.vladi.tarkastuspoytakirja.model.FollowUpLabels
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun pinLabels(language: String): Pair<String, String> = when(language.substringBefore('-')) {
    "ru" -> "Отметка на плане" to "Нажмите на нужное место плана"
    "fi" -> "Merkintä pohjapiirroksessa" to "Napauta kohtaa piirroksessa"
    "sv" -> "Markering på planritning" to "Tryck på platsen på ritningen"
    "nb", "no" -> "Markering på plantegning" to "Trykk på ønsket sted på tegningen"
    "da" -> "Markering på plantegning" to "Tryk på stedet på tegningen"
    "et" -> "Märge plaanil" to "Puuduta vajalikku kohta plaanil"
    "lv" -> "Atzīme plānā" to "Pieskarieties vajadzīgajai vietai plānā"
    "lt" -> "Žyma plane" to "Palieskite reikiamą vietą plane"
    "fr" -> "Repère sur le plan" to "Touchez l’emplacement sur le plan"
    "es" -> "Marca en el plano" to "Toque el lugar en el plano"
    "it" -> "Indicatore sulla planimetria" to "Tocca il punto sulla planimetria"
    "de" -> "Markierung im Grundriss" to "Tippen Sie auf die Stelle im Grundriss"
    "pl" -> "Znacznik na planie" to "Dotknij odpowiedniego miejsca na planie"
    "nl" -> "Markering op de plattegrond" to "Tik op de gewenste plek op de plattegrond"
    "pt" -> "Marcar na planta" to "Toque no local na planta"
    "cs" -> "Označit v plánu" to "Klepněte na místo v plánu"
    "sk" -> "Označiť v pláne" to "Ťuknite na miesto v pláne"
    "hu" -> "Jelölés az alaprajzon" to "Érintse meg a helyet az alaprajzon"
    "ro" -> "Marcați pe plan" to "Atingeți locul de pe plan"
    "bg" -> "Отбелязване върху плана" to "Докоснете мястото върху плана"
    "hr" -> "Označi na tlocrtu" to "Dodirnite mjesto na tlocrtu"
    "sl" -> "Označi na tlorisu" to "Dotaknite se mesta na tlorisu"
    "el" -> "Σήμανση στην κάτοψη" to "Αγγίξτε τη θέση στην κάτοψη"
    "uk" -> "Позначити на плані" to "Торкніться місця на плані"
    else -> "Mark on plan" to "Tap the location on the plan"
}

@Composable
fun PlanPinButton(
    reportId: String, number: Int, pin: PlanPin?, pages: List<ReportPlanPage>,
    allPins: List<NumberedPlanPin>, photoNumber: Int? = null, semanticTag: String = "",
    onNoPlan: (() -> Unit)? = null, onOpen: (() -> Unit)? = null, onChange: (PlanPin?) -> Unit
) {
    val available = pages.filter { it.valid() }.distinctBy { it.snapshotName }
    val context = LocalContext.current
    val requestWork = fi.vladi.tarkastuspoytakirja.LocalRequestWork.current
    val language = AppLanguage.selected(context)
    val words = pinLabels(language)
    val targetName = if (photoNumber == null) words.first else words.first + " · " +
        androidx.compose.ui.res.stringResource(fi.vladi.tarkastuspoytakirja.R.string.ui_photos)
    val label = photoNumber?.let { "$number.$it" } ?: number.toString()
    val tag = if (semanticTag.isEmpty()) Modifier else Modifier.testTag(semanticTag)
    if (available.isEmpty()) {
        if (onNoPlan != null) OutlinedButton(onClick = { if (requestWork()) onNoPlan() },
            modifier = Modifier.fillMaxWidth().then(tag)) { Text("$targetName · " + planLabels(language).add) }
        return
    }
    val current = pin?.takeIf { saved -> saved.valid() && available.any { it.snapshotName == saved.snapshotName && it.page == saved.page } }
    var open by remember(reportId, semanticTag) { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(onClick = { if (requestWork()) { if (onOpen == null) open = true else onOpen() } },
            modifier = Modifier.weight(1f).then(tag)) {
            Text(if (current == null) targetName else "#$label · ${current.title} · ${current.page + 1}")
        }
        if (current != null) TextButton(onClick = { if (requestWork()) onChange(null) }) { Text(FollowUpLabels.text("clear", language)) }
    }
    if (open) PinPicker(reportId, number, current, available, allPins, photoNumber, targetName,
        onBack = { open = false }, onSave = { updated -> onChange(updated); open = false })
}

@Composable
internal fun PlanPinEditorDialog(
    reportId: String, number: Int, pin: PlanPin?, pages: List<ReportPlanPage>,
    allPins: List<NumberedPlanPin>, photoNumber: Int?, onBack: () -> Unit, onSave: (PlanPin) -> Unit
) {
    val context = LocalContext.current
    val name = pinLabels(AppLanguage.selected(context)).first
    val targetName = if (photoNumber == null) name else name + " · " +
        androidx.compose.ui.res.stringResource(fi.vladi.tarkastuspoytakirja.R.string.ui_photos)
    val existing = pin?.takeIf { saved -> saved.valid() && pages.any { it.snapshotName == saved.snapshotName && it.page == saved.page } }
    PinPicker(reportId, number, existing, pages, allPins, photoNumber, targetName, onBack, onSave)
}

@Composable
private fun PinPicker(reportId: String, number: Int, original: PlanPin?, pages: List<ReportPlanPage>,
    allPins: List<NumberedPlanPin>, photoNumber: Int?, targetName: String,
    onBack: () -> Unit, onSave: (PlanPin) -> Unit) {
    val context = LocalContext.current
    val language = AppLanguage.selected(context)
    val labels = planLabels(language)
    val words = pinLabels(language)
    val requestWork = fi.vladi.tarkastuspoytakirja.LocalRequestWork.current
    var selected by remember { mutableStateOf(pages.firstOrNull { it.snapshotName == original?.snapshotName } ?: pages.first()) }
    var point by remember { mutableStateOf(original?.let { Offset(it.x, it.y) }) }
    Dialog(onDismissRequest = onBack, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        // Load in the visible dialog's composition. Each page owns a fresh state;
        // a superseded request cannot publish into the next page or marker.
        val requestedPage = selected
        var loadedBitmap by remember(reportId, requestedPage) { mutableStateOf<Bitmap?>(null) }
        var loadFailed by remember(reportId, requestedPage) { mutableStateOf(false) }
        LaunchedEffect(reportId, requestedPage) {
            val decoded = kotlinx.coroutines.withTimeoutOrNull(12000) {
                withContext(Dispatchers.IO) {
                    runCatching { PlanPinStore.loadDisplay(context, reportId, requestedPage) }.getOrNull()
                }
            }
            loadedBitmap = decoded
            loadFailed = decoded == null
        }
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onBack) { Text("← " + labels.back) }
                    Text(targetName + " #" + (photoNumber?.let { "$number.$it" } ?: number.toString()), modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                }
                var menu by remember { mutableStateOf(false) }
                Box {
                    OutlinedButton(onClick = { menu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("${selected.title} · ${selected.page + 1}")
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        pages.forEach { item ->
                            DropdownMenuItem(text = { Text("${item.title} · ${item.page + 1}") }, onClick = {
                                menu = false
                                if (selected.snapshotName != item.snapshotName) {
                                    selected = item
                                    point = original?.takeIf { it.snapshotName == item.snapshotName }?.let { Offset(it.x, it.y) }
                                }
                            })
                        }
                    }
                }
                val bitmap = loadedBitmap
                Button(onClick = {
                    if (!requestWork()) return@Button
                    val position = point ?: return@Button
                    val pin = selected.pin(position.x, position.y)
                    if (pin.valid()) onSave(pin)
                }, modifier = Modifier.fillMaxWidth().testTag("plan-pin-save"), enabled = bitmap != null && point != null) { Text(labels.save) }
                if (bitmap != null) {
                    val otherPins = allPins.filter { !it.sameTarget(number, photoNumber) && it.pin.snapshotName == selected.snapshotName && it.pin.valid() }
                    val current = point?.let {
                        NumberedPlanPin(number, selected.pin(it.x, it.y), allPins.firstOrNull { marker -> marker.sameTarget(number, photoNumber) }?.status.orEmpty(), photoNumber = photoNumber)
                    }
                    Text(words.second, style = MaterialTheme.typography.bodySmall)
                    key(selected.snapshotName) {
                        PlanPinCanvas(bitmap, otherPins + listOfNotNull(current), Modifier.weight(1f).testTag("plan-pin-canvas")) { x, y -> point = Offset(x, y) }
                    }
                } else Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (loadFailed) Text(labels.error)
                    else LinearProgressIndicator(
                        progress = { 0f },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp)
                    )
                }

            }
        }
    }
}

/** Draw and hit-test in the exact same fitted rectangle; zoom does not change stored coordinates. */
@Composable
internal fun PlanPinCanvas(bitmap: Bitmap, pins: List<NumberedPlanPin>, modifier: Modifier, onTap: ((Float, Float) -> Unit)?) {
    var zoom by remember { mutableStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    val transform = rememberTransformableState { scale, move, _ ->
        zoom = (zoom * scale).coerceIn(1f, 6f)
        pan = if (zoom == 1f) Offset.Zero else pan + move
    }
    BoxWithConstraints(modifier.fillMaxWidth().clipToBounds().transformable(transform), contentAlignment = Alignment.Center) {
        val aspect = bitmap.width.toFloat() / bitmap.height
        val width = minOf(maxWidth, maxHeight * aspect)
        val height = width / aspect
        val tap = rememberUpdatedState(onTap)
        Box(Modifier.size(width, height).graphicsLayer {
            scaleX = zoom; scaleY = zoom; translationX = pan.x; translationY = pan.y
        }.pointerInput(Unit) {
            detectTapGestures { position ->
                if (size.width > 0 && size.height > 0) tap.value?.invoke(
                    (position.x / size.width).coerceIn(0f, 1f), (position.y / size.height).coerceIn(0f, 1f))
            }
        }) {
            Image(bitmap.asImageBitmap(), null, Modifier.matchParentSize(), contentScale = ContentScale.FillBounds)
            Canvas(Modifier.matchParentSize()) {
                val radius = 13.dp.toPx() / zoom
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = android.graphics.Color.WHITE
                    textSize = radius
                    textAlign = Paint.Align.CENTER
                    typeface = android.graphics.Typeface.DEFAULT_BOLD
                }
                pins.filter { it.pin.valid() }.forEach { marker ->
                    val center = Offset(size.width * marker.pin.x, size.height * marker.pin.y)
                    drawCircle(Color.White, radius + 1.5.dp.toPx() / zoom, center)
                    drawCircle(Color(PlanPinStore.color(marker.status)), radius, center)
                    paint.textSize = radius
                    val measured = paint.measureText(marker.label)
                    if (measured > 1.7f * radius) paint.textSize *= 1.7f * radius / measured
                    drawIntoCanvas { canvas -> canvas.nativeCanvas.drawText(marker.label, center.x,
                        center.y - (paint.ascent() + paint.descent()) / 2f, paint) }
                }
            }
        }
    }
}

@Composable
fun ReportPlanOverview(reportId: String, pins: List<NumberedPlanPin>, pages: List<ReportPlanPage>, onSelect: (NumberedPlanPin) -> Unit) {
    val valid = pins.filter { it.pin.valid() }
    if (valid.isEmpty()) return
    val context = LocalContext.current
    val language = AppLanguage.selected(context)
    val labels = planLabels(language)
    var open by remember { mutableStateOf(false) }
    var selectedName by remember { mutableStateOf<String?>(null) }
    OutlinedButton(onClick = { selectedName = null; open = true }, modifier = Modifier.fillMaxWidth()) {
        Text(pinLabels(language).first + " · " + valid.size)
    }
    if (!open) return
    val groups = valid.groupBy { it.pin.snapshotName }
    val group = groups[selectedName]
    val bitmap by produceState<Bitmap?>(null, reportId, selectedName, pages) {
        value = null
        value = selectedName?.let { name ->
            val page = pages.firstOrNull { it.snapshotName == name }
            withContext(Dispatchers.IO) {
                runCatching { if (page != null) PlanPinStore.loadDisplay(context, reportId, page)
                    else PlanPinStore.load(context, reportId, name) }.getOrNull()
            }
        }
    }
    Dialog(onDismissRequest = { open = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { if (selectedName == null) open = false else selectedName = null }) { Text("← " + labels.back) }
                    Text(group?.firstOrNull()?.pin?.let { it.title + " · " + (it.page + 1) } ?: labels.plans,
                        modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                }
                if (group == null) {
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                        groups.forEach { (name, markers) ->
                            val pin = markers.first().pin
                            OutlinedButton(onClick = { selectedName = name }, modifier = Modifier.fillMaxWidth()) {
                                Text("${pin.title} · ${pin.page + 1} · ${markers.size}")
                            }
                        }
                    }
                } else {
                    val image = bitmap
                    if (image != null) key(selectedName) {
                        PlanPinCanvas(image, group, Modifier.weight(1f)) { x, y ->
                            val closest = group.minByOrNull {
                                val dx = (it.pin.x - x) * image.width
                                val dy = (it.pin.y - y) * image.height
                                dx * dx + dy * dy
                            }
                            if (closest != null) {
                                val dx = (closest.pin.x - x) * image.width
                                val dy = (closest.pin.y - y) * image.height
                                val threshold = maxOf(image.width, image.height) * 0.06f
                                if (dx * dx + dy * dy <= threshold * threshold) {
                                    open = false
                                    onSelect(closest)
                                }
                            }
                        }
                    } else Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(labels.error)
                    }
                    Column(Modifier.heightIn(max = 160.dp).verticalScroll(rememberScrollState())) {
                        group.forEach { marker ->
                            TextButton(onClick = { open = false; onSelect(marker) }, modifier = Modifier.fillMaxWidth()) {
                                Text(listOf("#${marker.label}", FollowUpLabels.value(marker.status, language), marker.description)
                                    .filter { it.isNotBlank() }.joinToString(" · "))
                            }
                        }
                    }
                }
            }
        }
    }
}
