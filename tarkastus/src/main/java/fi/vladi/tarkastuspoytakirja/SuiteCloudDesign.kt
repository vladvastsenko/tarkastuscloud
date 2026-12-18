package fi.vladi.tarkastuspoytakirja

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Visual tokens only. PDF renderers and launch artwork do not use this theme. */
object SuiteCloudLayout {
    val gutter = 16.dp
    val gap = 8.dp
    val controlHeight = 48.dp
    val menuHeight = 64.dp
    val contentWidth = 760.dp
    val corner = 12.dp
}

private val compactTypography = Typography().let {
    it.copy(
        headlineLarge = it.headlineLarge.copy(fontSize = 24.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
        headlineMedium = it.headlineMedium.copy(fontSize = 24.sp, lineHeight = 28.sp, fontWeight = FontWeight.SemiBold),
        headlineSmall = it.headlineSmall.copy(fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
        titleLarge = it.titleLarge.copy(fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.SemiBold),
        titleMedium = it.titleMedium.copy(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
        bodyLarge = it.bodyLarge.copy(fontSize = 16.sp, lineHeight = 22.sp),
        bodyMedium = it.bodyMedium.copy(fontSize = 16.sp, lineHeight = 22.sp),
        bodySmall = it.bodySmall.copy(fontSize = 14.sp, lineHeight = 20.sp),
        labelLarge = it.labelLarge.copy(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium),
        labelMedium = it.labelMedium.copy(fontSize = 14.sp, lineHeight = 20.sp),
    )
}
private val suiteShapes = Shapes(
    extraSmall = RoundedCornerShape(SuiteCloudLayout.corner),
    small = RoundedCornerShape(SuiteCloudLayout.corner),
    medium = RoundedCornerShape(SuiteCloudLayout.corner),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp),
)

@Composable
fun SuiteCloudTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = SuiteCloudColors, typography = compactTypography, shapes = suiteShapes, content = content)

/** Dark system icons only while a light Suite surface is on screen, never during welcome. */
@Composable
fun SuiteCloudSystemBars(window: android.view.Window) {
    androidx.compose.runtime.DisposableEffect(window) {
        val bars = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
        val oldStatusAppearance = bars.isAppearanceLightStatusBars
        val oldNavigationAppearance = bars.isAppearanceLightNavigationBars
        bars.isAppearanceLightStatusBars = true
        bars.isAppearanceLightNavigationBars = true
        onDispose {
            bars.isAppearanceLightStatusBars = oldStatusAppearance
            bars.isAppearanceLightNavigationBars = oldNavigationAppearance
        }
    }
}

/** Keep short rows and readable line lengths on tablets without constraining media dialogs. */
@Composable
fun SuiteCloudContent(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Surface(Modifier.widthIn(max = SuiteCloudLayout.contentWidth).fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            content()
        }
    }
}

/** Show the original color launcher artwork, without tinting or altering the launcher itself. */
@Composable
fun SuiteCloudHeaderBrand() {
    Image(
        painter = painterResource(R.drawable.tarkastus_cloud_header),
        contentDescription = "Tarkastus Cloud",
        modifier = Modifier.size(32.dp).testTag("suite-cloud-brand"),
    )
}

/** The compact product mark remains visible while long reports and settings scroll. */
@Composable
fun SuiteCloudPage(
    spacing: Dp = SuiteCloudLayout.gap,
    brandActions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.primary,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = SuiteCloudLayout.gutter, vertical = SuiteCloudLayout.gap),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(SuiteCloudLayout.gap),
            ) {
                Box(Modifier.weight(1f)) { SuiteCloudHeaderBrand() }
                brandActions()
            }
        }
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(SuiteCloudLayout.gutter),
            verticalArrangement = Arrangement.spacedBy(spacing),
            content = content,
        )
    }
}

@Composable
fun SuiteButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    content: @Composable RowScope.() -> Unit,
) = Button(
    onClick = onClick, modifier = modifier.heightIn(min = SuiteCloudLayout.controlHeight),
    enabled = enabled, shape = MaterialTheme.shapes.small, colors = colors,
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp), content = content,
)

@Composable
fun SuiteOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.surface),
    content: @Composable RowScope.() -> Unit,
) = OutlinedButton(
    onClick = onClick, modifier = modifier.heightIn(min = SuiteCloudLayout.controlHeight),
    enabled = enabled, shape = MaterialTheme.shapes.small, colors = colors,
    border = BorderStroke(1.dp, if (enabled) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.outlineVariant),
    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp), content = content,
)

@Composable
fun SuiteCard(
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = MaterialTheme.shapes.medium,
    content: @Composable ColumnScope.() -> Unit,
) = Card(
    modifier = modifier, shape = shape,
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    content = content,
)

enum class SuiteCloudSymbol { Inspection, FreeReport, Collection, Settings, Person, Language, Pdf, Backup, Premium, Drive, Guide, Folder, Add, Defect, Handover, Warranty, Visit, Supervision }

@Composable
fun SuiteCloudMenuCard(
    title: String, symbol: SuiteCloudSymbol, onClick: () -> Unit,
    modifier: Modifier = Modifier, enabled: Boolean = true,
    iconTint: androidx.compose.ui.graphics.Color? = null,
) {
    Card(
        onClick = onClick, enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = SuiteCloudLayout.menuHeight),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = SuiteCloudLayout.menuHeight).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SuiteCloudIcon(symbol, tint = if (enabled) iconTint ?: MaterialTheme.colorScheme.primary else LocalContentColor.current)
            Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Start)
        }
    }
}

@Composable
fun SuiteSettingsButton(label: String, onClick: () -> Unit) = IconButton(
    modifier = Modifier.size(SuiteCloudLayout.controlHeight)
        .background(MaterialTheme.colorScheme.surface, MaterialTheme.shapes.small)
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.small)
        .testTag("suite-management")
        .semantics { contentDescription = label },
    onClick = onClick,
) { SuiteCloudIcon(SuiteCloudSymbol.Settings) }

@Composable
fun SuiteCloudIcon(symbol: SuiteCloudSymbol, tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.primary) {
    val ink = tint
    Canvas(Modifier.size(24.dp)) {
        fun x(n: Float): Float = size.width * n / 24f
        fun p(a: Float, b: Float) = Offset(x(a), x(b))
        val outline = Stroke(width = x(1.65f), cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun path(vararg coords: Int) {
            val shape = Path().apply {
                moveTo(x(coords[0].toFloat()), x(coords[1].toFloat()))
                for (i in 2 until coords.size step 2) lineTo(x(coords[i].toFloat()), x(coords[i+1].toFloat()))
            }
            drawPath(shape, ink, style = outline)
        }
        fun box(a: Float, b: Float, c: Float, d: Float) =
            drawRoundRect(ink, p(a,b), Size(x(c-a),x(d-b)), CornerRadius(x(2f)), style = outline)
        fun ring(a: Float, b: Float, radius: Float) = drawCircle(ink, x(radius), p(a,b), style = outline)
        when (symbol) {
            SuiteCloudSymbol.Inspection -> {
                box(4f, 4f, 20f, 21f)
                box(8f, 2f, 16f, 7f)
                path(8, 14, 11, 17, 17, 11)
            }
            SuiteCloudSymbol.FreeReport -> {
                path(12, 21, 4, 21, 4, 3, 14, 3, 18, 7, 18, 10); path(14, 3, 14, 7, 18, 7)
                path(11, 18, 17, 12, 20, 15, 14, 21, 10, 22, 11, 18)
            }
            SuiteCloudSymbol.Collection -> {
                path(3, 6, 3, 20, 21, 20, 21, 8, 11, 8, 9, 5, 3, 5, 3, 6); path(7, 13, 17, 13); path(7, 16, 15, 16)
            }
            SuiteCloudSymbol.Settings -> {
                val gear = Path()
                for (i in 0 until 40) {
                    val angle = 2.0 * PI * i / 40 - PI / 2
                    val radius = if (i % 5 in 1..3) 9.5f else 7.3f
                    val point = p(12f + (radius*cos(angle)).toFloat(), 12f + (radius*sin(angle)).toFloat())
                    if (i == 0) gear.moveTo(point.x, point.y) else gear.lineTo(point.x,point.y)
                }
                gear.close()
                drawPath(gear, ink, style = outline); ring(12f,12f,3.2f)
            }
            SuiteCloudSymbol.Person -> {
                ring(12f, 7f, 3.5f); path(4, 21, 4, 18, 8, 14, 16, 14, 20, 18, 20, 21, 4, 21)
            }
            SuiteCloudSymbol.Language -> {
                ring(12f, 12f, 9f); path(3, 12, 21, 12); path(12, 3, 8, 8, 8, 16, 12, 21, 16, 16, 16, 8, 12, 3)
            }
            SuiteCloudSymbol.Pdf -> {
                path(5, 3, 14, 3, 19, 8, 19, 21, 5, 21, 5, 3); path(14, 3, 14, 8, 19, 8); path(8, 12, 16, 12); path(8, 16, 16, 16)
            }
            SuiteCloudSymbol.Backup -> {
                box(4f, 11f, 20f, 21f); path(12, 3, 12, 15); path(8, 11, 12, 15, 16, 11); path(8, 18, 16, 18)
            }
            SuiteCloudSymbol.Premium -> {
                path(3, 8, 7, 4, 17, 4, 21, 8, 12, 21, 3, 8, 21, 8); path(8, 8, 12, 21, 16, 8)
            }
            SuiteCloudSymbol.Drive -> {
                path(9, 3, 15, 3, 22, 16, 19, 21, 5, 21, 2, 16, 9, 3); path(9, 3, 16, 16, 22, 16); path(12, 9, 5, 21); path(7, 16, 16, 16)
            }
            SuiteCloudSymbol.Folder -> {
                path(3, 5, 9, 5, 11, 8, 21, 8, 21, 20, 3, 20, 3, 5)
            }
            SuiteCloudSymbol.Add -> {
                path(12, 4, 12, 20); path(4, 12, 20, 12)
            }
            SuiteCloudSymbol.Defect -> {
                path(12, 3, 22, 21, 2, 21, 12, 3); path(12, 10, 12, 14); ring(12f, 17.5f, .4f)
            }
            SuiteCloudSymbol.Handover -> {
                box(3f, 4f, 21f, 20f); path(6, 12, 10, 16, 18, 8)
            }
            SuiteCloudSymbol.Warranty -> {
                path(12, 2, 20, 6, 20, 14, 17, 18, 12, 22, 7, 18, 4, 14, 4, 6, 12, 2)
                path(8, 12, 11, 15, 16, 10)
            }
            SuiteCloudSymbol.Visit -> {
                path(12, 22, 6, 14, 4, 10, 5, 6, 8, 3, 12, 2, 16, 3, 19, 6, 20, 10, 18, 14, 12, 22)
                ring(12f, 9.5f, 3f)
            }
            SuiteCloudSymbol.Supervision -> {
                path(2, 12, 7, 7, 12, 5, 17, 7, 22, 12, 17, 17, 12, 19, 7, 17, 2, 12)
                ring(12f, 12f, 3f)
            }
            SuiteCloudSymbol.Guide -> {
                path(12, 6, 9, 4, 3, 4, 3, 19, 9, 19, 12, 21, 15, 19, 21, 19, 21, 4, 15, 4, 12, 6, 12, 21)
            }
        }
    }
}

/** Side by side only where both actions have room, retaining traversal order when stacked. */
@Composable
fun SuiteActionPair(first: @Composable (Modifier) -> Unit, second: @Composable (Modifier) -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val scale = androidx.compose.ui.platform.LocalDensity.current.fontScale
        if (maxWidth < 360.dp || scale >= 1.3f) {
            Column(verticalArrangement = Arrangement.spacedBy(SuiteCloudLayout.gap)) {
                first(Modifier.fillMaxWidth())
                second(Modifier.fillMaxWidth())
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(SuiteCloudLayout.gap),
                verticalAlignment = Alignment.CenterVertically) {
                first(Modifier.weight(1f))
                second(Modifier.weight(1f))
            }
        }
    }
}


internal fun suiteReportSymbol(id: String): SuiteCloudSymbol = when (id) {
    "defects" -> SuiteCloudSymbol.Defect
    "handover" -> SuiteCloudSymbol.Handover
    "warranty" -> SuiteCloudSymbol.Warranty
    "visit" -> SuiteCloudSymbol.Visit
    "supervision" -> SuiteCloudSymbol.Supervision
    "freeform" -> SuiteCloudSymbol.FreeReport
    "custom" -> SuiteCloudSymbol.Pdf
    else -> SuiteCloudSymbol.Inspection
}

/** Full-width dropdown trigger with space for a wrapping label and a fixed caret. */
@Composable
fun SuiteSelector(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    SuiteOutlinedButton(onClick = onClick, modifier = modifier) {
        Text(label, modifier = Modifier.weight(1f), textAlign = TextAlign.Start)
        Spacer(Modifier.width(8.dp))
        Canvas(Modifier.size(16.dp)) {
            val caret = Path().apply {
                moveTo(size.width * .2f, size.height * .35f)
                lineTo(size.width * .5f, size.height * .65f)
                lineTo(size.width * .8f, size.height * .35f)
            }
            drawPath(caret, color = color,
                style = Stroke(width = 1.65.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
