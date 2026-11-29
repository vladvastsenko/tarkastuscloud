package fi.vladi.valvontapoytakirja.cloud

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

internal data class SharedPdfEntry(val uri: Uri, val name: String, val directory: Boolean)

// Query the selected SAF tree directly. DocumentFile.listFiles can swallow provider
// errors and return an empty array, and per-child metadata queries are unreliable.
internal suspend fun readSharedPdfChildren(context: Context, tree: Uri, folder: Uri): List<SharedPdfEntry> {
    val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getDocumentId(folder))
    val columns = arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID,
        DocumentsContract.Document.COLUMN_DISPLAY_NAME, DocumentsContract.Document.COLUMN_MIME_TYPE)
    repeat(5) { attempt ->
        PremiumAccess.requireCloud()
        val result = context.contentResolver.query(children, columns, null, null, null)?.use { cursor ->
            val rows = mutableListOf<SharedPdfEntry>()
            val idIndex = cursor.getColumnIndexOrThrow(columns[0])
            val nameIndex = cursor.getColumnIndexOrThrow(columns[1])
            val mimeIndex = cursor.getColumnIndexOrThrow(columns[2])
            while (cursor.moveToNext()) {
                val id = cursor.getString(idIndex) ?: continue
                val name = cursor.getString(nameIndex) ?: continue
                val mime = cursor.getString(mimeIndex)
                val directory = mime == DocumentsContract.Document.MIME_TYPE_DIR
                if (directory || mime.equals("application/pdf", true) || name.endsWith(".pdf", true)) {
                    rows += SharedPdfEntry(DocumentsContract.buildDocumentUriUsingTree(tree, id), name, directory)
                }
            }
            if (cursor.extras.getBoolean(DocumentsContract.EXTRA_LOADING, false)) null
            else rows.sortedWith(compareBy<SharedPdfEntry> { !it.directory }.thenBy { it.name.lowercase(java.util.Locale.ROOT) })
        }
        if (result != null) return result
        if (attempt < 4) delay(700)
    }
    error("Shared folder listing unavailable")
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

@Composable
internal fun SharedPdfBrowser(tree: Uri, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val labels = browserLabels(AppLanguage.selected(context))
    val rootName = PdfArchiveSyncManager.pdfFolderName
    var trail by remember(tree) { mutableStateOf<List<SharedPdfEntry>>(emptyList()) }
    var entries by remember(tree) { mutableStateOf<List<SharedPdfEntry>>(emptyList()) }
    var loading by remember(tree) { mutableStateOf(true) }
    var failed by remember(tree) { mutableStateOf(false) }
    var refresh by remember(tree) { mutableStateOf(0) }

    LaunchedEffect(tree, trail, refresh) {
        loading = true
        failed = false
        entries = emptyList()
        try {
            if (trail.isEmpty()) {
                val root = withContext(Dispatchers.IO) {
                    val selected = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
                    readSharedPdfChildren(context, tree, selected).firstOrNull { it.directory && it.name == rootName }
                }
                // Do not create a new empty directory just by viewing it.
                if (root != null) {
                    trail = listOf(root)
                    return@LaunchedEffect
                }
            } else {
                entries = withContext(Dispatchers.IO) { readSharedPdfChildren(context, tree, trail.last().uri) }
            }
            loading = false
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            android.util.Log.w("SharedPdfBrowser", "Cannot read shared PDFs", error)
            failed = true
            loading = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(trail.lastOrNull()?.name ?: rootName) },
        text = {
            Column(Modifier.fillMaxWidth().heightIn(min = 100.dp, max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (trail.size > 1) Text(trail.joinToString(" / ") { it.name }, style = MaterialTheme.typography.bodySmall)
                when {
                    loading -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(Modifier.size(24.dp))
                        Text(stringResource(R.string.cloud_processing))
                    }
                    failed -> Text(labels[2], color = MaterialTheme.colorScheme.error)
                    entries.isEmpty() -> Text(labels[0])
                    else -> entries.forEach { child ->
                        OutlinedButton(modifier = Modifier.fillMaxWidth(), onClick = {
                            if (child.directory) {
                                loading = true
                                trail = trail + child
                            } else {
                                try {
                                    PremiumAccess.requireCloud()
                                    context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(child.uri, "application/pdf")
                                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                                } catch (error: Exception) {
                                    android.util.Log.w("SharedPdfBrowser", "Cannot open shared PDF", error)
                                    failed = true
                                }
                            }
                        }) { Text((if (child.directory) "📁 " else "PDF · ") + child.name) }
                    }
                }
                TextButton(enabled = !loading, onClick = { loading = true; refresh++ }) { Text(labels[1]) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (trail.size > 1) { loading = true; trail = trail.dropLast(1) } else onDismiss()
            }) { Text(stringResource(R.string.cloud_back)) }
        }
    )
}
