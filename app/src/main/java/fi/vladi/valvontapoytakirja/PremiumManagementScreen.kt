package fi.vladi.valvontapoytakirja

import fi.vladi.tarkastuspoytakirja.SuiteOutlinedButton as OutlinedButton
import fi.vladi.tarkastuspoytakirja.SuiteButton as Button
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import fi.vladi.tarkastuspoytakirja.AppLanguage

private fun labels(language: String): List<String> = when(language) {
    "fi" -> listOf("Tilaa", "Palauta tilaus", "Maksu ei ole käytettävissä", "Tarkistetaan…")
    "ru" -> listOf("Оформить подписку", "Восстановить подписку", "Оплата недоступна", "Проверка…")
    "sv" -> listOf("Prenumerera", "Återställ prenumeration", "Betalning inte tillgänglig", "Kontrollerar…")
    "nb" -> listOf("Abonner", "Gjenopprett abonnement", "Betaling utilgjengelig", "Kontrollerer…")
    "da" -> listOf("Abonner", "Gendan abonnement", "Betaling ikke tilgængelig", "Kontrollerer…")
    "et" -> listOf("Telli", "Taasta tellimus", "Makse pole saadaval", "Kontrollimine…")
    "lv" -> listOf("Abonēt", "Atjaunot abonementu", "Maksājums nav pieejams", "Pārbaude…")
    "lt" -> listOf("Prenumeruoti", "Atkurti prenumeratą", "Mokėjimas nepasiekiamas", "Tikrinama…")
    "fr" -> listOf("S’abonner", "Restaurer l’abonnement", "Paiement indisponible", "Vérification…")
    "es" -> listOf("Suscribirse", "Restaurar suscripción", "Pago no disponible", "Comprobando…")
    "it" -> listOf("Abbonati", "Ripristina abbonamento", "Pagamento non disponibile", "Verifica…")
    "de" -> listOf("Abonnieren", "Abo wiederherstellen", "Zahlung nicht verfügbar", "Wird geprüft…")
    "pl" -> listOf("Subskrybuj", "Przywróć subskrypcję", "Płatność niedostępna", "Sprawdzanie…")
    "nl" -> listOf("Abonneren", "Abonnement herstellen", "Betaling niet beschikbaar", "Controleren…")
    "pt" -> listOf("Subscrever", "Restaurar subscrição", "Pagamento indisponível", "A verificar…")
    "cs" -> listOf("Předplatit", "Obnovit předplatné", "Platba není dostupná", "Ověřování…")
    "sk" -> listOf("Predplatiť", "Obnoviť predplatné", "Platba nie je dostupná", "Overuje sa…")
    "hu" -> listOf("Előfizetés", "Előfizetés visszaállítása", "A fizetés nem érhető el", "Ellenőrzés…")
    "ro" -> listOf("Abonează-te", "Restabilește abonamentul", "Plata nu este disponibilă", "Se verifică…")
    "bg" -> listOf("Абониране", "Възстановяване на абонамента", "Плащането не е достъпно", "Проверява се…")
    "hr" -> listOf("Pretplati se", "Vrati pretplatu", "Plaćanje nije dostupno", "Provjera…")
    "sl" -> listOf("Naroči se", "Obnovi naročnino", "Plačilo ni na voljo", "Preverjanje…")
    "el" -> listOf("Εγγραφή στη συνδρομή", "Επαναφορά συνδρομής", "Η πληρωμή δεν είναι διαθέσιμη", "Έλεγχος…")
    "uk" -> listOf("Оформити підписку", "Відновити підписку", "Оплата недоступна", "Перевірка…")
    else -> listOf("Subscribe", "Restore subscription", "Payment unavailable", "Checking…")
}
@Composable
internal fun PremiumManagementScreen(controller: PremiumController, onBack: () -> Unit, trial: PremiumTrial? = null, online: Boolean = true) {
    val context = LocalContext.current
    val lang = AppLanguage.selected(context)
    val l = labels(lang)
    val trialWords = trialFullWords(lang)
    var startFailed by remember { mutableStateOf(false) }
    var manageFailed by remember { mutableStateOf(false) }
    var reviewDialog by remember { mutableStateOf(false) }
    var reviewCode by remember { mutableStateOf("") }
    var reviewFailed by remember { mutableStateOf(false) }
    if (reviewDialog) AlertDialog(
        onDismissRequest = { reviewDialog = false; reviewCode = ""; reviewFailed = false },
        title = { Text("Google Play review access") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                androidx.compose.material3.OutlinedTextField(
                    value = reviewCode,
                    onValueChange = { reviewCode = it.take(128); reviewFailed = false },
                    label = { Text("Review access code") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    isError = reviewFailed
                )
                if (reviewFailed) Text("Invalid or unavailable review access.", color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (controller.activateReview(reviewCode)) {
                    reviewDialog = false
                    reviewCode = ""
                    reviewFailed = false
                } else reviewFailed = true
            }, enabled = reviewCode.isNotBlank()) { Text("Activate") }
        },
        dismissButton = {
            TextButton(onClick = { reviewDialog = false; reviewCode = ""; reviewFailed = false }) { Text("Cancel") }
        }
    )
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Tarkastus Cloud Premium", style = MaterialTheme.typography.headlineMedium)
        Text(when {
            controller.active || controller.offlineActive -> "Premium"
            trial?.status?.active == true -> trialWords.active
            else -> subscriptionLabel(lang, SubscriptionState.FREE)
        })
        if (controller.reviewActive) {
            Text("Review access active — Premium enabled, no purchase or trial required.")
            OutlinedButton(onClick = { reviewFailed = !controller.deactivateReview() }) { Text("End review access") }
            if (reviewFailed) Text("Unable to end review access.", color = MaterialTheme.colorScheme.error)
        } else if ((controller.active || !controller.offlineActive) && trial?.status?.active != true)
            Text(subscriptionLabel(lang, controller.subscriptionState))
        Text(premiumTerms(lang))
        Text(offlineWorkWords(lang).note)
        Text(offlineWorkWords(lang).benefit)
        if (!controller.reviewActive) controller.offer?.pricingPhases?.pricingPhaseList?.lastOrNull()?.formattedPrice?.let { Text(it) }
        if (!controller.reviewActive && trial != null) {
            when {
                trial.status.active -> Text(stringResource(R.string.trial_active_days, trial.status.daysRemaining))
                trial.status.started -> Text(stringResource(R.string.trial_expired))
                else -> {
                    Text(trialWords.description)
                    Button(onClick = { startFailed = !trial.start() }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.trial_start))
                    }
                    if (startFailed) Text(stringResource(R.string.trial_start_failed), color = MaterialTheme.colorScheme.error)
                }
            }
        }
        if (BuildConfig.DEBUG && BuildConfig.OFFLINE_PREVIEW) {
            Text("TEST · Free / Premium")
            SubscriptionState.values().forEach { state ->
                OutlinedButton(onClick = { controller.simulate(state) }, modifier = Modifier.fillMaxWidth()) {
                    Text(subscriptionLabel(lang, state) + if (controller.simulatedState == state) " ✓" else "")
                }
            }
        } else if (isDeveloperTestAccount()) {
            Text("DEVELOPER · TEST")
            OutlinedButton(onClick = { controller.setDeveloperFree(true) }, modifier = Modifier.fillMaxWidth()) { Text("Free" + if (!controller.active) " ✓" else "") }
            OutlinedButton(onClick = { controller.setDeveloperFree(false) }, modifier = Modifier.fillMaxWidth()) { Text("Premium" + if (controller.active) " ✓" else "") }
        } else if (!controller.reviewActive) {
            Button(onClick = { (context as? android.app.Activity)?.let(controller::buy) },
                enabled = online && BuildConfig.PREMIUM_CHECKOUT_ENABLED && controller.ready && controller.offer != null && !controller.active && !controller.busy && controller.subscriptionState != SubscriptionState.PENDING) { Text(l[0]) }
            OutlinedButton(onClick = controller::refresh, enabled = online && BuildConfig.PREMIUM_CHECKOUT_ENABLED && !controller.busy) { Text(l[1]) }
        }
        if (!online) {
            OutlinedButton(onClick = {
                runCatching { context.startActivity(Intent(android.provider.Settings.ACTION_WIRELESS_SETTINGS)) }
            }) { Text(offlineWorkWords(lang).connection) }
        }
        if (BuildConfig.PREMIUM_CHECKOUT_ENABLED && !controller.reviewActive) {
            OutlinedButton(onClick = {
                val url = Uri.Builder().scheme("https").authority("play.google.com")
                    .appendPath("store").appendPath("account").appendPath("subscriptions")
                    .appendQueryParameter("sku", PREMIUM_PRODUCT)
                    .appendQueryParameter("package", context.packageName)
                    .build()
                manageFailed = runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url)) }.isFailure
            }) { Text(stringResource(R.string.subscription_manage)) }
            if (manageFailed) Text(l[2], color = MaterialTheme.colorScheme.error)
        }
        if (!controller.reviewActive) {
            if (controller.busy) Text(l[3])
            if (controller.error) Text(l[2], color = MaterialTheme.colorScheme.error)
            if (!BuildConfig.OFFLINE_PREVIEW && !isDeveloperTestAccount() &&
                (!BuildConfig.PREMIUM_CHECKOUT_ENABLED || !controller.ready)) Text(l[2])
            if (controller.reviewAvailable) TextButton(onClick = {
                reviewCode = ""; reviewFailed = false; reviewDialog = true
            }) { Text("Google Play review access") }
        }
        OutlinedButton(onClick = onBack) { Text(stringResource(R.string.back)) }
    }
}
