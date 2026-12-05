package fi.vladi.tarkastuspoytakirja.storage

import android.content.Context
import fi.vladi.tarkastuspoytakirja.AppLanguage

/** The PDF can still be shared, but it will not be synchronized if public archival fails. */
fun pdfArchiveFailureMessage(context: Context): String = when (AppLanguage.selected(context).substringBefore('-')) {
    "ru" -> "PDF создан, но не сохранён в папку синхронизации."
    "fi" -> "PDF luotiin, mutta sitä ei tallennettu synkronointikansioon."
    "sv" -> "PDF skapades men sparades inte i synkroniseringsmappen."
    "nb", "no" -> "PDF ble opprettet, men ikke lagret i synkroniseringsmappen."
    "da" -> "PDF blev oprettet, men ikke gemt i synkroniseringsmappen."
    "et" -> "PDF loodi, kuid seda ei salvestatud sünkroonimiskausta."
    "lv" -> "PDF izveidots, bet nav saglabāts sinhronizācijas mapē."
    "lt" -> "PDF sukurtas, bet neišsaugotas sinchronizavimo aplanke."
    "fr" -> "PDF créé, mais non enregistré dans le dossier de synchronisation."
    "es" -> "PDF creado, pero no guardado en la carpeta de sincronización."
    "it" -> "PDF creato, ma non salvato nella cartella di sincronizzazione."
    "de" -> "PDF erstellt, aber nicht im Synchronisierungsordner gespeichert."
    "pl" -> "PDF utworzony, ale niezapisany w folderze synchronizacji."
    else -> "PDF created, but not saved to the synchronization folder."
}


/** The app's archived PDF is separate from the optional copy chosen by the user. */
internal fun pdfCopyFailureMessage(context: Context): String = when (AppLanguage.selected(context).substringBefore('-')) {
    "fi" -> "PDF-kopion tallentaminen ei onnistunut."
    "ru" -> "Не удалось сохранить копию PDF."
    "et" -> "PDF-i koopiat ei õnnestunud salvestada."
    "sv" -> "Det gick inte att spara PDF-kopian."
    "nb", "no" -> "Kunne ikke lagre PDF-kopien."
    "da" -> "PDF-kopien kunne ikke gemmes."
    "it" -> "Impossibile salvare la copia del PDF."
    "fr" -> "Impossible d’enregistrer la copie du PDF."
    "es" -> "No se pudo guardar la copia del PDF."
    "de" -> "Die PDF-Kopie konnte nicht gespeichert werden."
    "pl" -> "Nie udało się zapisać kopii PDF."
    "lt" -> "Nepavyko išsaugoti PDF kopijos."
    "lv" -> "Neizdevās saglabāt PDF kopiju."
    "nl" -> "De PDF-kopie kon niet worden opgeslagen."
    "pt" -> "Não foi possível guardar a cópia do PDF."
    "cs" -> "Kopii PDF se nepodařilo uložit."
    "sk" -> "Kópiu PDF sa nepodarilo uložiť."
    "hu" -> "Nem sikerült menteni a PDF-másolatot."
    "ro" -> "Copia PDF nu a putut fi salvată."
    "bg" -> "Копието на PDF не можа да бъде запазено."
    "hr" -> "Kopiju PDF-a nije moguće spremiti."
    "sl" -> "Kopije PDF-ja ni bilo mogoče shraniti."
    "el" -> "Δεν ήταν δυνατή η αποθήκευση του αντιγράφου PDF."
    "uk" -> "Не вдалося зберегти копію PDF."
    else -> "Could not save the PDF copy."
}
