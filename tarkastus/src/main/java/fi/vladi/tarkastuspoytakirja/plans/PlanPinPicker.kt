package fi.vladi.tarkastuspoytakirja.plans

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
    else -> "Mark on plan" to "Tap the location on the plan"
}

@Composable
fun PlanPinButton(siteId: String, reportId: String, number: Int, pin: PlanPin?,
    allPins: List<NumberedPlanPin>, onChange: (PlanPin?) -> Unit) {
    if (!SitePlanStore.validSite(siteId) && pin == null) return
    val context = LocalContext.current
    val language = AppLanguage.selected(context)
    val words = pinLabels(language)
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.weight(1f)) {
            Text(if (pin == null) words.first else "#$number · ${pin.title} · ${pin.page + 1}")
        }
        if (pin != null) TextButton(onClick = { onChange(null) }) { Text(FollowUpLabels.text("clear", language)) }
    }
    if (open) PinPicker(siteId, reportId, number, pin, allPins, onBack = { open = false },
        onSave = { updated -> onChange(updated); open = false })
}

@Composable
private fun PinPicker(siteId: String, reportId: String, number: Int, original: PlanPin?,
    allPins: List<NumberedPlanPin>, onBack: () -> Unit, onSave: (PlanPin) -> Unit) {
    val context = LocalContext.current
    val language = AppLanguage.selected(context)
    val labels = planLabels(language)
    val words = pinLabels(language)
    val scope = rememberCoroutineScope()
    val plans by produceState<List<SitePlan>?>(null, siteId) {
        value = withContext(Dispatchers.IO) { SitePlanStore.list(context, siteId) }
    }
    var selected by remember { mutableStateOf<SitePlan?>(null) }
    var page by remember { mutableStateOf(0) }
    var point by remember { mutableStateOf<Offset?>(null) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(plans) {
        val match = plans?.firstOrNull { original?.snapshotName?.substringBefore('_') == it.id }
        if (match != null && selected == null) {
            selected = match
            page = original?.page ?: 0
            point = original?.let { Offset(it.x, it.y) }
        }
    }
    val plan = selected
    val pages by produceState(0, plan) {
        value = if (plan == null) 0 else withContext(Dispatchers.IO) { runCatching { SitePlanStore.pages(plan) }.getOrDefault(-1) }
    }
    val result by produceState<Result<Bitmap>?>(null, plan, page, original) {
        value = null
        if (plan != null) value = withContext(Dispatchers.IO) { runCatching { SitePlanStore.render(plan, page) } }
        else if (original != null) value = withContext(Dispatchers.IO) {
            runCatching { checkNotNull(PlanPinStore.load(context, reportId, original.snapshotName)) }
        }
    }
    Dialog(onDismissRequest = { if (!busy) onBack() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onBack, enabled = !busy) { Text("← " + labels.back) }
                    Text(words.first + " #$number", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                }
                var menu by remember { mutableStateOf(false) }
                Box {
                    OutlinedButton(onClick = { menu = true }, enabled = !busy && !plans.isNullOrEmpty(), modifier = Modifier.fillMaxWidth()) {
                        Text(plan?.title ?: original?.title ?: labels.plans)
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        plans.orEmpty().forEach { item ->
                            DropdownMenuItem(text = { Text(item.title) }, onClick = {
                                menu = false; selected = item; page = 0; point = null; failed = false
                            })
                        }
                    }
                }
                if (pages > 1) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = { page--; point = null }, enabled = page > 0 && !busy) { Text("‹") }
                    Text("${page + 1} / $pages")
                    TextButton(onClick = { page++; point = null }, enabled = page < pages - 1 && !busy) { Text("›") }
                }
                val bitmap = result?.getOrNull()
                val name = plan?.let { PlanPinStore.snapshotName(it, page) } ?: original?.snapshotName
                val otherPins = allPins.filter { it.number != number && it.pin.snapshotName == name && it.pin.valid() }
                if (bitmap != null) {
                    val current = point?.let { NumberedPlanPin(number, PlanPin(name.orEmpty(), plan?.title ?: original?.title.orEmpty(), page, it.x, it.y),
                        allPins.firstOrNull { marker -> marker.number == number }?.status.orEmpty()) }
                        ?: original?.takeIf { plan == null && it.valid() }?.let { NumberedPlanPin(number, it) }
                    Text(words.second, style = MaterialTheme.typography.bodySmall)
                    key(name) {
                        PlanPinCanvas(bitmap, otherPins + listOfNotNull(current), Modifier.weight(1f),
                            onTap = if (busy) null else { x, y -> point = Offset(x, y) })
                    }
                } else Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    when {
                        result?.isFailure == true || pages < 0 -> Text(labels.error)
                        plans == null || plan != null || original != null -> CircularProgressIndicator()
                        plans.isNullOrEmpty() -> Text(labels.empty)
                        else -> Column(Modifier.verticalScroll(rememberScrollState())) {
                            plans.orEmpty().forEach { item ->
                                TextButton(onClick = { selected = item; page = 0; point = null }) { Text(item.title) }
                            }
                        }
                    }
                }
                if (failed) Text(labels.error, color = MaterialTheme.colorScheme.error)
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                Button(onClick = {
                    val position = point ?: return@Button
                    val image = bitmap ?: return@Button
                    busy = true; failed = false
                    scope.launch {
                        try {
                            val pin = if (plan == null) checkNotNull(original).copy(x = position.x, y = position.y)
                            else withContext(Dispatchers.IO) { PlanPinStore.save(context, reportId, plan, page, image, position.x, position.y) }
                            onSave(pin)
                        } catch (cancelled: CancellationException) { throw cancelled }
                        catch (_: Exception) { failed = true }
                        finally { busy = false }
                    }
                }, modifier = Modifier.fillMaxWidth(), enabled = !busy && bitmap != null && point != null) { Text(labels.save) }
            }
        }
    }
}

/** Draw and hit-test in the exact same fitted rectangle; zoom does not change stored coordinates. */
@Composable
private fun PlanPinCanvas(bitmap: Bitmap, pins: List<NumberedPlanPin>, modifier: Modifier, onTap: ((Float, Float) -> Unit)?) {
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
                    drawIntoCanvas { canvas -> canvas.nativeCanvas.drawText(marker.number.toString(), center.x,
                        center.y - (paint.ascent() + paint.descent()) / 2f, paint) }
                }
            }
        }
    }
}

@Composable
fun ReportPlanOverview(reportId: String, pins: List<NumberedPlanPin>, onSelect: (Int) -> Unit) {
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
    val bitmap by produceState<Bitmap?>(null, reportId, selectedName) {
        value = selectedName?.let { name ->
            withContext(Dispatchers.IO) { runCatching { PlanPinStore.load(context, reportId, name) }.getOrNull() }
        }
    }
    Dialog(onDismissRequest = { open = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                                    onSelect(closest.number)
                                }
                            }
                        }
                    } else Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(labels.error)
                    }
                    Column(Modifier.heightIn(max = 160.dp).verticalScroll(rememberScrollState())) {
                        group.forEach { marker ->
                            TextButton(onClick = { open = false; onSelect(marker.number) }, modifier = Modifier.fillMaxWidth()) {
                                Text(listOf("#${marker.number}", FollowUpLabels.value(marker.status, language), marker.description)
                                    .filter { it.isNotBlank() }.joinToString(" · "))
                            }
                        }
                    }
                }
            }
        }
    }
}
