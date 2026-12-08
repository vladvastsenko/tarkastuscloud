package fi.vladi.tarkastuspoytakirja

import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource

@Composable
fun DeleteReportIconButton(onClick: () -> Unit) {
    var confirm by remember { mutableStateOf(false) }
    val language = AppLanguage.selected(LocalContext.current)
    IconButton(onClick = { confirm = true }) {
        Icon(
            painter = painterResource(R.drawable.ic_delete_report),
            contentDescription = stringResource(R.string.ui_delete),
            tint = MaterialTheme.colorScheme.primary
        )
    }
    if (confirm) AlertDialog(
        onDismissRequest = { confirm = false },
        title = { Text(stringResource(R.string.ui_delete)) },
        text = { Text(deleteReportWarning(language)) },
        confirmButton = { TextButton(onClick = { confirm = false; onClick() }) {
            Text(stringResource(R.string.ui_delete), color = MaterialTheme.colorScheme.error)
        } },
        dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.ui_cancel)) } }
    )
}

internal fun deleteReportWarning(language: String): String = when(language) {
    "fi" -> "Poistetaanko raportti ja sen valokuvat pysyvästi?"
    "sv" -> "Vill du radera rapporten och dess foton permanent?"
    "nb" -> "Vil du slette rapporten og bildene permanent?"
    "da" -> "Vil du slette rapporten og dens billeder permanent?"
    "et" -> "Kas kustutada aruanne ja selle fotod jäädavalt?"
    "lv" -> "Vai neatgriezeniski dzēst pārskatu un tā fotoattēlus?"
    "lt" -> "Ar visam laikui ištrinti ataskaitą ir jos nuotraukas?"
    "ru" -> "Удалить отчёт и его фотографии без возможности отмены?"
    "fr" -> "Supprimer définitivement le rapport et ses photos ?"
    "es" -> "¿Eliminar permanentemente el informe y sus fotos?"
    "it" -> "Eliminare definitivamente il rapporto e le sue foto?"
    "de" -> "Bericht und Fotos dauerhaft löschen?"
    "pl" -> "Trwale usunąć raport i jego zdjęcia?"
    "nl" -> "Het rapport en de foto’s definitief verwijderen?"
    "pt" -> "Eliminar permanentemente o relatório e as suas fotografias?"
    "cs" -> "Trvale odstranit protokol a jeho fotografie?"
    "sk" -> "Natrvalo odstrániť protokol a jeho fotografie?"
    "hu" -> "Végleg törli a jelentést és a fényképeit?"
    "ro" -> "Ștergi definitiv raportul și fotografiile sale?"
    "bg" -> "Да се изтрият ли окончателно докладът и снимките му?"
    "hr" -> "Trajno izbrisati izvještaj i njegove fotografije?"
    "sl" -> "Ali želite trajno izbrisati poročilo in pripadajoče fotografije?"
    "el" -> "Να διαγραφούν οριστικά η αναφορά και οι φωτογραφίες της;"
    "uk" -> "Видалити звіт і його фотографії без можливості відновлення?"
    else -> "Permanently delete the report and its photos?"
}
