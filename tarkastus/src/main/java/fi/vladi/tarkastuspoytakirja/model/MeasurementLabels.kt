package fi.vladi.tarkastuspoytakirja.model

object MeasurementLabels {
    private val languages = listOf("fi", "en", "sv", "nb", "da", "et", "lv", "lt", "ru", "fr", "es", "it", "de", "pl",
        "nl", "pt", "cs", "sk", "hu", "ro", "bg", "hr", "sl", "el", "uk")
    private val labels = mapOf(
        "heading" to listOf("Mittaukset", "Measurements", "Mätningar", "Målinger", "Målinger", "Mõõtmised", "Mērījumi", "Matavimai", "Измерения", "Mesures", "Mediciones", "Misurazioni", "Messungen", "Pomiary",
            "Metingen", "Medições", "Měření", "Merania", "Mérések", "Măsurători", "Измервания", "Mjerenja", "Meritve", "Μετρήσεις", "Вимірювання"),
        "parameter" to listOf("Mitattava suure", "Measured parameter", "Mätparameter", "Måleparameter", "Måleparameter", "Mõõdetav parameeter", "Mērāmais parametrs", "Matuojamas parametras", "Измеряемый параметр", "Paramètre mesuré", "Parámetro medido", "Parametro misurato", "Messparameter", "Mierzony parametr",
            "Gemeten parameter", "Parâmetro medido", "Měřená veličina", "Meraná veličina", "Mért mennyiség", "Parametru măsurat", "Измервана величина", "Mjerena veličina", "Merjena veličina", "Μετρούμενο μέγεθος", "Вимірювана величина"),
        "value" to listOf("Mittausarvo", "Measured value", "Mätvärde", "Måleverdi", "Måleværdi", "Mõõteväärtus", "Izmērītā vērtība", "Išmatuota vertė", "Измеренное значение", "Valeur mesurée", "Valor medido", "Valore misurato", "Messwert", "Wartość zmierzona",
            "Gemeten waarde", "Valor medido", "Naměřená hodnota", "Nameraná hodnota", "Mért érték", "Valoare măsurată", "Измерена стойност", "Izmjerena vrijednost", "Izmerjena vrednost", "Μετρούμενη τιμή", "Виміряне значення"),
        "unit" to listOf("Yksikkö", "Unit", "Enhet", "Enhet", "Enhed", "Ühik", "Mērvienība", "Matavimo vienetas", "Единица измерения", "Unité", "Unidad", "Unità", "Einheit", "Jednostka",
            "Eenheid", "Unidade", "Jednotka", "Jednotka", "Mértékegység", "Unitate de măsură", "Мерна единица", "Mjerna jedinica", "Merska enota", "Μονάδα μέτρησης", "Одиниця вимірювання"),
        "limit" to listOf("Sallittu arvo", "Permitted value", "Tillåtet värde", "Tillatt verdi", "Tilladt værdi", "Lubatud väärtus", "Pieļaujamā vērtība", "Leistina vertė", "Допустимое значение", "Valeur admissible", "Valor admisible", "Valore ammissibile", "Zulässiger Wert", "Wartość dopuszczalna",
            "Toegestane waarde", "Valor admissível", "Přípustná hodnota", "Prípustná hodnota", "Megengedett érték", "Valoare admisă", "Допустима стойност", "Dopuštena vrijednost", "Dopustna vrednost", "Επιτρεπόμενη τιμή", "Допустиме значення"),
        "add" to listOf("Lisää mittaus", "Add measurement", "Lägg till mätning", "Legg til måling", "Tilføj måling", "Lisa mõõtmine", "Pievienot mērījumu", "Pridėti matavimą", "Добавить измерение", "Ajouter une mesure", "Añadir medición", "Aggiungi misurazione", "Messung hinzufügen", "Dodaj pomiar",
            "Meting toevoegen", "Adicionar medição", "Přidat měření", "Pridať meranie", "Mérés hozzáadása", "Adaugă o măsurătoare", "Добавяне на измерване", "Dodaj mjerenje", "Dodaj meritev", "Προσθήκη μέτρησης", "Додати вимірювання")
    )
    fun text(key: String, language: String): String =
        labels[key]?.get(languages.indexOf(language).takeIf { it >= 0 } ?: 0) ?: key
}
