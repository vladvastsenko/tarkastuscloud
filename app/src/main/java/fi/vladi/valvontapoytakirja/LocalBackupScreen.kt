package fi.vladi.valvontapoytakirja
import fi.vladi.tarkastuspoytakirja.SuiteOutlinedButton as OutlinedButton
import fi.vladi.tarkastuspoytakirja.SuiteButton as Button
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import fi.vladi.tarkastuspoytakirja.AppLanguage
import fi.vladi.valvontapoytakirja.cloud.CloudBackupManager
import fi.vladi.valvontapoytakirja.cloud.isGoogleDriveZipDestination
import kotlinx.coroutines.*

internal fun localBackupLabels(language: String): List<String> = when(language) {
    "fi" -> listOf("Paikallinen varmuuskopio", "Tallenna ZIP", "Palauta ZIP", "Korvataanko nykyiset tiedot?", "Valmis", "Toiminto epäonnistui")
    "ru" -> listOf("Локальная резервная копия", "Сохранить ZIP", "Восстановить ZIP", "Заменить текущие данные приложения?", "Готово", "Ошибка операции")
    "sv" -> listOf("Lokal säkerhetskopia", "Spara ZIP", "Återställ ZIP", "Ersätta aktuella data?", "Klart", "Åtgärden misslyckades")
    "nb" -> listOf("Lokal sikkerhetskopi", "Lagre ZIP", "Gjenopprett ZIP", "Erstatte gjeldende data?", "Ferdig", "Operasjonen mislyktes")
    "da" -> listOf("Lokal sikkerhedskopi", "Gem ZIP", "Gendan ZIP", "Erstatte aktuelle data?", "Færdig", "Handlingen mislykkedes")
    "et" -> listOf("Kohalik varukoopia", "Salvesta ZIP", "Taasta ZIP", "Asendada praegused andmed?", "Valmis", "Toiming ebaõnnestus")
    "lv" -> listOf("Lokālā rezerves kopija", "Saglabāt ZIP", "Atjaunot ZIP", "Aizstāt pašreizējos datus?", "Pabeigts", "Darbība neizdevās")
    "lt" -> listOf("Vietinė atsarginė kopija", "Išsaugoti ZIP", "Atkurti ZIP", "Pakeisti dabartinius duomenis?", "Atlikta", "Veiksmas nepavyko")
    "fr" -> listOf("Sauvegarde locale", "Enregistrer ZIP", "Restaurer ZIP", "Remplacer les données actuelles ?", "Terminé", "Échec de l’opération")
    "es" -> listOf("Copia local", "Guardar ZIP", "Restaurar ZIP", "¿Reemplazar los datos actuales?", "Completado", "Error de operación")
    "it" -> listOf("Backup locale", "Salva ZIP", "Ripristina ZIP", "Sostituire i dati attuali?", "Completato", "Operazione non riuscita")
    "de" -> listOf("Lokale Sicherung", "ZIP speichern", "ZIP wiederherstellen", "Aktuelle Daten ersetzen?", "Fertig", "Vorgang fehlgeschlagen")
    "pl" -> listOf("Kopia lokalna", "Zapisz ZIP", "Przywróć ZIP", "Zastąpić bieżące dane?", "Gotowe", "Operacja nie powiodła się")
    "nl" -> listOf("Lokale back-up", "ZIP opslaan", "ZIP herstellen", "De huidige appgegevens vervangen?", "Voltooid", "Bewerking mislukt")
    "pt" -> listOf("Cópia de segurança local", "Guardar ZIP", "Restaurar ZIP", "Substituir os dados atuais da aplicação?", "Concluído", "Falha da operação")
    "cs" -> listOf("Místní záloha", "Uložit ZIP", "Obnovit ZIP", "Nahradit aktuální data aplikace?", "Dokončeno", "Operace se nezdařila")
    "sk" -> listOf("Miestna záloha", "Uložiť ZIP", "Obnoviť ZIP", "Nahradiť aktuálne údaje aplikácie?", "Dokončené", "Operácia zlyhala")
    "hu" -> listOf("Helyi biztonsági mentés", "ZIP mentése", "ZIP visszaállítása", "Felülírja az alkalmazás jelenlegi adatait?", "Befejezve", "Sikertelen művelet")
    "ro" -> listOf("Copie de siguranță locală", "Salvați ZIP", "Restaurați ZIP", "Înlocuiți datele curente ale aplicației?", "Finalizat", "Operațiune eșuată")
    "bg" -> listOf("Локално резервно копие", "Запазване на ZIP", "Възстановяване от ZIP", "Замяна на текущите данни на приложението?", "Завършено", "Неуспешна операция")
    "hr" -> listOf("Lokalna sigurnosna kopija", "Spremi ZIP", "Vrati ZIP", "Zamijeniti trenutačne podatke aplikacije?", "Dovršeno", "Radnja nije uspjela")
    "sl" -> listOf("Lokalna varnostna kopija", "Shrani ZIP", "Obnovi ZIP", "Zamenjati trenutne podatke aplikacije?", "Končano", "Postopek ni uspel")
    "el" -> listOf("Τοπικό αντίγραφο ασφαλείας", "Αποθήκευση ZIP", "Επαναφορά ZIP", "Να αντικατασταθούν τα τρέχοντα δεδομένα της εφαρμογής;", "Ολοκληρώθηκε", "Η ενέργεια απέτυχε")
    "uk" -> listOf("Локальна резервна копія", "Зберегти ZIP", "Відновити ZIP", "Замінити поточні дані застосунку?", "Завершено", "Помилка операції")
    else -> listOf("Local backup", "Save ZIP", "Restore ZIP", "Replace current app data?", "Completed", "Operation failed")
}
/** The free ZIP exporter opens the on-device Android document roots. */
internal class CreateLocalZip : ActivityResultContracts.CreateDocument("application/zip") {
    override fun createIntent(context: Context, input: String): Intent =
        super.createIntent(context, input).putExtra(Intent.EXTRA_LOCAL_ONLY, true)
}

@Composable
internal fun LocalBackupScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val requestWork = fi.vladi.tarkastuspoytakirja.LocalRequestWork.current
    val l = localBackupLabels(AppLanguage.selected(context))
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var restore by remember { mutableStateOf<Uri?>(null) }
    fun operate(reload: Boolean = false, action: () -> Unit) {
        busy = true
        scope.launch {
            try { withContext(Dispatchers.IO) { action() }; status = l[4]; if (reload) (context as? android.app.Activity)?.recreate() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                android.util.Log.w("LocalBackup", "Backup operation failed", e)
                status = l[5]
            }
            finally { busy = false }
        }
    }
    val save = rememberLauncherForActivityResult(CreateLocalZip()) { uri ->
        if (uri != null) {
            if (isGoogleDriveZipDestination(uri)) status = l[5]
            // The picker already created the file: finish the accepted local write even if
            // connectivity changed after the user opened the picker.
            else operate { CloudBackupManager.backupToDocument(context, uri) }
        }
    }
    val retained = remember { CloudBackupManager.retainedCopies(context) }
    var selectedCopy by rememberSaveable { mutableStateOf("") }
    val exportCopy = rememberLauncherForActivityResult(CreateLocalZip()) { uri ->
        if (uri != null && selectedCopy.isNotBlank()) {
            if (isGoogleDriveZipDestination(uri)) status = l[5]
            else {
                val name = selectedCopy
                operate { CloudBackupManager.exportRetainedCopy(context,name,uri) }
            }
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> restore = uri }
    BackHandler { if (!busy) onBack() }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(l[0], style = MaterialTheme.typography.headlineMedium)
        Button(onClick = { if (requestWork()) save.launch("TarkastusCloud_backup_${System.currentTimeMillis()}.zip") }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(l[1]) }
        OutlinedButton(onClick = { if (requestWork()) open.launch(arrayOf("application/zip","application/octet-stream")) }, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(l[2]) }
        retained.forEach { copy ->
            OutlinedButton(onClick = {
                if (!requestWork()) return@OutlinedButton
                selectedCopy = copy.name
                exportCopy.launch("TarkastusCloud_${copy.name}.zip")
            }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text(l[1] + " · " + recoveryLabels(AppLanguage.selected(context))[0] + " · " +
                    java.text.DateFormat.getDateTimeInstance().format(java.util.Date(copy.lastModified())) + " · " + copy.name.takeLast(8))
            }
        }
        if (busy) CircularProgressIndicator()
        Text(status)
        OutlinedButton(onClick = onBack, enabled = !busy) { Text(stringResource(R.string.back)) }
    }
    restore?.let { uri ->
        AlertDialog(onDismissRequest = { restore = null }, text = { Text(l[3]) },
            confirmButton = { TextButton(onClick = { if (requestWork()) { restore = null; operate(reload = true) { CloudBackupManager.restoreFromUri(context, uri) } } }) { Text(stringResource(R.string.cloud_restore)) } },
            dismissButton = { TextButton(onClick = { restore = null }) { Text(stringResource(R.string.cancel)) } })
    }
}
