package fi.vladi.tarkastuspoytakirja.plans

data class PlanLabels(val plans: String, val add: String, val camera: String, val name: String, val save: String, val empty: String, val error: String, val back: String, val refresh: String)
fun planLabels(language: String): PlanLabels = when(language.substringBefore('-')) {
    "ru" -> PlanLabels("Планы объекта", "Добавить план", "Сфотографировать", "Название плана", "Сохранить", "Планы пока не добавлены", "Не удалось открыть или сохранить план (PDF, JPG, PNG; до 50 МБ)", "Назад", "Обновить")
    "fi" -> PlanLabels("Kohteen pohjapiirrokset", "Lisää pohjapiirros", "Ota kuva", "Piirroksen nimi", "Tallenna", "Ei pohjapiirroksia", "Piirroksen avaaminen tai tallennus epäonnistui (PDF, JPG, PNG; enintään 50 Mt)", "Takaisin", "Päivitä")
    "sv" -> PlanLabels("Objektets planritningar", "Lägg till planritning", "Ta foto", "Ritningens namn", "Spara", "Inga planritningar", "Kunde inte öppna eller spara ritningen (PDF, JPG, PNG; högst 50 MB)", "Tillbaka", "Uppdatera")
    "nb", "no" -> PlanLabels("Objektets plantegninger", "Legg til plantegning", "Ta bilde", "Tegningens navn", "Lagre", "Ingen plantegninger", "Kunne ikke åpne eller lagre tegningen (PDF, JPG, PNG; maks 50 MB)", "Tilbake", "Oppdater")
    "da" -> PlanLabels("Objektets plantegninger", "Tilføj plantegning", "Tag foto", "Tegningens navn", "Gem", "Ingen plantegninger", "Kunne ikke åbne eller gemme tegningen (PDF, JPG, PNG; maks. 50 MB)", "Tilbage", "Opdater")
    "et" -> PlanLabels("Objekti plaanid", "Lisa plaan", "Pildista", "Plaani nimi", "Salvesta", "Plaane pole lisatud", "Plaani avamine või salvestamine nurjus (PDF, JPG, PNG; kuni 50 MB)", "Tagasi", "Värskenda")
    "lv" -> PlanLabels("Objekta plāni", "Pievienot plānu", "Fotografēt", "Plāna nosaukums", "Saglabāt", "Plānu vēl nav", "Neizdevās atvērt vai saglabāt plānu (PDF, JPG, PNG; līdz 50 MB)", "Atpakaļ", "Atsvaidzināt")
    "lt" -> PlanLabels("Objekto planai", "Pridėti planą", "Fotografuoti", "Plano pavadinimas", "Išsaugoti", "Planų dar nėra", "Nepavyko atidaryti arba išsaugoti plano (PDF, JPG, PNG; iki 50 MB)", "Atgal", "Atnaujinti")
    "fr" -> PlanLabels("Plans du site", "Ajouter un plan", "Prendre une photo", "Nom du plan", "Enregistrer", "Aucun plan", "Impossible d’ouvrir ou d’enregistrer le plan (PDF, JPG, PNG ; 50 Mo max.)", "Retour", "Actualiser")
    "es" -> PlanLabels("Planos del inmueble", "Añadir plano", "Hacer foto", "Nombre del plano", "Guardar", "No hay planos", "No se pudo abrir o guardar el plano (PDF, JPG, PNG; hasta 50 MB)", "Atrás", "Actualizar")
    "it" -> PlanLabels("Planimetrie del sito", "Aggiungi planimetria", "Scatta foto", "Nome della planimetria", "Salva", "Nessuna planimetria", "Impossibile aprire o salvare la planimetria (PDF, JPG, PNG; max 50 MB)", "Indietro", "Aggiorna")
    "de" -> PlanLabels("Grundrisse des Objekts", "Grundriss hinzufügen", "Foto aufnehmen", "Name des Grundrisses", "Speichern", "Keine Grundrisse", "Grundriss konnte nicht geöffnet oder gespeichert werden (PDF, JPG, PNG; max. 50 MB)", "Zurück", "Aktualisieren")
    "pl" -> PlanLabels("Plany obiektu", "Dodaj plan", "Zrób zdjęcie", "Nazwa planu", "Zapisz", "Brak planów", "Nie można otworzyć lub zapisać planu (PDF, JPG, PNG; do 50 MB)", "Wstecz", "Odśwież")
    else -> PlanLabels("Site floor plans", "Add plan", "Take photo", "Plan name", "Save", "No plans added yet", "Unable to open or save plan (PDF, JPG, PNG; up to 50 MB)", "Back", "Refresh")
}
