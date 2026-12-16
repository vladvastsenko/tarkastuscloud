package fi.vladi.valvontapoytakirja.cloud

import fi.vladi.tarkastuspoytakirja.SuiteCloudMenuCard
import fi.vladi.tarkastuspoytakirja.SuiteCloudSymbol
import fi.vladi.tarkastuspoytakirja.SuiteCard as Card
import fi.vladi.tarkastuspoytakirja.SuiteOutlinedButton as OutlinedButton
import fi.vladi.tarkastuspoytakirja.SuiteButton as Button
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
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

internal const val CloudDriveTitle = "Google Drive"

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
internal fun CloudBackupScreen(driveAvailable: Boolean, hasDriveEntitlement: () -> Boolean, onBack: () -> Unit) {
    val context = LocalContext.current
    fun stillEntitled(): Boolean = hasDriveEntitlement()
    fun requireDriveAccess(): Boolean {
        if (!stillEntitled()) return false
        if (fi.vladi.valvontapoytakirja.hasValidatedWorkConnection(context)) return true
        android.widget.Toast.makeText(context,
            fi.vladi.valvontapoytakirja.offlineWorkWords(fi.vladi.tarkastuspoytakirja.AppLanguage.selected(context)).title,
            android.widget.Toast.LENGTH_SHORT).show()
        return false
    }
    val preferences = remember(context) { context.getSharedPreferences("${BACKUP_PREFS}_device_v2", Context.MODE_PRIVATE) }
    var folderUri by remember { mutableStateOf(preferences.getString(DRIVE_TREE_URI, null)) }
    var privateBackupUri by remember { mutableStateOf(preferences.getString(PRIVATE_BACKUP_TREE_URI, null)) }
    var backups by remember { mutableStateOf<List<CloudBackupManager.BackupFile>>(emptyList()) }
    var selectedBackupUri by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf(context.getString(R.string.cloud_no_backups)) }
    var restoreCompleted by remember { mutableStateOf(false) }
    var showRestoreConfirmation by remember { mutableStateOf(false) }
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
        "nl" -> listOf("Persoonlijke back-ups")
        "pt" -> listOf("Cópias de segurança pessoais")
        "cs" -> listOf("Osobní zálohy")
        "sk" -> listOf("Osobné zálohy")
        "hu" -> listOf("Személyes biztonsági mentések")
        "ro" -> listOf("Copii de rezervă personale")
        "bg" -> listOf("Лични резервни копия")
        "hr" -> listOf("Osobne sigurnosne kopije")
        "sl" -> listOf("Osebne varnostne kopije")
        "el" -> listOf("Προσωπικά αντίγραφα ασφαλείας")
        "uk" -> listOf("Особисті резервні копії")
        else -> listOf("Personal backups")
    }
    var syncStatus by remember(folderUri) { mutableStateOf("") }
    var sharedName by remember(folderUri) { mutableStateOf<String?>(null) }
    var privateName by remember(privateBackupUri) { mutableStateOf<String?>(null) }
    LaunchedEffect(folderUri, privateBackupUri, driveAvailable) {
        if (!driveAvailable) return@LaunchedEffect
        sharedName = withContext(Dispatchers.IO) { folderUri?.let { runCatching { androidx.documentfile.provider.DocumentFile.fromTreeUri(context, Uri.parse(it))?.name }.getOrNull() } }
        privateName = withContext(Dispatchers.IO) { privateBackupUri?.let { runCatching { androidx.documentfile.provider.DocumentFile.fromTreeUri(context, Uri.parse(it))?.name }.getOrNull() } }
    }
    val scope = rememberCoroutineScope()
    androidx.activity.compose.BackHandler { if (!busy) onBack() }

    LaunchedEffect(privateBackupUri, folderUri, driveAvailable) {
        val savedUri = privateBackupUri
        if (driveAvailable && !savedUri.isNullOrBlank() && !foldersOverlap(savedUri, folderUri)) {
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
        if (uri != null && android.provider.DocumentsContract.isTreeUri(uri)) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val granted = context.contentResolver.persistedUriPermissions.any { it.uri == uri && it.isReadPermission }
            // The authorized picker grants the URI independently of a Play refresh on return.
            // No directory metadata or documents are read until the online entitlement is known.
            if (granted && !foldersOverlap(uri.toString(), privateBackupUri)) {
                preferences.edit().putString(DRIVE_TREE_URI, uri.toString()).apply()
                folderUri = uri.toString()
                syncStatus = context.getString(R.string.cloud_drive_selected)
            } else {
                syncStatus = sharedLabels.second
            }
        }
    }
    val privateBackupPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null && android.provider.DocumentsContract.isTreeUri(uri)) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            val granted = runCatching {
                context.contentResolver.takePersistableUriPermission(uri, flags)
                context.contentResolver.persistedUriPermissions.any {
                    it.uri == uri && it.isReadPermission && it.isWritePermission
                }
            }.getOrDefault(false)
            if (granted && !foldersOverlap(uri.toString(), folderUri)) {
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
        "nl" -> "Gedeelde PDF-map openen"
        "pt" -> "Abrir pasta de PDF partilhada"
        "cs" -> "Otevřít sdílenou složku PDF"
        "sk" -> "Otvoriť zdieľaný priečinok PDF"
        "hu" -> "Megosztott PDF-mappa megnyitása"
        "ro" -> "Deschide dosarul PDF partajat"
        "bg" -> "Отваряне на споделената папка с PDF"
        "hr" -> "Otvori dijeljenu mapu PDF-ova"
        "sl" -> "Odpri skupno mapo PDF"
        "el" -> "Άνοιγμα κοινόχρηστου φακέλου PDF"
        "uk" -> "Відкрити спільну папку PDF"
        else -> "Open shared PDF folder"
    }
    var showPdfBrowser by remember(folderUri) { mutableStateOf(false) }
    val selectedBackup = backups.firstOrNull { it.uri.toString() == selectedBackupUri }?.takeIf { driveAvailable && privateBackupTree != null }

    var showScoped by remember { mutableStateOf(false) }
    fun startBackup(group: fi.vladi.tarkastuspoytakirja.model.ReportCollection.SiteKey?) {
        if (!requireDriveAccess()) return
        val uri = privateBackupTree
        if (uri == null) status = context.getString(R.string.cloud_private_backup_invalid) else {
            busy = true
            scope.launch {
                status = try {
                    val result = withContext(Dispatchers.IO) {
                        check(stillEntitled() && fi.vladi.valvontapoytakirja.hasValidatedWorkConnection(context))
                        CloudBackupManager.backupToFolder(context, uri, group)
                    }
                    if (stillEntitled() && fi.vladi.valvontapoytakirja.hasValidatedWorkConnection(context)) {
                        val refreshed = withContext(Dispatchers.IO) {
                            runCatching { CloudBackupManager.listBackups(context, uri) }.getOrNull()
                        }
                        if (refreshed != null) {
                            backups = refreshed
                            selectedBackupUri = refreshed.firstOrNull()?.uri?.toString()
                        }
                    }
                    context.getString(R.string.cloud_backup_saved, result).also { preferences.edit().putString("last_backup_status", it).apply() }
                } catch (error: Throwable) {
                    if (error is kotlinx.coroutines.CancellationException) throw error
                    if (error is ScopedBackupCrossCustomer) context.getString(R.string.backup_group_cross_customer)
                    else context.getString(R.string.cloud_backup_error, context.getString(R.string.cloud_unknown_error))
                }
                finally { busy = false }
            }
        }
    }
    if (showScoped) ScopedBackupDialog(onDismiss = { showScoped = false }) { selected ->
        showScoped = false
        startBackup(selected)
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(onClick = onBack, enabled = !busy) { Text(stringResource(R.string.cloud_back)) }
        Text(CloudDriveTitle, style = MaterialTheme.typography.headlineMedium)
        if (!driveAvailable) Text(fi.vladi.valvontapoytakirja.subscriptionLabel(language,
            fi.vladi.valvontapoytakirja.SubscriptionState.UNKNOWN))
        Text(sharedLabels.first, style = MaterialTheme.typography.bodySmall)
        if (busy) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { CircularProgressIndicator(); Text(stringResource(R.string.cloud_processing)) }
        if (syncStatus.isNotBlank()) Text(syncStatus, style = MaterialTheme.typography.bodyMedium)
        if (driveAvailable && selectedTree != null) sharedName?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
        Text(if (folderUri.isNullOrBlank()) context.getString(R.string.cloud_folder_missing) else if (!hasFolderPermission || foldersOverlap(folderUri, privateBackupUri)) sharedLabels.second else context.getString(R.string.cloud_folder_selected),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        SharedPdfFolderActions(
            chooseLabel = stringResource(R.string.cloud_choose_folder),
            openLabel = openPdfLabel,
            canOpen = selectedTree != null,
            enabled = driveAvailable && !busy,
            onChoose = { if (requireDriveAccess()) folderPicker.launch(null) },
            onOpen = { if (requireDriveAccess()) showPdfBrowser = true }
        )
        androidx.compose.material3.HorizontalDivider()
        Text(labels.single(), style = MaterialTheme.typography.titleLarge)
        Text(status, style = MaterialTheme.typography.bodyMedium)
        if (driveAvailable && privateBackupTree != null) privateName?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
        OutlinedButton(onClick = { if (requireDriveAccess()) privateBackupPicker.launch(null) }, modifier = Modifier.fillMaxWidth(), enabled = driveAvailable && !busy) {
            Text(stringResource(R.string.cloud_choose_private_backup_folder))
        }
        Text(stringResource(R.string.cloud_private_backup_hint), style = MaterialTheme.typography.bodySmall)
        OutlinedButton(onClick = { startBackup(null) }, modifier = Modifier.fillMaxWidth(),
            enabled = driveAvailable && !busy) { Text(stringResource(R.string.cloud_backup)) }
        OutlinedButton(onClick = { if (requireDriveAccess()) showScoped = true }, modifier = Modifier.fillMaxWidth(),
            enabled = driveAvailable && privateBackupTree != null && !busy) { Text(stringResource(R.string.backup_group_action)) }

        Text(stringResource(R.string.cloud_backups), style = MaterialTheme.typography.titleMedium)
        if (!driveAvailable || backups.isEmpty()) {
            Text(stringResource(R.string.cloud_empty))
        } else {
            backups.forEachIndexed { index, backup ->
                Card(Modifier.fillMaxWidth().clickable { selectedBackupUri = backup.uri.toString() }) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = selectedBackupUri == backup.uri.toString(), onClick = { selectedBackupUri = backup.uri.toString() })
                        Column(Modifier.weight(1f)) {
                            Text(if (index == 0) context.getString(R.string.cloud_latest) else formatBackupDate(context, backup.name), style = MaterialTheme.typography.titleSmall)
                            if (index == 0) Text(formatBackupDate(context, backup.name), style = MaterialTheme.typography.bodySmall)
                            if (backup.name.startsWith("TarkastusCloud_backup_group_"))
                                Text(stringResource(R.string.backup_group_action), style = MaterialTheme.typography.bodySmall)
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

    if (driveAvailable && selectedTree != null && showPdfBrowser) {
        val stillSelected = {
            stillEntitled() &&
                preferences.getString(DRIVE_TREE_URI, null) == selectedTree.toString() &&
                !foldersOverlap(selectedTree.toString(), preferences.getString(PRIVATE_BACKUP_TREE_URI, null))
        }
        SharedPdfBrowser(selectedTree, stillSelected) { showPdfBrowser = false }
    }

    if (showRestoreConfirmation && selectedBackup != null) {
        AlertDialog(
            onDismissRequest = { if (!busy) showRestoreConfirmation = false },
            title = { Text(stringResource(R.string.cloud_confirm_title)) },
            text = { Text(stringResource(R.string.cloud_restore_confirm_details, formatBackupDate(context, selectedBackup.name),
                formatBackupSize(selectedBackup.sizeBytes)) + "\n\n" + stringResource(R.string.backup_group_restore_note)) },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    if (!requireDriveAccess()) return@TextButton
                    showRestoreConfirmation = false
                    busy = true
                    restoreCompleted = false
                    val backupToRestore = selectedBackup
                    val tree = privateBackupTree
                    scope.launch {
                        status = try {
                            check(tree != null) { context.getString(R.string.cloud_private_backup_invalid) }
                            var safetyCopy: String? = null
                            withContext(Dispatchers.IO) {
                                check(stillEntitled() && fi.vladi.valvontapoytakirja.hasValidatedWorkConnection(context))
                                CloudBackupManager.restoreCloudFromUri(context, backupToRestore.uri) {
                                    safetyCopy = CloudBackupManager.backupToFolder(context, tree)
                                }
                            }
                            restoreCompleted = true
                            val success = context.getString(R.string.cloud_restore_success)
                            safetyCopy?.let { context.getString(R.string.cloud_restore_safety_copy, success, it) } ?: success
                        } catch (error: Throwable) { if (error is kotlinx.coroutines.CancellationException) throw error
                            if (error is ScopedBackupConflict) context.getString(R.string.backup_group_conflict)
                            else if (error is ScopedBackupCrossCustomer) context.getString(R.string.backup_group_cross_customer)
                            else context.getString(R.string.cloud_restore_error, context.getString(R.string.cloud_unknown_error))
                        } finally { busy = false }
                    }
                }) { Text(stringResource(R.string.cloud_restore)) }
            },
            dismissButton = { TextButton(onClick = { showRestoreConfirmation = false }, enabled = !busy) { Text(stringResource(R.string.cloud_cancel)) } }
        )
    }
}

private fun formatBackupDate(context: Context, name: String): String {
    val stamp = name.removePrefix("TarkastusCloud_backup_").removePrefix("group_").removeSuffix(".zip")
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
    "nl" -> "Upload de voltooide PDF handmatig via de Google Drive-app. Kies de map in Tarkastus en tik op „Gedeelde PDF-map openen”. De app uploadt geen oorspronkelijke rapporten, foto’s, instellingen of back-ups naar de gedeelde map." to "Kan de map niet lezen. Selecteer de map opnieuw en geef leestoegang."
    "pt" -> "Carregue manualmente o PDF finalizado na aplicação Google Drive. No Tarkastus, selecione a pasta e toque em «Abrir pasta de PDF partilhada». A aplicação não carrega relatórios originais, fotografias, definições nem cópias de segurança para a pasta partilhada." to "Não foi possível ler a pasta. Selecione-a novamente e conceda permissões de leitura."
    "cs" -> "Hotové PDF nahrajte ručně v aplikaci Disk Google. V Tarkastus vyberte složku a klepněte na „Otevřít sdílenou složku PDF“. Do sdílené složky aplikace nenahrává původní protokoly, fotografie, nastavení ani zálohy." to "Složku nelze přečíst. Vyberte ji znovu a povolte čtení."
    "sk" -> "Hotové PDF nahrajte ručne v aplikácii Disk Google. V Tarkastus vyberte priečinok a ťuknite na „Otvoriť zdieľaný priečinok PDF“. Aplikácia do zdieľaného priečinka nenahráva pôvodné protokoly, fotografie, nastavenia ani zálohy." to "Priečinok sa nedá načítať. Vyberte ho znova a povoľte čítanie."
    "hu" -> "A kész PDF-et kézzel töltse fel a Google Drive alkalmazásban. A Tarkastusban válassza ki a mappát, majd koppintson a „Megosztott PDF-mappa megnyitása” gombra. Az alkalmazás nem tölti fel a megosztott mappába az eredeti jelentéseket, fényképeket, beállításokat vagy biztonsági mentéseket." to "A mappa nem olvasható. Válassza ki újra, és adjon olvasási jogosultságot."
    "ro" -> "Încarcă manual PDF-ul finalizat în aplicația Google Drive. În Tarkastus, alege dosarul și apasă „Deschide dosarul PDF partajat”. Aplicația nu încarcă rapoarte originale, fotografii, setări sau copii de rezervă în dosarul partajat." to "Dosarul nu a putut fi citit. Selectează-l din nou și acordă permisiunea de citire."
    "bg" -> "Качете готовия PDF ръчно в приложението Google Drive. В Tarkastus изберете папката и докоснете „Отваряне на споделената папка с PDF“. Приложението не качва оригинални доклади, снимки, настройки или резервни копия в споделената папка." to "Папката не може да бъде прочетена. Изберете я отново и разрешете четенето."
    "hr" -> "Ručno prenesi dovršeni PDF u aplikaciji Google disk. U Tarkastusu odaberi mapu i dodirni „Otvori dijeljenu mapu PDF-ova”. Aplikacija ne prenosi izvorne izvještaje, fotografije, postavke ni sigurnosne kopije u dijeljenu mapu." to "Mapu nije moguće pročitati. Ponovno je odaberi i dopusti čitanje."
    "sl" -> "Končani PDF ročno naloži v aplikaciji Google Drive. V Tarkastusu izberi mapo in tapni »Odpri skupno mapo PDF«. Aplikacija v skupno mapo ne nalaga izvornih poročil, fotografij, nastavitev ali varnostnih kopij." to "Mape ni mogoče prebrati. Ponovno jo izberi in dovoli branje."
    "el" -> "Μεταφορτώστε χειροκίνητα το ολοκληρωμένο PDF στην εφαρμογή Google Drive. Στο Tarkastus επιλέξτε τον φάκελο και πατήστε «Άνοιγμα κοινόχρηστου φακέλου PDF». Η εφαρμογή δεν μεταφορτώνει πρωτότυπες αναφορές, φωτογραφίες, ρυθμίσεις ή αντίγραφα ασφαλείας στον κοινόχρηστο φάκελο." to "Δεν ήταν δυνατή η ανάγνωση του φακέλου. Επιλέξτε τον ξανά και παραχωρήστε δικαίωμα ανάγνωσης."
    "uk" -> "Завантажте готовий PDF вручну через застосунок Google Диск. У Tarkastus виберіть папку й натисніть «Відкрити спільну папку PDF». Застосунок не завантажує оригінали звітів, фотографії, налаштування чи резервні копії до спільної папки." to "Не вдалося прочитати папку. Виберіть її знову й надайте доступ на читання."
    else -> "Upload the finished PDF manually in the Google Drive app. In Tarkastus, choose the folder and tap “Open shared PDF folder”. The app does not upload original reports, photos, settings or backups to the shared folder." to "Unable to read the folder. Select it again and grant read access."
}

@Composable
internal fun SharedPdfFolderActions(
    chooseLabel: String, openLabel: String, canOpen: Boolean, enabled: Boolean,
    onChoose: () -> Unit, onOpen: () -> Unit
) {
    SuiteCloudMenuCard(chooseLabel, SuiteCloudSymbol.Drive, onChoose, enabled = enabled)
    if (canOpen) {
        SuiteCloudMenuCard(openLabel, SuiteCloudSymbol.Folder, onOpen, enabled = enabled)
    }
}
