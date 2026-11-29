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
    var showSyncConfirmation by remember { mutableStateOf(false) }
    var showShareGuide by remember { mutableStateOf(false) }
    val labels = when (fi.vladi.tarkastuspoytakirja.AppLanguage.selected(context)) {
        "ru" -> listOf("Общая синхронизация", "Личные резервные копии", "Передаются рабочие отчёты, фотографии, заказчики, объекты и PDF. Личные настройки и шаблоны не передаются.", "Последняя синхронизация")
        "fi" -> listOf("Yhteinen synkronointi", "Henkilökohtaiset varmuuskopiot", "Jaetaan työraportit, kuvat, asiakkaat, kohteet ja PDF-tiedostot. Henkilökohtaisia asetuksia ja malleja ei jaeta.", "Viimeisin synkronointi")
        "sv" -> listOf("Gemensam synkronisering", "Personliga säkerhetskopior", "Rapporter, foton, kunder, objekt och PDF-filer delas. Personliga inställningar och mallar delas inte.", "Senaste synkronisering")
        "nb" -> listOf("Felles synkronisering", "Personlige sikkerhetskopier", "Rapporter, bilder, kunder, objekter og PDF-filer deles. Personlige innstillinger og maler deles ikke.", "Siste synkronisering")
        "da" -> listOf("Fælles synkronisering", "Personlige sikkerhedskopier", "Rapporter, fotos, kunder, objekter og PDF-filer deles. Personlige indstillinger og skabeloner deles ikke.", "Seneste synkronisering")
        "et" -> listOf("Ühine sünkroonimine", "Isiklikud varukoopiad", "Jagatakse aruandeid, fotosid, kliente, objekte ja PDF-faile. Isiklikke seadeid ega malle ei jagata.", "Viimane sünkroonimine")
        "lv" -> listOf("Kopīgā sinhronizācija", "Personīgās rezerves kopijas", "Tiek kopīgoti pārskati, fotoattēli, klienti, objekti un PDF faili. Personīgie iestatījumi un veidnes netiek kopīgoti.", "Pēdējā sinhronizācija")
        "lt" -> listOf("Bendras sinchronizavimas", "Asmeninės atsarginės kopijos", "Bendrinamos ataskaitos, nuotraukos, klientai, objektai ir PDF failai. Asmeniniai nustatymai ir šablonai nebendrinami.", "Paskutinis sinchronizavimas")
        "fr" -> listOf("Synchronisation partagée", "Sauvegardes personnelles", "Les rapports, photos, clients, sites et PDF sont partagés. Les paramètres personnels et modèles ne le sont pas.", "Dernière synchronisation")
        "es" -> listOf("Sincronización compartida", "Copias personales", "Se comparten informes, fotos, clientes, obras y PDF. No se comparten ajustes personales ni plantillas.", "Última sincronización")
        "it" -> listOf("Sincronizzazione condivisa", "Backup personali", "Si condividono rapporti, foto, clienti, siti e PDF. Impostazioni personali e modelli non sono condivisi.", "Ultima sincronizzazione")
        "de" -> listOf("Gemeinsame Synchronisierung", "Persönliche Sicherungen", "Berichte, Fotos, Kunden, Objekte und PDFs werden geteilt. Persönliche Einstellungen und Vorlagen nicht.", "Letzte Synchronisierung")
        "pl" -> listOf("Wspólna synchronizacja", "Osobiste kopie zapasowe", "Udostępniane są raporty, zdjęcia, klienci, obiekty i PDF. Ustawienia osobiste i szablony nie są udostępniane.", "Ostatnia synchronizacja")
        else -> listOf("Shared synchronization", "Personal backups", "Work reports, photos, customers, sites and PDFs are shared. Personal settings and templates are not shared.", "Last synchronization")
    }
    var syncStatus by remember(uid, folderUri) { mutableStateOf("") }
    var lastSyncCounts by remember(uid, folderUri) { mutableStateOf(preferences.getString("last_sync_counts_" + folderUri, null)) }
    var lastSync by remember(uid, folderUri) { mutableStateOf(preferences.getLong("last_sync_" + folderUri, 0L)) }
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

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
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
                !foldersOverlap(uri.toString(), privateBackupUri)) {
                preferences.edit().putString(DRIVE_TREE_URI, uri.toString()).apply()
                folderUri = uri.toString()
                syncStatus = context.getString(R.string.cloud_drive_selected)
            } else {
                syncStatus = context.getString(R.string.cloud_folder_access_denied)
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
        context.contentResolver.persistedUriPermissions.any {
            it.uri.toString() == saved && it.isReadPermission && it.isWritePermission
        }
    } == true
    val selectedTree = folderUri?.takeIf { hasFolderPermission && !foldersOverlap(it, privateBackupUri) }?.let(Uri::parse)
    val openPdfLabel = when (fi.vladi.tarkastuspoytakirja.AppLanguage.selected(context)) {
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
    var pdfFolder by remember(folderUri) { mutableStateOf<androidx.documentfile.provider.DocumentFile?>(null) }
    var pdfChildren by remember(pdfFolder) { mutableStateOf<List<androidx.documentfile.provider.DocumentFile>>(emptyList()) }
    LaunchedEffect(pdfFolder) {
        val folder = pdfFolder ?: return@LaunchedEffect
        try {
            pdfChildren = withContext(Dispatchers.IO) {
                folder.listFiles().filter { it.isDirectory || (it.isFile && it.name.orEmpty().endsWith(".pdf", ignoreCase = true)) }
                    .sortedWith(compareBy<androidx.documentfile.provider.DocumentFile> { !it.isDirectory }.thenBy { it.name.orEmpty() })
            }
        } catch (error: Exception) {
            if (error is kotlinx.coroutines.CancellationException) throw error
            syncStatus = context.getString(R.string.cloud_read_error, context.getString(R.string.cloud_unknown_error))
            pdfFolder = null
        }
    }
    val selectedBackup = backups.firstOrNull { it.uri.toString() == selectedBackupUri }?.takeIf { privateBackupTree != null }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(onClick = onBack, enabled = !busy) { Text(stringResource(R.string.cloud_back)) }
        Text(stringResource(R.string.cloud_title), style = MaterialTheme.typography.headlineMedium)
        Text(labels[0], style = MaterialTheme.typography.titleLarge)
        if (busy) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { CircularProgressIndicator(); Text(stringResource(R.string.cloud_processing)) }
        if (syncStatus.isNotBlank()) Text(syncStatus, style = MaterialTheme.typography.bodyMedium)
        lastSyncCounts?.split(',')?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size == 10 }?.let { counts ->
            Text(context.getString(R.string.cloud_sync_complete, *counts.toTypedArray()), style = MaterialTheme.typography.bodyMedium)
        }
        if (lastSync > 0L) Text(labels[3] + ": " + java.text.DateFormat.getDateTimeInstance().format(java.util.Date(lastSync)))
        if (selectedTree != null) sharedName?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
        Text(if (folderUri.isNullOrBlank()) context.getString(R.string.cloud_folder_missing) else if (!hasFolderPermission || foldersOverlap(folderUri, privateBackupUri)) context.getString(R.string.cloud_folder_access_denied) else context.getString(R.string.cloud_folder_selected),
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        OutlinedButton(onClick = { folderPicker.launch(null) }, modifier = Modifier.fillMaxWidth(), enabled = !busy) {
            Text(stringResource(R.string.cloud_choose_folder))
        }
        if (selectedTree != null) {
            OutlinedButton(onClick = {
                busy = true
                scope.launch {
                    try {
                        pdfFolder = withContext(Dispatchers.IO) {
                            fi.vladi.valvontapoytakirja.PremiumAccess.requireCloud()
                            val root = androidx.documentfile.provider.DocumentFile.fromTreeUri(context, selectedTree)
                                ?: error("Shared folder unavailable")
                            PdfArchiveSyncManager.openPdfFolder(root)
                        }
                    } catch (error: Exception) {
                        if (error is kotlinx.coroutines.CancellationException) throw error
                        syncStatus = context.getString(R.string.cloud_read_error, context.getString(R.string.cloud_unknown_error))
                    } finally { busy = false }
                }
            }, modifier = Modifier.fillMaxWidth(), enabled = !busy) { Text(openPdfLabel) }
        }
        Text(stringResource(R.string.cloud_team_access_title), style = MaterialTheme.typography.titleMedium)
        Text(stringResource(R.string.cloud_team_access_hint), style = MaterialTheme.typography.bodySmall)
        OutlinedButton(
            onClick = { showShareGuide = true },
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy
        ) { Text(stringResource(R.string.cloud_invite_teammate)) }
        Text(stringResource(R.string.cloud_invite_hint), style = MaterialTheme.typography.bodySmall)
        Button(
            onClick = { if (selectedTree == null) syncStatus = context.getString(R.string.cloud_folder_access_denied) else showSyncConfirmation = true },
            modifier = Modifier.fillMaxWidth(),
            enabled = !busy
        ) { Text(stringResource(R.string.cloud_sync_now)) }
        Text(labels[2],
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Text(stringResource(R.string.cloud_sync_warning), style = MaterialTheme.typography.bodySmall)
        androidx.compose.material3.HorizontalDivider()
        Text(labels[1], style = MaterialTheme.typography.titleLarge)
        Text(status, style = MaterialTheme.typography.bodyMedium)
        if (privateBackupTree != null) privateName?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
        OutlinedButton(onClick = { privateBackupPicker.launch(null) }, modifier = Modifier.fillMaxWidth(), enabled = !busy) {
            Text(stringResource(R.string.cloud_choose_private_backup_folder))
        }
        Text(stringResource(R.string.cloud_private_backup_hint), style = MaterialTheme.typography.bodySmall)
        OutlinedButton(
            onClick = {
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

    pdfFolder?.let { folder ->
        AlertDialog(
            onDismissRequest = { pdfFolder = null },
            title = { Text(folder.name ?: openPdfLabel) },
            text = {
                Column(Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState())) {
                    pdfChildren.forEach { child ->
                        TextButton(onClick = {
                            if (child.isDirectory) pdfFolder = child
                            else runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(child.uri, "application/pdf")
                                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                            }.onFailure {
                                pdfFolder = null
                                syncStatus = context.getString(R.string.cloud_read_error, context.getString(R.string.cloud_unknown_error))
                            }
                        }) { Text((if (child.isDirectory) "📁 " else "PDF · ") + child.name.orEmpty()) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pdfFolder = null }) { Text(stringResource(R.string.cloud_back)) } },
            dismissButton = {
                val parent = folder.parentFile
                if (parent != null && folder.name != PdfArchiveSyncManager.pdfFolderName) {
                    TextButton(onClick = { pdfFolder = parent }) { Text("↑") }
                }
            }
        )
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

    if (showSyncConfirmation) {
        AlertDialog(
            onDismissRequest = { if (!busy) showSyncConfirmation = false },
            title = { Text(stringResource(R.string.cloud_sync_confirm_title)) },
            text = { Text(stringResource(R.string.cloud_sync_confirm_message)) },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
                    showSyncConfirmation = false
                    val uri = selectedTree ?: return@TextButton
                    busy = true
                    restoreCompleted = false
                    scope.launch {
                        syncStatus = try {
                            withContext(Dispatchers.IO) { CloudSyncManager.sync(context, uri) }.let { result ->
                                lastSync = System.currentTimeMillis()
                                lastSyncCounts = listOf(result.uploaded, result.downloaded, result.deleted, result.conflicts, result.pdfFoundLocal, result.pdfFoundDrive, result.pdfUploaded, result.pdfDownloaded, result.pdfDeleted, result.pdfConflicts).joinToString(",")
                                preferences.edit().putLong("last_sync_" + folderUri, lastSync)
                                    .putString("last_sync_counts_" + folderUri, lastSyncCounts).apply()
                                ""
                            }
                        } catch (error: Throwable) { if (error is kotlinx.coroutines.CancellationException) throw error;
                            context.getString(R.string.cloud_sync_error, context.getString(R.string.cloud_unknown_error)).also { android.util.Log.w("TarkastusSync", "Synchronization failed", error) }
                        } finally { busy = false }
                    }
                }) { Text(stringResource(R.string.cloud_sync_now)) }
            },
            dismissButton = { TextButton(onClick = { showSyncConfirmation = false }) { Text(stringResource(R.string.cloud_cancel)) } }
        )
    }

    if (showRestoreConfirmation && selectedBackup != null) {
        AlertDialog(
            onDismissRequest = { if (!busy) showRestoreConfirmation = false },
            title = { Text(stringResource(R.string.cloud_confirm_title)) },
            text = { Text(stringResource(R.string.cloud_restore_confirm_details, formatBackupDate(context, selectedBackup.name), formatBackupSize(selectedBackup.sizeBytes))) },
            confirmButton = {
                TextButton(enabled = !busy, onClick = {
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
