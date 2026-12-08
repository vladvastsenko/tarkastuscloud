package fi.vladi.valvontapoytakirja.cloud

import android.content.ClipData
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import fi.vladi.tarkastuspoytakirja.AppLanguage
import fi.vladi.valvontapoytakirja.PremiumAccess
import fi.vladi.valvontapoytakirja.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

internal data class SharedPdfEntry(val uri: Uri, val name: String, val mime: String?) {
    val directory: Boolean get() = mime == DocumentsContract.Document.MIME_TYPE_DIR
}

private fun selectedRoot(tree: Uri): Uri =
    DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))

private fun authorizeSharedPdf(context: Context, tree: Uri, write: Boolean, isCurrent: () -> Boolean) {
    check(isCurrent()) { "Drive account or folder changed" }
    PremiumAccess.requireCloud()
    val network = context.getSystemService(ConnectivityManager::class.java)
    check(network?.getNetworkCapabilities(network.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true) {
        "Internet unavailable"
    }
    check(context.contentResolver.persistedUriPermissions.any { it.uri == tree && it.isReadPermission && (!write || it.isWritePermission) }) {
        "Drive folder permission lost"
    }
}

// Read actual rows, not DocumentFile.listFiles (which can turn provider failures into empty lists).
private suspend fun readSharedPdfChildren(resolver: ContentResolver, tree: Uri, folder: Uri,
                                          authorize: suspend () -> Unit): List<SharedPdfEntry> {
    val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getDocumentId(folder))
    val columns = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID,
        DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE)
    repeat(5) { attempt ->
        authorize()
        val result = resolver.query(children, columns, null, null, null)?.use { cursor ->
            val rows = mutableListOf<SharedPdfEntry>()
            val idIndex = cursor.getColumnIndexOrThrow(columns[0])
            val nameIndex = cursor.getColumnIndexOrThrow(columns[1])
            val mimeIndex = cursor.getColumnIndexOrThrow(columns[2])
            while (cursor.moveToNext()) {
                val id = cursor.getString(idIndex)?.takeIf(String::isNotBlank) ?: continue
                val name = cursor.getString(nameIndex).orEmpty()
                rows += SharedPdfEntry(DocumentsContract.buildDocumentUriUsingTree(tree, id), name, cursor.getString(mimeIndex))
            }
            if (cursor.extras.getBoolean(DocumentsContract.EXTRA_LOADING, false)) null else rows
        }
        authorize()
        if (result != null) return result
        if (attempt < 4) delay(700)
    }
    error("Shared folder listing unavailable")
}

private val publishMutex = Mutex()

private suspend fun publishPickedPdf(
    context: Context, tree: Uri, source: Uri, objectFolder: String?, isCurrent: () -> Boolean
) = publishMutex.withLock {
    val resolver = context.contentResolver
    val root = selectedRoot(tree)
    val authorize: suspend () -> Unit = {
        currentCoroutineContext().ensureActive()
        authorizeSharedPdf(context, tree, true, isCurrent)
    }
    authorize()
    val sourceInfo = resolver.query(source, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use {
        if (it.moveToFirst()) {
            val nameColumn = it.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeColumn = it.getColumnIndex(OpenableColumns.SIZE)
            (if (nameColumn >= 0) it.getString(nameColumn).orEmpty() else "") to
                (if (sizeColumn >= 0 && !it.isNull(sizeColumn)) it.getLong(sizeColumn) else null)
        } else "" to null
    } ?: ("" to null)
    if ((sourceInfo.second ?: 0L) > COMMON_PDF_MAX_BYTES) throw SharedPdfTooLarge()
    val name = publishedPdfName(sourceInfo.first)
    // Android providers may not advertise source size. Read bounded content before creating a Drive item.
    val staging = File.createTempFile("shared-pdf-publish-", ".pdf", context.cacheDir)
    try {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        checkNotNull(resolver.openInputStream(source)).use { input ->
            java.security.DigestOutputStream(staging.outputStream(), digest).use { output ->
                copySharedPdf(input, output, authorize)
            }
        }
        publishStagedPdf(resolver, tree, root, objectFolder, staging, name, digest.digest(), authorize) {
            authorizeSharedPdf(context, tree, true, isCurrent)
        }
    } finally { staging.delete() }
}

private suspend fun publishStagedPdf(
    resolver: ContentResolver, tree: Uri, root: Uri, objectFolder: String?, staging: File, name: String, expectedDigest: ByteArray,
    authorize: suspend () -> Unit, authorizeCleanup: () -> Unit
) {
    suspend fun folderAt(parent: Uri, displayName: String): Uri {
        val existing = readSharedPdfChildren(resolver, tree, parent, authorize)
        return resolveCommonPdfFolder(
            children = { existing.map { SharedPdfChild(it.uri, it.name, it.directory) } },
            createFolder = { folderName ->
                authorize()
                val created = checkNotNull(DocumentsContract.createDocument(resolver, parent,
                    DocumentsContract.Document.MIME_TYPE_DIR, folderName))
                check(created.authority == tree.authority)
                DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getDocumentId(created))
            },
            reload = {
                var rows = emptyList<SharedPdfEntry>()
                for (attempt in 0..4) {
                    rows = readSharedPdfChildren(resolver, tree, parent, authorize)
                    if (rows.any { it.name == displayName }) break
                    if (attempt < 4) delay(700)
                }
                rows.map { SharedPdfChild(it.uri, it.name, it.directory) }
            },
            folderName = displayName
        )
    }
    val common = folderAt(root, COMMON_PDF_FOLDER)
    val folder = if (objectFolder == null) common else folderAt(common, objectFolder)
    val previous = readSharedPdfChildren(resolver, tree, folder, authorize).map { DocumentsContract.getDocumentId(it.uri) }.toSet()
    staging.inputStream().use { input ->
        publishSharedPdf(name, previous, input, authorize,
            create = { display ->
                val result = checkNotNull(DocumentsContract.createDocument(resolver, folder, SHARED_PDF_TYPE, display))
                check(result.authority == tree.authority) { "Unexpected PDF authority" }
                DocumentsContract.getDocumentId(result)
            },
            open = { id -> checkNotNull(resolver.openOutputStream(DocumentsContract.buildDocumentUriUsingTree(tree, id), "w")) },
            removePartial = { id ->
                // Recheck identity/grant even during cleanup; never remove a predecessor on failure.
                authorizeCleanup()
                DocumentsContract.deleteDocument(resolver, DocumentsContract.buildDocumentUriUsingTree(tree, id))
            },
            verify = { id ->
                val document = DocumentsContract.buildDocumentUriUsingTree(tree, id)
                var confirmed = false
                for (attempt in 0..3) {
                    authorize()
                    val match = try {
                        resolver.openInputStream(document)?.use {
                            sharedPdfDigest(it, authorize).contentEquals(expectedDigest)
                        } == true
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: java.io.IOException) { false }
                    if (match) { confirmed = true; break }
                    if (attempt < 3) delay(700)
                }
                check(confirmed) { "Published PDF could not be verified" }
            })
    }
}

internal data class PdfActions(val publish: String, val open: String, val save: String, val share: String, val done: String)
internal fun pdfActions(language: String): PdfActions = when (language.substringBefore('-')) {
    "ru" -> PdfActions("Опубликовать PDF", "Открыть", "Сохранить копию", "Поделиться", "Готово")
    "fi" -> PdfActions("Julkaise PDF", "Avaa", "Tallenna kopio", "Jaa", "Valmis")
    "sv" -> PdfActions("Publicera PDF", "Öppna", "Spara en kopia", "Dela", "Klart")
    "nb", "no" -> PdfActions("Publiser PDF", "Åpne", "Lagre en kopi", "Del", "Ferdig")
    "da" -> PdfActions("Udgiv PDF", "Åbn", "Gem en kopi", "Del", "Færdig")
    "et" -> PdfActions("Avalda PDF", "Ava", "Salvesta koopia", "Jaga", "Valmis")
    "lv" -> PdfActions("Publicēt PDF", "Atvērt", "Saglabāt kopiju", "Kopīgot", "Gatavs")
    "lt" -> PdfActions("Paskelbti PDF", "Atidaryti", "Išsaugoti kopiją", "Bendrinti", "Atlikta")
    "fr" -> PdfActions("Publier le PDF", "Ouvrir", "Enregistrer une copie", "Partager", "Terminé")
    "es" -> PdfActions("Publicar PDF", "Abrir", "Guardar una copia", "Compartir", "Listo")
    "it" -> PdfActions("Pubblica PDF", "Apri", "Salva una copia", "Condividi", "Fatto")
    "de" -> PdfActions("PDF veröffentlichen", "Öffnen", "Kopie speichern", "Teilen", "Fertig")
    "pl" -> PdfActions("Opublikuj PDF", "Otwórz", "Zapisz kopię", "Udostępnij", "Gotowe")
    else -> PdfActions("Publish PDF", "Open", "Save a copy", "Share", "Done")
}

private fun browserLabels(language: String): List<String> = when (language.substringBefore('-')) {
    "ru" -> listOf("В этой папке пока нет PDF. Создайте и экспортируйте отчёт, затем выполните синхронизацию.", "Обновить", "Не удалось прочитать папку или открыть PDF. Проверьте подключение и доступ.")
    "fi" -> listOf("Kansiossa ei vielä ole PDF-tiedostoja. Luo ja vie raportti ja synkronoi sitten.", "Päivitä", "Kansiota tai PDF-tiedostoa ei voitu avata. Tarkista yhteys ja käyttöoikeudet.")
    "sv" -> listOf("Det finns inga PDF-filer i mappen ännu. Skapa och exportera en rapport och synkronisera sedan.", "Uppdatera", "Mappen eller PDF-filen kunde inte öppnas. Kontrollera anslutning och behörighet.")
    "nb", "no" -> listOf("Ingen PDF-filer i mappen ennå. Opprett og eksporter en rapport, og synkroniser deretter.", "Oppdater", "Kunne ikke åpne mappen eller PDF-filen. Kontroller tilkobling og tilgang.")
    "da" -> listOf("Der er endnu ingen PDF-filer i mappen. Opret og eksportér en rapport, og synkronisér derefter.", "Opdater", "Mappen eller PDF-filen kunne ikke åbnes. Kontrollér forbindelse og adgang.")
    "et" -> listOf("Kaustas pole veel PDF-faile. Loo ja ekspordi aruanne ning seejärel sünkrooni.", "Värskenda", "Kausta või PDF-faili ei saanud avada. Kontrolli ühendust ja juurdepääsu.")
    "lv" -> listOf("Mapē vēl nav PDF failu. Izveidojiet un eksportējiet pārskatu, pēc tam sinhronizējiet.", "Atsvaidzināt", "Neizdevās atvērt mapi vai PDF failu. Pārbaudiet savienojumu un piekļuvi.")
    "lt" -> listOf("Aplanke dar nėra PDF failų. Sukurkite ir eksportuokite ataskaitą, tada sinchronizuokite.", "Atnaujinti", "Nepavyko atidaryti aplanko arba PDF failo. Patikrinkite ryšį ir prieigą.")
    "fr" -> listOf("Aucun PDF dans ce dossier. Créez et exportez un rapport, puis synchronisez.", "Actualiser", "Impossible d’ouvrir le dossier ou le PDF. Vérifiez la connexion et les droits d’accès.")
    "es" -> listOf("Aún no hay PDF en esta carpeta. Cree y exporte un informe y después sincronice.", "Actualizar", "No se pudo abrir la carpeta o el PDF. Compruebe la conexión y los permisos.")
    "it" -> listOf("Non ci sono ancora PDF nella cartella. Crea ed esporta un rapporto, poi sincronizza.", "Aggiorna", "Impossibile aprire la cartella o il PDF. Controlla la connessione e i permessi.")
    "de" -> listOf("Dieser Ordner enthält noch keine PDFs. Erstellen und exportieren Sie einen Bericht und synchronisieren Sie anschließend.", "Aktualisieren", "Ordner oder PDF konnte nicht geöffnet werden. Prüfen Sie Verbindung und Zugriff.")
    "pl" -> listOf("W folderze nie ma jeszcze PDF-ów. Utwórz i wyeksportuj raport, a następnie zsynchronizuj.", "Odśwież", "Nie można otworzyć folderu lub PDF. Sprawdź połączenie i uprawnienia.")
    else -> listOf("There are no PDFs in this folder yet. Create and export a report, then synchronize.", "Refresh", "Unable to open the folder or PDF. Check your connection and access.")
}

private fun pdfTooLarge(language: String) = when (language.substringBefore('-')) {
        "ru" -> "PDF должен быть не больше 64 МБ."
        "fi" -> "PDF-tiedoston enimmäiskoko on 64 Mt."
        "sv" -> "PDF-filen får vara högst 64 MB."
        "nb", "no" -> "PDF-filen kan ikke være større enn 64 MB."
        "da" -> "PDF-filen må højst være 64 MB."
        "et" -> "PDF-fail võib olla kuni 64 MB."
        "lv" -> "PDF fails nedrīkst pārsniegt 64 MB."
        "lt" -> "PDF failas negali būti didesnis nei 64 MB."
        "fr" -> "Le PDF ne doit pas dépasser 64 Mo."
        "es" -> "El PDF no puede superar los 64 MB."
        "it" -> "Il PDF non può superare 64 MB."
        "de" -> "Die PDF-Datei darf höchstens 64 MB groß sein."
        "pl" -> "Plik PDF nie może przekraczać 64 MB."
        else -> "The PDF must be 64 MB or smaller."
    }

private fun commonFolderLabel(language: String): String = when (language.substringBefore('-')) {
    "ru" -> "Общая папка"
    "fi" -> "Yhteinen kansio"
    "sv" -> "Gemensam mapp"
    "nb", "no" -> "Felles mappe"
    "da" -> "Fælles mappe"
    "et" -> "Ühine kaust"
    "lv" -> "Kopīgā mape"
    "lt" -> "Bendras aplankas"
    "fr" -> "Dossier commun"
    "es" -> "Carpeta común"
    "it" -> "Cartella comune"
    "de" -> "Gemeinsamer Ordner"
    "pl" -> "Wspólny folder"
    else -> "Common folder"
}

@Composable
internal fun SharedPdfPublishDialog(
    tree: Uri, objectFolders: List<String>, isCurrent: () -> Boolean, onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val language = AppLanguage.selected(context)
    val actions = pdfActions(language)
    val latestAccess by rememberUpdatedState(isCurrent)
    var destination by remember(tree) { mutableStateOf<String?>(null) }
    var busy by remember(tree) { mutableStateOf(false) }
    var actionStatus by remember(tree) { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { source ->
        if (source != null && !busy) {
            val objectFolder = destination
            busy = true
            actionStatus = ""
            scope.launch {
                try {
                    withContext(Dispatchers.IO) { publishPickedPdf(context, tree, source, objectFolder, latestAccess) }
                    actionStatus = actions.done
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: SharedPdfTooLarge) {
                    actionStatus = pdfTooLarge(language)
                } catch (_: Exception) {
                    actionStatus = browserLabels(language)[2]
                } finally { busy = false }
            }
        }
    }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(actions.publish) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (actionStatus.isNotEmpty()) Text(actionStatus)
                if (busy) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(Modifier.size(24.dp))
                        Text(stringResource(R.string.cloud_processing))
                    }
                }
                androidx.compose.foundation.lazy.LazyColumn(Modifier.heightIn(max = 280.dp)) {
                    item {
                        TextButton(enabled = !busy, onClick = { destination = null }) {
                            Text((if (destination == null) "✓ " else "") + commonFolderLabel(language))
                        }
                    }
                    items(objectFolders.size) { index ->
                        val folder = objectFolders[index]
                        TextButton(enabled = !busy, onClick = { destination = folder }) {
                            Text((if (destination == folder) "✓ " else "") + folder)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = {
                try {
                    authorizeSharedPdf(context, tree, true, latestAccess)
                    picker.launch(arrayOf(SHARED_PDF_TYPE))
                } catch (_: Exception) { actionStatus = browserLabels(language)[2] }
            }) { Text(actions.publish) }
        },
        dismissButton = {
            TextButton(enabled = !busy, onClick = onDismiss) { Text(stringResource(R.string.cloud_back)) }
        })
}

@Composable
internal fun SharedPdfBrowser(tree: Uri, isCurrent: () -> Boolean, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val language = AppLanguage.selected(context)
    val labels = browserLabels(language).let { listOf(it[0].substringBefore(". ") + ".", it[1], it[2]) }
    val actions = pdfActions(language)
    val tooLarge = pdfTooLarge(language)
    var trail by remember(tree) { mutableStateOf<List<SharedPdfEntry>>(emptyList()) }
    var entries by remember(tree) { mutableStateOf<List<SharedPdfEntry>>(emptyList()) }
    var selected by remember(tree) { mutableStateOf<SharedPdfEntry?>(null) }
    var pendingSave by remember(tree) { mutableStateOf<SharedPdfEntry?>(null) }
    var loading by remember(tree) { mutableStateOf(true) }
    var failed by remember(tree) { mutableStateOf(false) }
    var busy by remember(tree) { mutableStateOf(false) }
    var actionStatus by remember(tree) { mutableStateOf("") }
    var refresh by remember(tree) { mutableStateOf(0) }
    val latestAccess by rememberUpdatedState(isCurrent)
    fun authorize(write: Boolean = false) = authorizeSharedPdf(context, tree, write, latestAccess)

    fun perform(block: suspend () -> Unit) {
        if (busy) return
        busy = true
        actionStatus = ""
        scope.launch {
            try {
                withContext(Dispatchers.IO) { block() }
                actionStatus = actions.done
                refresh++
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: SharedPdfTooLarge) {
                actionStatus = tooLarge
            } catch (_: Exception) {
                actionStatus = labels[2]
            } finally { busy = false }
        }
    }

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(SHARED_PDF_TYPE)) { destination ->
        val source = pendingSave
        pendingSave = null
        if (source != null && destination != null) perform {
            authorize()
            check(destination != source.uri)
            // ACTION_CREATE_DOCUMENT creates a new file, but also refuse a provider alias of the source.
            if (destination.authority == tree.authority) {
                check(DocumentsContract.getDocumentId(destination) != DocumentsContract.getDocumentId(source.uri))
            }
            val resolver = context.contentResolver
            checkNotNull(resolver.openInputStream(source.uri)).use { input ->
                checkNotNull(resolver.openOutputStream(destination, "w")).use { output ->
                    copySharedPdf(input, output) { currentCoroutineContext().ensureActive(); authorize() }
                }
            }
        }
    }

    LaunchedEffect(tree, trail, refresh) {
        loading = true
        failed = false
        entries = emptyList()
        try {
            val rootLevel = trail.isEmpty()
            val inCommon = trail.firstOrNull()?.name == COMMON_PDF_FOLDER
            entries = withContext(Dispatchers.IO) {
                readSharedPdfChildren(context.contentResolver, tree, trail.lastOrNull()?.uri ?: selectedRoot(tree)) { authorize() }
                    .filter {
                        it.name.isNotBlank() && if (!it.directory) isSharedPdf(it.name, it.mime)
                        else if (inCommon) trail.size == 1 && " — " in it.name
                        else showSharedPdfFolder(it.name, rootLevel)
                    }
                    .sortedWith(compareBy<SharedPdfEntry> { !it.directory }.thenBy { it.name.lowercase(java.util.Locale.ROOT) })
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            failed = true
        } finally { loading = false }
    }

    fun openOrShare(file: SharedPdfEntry, share: Boolean) {
        try {
            authorize()
            val clip = ClipData.newRawUri("PDF", file.uri)
            val intent = if (share) Intent(Intent.ACTION_SEND).setType(SHARED_PDF_TYPE)
                .putExtra(Intent.EXTRA_STREAM, file.uri) else Intent(Intent.ACTION_VIEW).setDataAndType(file.uri, SHARED_PDF_TYPE)
            intent.clipData = clip
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            context.startActivity(if (share) Intent.createChooser(intent, null) else intent)
        } catch (_: Exception) { actionStatus = labels[2] }
    }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(selected?.name ?: trail.lastOrNull()?.name ?: "Tarkastus PDF") },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(min = 100.dp, max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (actionStatus.isNotEmpty()) Text(actionStatus)
                val pdf = selected
                if (pdf != null) {
                    OutlinedButton(enabled = !busy, onClick = { openOrShare(pdf, false) }) { Text(actions.open) }
                    OutlinedButton(enabled = !busy, onClick = {
                        try {
                            authorize()
                            pendingSave = pdf
                            save.launch(if (pdf.name.endsWith(".pdf", true)) pdf.name else pdf.name + ".pdf")
                        } catch (_: Exception) { pendingSave = null; actionStatus = labels[2] }
                    }) { Text(actions.save) }
                    OutlinedButton(enabled = !busy, onClick = { openOrShare(pdf, true) }) { Text(actions.share) }
                } else {
                    if (trail.size > 1) Text(trail.joinToString(" / ") { it.name }, style = MaterialTheme.typography.bodySmall)
                    when {
                        loading || busy -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator(Modifier.size(24.dp))
                            Text(stringResource(R.string.cloud_processing))
                        }
                        failed -> Text(labels[2], color = MaterialTheme.colorScheme.error)
                        entries.isEmpty() -> Text(labels[0])
                        else -> entries.forEach { child ->
                            OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = {
                                actionStatus = ""
                                if (child.directory) trail = trail + child else selected = child
                            }) { Text((if (child.directory) "📁 " else "PDF · ") + child.name) }
                        }
                    }
                    TextButton(enabled = !loading && !busy, onClick = { refresh++ }) { Text(labels[1]) }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = !busy, onClick = {
                actionStatus = ""
                if (selected != null) selected = null
                else if (trail.isNotEmpty()) trail = trail.dropLast(1) else onDismiss()
            }) { Text(stringResource(R.string.cloud_back)) }
        })
}
