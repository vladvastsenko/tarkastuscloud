package fi.vladi.tarkastuspoytakirja.plans

internal data class PlanEditLabels(val gallery: String, val draw: String, val hint: String, val reset: String)
internal fun planEditLabels(language: String): PlanEditLabels = when (language.substringBefore('-')) {
    "ru" -> PlanEditLabels("Из галереи", "Рисовать на плане", "Рисуйте пальцем или стилусом. Пометки попадут в PDF.", "Удалить рисунок")
    "fi" -> PlanEditLabels("Galleriasta", "Piirrä pohjapiirrokseen", "Piirrä sormella tai kynällä. Merkinnät näkyvät PDF:ssä.", "Poista piirrokset")
    "sv" -> PlanEditLabels("Från galleriet", "Rita på planritningen", "Rita med fingret eller pennan. Markeringarna visas i PDF.", "Ta bort ritade markeringar")
    "nb", "no" -> PlanEditLabels("Fra galleriet", "Tegn på plantegningen", "Tegn med fingeren eller pennen. Merkene vises i PDF.", "Fjern tegninger")
    "da" -> PlanEditLabels("Fra galleriet", "Tegn på plantegningen", "Tegn med fingeren eller pennen. Markeringerne vises i PDF.", "Fjern tegninger")
    "et" -> PlanEditLabels("Galeriist", "Joonista plaanile", "Joonista sõrme või pliiatsiga. Märked ilmuvad PDF-is.", "Eemalda joonistused")
    "lv" -> PlanEditLabels("No galerijas", "Zīmēt uz plāna", "Zīmējiet ar pirkstu vai irbuli. Atzīmes būs PDF failā.", "Noņemt zīmējumus")
    "lt" -> PlanEditLabels("Iš galerijos", "Piešti plane", "Pieškite pirštu arba rašikliu. Žymos bus PDF faile.", "Pašalinti piešinius")
    "fr" -> PlanEditLabels("Depuis la galerie", "Dessiner sur le plan", "Dessinez au doigt ou au stylet. Les marques seront dans le PDF.", "Supprimer les dessins")
    "es" -> PlanEditLabels("Desde la galería", "Dibujar en el plano", "Dibuje con el dedo o el lápiz. Las marcas aparecerán en el PDF.", "Quitar dibujos")
    "it" -> PlanEditLabels("Dalla galleria", "Disegna sulla planimetria", "Disegna con il dito o la penna. I segni appariranno nel PDF.", "Rimuovi disegni")
    "de" -> PlanEditLabels("Aus der Galerie", "Im Grundriss zeichnen", "Zeichnen Sie mit Finger oder Stift. Markierungen erscheinen im PDF.", "Zeichnungen entfernen")
    "pl" -> PlanEditLabels("Z galerii", "Rysuj na planie", "Rysuj palcem lub rysikiem. Oznaczenia znajdą się w PDF.", "Usuń rysunki")
    else -> PlanEditLabels("From gallery", "Draw on plan", "Draw with a finger or stylus. Marks will appear in the PDF.", "Remove drawings")
}

/** Labels shared by the report card and the independent PDF language. */
data class PlanCardLabels(val edit: String, val comment: String, val optional: String, val open: String) {
    val commentField: String get() = "$comment ($optional)"
}
fun planCardLabels(language: String): PlanCardLabels = when (language.substringBefore('-')) {
    "ru" -> PlanCardLabels("Редактировать план", "Комментарий к плану", "необязательно", "Открыть план")
    "fi" -> PlanCardLabels("Muokkaa pohjapiirrosta", "Pohjapiirroksen kommentti", "valinnainen", "Avaa pohjapiirros")
    "sv" -> PlanCardLabels("Redigera planritning", "Kommentar till planritningen", "valfritt", "Öppna planritning")
    "nb", "no" -> PlanCardLabels("Rediger plantegning", "Kommentar til plantegningen", "valgfritt", "Åpne plantegning")
    "da" -> PlanCardLabels("Rediger plantegning", "Kommentar til plantegningen", "valgfrit", "Åbn plantegning")
    "et" -> PlanCardLabels("Muuda plaani", "Plaani kommentaar", "valikuline", "Ava plaan")
    "lv" -> PlanCardLabels("Rediģēt plānu", "Komentārs par plānu", "neobligāti", "Atvērt plānu")
    "lt" -> PlanCardLabels("Redaguoti planą", "Plano komentaras", "neprivaloma", "Atidaryti planą")
    "fr" -> PlanCardLabels("Modifier le plan", "Commentaire du plan", "facultatif", "Ouvrir le plan")
    "es" -> PlanCardLabels("Editar plano", "Comentario del plano", "opcional", "Abrir plano")
    "it" -> PlanCardLabels("Modifica planimetria", "Commento alla planimetria", "facoltativo", "Apri planimetria")
    "de" -> PlanCardLabels("Grundriss bearbeiten", "Kommentar zum Grundriss", "optional", "Grundriss öffnen")
    "pl" -> PlanCardLabels("Edytuj plan", "Komentarz do planu", "opcjonalnie", "Otwórz plan")
    else -> PlanCardLabels("Edit plan", "Plan comment", "optional", "Open plan")
}
