package fi.vladi.valvontapoytakirja.cloud

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import fi.vladi.valvontapoytakirja.R
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Locale

private const val BACKUP_PREFS = "tarkastus_cloud_universal_backup"
private const val DRIVE_TREE_URI = "drive_tree_uri"
private const val PRIVATE_BACKUP_TREE_URI = "private_backup_tree_uri"

// SAF grants can point to an ancestor or descendant of another selected folder.
// Compare tree document IDs, not URI strings, to prevent storing private archives
// anywhere inside a shared company directory (or its parent).
private fun foldersOverlap(first: String?, second: String?): Boolean {
    if (first.isNullOrBlank() || second.isNullOrBlank()) return false
    return runCatching {
        val a = android.provider.DocumentsContract.getTreeDocumentId(Uri.parse(first)).trimEnd('/')
        val b = android.provider.DocumentsContract.getTreeDocumentId(Uri.parse(second)).trimEnd('/')
        val authorityA = Uri.parse(first).authority
        val authorityB = Uri.parse(second).authority
        if (authorityA != authorityB) false
        else a == b || a.startsWith("${b}/") || b.startsWith("${a}/") ||
            a.startsWith("${b}:") || b.startsWith("${a}:")
    }.getOrDefault(first == second)
}

@Composable
fun CloudBackupScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    fun requireConnection(): Boolean {
        if (fi.vladi.valvontapoytakirja.hasValidatedWorkConnection(context)) return true
        android.widget.Toast.makeText(context,
            fi.vladi.valvontapoytakirja.offlineWorkWords(fi.vladi.tarkastuspoytakirja.AppLanguage.selected(context)).title,
            android.widget.Toast.LENGTH_SHORT).show()
        return false
    }
    if (com.google.firebase.auth.FirebaseAuth.getInstance().currentUser == null) {
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.guest_cloud_required))
            Button(onClick = onBack) { Text(stringResource(R.string.back)) }
        }
        return
    }
    val uid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser!!.uid
    val preferences = remember(uid) { context.getSharedPreferences("${BACKUP_PREFS}_$uid", Context.MODE_PRIVATE) }
    var folderUri by remember { mutableStateOf(preferences.getString(DRIVE_TREE_URI, null)) }
    var privateBackupUri by remember { mutableStateOf(preferences.getString(PRIVATE_BACKUP_TREE_URI, null)) }
    var backups by remember { mutableStateOf<List<CloudBackupManager.BackupFile>>(emptyList()) }
    var selectedBackupUri by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf(context.getString(R.string.cloud_no_backups)) }
    var restoreCompleted by remember { mutableStateOf(false) }
    var showRestoreConfirmation by remember { mutableStateOf(false) }
    var showShareGuide by remember { mutableStateOf(false) }
    val labels = when (fi.vladi.tarkastuspoytakirja.AppLanguage.selected(context)) {
        "ru" -> listOf("Личные резервные копии")
        "fi" -> listOf("Henkilökohtaiset varmuuskopiot")
        "sv" -> listOf("Personliga säkerhetskopior")
        "nb" -> listOf("Personlige sikkerhetskopier")
        "da" -> listOf("Personlige sikkerhedskopier")
        "et" -> listOf("Isiklikud varukoopiad")
        "lv" -> listOf("Personīgās rezerves kopijas")
        "lt" -> listOf("Asmeninės atsarginės kopijos")
        "fr" -> listOf("Sauvegardes personnelles")
        "es" -> listOf("Copias personales")
        "it" -> listOf("Backup personali")
        "de" -> listOf("Persönliche Sicherungen")
        "pl" -> listOf("Osobiste kopie zapasowe")
        else -> listOf("Personal backups")
    }
    var syncStatus by remember(uid, folderUri) { mutableStateOf("") }
    var sharedName by remember(folderUri) { mutableStateOf<String?>(null) }
    var privateName by remember(privateBackupUri) { mutableStateOf<String?>(null) }
    LaunchedEffect(folderUri, privateBackupUri) {
        sharedName = withContext(Dispatchers.IO) { folderUri?.let { runCatching { androidx.documentfile.provider.DocumentFile.fromTreeUri(context, Uri.parse(it))?.name }.getOrNull() } }
        privateName = withContext(Dispatchers.IO) { privateBackupUri?.let { runCatching { androidx.documentfile.provider.DocumentFile.fromTreeUri(context, Uri.parse(it))?.name }.getOrNull() } }
    }
    val scope = rememberCoroutineScope()
    androidx.activity.compose.BackHandler { if (!busy) onBack() }

    LaunchedEffect(privateBackupUri, folderUri) {
        val savedUri = privateBackupUri
        if (!savedUri.isNullOrBlank() && !foldersOverlap(savedUri, folderUri)) {
            runCatching { withContext(Dispatchers.IO) { CloudBackupManager.listBackups(context, Uri.parse(savedUri)) } }
                .onSuccess { found ->
                    backups = found
                    selectedBackupUri = found.firstOrNull()?.uri?.toString()
                    status = if (found.isEmpty()) context.getString(R.string.cloud_no_found)
                        else context.getString(R.string.cloud_found_backups, found.size)
                }.onFailure { error ->
                    if (error is kotlinx.coroutines.CancellationException) throw error
                    backups = emptyList()
                    selectedBackupUri = null
                    status = context.getString(R.string.cloud_read_error, context.getString(R.string.cloud_unknown_error))
                }
        } else {
            backups = emptyList()
            selectedBackupUri = null
        }
    }

    val language = fi.vladi.tarkastuspoytakirja.AppLanguage.selected(context)
    val sharedLabels = sharedPdfFolderWords(language)
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val granted = context.contentResolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission }
            val directory = if (granted) androidx.documentfile.provider.DocumentFile.fromTreeUri(context, uri) else null
            if (directory?.isDirectory == true && directory.canRead() &&
                !foldersOverlap(uri.toString(), privateBackupUri)) {
                preferences.edit().putString(DRIVE_TREE_URI, uri.toString()).apply()
                folderUri = uri.toString()
                syncStatus = context.getString(R.string.cloud_drive_selected)
            } else {
                syncStatus = sharedLabels.second
            }
        }
    }
    val privateBackupPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            val granted = runCatching {
                context.contentResolver.takePersistableUriPermission(uri, flags)
                context.contentResolver.persistedUriPermissions.any {
                    it.uri == uri && it.isReadPermission && it.isWritePermission
                }
            }.getOrDefault(false)
            val directory = if (granted) androidx.documentfile.provider.DocumentFile.fromTreeUri(context, uri) else null
            if (granted && directory?.isDirectory == true && directory.canRead() && directory.canWrite() &&
                !foldersOverlap(uri.toString(), folderUri)) {
                preferences.edit().putString(PRIVATE_BACKUP_TREE_URI, uri.toString()).apply()
                privateBackupUri = uri.toString()
                status = context.getString(R.string.cloud_private_backup_selected)
            } else {
                status = context.getString(R.string.cloud_private_backup_invalid)
            }
        }
    }
    val hasPrivateBackupPermission = privateBackupUri?.let { saved ->
        context.contentResolver.persistedUriPermissions.any {
            it.uri.toString() == saved && it.isReadPermission && it.isWritePermission
        }
    } == true
    val privateBackupTree = privateBackupUri?.takeIf { hasPrivateBackupPermission && !foldersOverlap(it, folderUri) }?.let(Uri::parse)
    val hasFolderPermission = folderUri?.let { saved ->
        context.contentResolver.persistedUriPermissions.any { it.uri.toString() == saved && it.isReadPermission }
    } == true
    val selectedTree = folderUri?.takeIf { hasFolderPermission && !foldersOverlap(it, privateBackupUri) }?.let(Uri::parse)
    val openPdfLabel = when (language) {
        "ru" -> "Открыть общую папку PDF"
        "fi" -> "Avaa yhteinen PDF-kansio"
        "sv" -> "Öppna gemensam PDF-mapp"
        "nb", "no" -> "Åpne felles PDF-mappe"
        "da" -> "Åbn fælles PDF-mappe"
        "et" -> "Ava ühine PDF-kaust"
        "lv" -> "Atvērt kopīgo PDF mapi"
        "lt" -> "Atidaryti bendrą PDF aplanką"
        "fr" -> "Ouvrir le dossier PDF partagé"
        "es" -> "Abrir carpeta PDF compartida"
        "it" -> "Apri cartella PDF condivisa"
        "de" -> "Gemeinsamen PDF-Ordner öffnen"
        "pl" -> "Otwórz wspólny folder PDF"
        else -> "Open shared PDF folder"
    }
    var showPdfBrowser by remember(folderUri) { mutableStateOf(false) }
    val selectedBackup = backups.firstOrNull { it.uri.toString() == selectedBackupUri }?.takeIf { privateBackupTree != null }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(onClick = onBack, enabled = !busy) { Text(stringResource(R.string.cloud_back)) }
        Text("Google Drive", style = MaterialTheme.typography.headlineMedium)
        Text(if (language == "ru") "Общие PDF" else "PDF · Google Drive",
            style = MaterialTheme.typography.titleLarge)
        Text(sharedLabels.first, style = MaterialTheme.typography.bodySmall)
        if (busy) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { CircularProgressIndicator(); Text(stringResource(R.string.cloud_processing)) }
        if (syncStatus.isNotBlank()) Text(syncStatus, style = MaterialTheme.typography.bodyMedium)
        if (selectedTree != null) sharedName?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
        Text(if (folderUri.isNullOrBlank()) context.getString(R.string.cloud_folder_missing) else if (!hasFolderPermission || foldersOverlap(folderUri, privateBackupUri)) sharedLabels.second else context.getString(R.string.cloud_folder_selected),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        SharedPdfFolderActions(
            chooseLabel = stringResource(R.string.cloud_choose_folder),
            openLabel = openPdfLabel,
            canOpen = selectedTree != null,
            enabled = !busy,
            onChoose = { if (requireConnection()) folderPicker.launch(null) },
            onOpen = { if (requireConnection()) showPdfBrowser = true }
        )
        Text(stringResource(R.string.cloud_team_access_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.cloud_team_access_hint), style = MaterialTheme.typography.bodySmall)
        OutlinedButton(
            onClick = { showShareGuide = true },
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy
        ) { Text(stringResource(R.string.cloud_invite_teammate)) }
        Text(stringResource(R.string.cloud_invite_hint), style = MaterialTheme.typography.bodySmall)
        androidx.compose.material3.HorizontalDivider()
        Text(labels.single(), style = MaterialTheme.typography.titleLarge)
        Text(status, style = MaterialTheme.typography.bodyMedium)
        if (privateBackupTree != null) privateName?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
        OutlinedButton(onClick = { if (requireConnection()) privateBackupPicker.launch(null) }, modifier = Modifier.fillMaxWidth(), enabled = !busy) {
            Text(stringResource(R.string.cloud_choose_private_backup_folder))
        }
        Text(stringResource(R.string.cloud_private_backup_hint), style = MaterialTheme.typography.bodySmall)
        OutlinedButton(
            onClick = {
                if (!requireConnection()) return@OutlinedButton
                val uri = privateBackupTree
                if (uri == null) status = context.getString(R.string.cloud_private_backup_invalid) else {
                    busy = true
                    scope.launch {
                        status = try {
                            val result = withContext(Dispatchers.IO) { CloudBackupManager.backupToFolder(context, uri) }
                            val refreshed = withContext(Dispatchers.IO) { CloudBackupManager.listBackups(context, uri) }
                            backups = refreshed
                            selectedBackupUri = refreshed.firstOrNull()?.uri?.toString()
                            context.getString(R.string.cloud_backup_saved, result).also { preferences.edit().putString("last_backup_status", it).apply() }
                        } catch (error: Throwable) { if (error is kotlinx.coroutines.CancellationException) throw error; context.getString(R.string.cloud_backup_error, context.getString(R.string.cloud_unknown_error)) }
                        finally { busy = false }
                    }
                }
            }, modifier = Modifier.fillMaxWidth(), enabled = !busy
        ) { Text(stringResource(R.string.cloud_backup)) }

        Text(stringResource(R.string.cloud_backups), style = MaterialTheme.typography.titleMedium)
        if (backups.isEmpty()) {
            Text(stringResource(R.string.cloud_empty))
        } else {
            backups.forEachIndexed { index, backup ->
                Card(Modifier.fillMaxWidth().clickable { selectedBackupUri = backup.uri.toString() }) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = selectedBackupUri == backup.uri.toString(), onClick = { selectedBackupUri = backup.uri.toString() })
                        Column(Modifier.weight(1f)) {
                            Text(if (index == 0) context.getString(R.string.cloud_latest) else formatBackupDate(context, backup.name), style = MaterialTheme.typography.titleSmall)
                            if (index == 0) Text(formatBackupDate(context, backup.name), style = MaterialTheme.typography.bodySmall)
                            Text(stringResource(R.string.cloud_size_label, formatBackupSize(backup.sizeBytes)), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
        OutlinedButton(onClick = { showRestoreConfirmation = true }, modifier = Modifier.fillMaxWidth(),
            enabled = !busy && selectedBackup != null) { Text(stringResource(R.string.cloud_restore_selected)) }
        Text(stringResource(R.string.cloud_restore_hint),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (restoreCompleted) Button(onClick = { (context as? Activity)?.recreate() }, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.cloud_reload))
        }
        OutlinedButton(onClick = onBack, enabled = !busy, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.cloud_back)) }
        Spacer(Modifier.height(8.dp))
    }

    if (selectedTree != null && showPdfBrowser) {
        val stillSelected = {
            com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid == uid &&
                preferences.getString(DRIVE_TREE_URI, null) == selectedTree.toString() &&
                !foldersOverlap(selectedTree.toString(), preferences.getString(PRIVATE_BACKUP_TREE_URI, null))
        }
        SharedPdfBrowser(selectedTree, stillSelected) { showPdfBrowser = false }
    }

    if (showShareGuide) {
        AlertDialog(
            onDismissRequest = { showShareGuide = false },
            title = { Text(stringResource(R.string.cloud_share_guide_title)) },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.cloud_share_guide_steps))
            } },
            confirmButton = {
                TextButton(onClick = {
                    showShareGuide = false
                    val driveIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://drive.google.com/drive/my-drive"))
                    runCatching { context.startActivity(Intent.createChooser(driveIntent, null)) }
                        .onFailure { syncStatus = context.getString(R.string.cloud_read_error, context.getString(R.string.cloud_unknown_error)); android.util.Log.w("TarkastusSync", "Cannot open Drive", it) }
                }) { Text(stringResource(R.string.cloud_share_open_drive)) }
            },
            dismissButton = { TextButton(onClick = { showShareGuide = false }) {
                Text(stringResource(R.string.cloud_cancel))
            } }
        )
    }

    if (showRestoreConfirmation && selectedBackup != null) {
        AlertDialog(
            onDismissRequest = { if (!busy) showRestoreConfirmation = false },
            title = { Text(stringResource(R.string.cloud_confirm_title)) },
            text = { Text(stringResource(R.string.cloud_restore_confirm_details, formatBackupDate(context, selectedBackup.name), formatBackupSize(selectedBackup.sizeBytes))) },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    if (!requireConnection()) return@TextButton
                    showRestoreConfirmation = false
                    busy = true
                    restoreCompleted = false
                    val backupToRestore = selectedBackup
                    val tree = privateBackupTree
                    scope.launch {
                        status = try {
                            check(tree != null) { context.getString(R.string.cloud_private_backup_invalid) }
                            val safetyCopy = withContext(Dispatchers.IO) { CloudBackupManager.backupToFolder(context, tree) }
                            withContext(Dispatchers.IO) { CloudBackupManager.restoreCloudFromUri(context, backupToRestore.uri) }
                            restoreCompleted = true
                            context.getString(R.string.cloud_restore_safety_copy, context.getString(R.string.cloud_restore_success), safetyCopy)
                        } catch (error: Throwable) { if (error is kotlinx.coroutines.CancellationException) throw error;
                            context.getString(R.string.cloud_restore_error, context.getString(R.string.cloud_unknown_error))
                        } finally { busy = false }
                    }
                }) { Text(stringResource(R.string.cloud_restore)) }
            },
            dismissButton = { TextButton(onClick = { showRestoreConfirmation = false }, enabled = !busy) { Text(stringResource(R.string.cloud_cancel)) } }
        )
    }
}

private fun formatBackupDate(context: Context, name: String): String {
    val stamp = name.removePrefix("TarkastusCloud_backup_").removeSuffix(".zip")
    val date = listOf("yyyyMMdd_HHmmss_SSS", "yyyyMMdd_HHmmss").firstNotNullOfOrNull { pattern ->
        runCatching { SimpleDateFormat(pattern, Locale.US).parse(stamp) }.getOrNull()
    }
    return date?.let { SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.getDefault()).format(it) } ?: context.getString(R.string.cloud_date_missing)
}

private fun formatBackupSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format(Locale.getDefault(), "%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> String.format(Locale.getDefault(), "%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}

private fun sharedPdfFolderWords(language: String): Pair<String, String> = when (language) {
    "ru" -> "Загрузите готовый PDF вручную через приложение Google Drive. В Tarkastus выберите папку и нажмите «Открыть общую папку PDF». Приложение не выгружает в общую папку исходные отчёты, фото, настройки и резервные копии." to "Не удалось прочитать папку. Выберите её ещё раз и разрешите чтение."
    "fi" -> "Lataa valmis PDF itse Google Drive -sovelluksella. Valitse Tarkastuksessa kansio ja napauta ”Avaa yhteinen PDF-kansio”. Sovellus ei lataa yhteiseen kansioon alkuperäisiä raportteja, kuvia, asetuksia eikä varmuuskopioita." to "Kansiota ei voitu lukea. Valitse se uudelleen ja myönnä lukuoikeus."
    "sv" -> "Ladda upp den färdiga PDF-filen manuellt i Google Drive-appen. Välj mappen i Tarkastus och tryck på ”Öppna gemensam PDF-mapp”. Appen laddar inte upp originalrapporter, foton, inställningar eller säkerhetskopior till den gemensamma mappen." to "Mappen kunde inte läsas. Välj den igen och ge läsbehörighet."
    "nb", "no" -> "Last opp den ferdige PDF-filen manuelt i Google Drive-appen. Velg mappen i Tarkastus og trykk på «Åpne felles PDF-mappe». Appen laster ikke opp originalrapporter, bilder, innstillinger eller sikkerhetskopier til fellesmappen." to "Mappen kunne ikke leses. Velg den igjen og gi lesetilgang."
    "da" -> "Upload den færdige PDF manuelt i Google Drive-appen. Vælg mappen i Tarkastus, og tryk på ”Åbn fælles PDF-mappe”. Appen uploader ikke oprindelige rapporter, billeder, indstillinger eller sikkerhedskopier til fællesmappen." to "Mappen kunne ikke læses. Vælg den igen, og giv læseadgang."
    "et" -> "Laadi valmis PDF käsitsi üles Google Drive’i rakenduses. Vali Tarkastuses kaust ja puuduta „Ava ühine PDF-kaust”. Rakendus ei laadi ühiskausta üles algaruandeid, fotosid, seadeid ega varukoopiaid." to "Kausta ei saanud lugeda. Vali kaust uuesti ja luba lugemisjuurdepääs."
    "lv" -> "Augšupielādējiet pabeigto PDF manuāli lietotnē Google Drive. Lietotnē Tarkastus izvēlieties mapi un pieskarieties “Atvērt kopīgo PDF mapi”. Lietotne kopīgajā mapē neaugšupielādē sākotnējos pārskatus, fotoattēlus, iestatījumus vai dublējumus." to "Mapi neizdevās nolasīt. Izvēlieties to vēlreiz un atļaujiet lasīšanu."
    "lt" -> "Baigtą PDF įkelkite rankiniu būdu naudodami „Google Drive“ programėlę. „Tarkastus“ pasirinkite aplanką ir bakstelėkite „Atidaryti bendrą PDF aplanką“. Programa neįkelia pradinių ataskaitų, nuotraukų, nuostatų ir kopijų į bendrą aplanką." to "Nepavyko perskaityti aplanko. Pasirinkite jį dar kartą ir suteikite skaitymo leidimą."
    "fr" -> "Téléversez le PDF finalisé manuellement dans l’application Google Drive. Dans Tarkastus, choisissez le dossier et appuyez sur « Ouvrir le dossier PDF partagé ». L’application ne téléverse pas les rapports d’origine, les photos, les réglages ni les sauvegardes dans le dossier partagé." to "Impossible de lire le dossier. Sélectionnez-le de nouveau et autorisez la lecture."
    "es" -> "Sube el PDF terminado manualmente con la aplicación Google Drive. En Tarkastus, elige la carpeta y toca «Abrir carpeta PDF compartida». La aplicación no sube a la carpeta compartida los informes originales, las fotos, los ajustes ni las copias de seguridad." to "No se pudo leer la carpeta. Vuelve a elegirla y concede acceso de lectura."
    "it" -> "Carica il PDF definitivo manualmente nell’app Google Drive. In Tarkastus seleziona la cartella e tocca «Apri cartella PDF condivisa». L’app non carica rapporti originali, foto, impostazioni o backup nella cartella condivisa." to "Impossibile leggere la cartella. Selezionala di nuovo e consenti la lettura."
    "de" -> "Lade fertige PDFs manuell in der Google-Drive-App hoch. Wähle den Ordner in Tarkastus und tippe auf „Gemeinsamen PDF-Ordner öffnen“. Die App lädt keine Originalberichte, Fotos, Einstellungen oder Sicherungen in den gemeinsamen Ordner hoch." to "Ordner konnte nicht gelesen werden. Wähle ihn erneut und erlaube den Lesezugriff."
    "pl" -> "Prześlij gotowy PDF ręcznie w aplikacji Dysk Google. W Tarkastus wybierz folder i dotknij „Otwórz wspólny folder PDF”. Aplikacja nie wysyła do wspólnego folderu oryginalnych raportów, zdjęć, ustawień ani kopii zapasowych." to "Nie można odczytać folderu. Wybierz go ponownie i zezwól na odczyt."
    else -> "Upload the finished PDF manually in the Google Drive app. In Tarkastus, choose the folder and tap “Open shared PDF folder”. The app does not upload original reports, photos, settings or backups to the shared folder." to "Unable to read the folder. Select it again and grant read access."
}

@Composable
internal fun SharedPdfFolderActions(
    chooseLabel: String, openLabel: String, canOpen: Boolean, enabled: Boolean,
    onChoose: () -> Unit, onOpen: () -> Unit
) {
    OutlinedButton(onClick = onChoose, modifier = Modifier.fillMaxWidth(), enabled = enabled) { Text(chooseLabel) }
    if (canOpen) {
        OutlinedButton(onClick = onOpen, modifier = Modifier.fillMaxWidth(), enabled = enabled) { Text(openLabel) }
    }
}
