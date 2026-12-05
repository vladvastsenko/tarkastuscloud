package fi.vladi.tarkastuspoytakirja.model

object ChecklistLabels {
    val results = listOf("", "pass", "fail", "na")
    private val languages = listOf("fi", "en", "sv", "nb", "da", "et", "lv", "lt", "ru", "fr", "es", "it", "de", "pl",
        "nl", "pt", "cs", "sk", "hu", "ro", "bg", "hr", "sl", "el", "uk")
    private val labels = mapOf(
        "heading" to listOf("Tarkistuslista", "Checklist", "Checklista", "Sjekkliste", "Tjekliste", "Kontrollnimekiri", "Kontrolsaraksts", "Kontrolinis sąrašas", "Чек-лист", "Liste de contrôle", "Lista de comprobación", "Lista di controllo", "Checkliste", "Lista kontrolna",
            "Controlelijst", "Lista de verificação", "Kontrolní seznam", "Kontrolný zoznam", "Ellenőrzőlista", "Listă de verificare", "Контролен списък", "Kontrolni popis", "Kontrolni seznam", "Λίστα ελέγχου", "Контрольний список"),
        "item" to listOf("Tarkistettava asia", "Check item", "Kontrollpunkt", "Kontrollpunkt", "Kontrolpunkt", "Kontrollpunkt", "Pārbaudes punkts", "Patikros punktas", "Пункт проверки", "Point de contrôle", "Punto de control", "Voce di controllo", "Prüfpunkt", "Punkt kontroli",
            "Controlepunt", "Ponto de verificação", "Kontrolní bod", "Kontrolný bod", "Ellenőrzési pont", "Punct de verificare", "Точка за проверка", "Stavka provjere", "Točka pregleda", "Σημείο ελέγχου", "Пункт перевірки"),
        "add" to listOf("Lisää tarkistuskohta", "Add check item", "Lägg till kontrollpunkt", "Legg til kontrollpunkt", "Tilføj kontrolpunkt", "Lisa kontrollpunkt", "Pievienot pārbaudes punktu", "Pridėti patikros punktą", "Добавить пункт проверки", "Ajouter un point", "Añadir punto", "Aggiungi voce", "Prüfpunkt hinzufügen", "Dodaj punkt",
            "Controlepunt toevoegen", "Adicionar ponto de verificação", "Přidat kontrolní bod", "Pridať kontrolný bod", "Ellenőrzési pont hozzáadása", "Adaugă un punct de verificare", "Добавяне на точка за проверка", "Dodaj stavku provjere", "Dodaj točko pregleda", "Προσθήκη σημείου ελέγχου", "Додати пункт перевірки"),
        "result" to listOf("Tulos", "Result", "Resultat", "Resultat", "Resultat", "Tulemus", "Rezultāts", "Rezultatas", "Результат", "Résultat", "Resultado", "Esito", "Ergebnis", "Wynik",
            "Resultaat", "Resultado", "Výsledek", "Výsledok", "Eredmény", "Rezultat", "Резултат", "Rezultat", "Rezultat", "Αποτέλεσμα", "Результат"),
        "none" to listOf("Ei valittu", "Not selected", "Inte valt", "Ikke valgt", "Ikke valgt", "Valimata", "Nav izvēlēts", "Nepasirinkta", "Не выбрано", "Non sélectionné", "Sin seleccionar", "Non selezionato", "Nicht ausgewählt", "Nie wybrano",
            "Niet geselecteerd", "Não selecionado", "Nevybráno", "Nevybraté", "Nincs kiválasztva", "Neselectat", "Няма избор", "Nije odabrano", "Ni izbrano", "Δεν έχει επιλεγεί", "Не вибрано"),
        "pass" to listOf("Vaatimusten mukainen", "Compliant", "Uppfyller kraven", "Oppfyller kravene", "Opfylder kravene", "Vastab nõuetele", "Atbilst prasībām", "Atitinka reikalavimus", "Соответствует", "Conforme", "Conforme", "Conforme", "Konform", "Zgodne",
            "Voldoet aan de eisen", "Conforme", "Vyhovuje", "Vyhovuje", "Megfelel", "Conform", "Отговаря на изискванията", "Sukladno", "Skladno", "Συμμορφώνεται", "Відповідає вимогам"),
        "fail" to listOf("Ei vaatimusten mukainen", "Non-compliant", "Uppfyller inte kraven", "Oppfyller ikke kravene", "Opfylder ikke kravene", "Ei vasta nõuetele", "Neatbilst prasībām", "Neatitinka reikalavimų", "Не соответствует", "Non conforme", "No conforme", "Non conforme", "Nicht konform", "Niezgodne",
            "Voldoet niet aan de eisen", "Não conforme", "Nevyhovuje", "Nevyhovuje", "Nem felel meg", "Neconform", "Не отговаря на изискванията", "Nesukladno", "Neskladno", "Δεν συμμορφώνεται", "Не відповідає вимогам"),
        "na" to listOf("Ei sovellu", "Not applicable", "Ej tillämpligt", "Ikke relevant", "Ikke relevant", "Ei kohaldu", "Nav piemērojams", "Netaikoma", "Не применимо", "Sans objet", "No aplicable", "Non applicabile", "Nicht anwendbar", "Nie dotyczy",
            "Niet van toepassing", "Não aplicável", "Netýká se", "Netýka sa", "Nem alkalmazható", "Nu se aplică", "Неприложимо", "Nije primjenjivo", "Se ne uporablja", "Δεν εφαρμόζεται", "Не застосовується")
    )
    fun text(key: String, language: String): String =
        labels[key]?.get(languages.indexOf(language).takeIf { it >= 0 } ?: 0) ?: key
}
