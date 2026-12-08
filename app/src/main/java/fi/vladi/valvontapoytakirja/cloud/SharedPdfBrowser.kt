package fi.vladi.valvontapoytakirja.cloud

import fi.vladi.tarkastuspoytakirja.SuiteOutlinedButton as OutlinedButton
import android.app.Activity
import android.content.ClipData
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.provider.DocumentsContract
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
import kotlinx.coroutines.withContext

internal data class SharedPdfEntry(val uri: Uri, val name: String, val mime: String?) {
    val directory: Boolean get() = mime == DocumentsContract.Document.MIME_TYPE_DIR
}

private fun selectedRoot(tree: Uri): Uri =
    DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))

private fun authorizeSharedPdf(context: Context, tree: Uri, isCurrent: () -> Boolean) {
    check(isCurrent()) { "Drive account or folder changed" }
    PremiumAccess.requireCloud()
    val network = context.getSystemService(ConnectivityManager::class.java)
    check(network?.getNetworkCapabilities(network.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true) {
        "Internet unavailable"
    }
    check(context.contentResolver.persistedUriPermissions.any { it.uri == tree && it.isReadPermission }) {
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

internal data class PdfActions(val open: String, val save: String, val share: String, val done: String)
internal fun pdfActions(language: String): PdfActions = when (language.substringBefore('-')) {
    "ru" -> PdfActions("Открыть", "Сохранить копию", "Поделиться", "Готово")
    "fi" -> PdfActions("Avaa", "Tallenna kopio", "Jaa", "Valmis")
    "sv" -> PdfActions("Öppna", "Spara en kopia", "Dela", "Klart")
    "nb", "no" -> PdfActions("Åpne", "Lagre en kopi", "Del", "Ferdig")
    "da" -> PdfActions("Åbn", "Gem en kopi", "Del", "Færdig")
    "et" -> PdfActions("Ava", "Salvesta koopia", "Jaga", "Valmis")
    "lv" -> PdfActions("Atvērt", "Saglabāt kopiju", "Kopīgot", "Gatavs")
    "lt" -> PdfActions("Atidaryti", "Išsaugoti kopiją", "Bendrinti", "Atlikta")
    "fr" -> PdfActions("Ouvrir", "Enregistrer une copie", "Partager", "Terminé")
    "es" -> PdfActions("Abrir", "Guardar una copia", "Compartir", "Listo")
    "it" -> PdfActions("Apri", "Salva una copia", "Condividi", "Fatto")
    "de" -> PdfActions("Öffnen", "Kopie speichern", "Teilen", "Fertig")
    "pl" -> PdfActions("Otwórz", "Zapisz kopię", "Udostępnij", "Gotowe")
    "nl" -> PdfActions("Openen", "Kopie opslaan", "Delen", "Gereed")
    "pt" -> PdfActions("Abrir", "Guardar cópia", "Partilhar", "Concluído")
    "cs" -> PdfActions("Otevřít", "Uložit kopii", "Sdílet", "Hotovo")
    "sk" -> PdfActions("Otvoriť", "Uložiť kópiu", "Zdieľať", "Hotovo")
    "hu" -> PdfActions("Megnyitás", "Másolat mentése", "Megosztás", "Kész")
    "ro" -> PdfActions("Deschide", "Salvează o copie", "Distribuie", "Gata")
    "bg" -> PdfActions("Отваряне", "Запазване на копие", "Споделяне", "Готово")
    "hr" -> PdfActions("Otvori", "Spremi kopiju", "Podijeli", "Gotovo")
    "sl" -> PdfActions("Odpri", "Shrani kopijo", "Deli", "Končano")
    "el" -> PdfActions("Άνοιγμα", "Αποθήκευση αντιγράφου", "Κοινοποίηση", "Ολοκληρώθηκε")
    "uk" -> PdfActions("Відкрити", "Зберегти копію", "Поділитися", "Готово")
    else -> PdfActions("Open", "Save a copy", "Share", "Done")
}

private fun browserLabels(language: String): List<String> = when (language.substringBefore('-')) {
    "ru" -> listOf("В этой папке пока нет PDF.", "Обновить", "Не удалось прочитать папку или открыть PDF. Проверьте подключение и доступ.")
    "fi" -> listOf("Kansiossa ei vielä ole PDF-tiedostoja.", "Päivitä", "Kansiota tai PDF-tiedostoa ei voitu avata. Tarkista yhteys ja käyttöoikeudet.")
    "sv" -> listOf("Det finns inga PDF-filer i mappen ännu.", "Uppdatera", "Mappen eller PDF-filen kunde inte öppnas. Kontrollera anslutning och behörighet.")
    "nb", "no" -> listOf("Ingen PDF-filer i mappen ennå.", "Oppdater", "Kunne ikke åpne mappen eller PDF-filen. Kontroller tilkobling og tilgang.")
    "da" -> listOf("Der er endnu ingen PDF-filer i mappen.", "Opdater", "Mappen eller PDF-filen kunne ikke åbnes. Kontrollér forbindelse og adgang.")
    "et" -> listOf("Kaustas pole veel PDF-faile.", "Värskenda", "Kausta või PDF-faili ei saanud avada. Kontrolli ühendust ja juurdepääsu.")
    "lv" -> listOf("Mapē vēl nav PDF failu.", "Atsvaidzināt", "Neizdevās atvērt mapi vai PDF failu. Pārbaudiet savienojumu un piekļuvi.")
    "lt" -> listOf("Aplanke dar nėra PDF failų.", "Atnaujinti", "Nepavyko atidaryti aplanko arba PDF failo. Patikrinkite ryšį ir prieigą.")
    "fr" -> listOf("Aucun PDF dans ce dossier.", "Actualiser", "Impossible d’ouvrir le dossier ou le PDF. Vérifiez la connexion et les droits d’accès.")
    "es" -> listOf("Aún no hay PDF en esta carpeta.", "Actualizar", "No se pudo abrir la carpeta o el PDF. Compruebe la conexión y los permisos.")
    "it" -> listOf("Non ci sono ancora PDF nella cartella.", "Aggiorna", "Impossibile aprire la cartella o il PDF. Controlla la connessione e i permessi.")
    "de" -> listOf("Dieser Ordner enthält noch keine PDFs.", "Aktualisieren", "Ordner oder PDF konnte nicht geöffnet werden. Prüfen Sie Verbindung und Zugriff.")
    "pl" -> listOf("W folderze nie ma jeszcze PDF-ów.", "Odśwież", "Nie można otworzyć folderu lub PDF. Sprawdź połączenie i uprawnienia.")
    "nl" -> listOf("Deze map bevat nog geen PDF-bestanden.", "Vernieuwen", "De map of PDF kon niet worden geopend. Controleer uw verbinding en toegang.")
    "pt" -> listOf("Esta pasta ainda não contém PDF.", "Atualizar", "Não foi possível abrir a pasta ou o PDF. Verifique a ligação e as permissões de acesso.")
    "cs" -> listOf("V této složce zatím nejsou žádné soubory PDF.", "Obnovit", "Složku nebo PDF nelze otevřít. Zkontrolujte připojení a oprávnění.")
    "sk" -> listOf("V tomto priečinku zatiaľ nie sú súbory PDF.", "Obnoviť", "Priečinok alebo PDF sa nedá otvoriť. Skontrolujte pripojenie a oprávnenia.")
    "hu" -> listOf("Ebben a mappában még nincsenek PDF-ek.", "Frissítés", "A mappa vagy a PDF nem nyitható meg. Ellenőrizze a kapcsolatot és a hozzáférést.")
    "ro" -> listOf("În acest dosar nu există încă fișiere PDF.", "Reîmprospătează", "Dosarul sau PDF-ul nu a putut fi deschis. Verifică conexiunea și permisiunile.")
    "bg" -> listOf("В тази папка все още няма PDF файлове.", "Обновяване", "Папката или PDF файлът не могат да бъдат отворени. Проверете връзката и достъпа.")
    "hr" -> listOf("U ovoj mapi još nema PDF datoteka.", "Osvježi", "Mapu ili PDF nije moguće otvoriti. Provjeri vezu i dopuštenja.")
    "sl" -> listOf("V tej mapi še ni datotek PDF.", "Osveži", "Mape ali PDF-ja ni mogoče odpreti. Preveri povezavo in dovoljenja.")
    "el" -> listOf("Δεν υπάρχουν ακόμη PDF σε αυτόν τον φάκελο.", "Ανανέωση", "Δεν ήταν δυνατό το άνοιγμα του φακέλου ή του PDF. Ελέγξτε τη σύνδεση και την πρόσβαση.")
    "uk" -> listOf("У цій папці ще немає файлів PDF.", "Оновити", "Не вдалося відкрити папку або PDF. Перевірте з’єднання й дозволи.")
    else -> listOf("There are no PDFs in this folder yet.", "Refresh", "Unable to open the folder or PDF. Check your connection and access.")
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
        "nl" -> "Het PDF-bestand mag maximaal 64 MB groot zijn."
        "pt" -> "O PDF não pode exceder 64 MB."
        "cs" -> "Soubor PDF nesmí přesáhnout 64 MB."
        "sk" -> "Súbor PDF nesmie presiahnuť 64 MB."
        "hu" -> "A PDF legfeljebb 64 MB lehet."
        "ro" -> "Fișierul PDF nu poate depăși 64 MB."
        "bg" -> "PDF файлът не трябва да надвишава 64 MB."
        "hr" -> "PDF datoteka ne smije biti veća od 64 MB."
        "sl" -> "Datoteka PDF ne sme biti večja od 64 MB."
        "el" -> "Το PDF δεν πρέπει να υπερβαίνει τα 64 MB."
        "uk" -> "Розмір PDF не має перевищувати 64 МБ."
        else -> "The PDF must be 64 MB or smaller."
    }

@Composable
internal fun SharedPdfBrowser(tree: Uri, isCurrent: () -> Boolean, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val language = AppLanguage.selected(context)
    val labels = browserLabels(language)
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
    fun authorize() = authorizeSharedPdf(context, tree, latestAccess)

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

    val save = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val destination = result.data?.data?.takeIf { result.resultCode == Activity.RESULT_OK }
        val source = pendingSave
        pendingSave = null
        if (source != null && destination != null) perform {
            authorize()
            // The picker is local-only; fail closed if an OEM picker still returns a remote provider.
            check(destination.scheme == ContentResolver.SCHEME_CONTENT && isLocalPdfCopyAuthority(destination.authority))
            check(DocumentsContract.isDocumentUri(context, destination))
            check(destination != source.uri)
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
            val underCommonRoot = trail.size == 1 && trail.first().name.equals(COMMON_PDF_FOLDER, true)
            entries = withContext(Dispatchers.IO) {
                readSharedPdfChildren(context.contentResolver, tree, trail.lastOrNull()?.uri ?: selectedRoot(tree)) { authorize() }
                    .filter {
                        it.name.isNotBlank() && if (!it.directory) isSharedPdf(it.name, it.mime)
                        else trail.none { parent -> parent.uri == it.uri } &&
                            it.uri != selectedRoot(tree) && showSharedPdfFolder(it.name, underCommonRoot)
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
                            save.launch(Intent(Intent.ACTION_CREATE_DOCUMENT)
                                .addCategory(Intent.CATEGORY_OPENABLE)
                                .setType(SHARED_PDF_TYPE)
                                .putExtra(Intent.EXTRA_LOCAL_ONLY, true)
                                .putExtra(Intent.EXTRA_TITLE, if (pdf.name.endsWith(".pdf", true)) pdf.name else pdf.name + ".pdf"))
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
