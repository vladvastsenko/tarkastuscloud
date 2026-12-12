package fi.vladi.valvontapoytakirja
internal fun subscriptionLabel(language: String, state: SubscriptionState): String {
    val labels = when(language) {
        "fi" -> "Maksuton|Odottaa|Aktiivinen|Peruttu|Lisäaika|Vanhentunut|Maksu keskeytynyt|Tauolla|Tuntematon"
        "ru" -> "Бесплатная|Ожидание оплаты|Активная|Отменена|Льготный период|Истекла|Проблема с оплатой|Приостановлена|Неизвестно"
        "sv" -> "Gratis|Väntar|Aktiv|Uppsagd|Respitperiod|Utgången|Betalningsspärr|Pausad|Okänd"
        "nb" -> "Gratis|Venter|Aktiv|Oppsagt|Fristperiode|Utløpt|Betalingsstans|På pause|Ukjent"
        "da" -> "Gratis|Afventer|Aktiv|Opsagt|Henstandsperiode|Udløbet|Betalingsstop|Sat på pause|Ukendt"
        "et" -> "Tasuta|Ootel|Aktiivne|Tühistatud|Ajapikendus|Aegunud|Makse peatatud|Pausil|Teadmata"
        "lv" -> "Bezmaksas|Gaida maksājumu|Aktīvs|Atcelts|Labvēlības periods|Beidzies|Maksājums aizturēts|Pauzēts|Nezināms"
        "lt" -> "Nemokama|Laukiama|Aktyvi|Atšaukta|Atidėjimo laikotarpis|Pasibaigusi|Mokėjimas sustabdytas|Pristabdyta|Nežinoma"
        "fr" -> "Gratuit|En attente|Actif|Annulé|Délai de grâce|Expiré|Paiement suspendu|En pause|Inconnu"
        "es" -> "Gratis|Pendiente|Activa|Cancelada|Periodo de gracia|Caducada|Pago retenido|En pausa|Desconocida"
        "it" -> "Gratuito|In attesa|Attivo|Annullato|Periodo di tolleranza|Scaduto|Pagamento sospeso|In pausa|Sconosciuto"
        "de" -> "Kostenlos|Ausstehend|Aktiv|Gekündigt|Kulanzzeit|Abgelaufen|Zahlung ausgesetzt|Pausiert|Unbekannt"
        "pl" -> "Bezpłatna|Oczekująca|Aktywna|Anulowana|Okres karencji|Wygasła|Wstrzymana płatność|Wstrzymana|Nieznana"
        "nl" -> "Gratis|In behandeling|Actief|Geannuleerd|Respijtperiode|Verlopen|Betaling opgeschort|Gepauzeerd|Onbekend"
        "pt" -> "Gratuito|Pendente|Ativo|Cancelado|Período de tolerância|Expirado|Suspenso por pagamento|Em pausa|Desconhecido"
        "cs" -> "Bezplatné|Čeká na vyřízení|Aktivní|Zrušeno|Ochranná lhůta|Platnost skončila|Pozastaveno kvůli platbě|Pozastaveno|Neznámé"
        "sk" -> "Bezplatné|Čaká na spracovanie|Aktívne|Zrušené|Ochranná lehota|Platnosť skončila|Pozastavené pre platbu|Pozastavené|Neznáme"
        "hu" -> "Ingyenes|Függőben|Aktív|Lemondva|Türelmi idő|Lejárt|Fizetés miatt felfüggesztve|Szüneteltetve|Ismeretlen"
        "ro" -> "Gratuit|În așteptare|Activ|Anulat|Perioadă de grație|Expirat|Suspendat pentru plată|În pauză|Necunoscut"
        "bg" -> "Безплатно|В изчакване|Активен|Отменен|Гратисен период|Изтекъл|Спрян поради плащане|На пауза|Неизвестен"
        "hr" -> "Besplatno|Na čekanju|Aktivno|Otkazano|Razdoblje odgode|Isteklo|Obustavljeno zbog plaćanja|Pauzirano|Nepoznato"
        "sl" -> "Brezplačno|V čakanju|Aktivno|Preklicano|Prehodno obdobje|Poteklo|Zadržano zaradi plačila|Začasno ustavljeno|Neznano"
        "el" -> "Δωρεάν|Σε εκκρεμότητα|Ενεργή|Ακυρωμένη|Περίοδος χάριτος|Έληξε|Σε αναστολή λόγω πληρωμής|Σε παύση|Άγνωστη"
        "uk" -> "Безкоштовно|Очікування|Активна|Скасована|Пільговий період|Термін минув|Призупинена через оплату|На паузі|Невідома"
        else -> "Free|Pending|Active|Cancelled|Grace period|Expired|On hold|Paused|Unknown"
    }
    return labels.split('|')[state.ordinal]
}
