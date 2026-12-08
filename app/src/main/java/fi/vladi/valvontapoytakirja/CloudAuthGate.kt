package fi.vladi.valvontapoytakirja

import fi.vladi.tarkastuspoytakirja.SuiteOutlinedButton as OutlinedButton
import fi.vladi.tarkastuspoytakirja.SuiteButton as Button
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.ui.Alignment
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.auth.GoogleAuthProvider

@Composable
internal fun CloudAuthGate(content: @Composable (onSignOut: () -> Unit, onGuestPurchase: () -> Unit, onGuestTrial: (Long) -> Unit, registrationCheckout: Boolean, onCheckoutFinished: () -> Unit, onCheckoutDeclined: () -> Unit) -> Unit) {
    val context = LocalContext.current
    val auth = remember { FirebaseAuth.getInstance() }
    var signedIn by remember { mutableStateOf(auth.currentUser != null) }
    val guestPrefs = remember { context.getSharedPreferences("tarkastus_guest_mode", android.content.Context.MODE_PRIVATE) }
    var guest by remember { mutableStateOf(auth.currentUser == null && guestPrefs.getBoolean("enabled", true)) }
    var registrationCheckout by remember { mutableStateOf(guestPrefs.getBoolean("registration_checkout", false) && auth.currentUser != null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var register by remember { mutableStateOf(false) }
    var showPremiumTerms by remember { mutableStateOf(false) }
    var simulatedCheckout by remember { mutableStateOf(false) }
    var googleRegistrationIdentity by remember {
        mutableStateOf(guestPrefs.getString("pending_google_subject", null))
    }
    fun clearGoogleRegistration() {
        googleRegistrationIdentity = null
        guestPrefs.edit().remove("pending_google_subject").apply()
    }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (!signedIn && !guest && googleRegistrationIdentity != null &&
            BuildConfig.PREMIUM_CHECKOUT_ENABLED) register = true
    }
    var message by remember { mutableStateOf<String?>(null) }
    val declineCheckout: () -> Unit = {
        auth.signOut()
        registrationCheckout = false
        guestPrefs.edit().remove("registration_checkout").putBoolean("enabled", true).apply()
        signedIn = false
        guest = true
        register = false
        password = ""
    }
    val finishCheckout: () -> Unit = {
        registrationCheckout = false
        guestPrefs.edit().remove("registration_checkout").apply()
    }
    fun returnToGuest() {
        clearGoogleRegistration()
        showPremiumTerms = false
        simulatedCheckout = false
        register = false
        guest = true
        email = ""
        password = ""
        busy = false
        error = null
        guestPrefs.edit().putBoolean("enabled", true).apply()
    }
    val registrationPurchase = remember { PremiumRegistrationPurchase(context) }
    var registrationBilling by remember { mutableStateOf<PremiumBilling?>(null) }
    var paidPurchase by remember { mutableStateOf<com.android.billingclient.api.Purchase?>(null) }
    var pendingPurchase by remember { mutableStateOf(false) }
    var billingReady by remember { mutableStateOf(false) }
    var verifiedRegistrationToken by remember { mutableStateOf<String?>(null) }
    var verificationAttempt by remember { mutableStateOf(0) }
    var checkingPurchase by remember { mutableStateOf(false) }
    var registrationOffer by remember {
        mutableStateOf<Pair<com.android.billingclient.api.ProductDetails, com.android.billingclient.api.ProductDetails.SubscriptionOfferDetails>?>(null)
    }
    fun acceptRegistrationPurchases(purchases: List<com.android.billingclient.api.Purchase>) {
        val relevant = purchases.filter { PREMIUM_PRODUCT in it.products &&
            it.accountIdentifiers?.obfuscatedAccountId == registrationPurchase.accountHash }
        pendingPurchase = relevant.any { it.purchaseState == com.android.billingclient.api.Purchase.PurchaseState.PENDING }
        paidPurchase = relevant.firstOrNull {
            it.purchaseState == com.android.billingclient.api.Purchase.PurchaseState.PURCHASED && !it.isSuspended
        }
    }
    androidx.compose.runtime.DisposableEffect(register) {
        if (register && BuildConfig.PREMIUM_CHECKOUT_ENABLED) {
            var open = true
            val billing = PremiumBilling(context) { result, purchases ->
                if (open) {
                    busy = false
                    if (result.responseCode == com.android.billingclient.api.BillingClient.BillingResponseCode.OK) {
                        acceptRegistrationPurchases(purchases)
                    } else if (result.responseCode != com.android.billingclient.api.BillingClient.BillingResponseCode.USER_CANCELED) {
                        error = context.getString(R.string.auth_failed)
                    }
                }
            }
            registrationBilling = billing
            billing.connect { result ->
                if (open && result.responseCode == com.android.billingclient.api.BillingClient.BillingResponseCode.OK) {
                    billing.queryPurchases { query, purchases ->
                        if (open) {
                            billingReady = query.responseCode == com.android.billingclient.api.BillingClient.BillingResponseCode.OK
                            if (billingReady) {
                                acceptRegistrationPurchases(purchases)
                                billing.queryOffer { response, details, offer ->
                                    if (open && response.responseCode == com.android.billingclient.api.BillingClient.BillingResponseCode.OK &&
                                        details != null && offer != null) registrationOffer = details to offer
                                }
                            } else error = context.getString(R.string.auth_failed)
                        }
                    }
                } else if (open) error = context.getString(R.string.auth_failed)
            }
            onDispose {
                open = false
                billing.close()
                registrationBilling = null
                registrationOffer = null
                billingReady = false
                paidPurchase = null
                pendingPurchase = false
                verifiedRegistrationToken = null
                checkingPurchase = false
            }
        } else onDispose {}
    }
    androidx.compose.runtime.DisposableEffect(register, paidPurchase?.purchaseToken, verificationAttempt) {
        val current = paidPurchase
        if (register && !signedIn && !guest && current != null) {
            var open = true
            verifiedRegistrationToken = null
            checkingPurchase = true
            registrationPurchase.prepare(current) { permit ->
                if (open) {
                    checkingPurchase = false
                    if (permit != null) verifiedRegistrationToken = current.purchaseToken
                    else error = context.getString(R.string.auth_failed)
                }
            }
            onDispose { open = false }
        } else onDispose {}
    }
    val developerGoogle = BuildConfig.DEBUG && !BuildConfig.OFFLINE_PREVIEW && !BuildConfig.PREMIUM_CHECKOUT_ENABLED
    val webClientId = context.resources.getIdentifier("default_web_client_id", "string", context.packageName).let { if (it != 0) context.getString(it) else "" }
    val options = remember(webClientId) {
        GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .apply { if (webClientId.isNotBlank()) requestIdToken(webClientId) }
            .requestEmail()
            .build()
    }
    var trialEnrollment by remember { mutableStateOf<Long?>(null) }
    fun showTrialError() {
        android.widget.Toast.makeText(context, context.getString(R.string.google_failed),
            android.widget.Toast.LENGTH_LONG).show()
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val trialDeadline = trialEnrollment
        trialEnrollment = null
        run {
            try {
                val account = GoogleSignIn.getSignedInAccountFromIntent(result.data)
                    .getResult(ApiException::class.java)
                val token = account.idToken ?: throw IllegalStateException("Missing Google ID token")
                if (trialDeadline != null) {
                    FirebaseFunctions.getInstance("europe-west1").getHttpsCallable("signInExistingGoogle")
                        .call(mapOf("idToken" to token, "trialAction" to "start", "localTrialEndsAt" to trialDeadline))
                        .addOnCompleteListener { response ->
                            val data = if (response.isSuccessful) response.result.data as? Map<*, *> else null
                            val customToken = data?.takeIf { it["source"] == "trial" }?.get("customToken") as? String
                            if (customToken == null) {
                                busy = false
                                showTrialError()
                            } else auth.signInWithCustomToken(customToken).addOnCompleteListener { task ->
                                busy = false
                                if (task.isSuccessful) {
                                    guest = false
                                    guestPrefs.edit().putBoolean("enabled", false).apply()
                                    signedIn = true
                                } else showTrialError()
                            }
                        }
                    return@rememberLauncherForActivityResult
                }
                if (!developerGoogle) {
                    if (register) {
                        val purchase = paidPurchase
                        val expectedIdentity = googleRegistrationIdentity
                        if (purchase == null || verifiedRegistrationToken != purchase.purchaseToken ||
                            expectedIdentity != null && account.id != expectedIdentity) {
                            busy = false
                            error = context.getString(R.string.google_failed)
                            return@rememberLauncherForActivityResult
                        }
                        registrationPurchase.completeGoogle(purchase, token) { customToken ->
                            if (customToken == null) {
                                busy = false
                                error = context.getString(R.string.google_failed)
                            } else auth.signInWithCustomToken(customToken).addOnCompleteListener { task ->
                                busy = false
                                if (task.isSuccessful) {
                                    clearGoogleRegistration()
                                    register = false
                                    guest = false
                                    guestPrefs.edit().putBoolean("enabled", false).apply()
                                    signedIn = true
                                } else error = localizedAuthError(context, task.exception, R.string.google_failed)
                            }
                        }
                    } else FirebaseFunctions.getInstance("europe-west1").getHttpsCallable("signInExistingGoogle")
                        .call(mapOf("idToken" to token)).addOnCompleteListener { result ->
                            val data = if (result.isSuccessful) result.result.data as? Map<*, *> else null
                            val customToken = data?.get("customToken") as? String
                            if (data?.get("registrationRequired") == true) {
                                googleRegistrationIdentity = account.id ?: throw IllegalStateException("Missing Google identity")
                                check(guestPrefs.edit().putString("pending_google_subject", googleRegistrationIdentity).commit())
                                busy = false
                                showPremiumTerms = true
                            } else if (customToken != null) {
                                auth.signInWithCustomToken(customToken).addOnCompleteListener { task ->
                                    busy = false
                                    if (task.isSuccessful) {
                                        guest = false
                                        guestPrefs.edit().putBoolean("enabled", false).apply()
                                        signedIn = true
                                    } else error = localizedAuthError(context, task.exception, R.string.google_failed)
                                }
                            } else {
                                busy = false
                                error = context.getString(R.string.google_failed)
                            }
                        }
                    return@rememberLauncherForActivityResult
                }
                val login = run {
                    if (!account.email.equals("vlad.vastsenko@gmail.com", ignoreCase = true)) {
                        busy = false
                        showPremiumTerms = true
                        return@rememberLauncherForActivityResult
                    }
                    auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                }
                login.addOnCompleteListener { task ->
                    busy = false
                    if (task.isSuccessful) {
                        guest = false
                        guestPrefs.edit().putBoolean("enabled", false).apply()
                        signedIn = true
                        error = null
                    } else {
                        error = localizedAuthError(context, task.exception, R.string.google_failed) + (if (developerGoogle) (task.exception as? FirebaseAuthException)?.errorCode?.let { " ($it)" }.orEmpty() else "")
                    }
                }
            } catch (exception: Exception) {
                busy = false
                if (trialDeadline != null) showTrialError()
                error = localizedAuthError(context, exception, R.string.google_failed) + (if (exception is ApiException) " (${exception.statusCode})" else "")
            }
        }
    }
    if (showPremiumTerms && !signedIn && !guest) {
        PremiumRegistrationScreen(onContinue = { showPremiumTerms = false; if (developerGoogle) simulatedCheckout = true else register = true },
            onBack = { showPremiumTerms = false; clearGoogleRegistration() },
            onFree = ::returnToGuest)
        return
    }
    if (simulatedCheckout && developerGoogle && !signedIn && !guest) {
        Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(testCheckoutText(context, 0), style = MaterialTheme.typography.headlineSmall)
            Text(testCheckoutText(context, 1))
            Button(onClick = {
                simulatedCheckout = false
                message = testCheckoutText(context, 3)
            }, modifier = Modifier.fillMaxWidth()) { Text(testCheckoutText(context, 2)) }
            OutlinedButton(onClick = {
                simulatedCheckout = false
                message = testCheckoutText(context, 4)
            }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.back)) }
        }
        return
    }
    if (guest && !signedIn) {
        content({ guest = false; guestPrefs.edit().putBoolean("enabled", false).apply() },
            { if (BuildConfig.PREMIUM_CHECKOUT_ENABLED) {
                guest = false
                error = null
                showPremiumTerms = true
            } }, { end ->
                if (BuildConfig.PREMIUM_TRIAL_SERVER_ENABLED && !busy && end > System.currentTimeMillis()) {
                    if (!hasValidatedWorkConnection(context) || webClientId.isBlank()) showTrialError()
                    else {
                        busy = true
                        trialEnrollment = end
                        runCatching { launcher.launch(GoogleSignIn.getClient(context, options).signInIntent) }
                            .onFailure { trialEnrollment = null; busy = false; showTrialError() }
                    }
                }
            }, false, {}, {})
    } else if (signedIn) {
        BiometricSessionGate(onSignOut = {
            finishCheckout()
            auth.signOut()
            GoogleSignIn.getClient(context, options).signOut()
            signedIn = false
            password = ""
            error = null
            message = null
        }) { content({
            auth.signOut()
            GoogleSignIn.getClient(context, options).signOut()
            signedIn = false
            password = ""
            error = null
            message = null
        }, {}, {}, registrationCheckout, finishCheckout, declineCheckout) }
    } else if (register && (paidPurchase == null || verifiedRegistrationToken != paidPurchase?.purchaseToken)) {
        androidx.activity.compose.BackHandler(enabled = !busy, onBack = ::returnToGuest)
        val offer = registrationOffer
        val price = offer?.second?.pricingPhases?.pricingPhaseList?.lastOrNull()?.formattedPrice
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Tarkastus Cloud Premium", style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.trial_checkout_explanation))
            price?.let { Text(it) }
            if (paidPurchase == null && !pendingPurchase) {
                Button(onClick = {
                    val billing = registrationBilling
                    val activity = context as? android.app.Activity
                    if (billing != null && activity != null && offer != null) {
                        busy = true
                        error = null
                        val result = registrationPurchase.launch(billing, activity, offer.first, offer.second)
                        if (result.responseCode != com.android.billingclient.api.BillingClient.BillingResponseCode.OK) {
                            busy = false
                            error = context.getString(R.string.auth_failed)
                        }
                    }
                }, enabled = billingReady && !busy && price != null, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.trial_buy))
                }
            }
            OutlinedButton(onClick = {
                error = null
                if (paidPurchase != null) verificationAttempt++
                else {
                    val billing = registrationBilling
                    if (billing != null) {
                        busy = true
                        billing.queryPurchases { result, purchases ->
                            if (register) {
                                busy = false
                                if (result.responseCode == com.android.billingclient.api.BillingClient.BillingResponseCode.OK)
                                    acceptRegistrationPurchases(purchases)
                                else error = context.getString(R.string.auth_failed)
                            }
                        }
                    }
                }
            }, enabled = billingReady && !busy && !checkingPurchase, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.trial_check_payment))
            }
            TextButton(onClick = ::returnToGuest, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.trial_continue_free))
            }
            if (busy || checkingPurchase) CircularProgressIndicator()
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("Tarkastus Cloud", style = MaterialTheme.typography.headlineSmall)
            Text(stringResource(R.string.guest_explanation), style = MaterialTheme.typography.bodyMedium)
            Button(onClick = {
                returnToGuest()
            }, enabled = !busy, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer), modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.guest_continue))
            }
            if (!register || googleRegistrationIdentity == null) Button(
                onClick = {
                    if ((!developerGoogle && !BuildConfig.PREMIUM_CHECKOUT_ENABLED) || webClientId.isBlank()) { error = context.getString(R.string.google_failed) }
                    else {
                        busy = true
                        error = null
                        try {
                            val client = GoogleSignIn.getClient(context, options)
                            client.signOut().addOnCompleteListener {
                                try { launcher.launch(client.signInIntent) }
                                catch (e: Exception) { busy = false; error = localizedAuthError(context, e, R.string.google_failed) }
                            }
                        }
                        catch (e: Exception) { busy = false; error = localizedAuthError(context, e, R.string.google_failed) }
                    }
                },
                enabled = !busy && (developerGoogle || BuildConfig.PREMIUM_CHECKOUT_ENABLED),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (register) "${stringResource(R.string.create_account)} · Google" else stringResource(R.string.sign_in))
            }
            Text(stringResource(R.string.auth_title))
            if (!register || googleRegistrationIdentity == null) OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text(stringResource(R.string.email)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
            if (!register || googleRegistrationIdentity == null) OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text(stringResource(R.string.password)) },
                singleLine = true,
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            imageVector = if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = stringResource(if (passwordVisible) R.string.password_hide else R.string.password_show)
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            message?.let { Text(it) }
            Button(onClick = {
                busy = true
                error = null
                message = null
                val address = email.trim()
                if (googleRegistrationIdentity == null && (address.isBlank() || password.length < (if (register) 8 else 6))) {
                    busy = false
                    error = context.getString(R.string.password_short)
                } else {
                    if (register && googleRegistrationIdentity != null) {
                        try { launcher.launch(GoogleSignIn.getClient(context, options).signInIntent) }
                        catch (e: Exception) { busy = false; error = localizedAuthError(context, e, R.string.google_failed) }
                        return@Button
                    }
                    fun signIn() {
                    val task = auth.signInWithEmailAndPassword(address, password)
                    task.addOnCompleteListener { result ->
                        busy = false
                        if (result.isSuccessful) {
                            guest = false
                            guestPrefs.edit().putBoolean("enabled", false).apply()
                            signedIn = true
                            if (register) {
                                auth.currentUser?.sendEmailVerification()
                            }
                            register = false
                        } else error = localizedAuthError(context, result.exception, R.string.auth_failed)
                    }
                    }
                    if (register) {
                        val purchase = paidPurchase
                        if (purchase == null || verifiedRegistrationToken != purchase.purchaseToken) { busy = false; error = context.getString(R.string.auth_failed) }
                        else registrationPurchase.complete(purchase, address, password) { created ->
                            if (created) signIn() else { busy = false; error = context.getString(R.string.auth_failed) }
                        }
                    } else signIn()
                }
            }, enabled = !busy && (!register || billingReady), modifier = Modifier.fillMaxWidth()) { Text(if (register) stringResource(R.string.create_account) else stringResource(R.string.email_sign_in)) }
            // Separate rows prevent long translations from clipping the password-reset action.
            OutlinedButton(onClick = { if (register) { register = false; clearGoogleRegistration() } else showPremiumTerms = true; error = null }, enabled = !busy,
                modifier = Modifier.fillMaxWidth()) {
                Text(if (register) stringResource(R.string.already_registered) else stringResource(R.string.new_user))
            }
            if (!register) TextButton(onClick = {
                if (email.trim().isBlank()) error = context.getString(R.string.email_required)
                else {
                    busy = true
                    error = null
                    auth.sendPasswordResetEmail(email.trim()).addOnCompleteListener { result ->
                        busy = false
                        if (result.isSuccessful) message = context.getString(R.string.reset_sent)
                        else error = localizedAuthError(context, result.exception, R.string.reset_failed)
                    }
                }
            }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.forgot_password))
            }
            if (busy) CircularProgressIndicator()
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }
}

private fun localizedAuthError(context: android.content.Context, error: Exception?, fallback: Int): String {
    val resource = when {
        error is FirebaseNetworkException -> R.string.auth_error_network
        error is FirebaseAuthException -> when (error.errorCode) {
            "ERROR_INVALID_EMAIL" -> R.string.auth_error_invalid_email
            "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL", "ERROR_USER_NOT_FOUND",
            "ERROR_USER_DISABLED", "ERROR_INVALID_LOGIN_CREDENTIALS" -> R.string.auth_error_invalid_credentials
            "ERROR_EMAIL_ALREADY_IN_USE" -> R.string.auth_error_email_in_use
            "ERROR_WEAK_PASSWORD" -> R.string.auth_error_weak_password
            "ERROR_TOO_MANY_REQUESTS" -> R.string.auth_error_too_many
            "ERROR_NETWORK_REQUEST_FAILED" -> R.string.auth_error_network
            else -> fallback
        }
        else -> fallback
    }
    return context.getString(resource)
}



private fun testCheckoutText(context: android.content.Context, index: Int): String {
    val language = context.resources.configuration.locales[0].language
    val labels = when (language) {
        "fi" -> listOf("Testimaksu", "Maksua simuloidaan. Ei veloitusta, Firebase-tiliä eikä pilvipalvelua.", "Vahvista testimaksu", "Testimaksu onnistui. Tiliä ei luotu.", "Testimaksu peruttu")
        "ru" -> listOf("Тестовая оплата", "Имитация оплаты. Без списания денег, аккаунта Firebase и доступа к облаку.", "Подтвердить тестовую оплату", "Тестовая оплата успешна. Аккаунт не создан.", "Тестовая оплата отменена")
        "sv" -> listOf("Testbetalning", "Simulerad betalning. Ingen debitering, inget Firebase-konto eller molnåtkomst.", "Bekräfta testbetalning", "Testbetalningen lyckades. Inget konto skapades.", "Testbetalningen avbröts")
        "nb" -> listOf("Testbetaling", "Simulert betaling. Ingen belastning, Firebase-konto eller skytilgang.", "Bekreft testbetaling", "Testbetalingen lyktes. Ingen konto opprettet.", "Testbetalingen ble avbrutt")
        "da" -> listOf("Testbetaling", "Simuleret betaling. Ingen opkrævning, Firebase-konto eller skyadgang.", "Bekræft testbetaling", "Testbetalingen lykkedes. Ingen konto oprettet.", "Testbetalingen blev annulleret")
        "et" -> listOf("Testmakse", "Simuleeritud makse. Raha ei võeta, Firebase’i kontot ega pilvejuurdepääsu ei looda.", "Kinnita testmakse", "Testmakse õnnestus. Kontot ei loodud.", "Testmakse tühistati")
        "lv" -> listOf("Testa maksājums", "Simulēts maksājums. Nav maksas, Firebase konta vai mākoņa piekļuves.", "Apstiprināt testa maksājumu", "Testa maksājums veiksmīgs. Konts nav izveidots.", "Testa maksājums atcelts")
        "lt" -> listOf("Bandomasis mokėjimas", "Imituojamas mokėjimas. Nėra mokesčio, Firebase paskyros ar prieigos prie debesijos.", "Patvirtinti bandomąjį mokėjimą", "Bandomasis mokėjimas sėkmingas. Paskyra nesukurta.", "Bandomasis mokėjimas atšauktas")
        "fr" -> listOf("Paiement de test", "Paiement simulé. Aucun débit, compte Firebase ni accès au cloud.", "Confirmer le paiement de test", "Paiement de test réussi. Aucun compte créé.", "Paiement de test annulé")
        "es" -> listOf("Pago de prueba", "Pago simulado. Sin cargo, cuenta de Firebase ni acceso a la nube.", "Confirmar pago de prueba", "Pago de prueba correcto. No se creó ninguna cuenta.", "Pago de prueba cancelado")
        "it" -> listOf("Pagamento di prova", "Pagamento simulato. Nessun addebito, account Firebase o accesso al cloud.", "Conferma pagamento di prova", "Pagamento di prova riuscito. Nessun account creato.", "Pagamento di prova annullato")
        "de" -> listOf("Testzahlung", "Simulierte Zahlung. Keine Abbuchung, kein Firebase-Konto und kein Cloud-Zugriff.", "Testzahlung bestätigen", "Testzahlung erfolgreich. Kein Konto erstellt.", "Testzahlung abgebrochen")
        "pl" -> listOf("Płatność testowa", "Symulowana płatność. Bez obciążenia, konta Firebase ani dostępu do chmury.", "Potwierdź płatność testową", "Płatność testowa udana. Nie utworzono konta.", "Płatność testowa anulowana")
        "nl" -> listOf("Testbetaling", "Gesimuleerde betaling. Geen afschrijving, Firebase-account of toegang tot de cloud.", "Testbetaling bevestigen", "Testbetaling geslaagd. Er is geen account gemaakt.", "Testbetaling geannuleerd")
        "pt" -> listOf("Pagamento de teste", "Pagamento simulado. Sem cobrança, conta Firebase ou acesso à nuvem.", "Confirmar pagamento de teste", "Pagamento de teste bem-sucedido. Nenhuma conta criada.", "Pagamento de teste cancelado")
        "cs" -> listOf("Testovací platba", "Simulovaná platba. Bez účtování, účtu Firebase nebo přístupu ke cloudu.", "Potvrdit testovací platbu", "Testovací platba úspěšná. Účet nebyl vytvořen.", "Testovací platba zrušena")
        "sk" -> listOf("Testovacia platba", "Simulovaná platba. Bez účtovania, účtu Firebase alebo prístupu ku cloudu.", "Potvrdiť testovaciu platbu", "Testovacia platba úspešná. Účet nebol vytvorený.", "Testovacia platba zrušená")
        "hu" -> listOf("Tesztfizetés", "Szimulált fizetés. Nincs terhelés, Firebase-fiók vagy felhőhozzáférés.", "Tesztfizetés megerősítése", "Sikeres tesztfizetés. Nem jött létre fiók.", "Tesztfizetés megszakítva")
        "ro" -> listOf("Plată de test", "Plată simulată. Fără debitare, cont Firebase sau acces la cloud.", "Confirmați plata de test", "Plată de test reușită. Nu s-a creat niciun cont.", "Plată de test anulată")
        "bg" -> listOf("Тестово плащане", "Симулирано плащане. Без таксуване, акаунт във Firebase или достъп до облака.", "Потвърждаване на тестовото плащане", "Успешно тестово плащане. Не е създаден акаунт.", "Тестовото плащане е отменено")
        "hr" -> listOf("Testno plaćanje", "Simulirano plaćanje. Bez naplate, Firebase računa ili pristupa oblaku.", "Potvrdi testno plaćanje", "Testno plaćanje uspješno. Račun nije izrađen.", "Testno plaćanje otkazano")
        "sl" -> listOf("Testno plačilo", "Simulirano plačilo. Brez bremenitve, računa Firebase ali dostopa do oblaka.", "Potrdi testno plačilo", "Testno plačilo je uspelo. Račun ni bil ustvarjen.", "Testno plačilo preklicano")
        "el" -> listOf("Δοκιμαστική πληρωμή", "Προσομοιωμένη πληρωμή. Χωρίς χρέωση, λογαριασμό Firebase ή πρόσβαση στο cloud.", "Επιβεβαίωση δοκιμαστικής πληρωμής", "Επιτυχής δοκιμαστική πληρωμή. Δεν δημιουργήθηκε λογαριασμός.", "Ακυρώθηκε η δοκιμαστική πληρωμή")
        "uk" -> listOf("Тестовий платіж", "Імітація платежу. Без списання коштів, облікового запису Firebase чи доступу до хмари.", "Підтвердити тестовий платіж", "Тестовий платіж успішний. Обліковий запис не створено.", "Тестовий платіж скасовано")
        else -> listOf("Test payment", "Simulated payment. No charge, Firebase account or cloud access.", "Confirm test payment", "Test payment successful. No account created.", "Test payment cancelled")
    }
    return labels[index]
}
