package fi.vladi.tarkastuspoytakirja

data class ReportCollectionLabels(val search: String, val noResults: String, val bundle: String,
    val site: String, val customer: String, val selectReports: String, val all: String,
    val clear: String, val contents: String, val create: String, val date: String, val back: String,
    val currentData: String, val page: String)

private val collectionTranslations = mapOf(
    "en" to "Search reports|No matching reports|Final document package|Site|Customer|Select reports and their order|Select all|Clear selection|Contents|Create combined PDF|Date|Back|Uses current saved report data, not previously exported PDFs.|Page",
    "fi" to "Hae raportteja|Ei hakutuloksia|Kohteen loppudokumentti|Kohde|Tilaaja|Valitse raportit ja niiden järjestys|Valitse kaikki|Tyhjennä valinta|Sisällys|Luo yhdistetty PDF|Päivämäärä|Takaisin|Käyttää nykyisiä tallennettuja raporttitietoja, ei aiemmin luotuja PDF-tiedostoja.|Sivu",
    "sv" to "Sök rapporter|Inga träffar|Slutdokumentation|Objekt|Beställare|Välj rapporter och ordning|Välj alla|Rensa urval|Innehåll|Skapa samlad PDF|Datum|Tillbaka|Använder aktuella sparade rapportdata, inte tidigare exporterade PDF-filer.|Sida",
    "nb" to "Søk i rapporter|Ingen treff|Sluttdokumentasjon|Objekt|Kunde|Velg rapporter og rekkefølge|Velg alle|Fjern valg|Innhold|Opprett samlet PDF|Dato|Tilbake|Bruker gjeldende lagrede rapportdata, ikke tidligere eksporterte PDF-filer.|Side",
    "da" to "Søg i rapporter|Ingen resultater|Slutdokumentation|Objekt|Kunde|Vælg rapporter og rækkefølge|Vælg alle|Ryd valg|Indhold|Opret samlet PDF|Dato|Tilbage|Bruger aktuelle gemte rapportdata, ikke tidligere eksporterede PDF-filer.|Side",
    "et" to "Otsi aruandeid|Vasteid ei leitud|Objekti lõppdokumentatsioon|Objekt|Tellija|Vali aruanded ja nende järjestus|Vali kõik|Tühjenda valik|Sisukord|Loo koond-PDF|Kuupäev|Tagasi|Kasutab praegu salvestatud aruandeandmeid, mitte varem eksporditud PDF-faile.|Lehekülg",
    "lv" to "Meklēt pārskatus|Nav atbilstošu pārskatu|Noslēguma dokumentācija|Objekts|Pasūtītājs|Atlasiet pārskatus un to secību|Atlasīt visus|Notīrīt atlasi|Saturs|Izveidot apvienotu PDF|Datums|Atpakaļ|Izmanto pašreiz saglabātos pārskatu datus, nevis iepriekš eksportētus PDF failus.|Lapa",
    "lt" to "Ieškoti ataskaitų|Ataskaitų nerasta|Baigiamieji objekto dokumentai|Objektas|Užsakovas|Pasirinkite ataskaitas ir jų eilę|Pasirinkti visas|Išvalyti pasirinkimą|Turinys|Sukurti bendrą PDF|Data|Atgal|Naudoja dabartinius išsaugotus ataskaitų duomenis, o ne anksčiau eksportuotus PDF failus.|Puslapis",
    "ru" to "Поиск отчётов|Отчёты не найдены|Итоговый документ объекта|Объект|Клиент|Выберите отчёты и их порядок|Выбрать все|Снять выбор|Оглавление|Создать общий PDF|Дата|Назад|Используются текущие сохранённые данные отчётов, а не ранее экспортированные PDF.|Страница",
    "fr" to "Rechercher des rapports|Aucun résultat|Dossier final du chantier|Chantier|Client|Sélectionner les rapports et leur ordre|Tout sélectionner|Effacer la sélection|Sommaire|Créer un PDF groupé|Date|Retour|Utilise les données enregistrées actuelles, pas les PDF exportés précédemment.|Page",
    "es" to "Buscar informes|No se encontraron informes|Documentación final de obra|Obra|Cliente|Seleccionar informes y su orden|Seleccionar todo|Borrar selección|Índice|Crear PDF combinado|Fecha|Atrás|Usa los datos guardados actuales, no los PDF exportados anteriormente.|Página",
    "it" to "Cerca rapporti|Nessun risultato|Documentazione finale del cantiere|Cantiere|Cliente|Seleziona i rapporti e il loro ordine|Seleziona tutti|Deseleziona tutto|Indice|Crea PDF unificato|Data|Indietro|Usa i dati salvati attuali, non i PDF esportati in precedenza.|Pagina",
    "de" to "Berichte suchen|Keine Treffer|Abschlussdokumentation|Objekt|Auftraggeber|Berichte und Reihenfolge auswählen|Alle auswählen|Auswahl aufheben|Inhalt|Sammel-PDF erstellen|Datum|Zurück|Verwendet aktuell gespeicherte Berichtsdaten, nicht früher exportierte PDFs.|Seite",
    "pl" to "Szukaj raportów|Brak wyników|Dokumentacja końcowa obiektu|Obiekt|Zleceniodawca|Wybierz raporty i ich kolejność|Wybierz wszystkie|Wyczyść wybór|Spis treści|Utwórz zbiorczy PDF|Data|Wstecz|Używa aktualnie zapisanych danych raportów, nie wcześniej wyeksportowanych plików PDF.|Strona"
)
fun reportCollectionLabels(language: String): ReportCollectionLabels {
    val p = (collectionTranslations[language] ?: collectionTranslations.getValue("en")).split('|')
    return ReportCollectionLabels(p[0],p[1],p[2],p[3],p[4],p[5],p[6],p[7],p[8],p[9],p[10],p[11],p[12],p[13])
}
