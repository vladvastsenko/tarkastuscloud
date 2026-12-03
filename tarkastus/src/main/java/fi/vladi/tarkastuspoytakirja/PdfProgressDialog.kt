package fi.vladi.tarkastuspoytakirja

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

data class PdfProgressText(val title: String, val detail: String, val error: String)

private val pdfProgressTexts = mapOf(
    "en" to PdfProgressText("Creating PDF…", "This may take some time depending on the number of photos and your device’s performance.", "Could not create the PDF. Please try again."),
    "fi" to PdfProgressText("Luodaan PDF-tiedostoa…", "Tämä voi kestää hetken kuvien määrästä ja laitteen suorituskyvystä riippuen.", "PDF-tiedoston luominen epäonnistui. Yritä uudelleen."),
    "sv" to PdfProgressText("Skapar PDF…", "Detta kan ta en stund beroende på antalet foton och enhetens prestanda.", "Det gick inte att skapa PDF-filen. Försök igen."),
    "nb" to PdfProgressText("Oppretter PDF…", "Dette kan ta litt tid, avhengig av antall bilder og enhetens ytelse.", "Kunne ikke opprette PDF-filen. Prøv igjen."),
    "da" to PdfProgressText("Opretter PDF…", "Dette kan tage lidt tid afhængigt af antallet af billeder og enhedens ydeevne.", "PDF-filen kunne ikke oprettes. Prøv igen."),
    "et" to PdfProgressText("PDF-i loomine…", "See võib võtta aega olenevalt fotode arvust ja seadme jõudlusest.", "PDF-i loomine ebaõnnestus. Proovi uuesti."),
    "lv" to PdfProgressText("Tiek veidots PDF…", "Tas var aizņemt kādu laiku atkarībā no fotoattēlu skaita un ierīces veiktspējas.", "Neizdevās izveidot PDF failu. Mēģiniet vēlreiz."),
    "lt" to PdfProgressText("Kuriamas PDF…", "Tai gali užtrukti, priklausomai nuo nuotraukų skaičiaus ir įrenginio našumo.", "Nepavyko sukurti PDF failo. Bandykite dar kartą."),
    "ru" to PdfProgressText("Создание PDF…", "Это может занять некоторое время в зависимости от количества фотографий и производительности устройства.", "Не удалось создать PDF. Попробуйте ещё раз."),
    "fr" to PdfProgressText("Création du PDF…", "Cette opération peut prendre un certain temps selon le nombre de photos et les performances de l’appareil.", "Impossible de créer le PDF. Veuillez réessayer."),
    "es" to PdfProgressText("Creando PDF…", "Esto puede tardar un poco según el número de fotos y el rendimiento del dispositivo.", "No se pudo crear el PDF. Inténtalo de nuevo."),
    "it" to PdfProgressText("Creazione del PDF…", "L’operazione può richiedere del tempo in base al numero di foto e alle prestazioni del dispositivo.", "Impossibile creare il PDF. Riprova."),
    "de" to PdfProgressText("PDF wird erstellt…", "Dies kann je nach Anzahl der Fotos und Leistung des Geräts einige Zeit dauern.", "Die PDF-Datei konnte nicht erstellt werden. Bitte erneut versuchen."),
    "pl" to PdfProgressText("Tworzenie PDF…", "Może to potrwać w zależności od liczby zdjęć i wydajności urządzenia.", "Nie udało się utworzyć pliku PDF. Spróbuj ponownie.")
)

fun pdfProgressText(language: String): PdfProgressText =
    pdfProgressTexts[language] ?: pdfProgressTexts.getValue("en")

@Composable
fun PdfProgressDialog() {
    val labels = pdfProgressText(AppLanguage.selected(LocalContext.current))
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false)
    ) {
        Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(48.dp))
                Text(labels.title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
                Text(labels.detail, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            }
        }
    }
}
