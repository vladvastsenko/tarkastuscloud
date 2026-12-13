package fi.vladi.valvontapoytakirja

import java.time.LocalTime
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import fi.vladi.valvontapoytakirja.data.ReportRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal object CloudLaunchGreeting {
    const val DURATION_MS = 2_500L

    private data class DayParts(val morning: String, val day: String, val evening: String)

    // The additional planned locales do not change the app language selector.
    private val translations = mapOf(
        "en" to DayParts("Good morning", "Good afternoon", "Good evening"),
        "fi" to DayParts("Huomenta", "Hyvää päivää", "Hyvää iltaa"),
        "ru" to DayParts("Доброе утро", "Добрый день", "Добрый вечер"),
        "et" to DayParts("Tere hommikust", "Tere päevast", "Tere õhtust"),
        "sv" to DayParts("God morgon", "God dag", "God kväll"),
        "nb" to DayParts("God morgen", "God dag", "God kveld"),
        "da" to DayParts("Godmorgen", "Goddag", "Godaften"),
        "it" to DayParts("Buongiorno", "Buon pomeriggio", "Buonasera"),
        "fr" to DayParts("Bonjour", "Bonjour", "Bonsoir"),
        "es" to DayParts("Buenos días", "Buenas tardes", "Buenas noches"),
        "de" to DayParts("Guten Morgen", "Guten Tag", "Guten Abend"),
        "pl" to DayParts("Dzień dobry", "Dzień dobry", "Dobry wieczór"),
        "lt" to DayParts("Labas rytas", "Laba diena", "Labas vakaras"),
        "lv" to DayParts("Labrīt", "Labdien", "Labvakar"),
        "nl" to DayParts("Goedemorgen", "Goedemiddag", "Goedenavond"),
        "pt" to DayParts("Bom dia", "Boa tarde", "Boa noite"),
        "cs" to DayParts("Dobré ráno", "Dobrý den", "Dobrý večer"),
        "sk" to DayParts("Dobré ráno", "Dobrý deň", "Dobrý večer"),
        "hu" to DayParts("Jó reggelt", "Jó napot", "Jó estét"),
        "ro" to DayParts("Bună dimineața", "Bună ziua", "Bună seara"),
        "bg" to DayParts("Добро утро", "Добър ден", "Добър вечер"),
        "hr" to DayParts("Dobro jutro", "Dobar dan", "Dobra večer"),
        "sl" to DayParts("Dobro jutro", "Dober dan", "Dober večer"),
        "el" to DayParts("Καλημέρα", "Καλησπέρα", "Καλησπέρα"),
        "uk" to DayParts("Доброго ранку", "Добрий день", "Добрий вечір")
    )

    val languageCodes: Set<String> get() = translations.keys

    fun deadline(languageChosen: Boolean, restoring: Boolean, elapsedNow: Long): Long =
        if (languageChosen && !restoring) elapsedNow + DURATION_MS else 0L

    fun remaining(deadline: Long, elapsedNow: Long): Long =
        (deadline - elapsedNow).coerceIn(0L, DURATION_MS)

    fun firstName(personalName: String): String =
        personalName.trim().takeWhile { !it.isWhitespace() && !it.isISOControl() }

    fun message(language: String, hour: Int, firstName: String): String {
        val parts = translations[language] ?: translations.getValue("en")
        val greeting = when (hour) {
            in 5..11 -> parts.morning
            in 12..17 -> parts.day
            else -> parts.evening
        }
        return if (firstName.isBlank()) greeting else "$greeting, $firstName"
    }
}

@Composable
internal fun CloudLaunchGreetingScreen(language: String) {
    val context = LocalContext.current
    val hour = remember { LocalTime.now().hour }
    var name by remember { mutableStateOf("") }
    LaunchedEffect(context) {
        name = withContext(Dispatchers.IO) {
            runCatching {
                CloudLaunchGreeting.firstName(ReportRepository(context).loadSettings().inspectorName)
            }.getOrDefault("")
        }
    }
    val message = CloudLaunchGreeting.message(language, hour, name)
    CloudBrandWelcome(Modifier.safeDrawingPadding()) {
        GreetingText(message, Modifier.fillMaxWidth().padding(vertical = 8.dp))
    }
}

/** Fit all of the supplied artwork and keep text/controls off its logo and title. */
@Composable
internal fun CloudBrandWelcome(
    modifier: Modifier = Modifier,
    footer: @Composable () -> Unit
) {
    val aspect = 941f / 1672f
    Box(
        modifier = Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Color(0xFF72B0F8), Color(0xFFE9F4FE), Color(0xFFBDD9FA)))
        ).then(modifier)
    ) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            if (maxWidth > maxHeight) {
                val artWidth = minOf(maxWidth * 0.46f, maxHeight * aspect)
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CloudBrandArtwork(Modifier.width(artWidth).height(artWidth / aspect))
                    Box(Modifier.weight(1f, fill = false).widthIn(max = 360.dp).padding(horizontal = 12.dp)) {
                        footer()
                    }
                }
            } else {
                Column(
                    Modifier.fillMaxSize().padding(bottom = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    CloudBrandArtwork(Modifier.weight(1f, fill = false).fillMaxWidth())
                    Box(Modifier.widthIn(max = 360.dp).fillMaxWidth().padding(horizontal = 12.dp)) {
                        footer()
                    }
                }
            }
        }
    }
}

@Composable
private fun CloudBrandArtwork(modifier: Modifier) {
    Image(
        painter = painterResource(R.drawable.tarkastuscloud),
        contentDescription = null,
        modifier = modifier.testTag("cloud-brand-artwork"),
        contentScale = ContentScale.Fit
    )
}

@Composable
private fun GreetingText(message: String, modifier: Modifier) {
    Text(
        text = message,
        modifier = modifier,
        color = Color(0xFF092C55),
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
}
