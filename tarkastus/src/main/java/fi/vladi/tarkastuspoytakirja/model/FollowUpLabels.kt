package fi.vladi.tarkastuspoytakirja.model

object FollowUpLabels {
    private val languages = listOf("fi", "en", "sv", "nb", "da", "et", "lv", "lt", "ru", "fr", "es", "it", "de", "pl",
        "nl", "pt", "cs", "sk", "hu", "ro", "bg", "hr", "sl", "el", "uk")
    val statuses = listOf("", "open", "progress", "resolved", "verified")
    val priorities = listOf("", "low", "normal", "high", "urgent")
    private val labels = mapOf(
        "details" to listOf("Seurantatiedot", "Follow-up details", "Uppföljningsuppgifter", "Oppfølgingsdetaljer", "Opfølgningsoplysninger", "Järelkontrolli andmed", "Pēcpārbaudes dati", "Tolesnės patikros duomenys", "Контроль устранения", "Suivi", "Seguimiento", "Monitoraggio", "Nachverfolgung", "Działania następcze",
            "Opvolgingsgegevens", "Dados de acompanhamento", "Údaje o nápravě", "Údaje o náprave", "Utókövetési adatok", "Detalii de urmărire", "Данни за последващ контрол", "Podaci o praćenju", "Podatki o spremljanju", "Στοιχεία παρακολούθησης", "Відомості про усунення недоліків"),
        "status" to listOf("Tila", "Status", "Status", "Status", "Status", "Olek", "Statuss", "Būsena", "Статус", "Statut", "Estado", "Stato", "Status", "Status",
            "Status", "Estado", "Stav", "Stav", "Állapot", "Stare", "Статус", "Status", "Stanje", "Κατάσταση", "Стан"),
        "priority" to listOf("Kiireellisyys", "Priority", "Prioritet", "Prioritet", "Prioritet", "Prioriteet", "Prioritāte", "Prioritetas", "Приоритет", "Priorité", "Prioridad", "Priorità", "Priorität", "Priorytet",
            "Prioriteit", "Prioridade", "Priorita", "Priorita", "Prioritás", "Prioritate", "Приоритет", "Prioritet", "Prednost", "Προτεραιότητα", "Пріоритет"),
        "responsible" to listOf("Vastuuhenkilö", "Responsible person", "Ansvarig", "Ansvarlig", "Ansvarlig", "Vastutaja", "Atbildīgā persona", "Atsakingas asmuo", "Ответственный", "Responsable", "Responsable", "Responsabile", "Verantwortliche Person", "Osoba odpowiedzialna",
            "Verantwoordelijke", "Responsável", "Odpovědná osoba", "Zodpovedná osoba", "Felelős személy", "Persoană responsabilă", "Отговорно лице", "Odgovorna osoba", "Odgovorna oseba", "Υπεύθυνος", "Відповідальна особа"),
        "due" to listOf("Korjaamisen määräaika", "Remediation deadline", "Åtgärdsfrist", "Utbedringsfrist", "Udbedringsfrist", "Parandamise tähtaeg", "Novēršanas termiņš", "Šalinimo terminas", "Срок устранения", "Délai de correction", "Plazo de subsanación", "Termine di riparazione", "Behebungsfrist", "Termin usunięcia usterki",
            "Termijn voor herstel", "Prazo para correção", "Termín nápravy", "Termín nápravy", "Javítási határidő", "Termen de remediere", "Срок за отстраняване", "Rok za otklanjanje nedostatka", "Rok za odpravo pomanjkljivosti", "Προθεσμία αποκατάστασης", "Строк усунення"),
        "recheck" to listOf("Uusintatarkastus", "Reinspection date", "Efterbesiktning", "Ny kontroll", "Efterkontrol", "Järelkontroll", "Atkārtota pārbaude", "Pakartotinė patikra", "Дата повторной проверки", "Date de contre-visite", "Fecha de reinspección", "Data di nuova verifica", "Nachprüfdatum", "Data ponownej kontroli",
            "Datum herinspectie", "Data da reinspeção", "Datum opakované kontroly", "Dátum opakovanej kontroly", "Ismételt ellenőrzés dátuma", "Data reverificării", "Дата на повторната проверка", "Datum ponovne provjere", "Datum ponovnega pregleda", "Ημερομηνία επανελέγχου", "Дата повторної перевірки"),
        "open" to listOf("Avoin", "Open", "Öppen", "Åpen", "Åben", "Avatud", "Atvērts", "Atvira", "Открыто", "Ouvert", "Abierto", "Aperto", "Offen", "Otwarte",
            "Open", "Em aberto", "Otevřeno", "Otvorené", "Nyitott", "Deschis", "Отворено", "Otvoreno", "Odprto", "Ανοιχτό", "Відкрито"),
        "progress" to listOf("Työn alla", "In progress", "Pågående", "Pågår", "I gang", "Töös", "Procesā", "Vykdoma", "В работе", "En cours", "En curso", "In corso", "In Bearbeitung", "W trakcie",
            "In behandeling", "Em curso", "Rozpracováno", "Rozpracované", "Folyamatban", "În curs", "В процес на изпълнение", "U tijeku", "V teku", "Σε εξέλιξη", "У роботі"),
        "resolved" to listOf("Korjattu", "Resolved", "Åtgärdad", "Utbedret", "Udbedret", "Parandatud", "Novērsts", "Pašalinta", "Устранено", "Corrigé", "Subsanado", "Risolto", "Behoben", "Usunięte",
            "Opgelost", "Corrigido", "Vyřešeno", "Vyriešené", "Megoldva", "Remediat", "Отстранено", "Otklonjeno", "Odpravljeno", "Διορθώθηκε", "Усунено"),
        "verified" to listOf("Tarkastettu", "Verified", "Verifierad", "Verifisert", "Kontrolleret", "Kontrollitud", "Pārbaudīts", "Patikrinta", "Проверено", "Vérifié", "Verificado", "Verificato", "Geprüft", "Sprawdzone",
            "Gecontroleerd", "Verificado", "Ověřeno", "Overené", "Ellenőrizve", "Verificat", "Проверено", "Provjereno", "Preverjeno", "Επαληθεύτηκε", "Перевірено"),
        "low" to listOf("Matala", "Low", "Låg", "Lav", "Lav", "Madal", "Zema", "Žemas", "Низкий", "Faible", "Baja", "Bassa", "Niedrig", "Niski",
            "Laag", "Baixa", "Nízká", "Nízka", "Alacsony", "Scăzută", "Нисък", "Nizak", "Nizka", "Χαμηλή", "Низький"),
        "normal" to listOf("Normaali", "Normal", "Normal", "Normal", "Normal", "Tavaline", "Normāla", "Įprastas", "Обычный", "Normale", "Normal", "Normale", "Normal", "Normalny",
            "Normaal", "Normal", "Běžná", "Bežná", "Normál", "Normală", "Нормален", "Uobičajen", "Običajna", "Κανονική", "Звичайний"),
        "high" to listOf("Korkea", "High", "Hög", "Høy", "Høj", "Kõrge", "Augsta", "Aukštas", "Высокий", "Élevée", "Alta", "Alta", "Hoch", "Wysoki",
            "Hoog", "Alta", "Vysoká", "Vysoká", "Magas", "Ridicată", "Висок", "Visok", "Visoka", "Υψηλή", "Високий"),
        "urgent" to listOf("Kiireellinen", "Urgent", "Brådskande", "Haster", "Haster", "Kiire", "Steidzama", "Skubus", "Срочный", "Urgente", "Urgente", "Urgente", "Dringend", "Pilny",
            "Dringend", "Urgente", "Naléhavá", "Naliehavá", "Sürgős", "Urgentă", "Спешен", "Hitan", "Nujna", "Επείγουσα", "Терміновий"),
        "none" to listOf("Ei valittu", "Not selected", "Inte valt", "Ikke valgt", "Ikke valgt", "Valimata", "Nav izvēlēts", "Nepasirinkta", "Не выбрано", "Non sélectionné", "Sin seleccionar", "Non selezionato", "Nicht ausgewählt", "Nie wybrano",
            "Niet geselecteerd", "Não selecionado", "Nevybráno", "Nevybraté", "Nincs kiválasztva", "Neselectat", "Няма избор", "Nije odabrano", "Ni izbrano", "Δεν έχει επιλεγεί", "Не вибрано"),
        "clear" to listOf("Tyhjennä", "Clear", "Rensa", "Tøm", "Ryd", "Tühjenda", "Notīrīt", "Išvalyti", "Очистить", "Effacer", "Borrar", "Cancella", "Leeren", "Wyczyść",
            "Wissen", "Limpar", "Vymazat", "Vymazať", "Törlés", "Golește", "Изчистване", "Očisti", "Počisti", "Εκκαθάριση", "Очистити")
    )
    fun text(key: String, language: String): String =
        labels[key]?.get(languages.indexOf(language).takeIf { it >= 0 } ?: 0) ?: key
    fun value(key: String, language: String): String =
        if (key.isBlank()) "" else text(key, language)
    fun date(value: String): String = if (value.isBlank()) "" else
        runCatching { java.time.LocalDate.parse(value).format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy")) }.getOrDefault(value)
}
