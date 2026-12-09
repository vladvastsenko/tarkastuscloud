package fi.vladi.valvontapoytakirja

import fi.vladi.tarkastuspoytakirja.SuiteSelector
import fi.vladi.tarkastuspoytakirja.pdf.PdfPhotoQuality
import fi.vladi.tarkastuspoytakirja.SuiteCloudTheme
import fi.vladi.tarkastuspoytakirja.SuiteCloudSystemBars
import fi.vladi.tarkastuspoytakirja.SuiteCloudContent
import fi.vladi.tarkastuspoytakirja.SuiteCloudPage
import fi.vladi.tarkastuspoytakirja.SuiteCloudMenuCard
import fi.vladi.tarkastuspoytakirja.SuiteCloudSymbol
import fi.vladi.tarkastuspoytakirja.SuiteOutlinedButton as OutlinedButton
import fi.vladi.tarkastuspoytakirja.SuiteButton as Button
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import androidx.core.content.FileProvider
import fi.vladi.tarkastuspoytakirja.AppLanguage
import fi.vladi.tarkastuspoytakirja.MainActivity as TarkastusMainActivity
import fi.vladi.valvontapoytakirja.cloud.CloudBackupScreen
import fi.vladi.valvontapoytakirja.cloud.CloudDriveTitle
import fi.vladi.tarkastuspoytakirja.storage.SharedDocumentsArchive
import fi.vladi.valvontapoytakirja.data.ReportRepository
import fi.vladi.valvontapoytakirja.model.InspectorProfile
import fi.vladi.valvontapoytakirja.model.AppSettings
import fi.vladi.valvontapoytakirja.model.CustomerProfile
import fi.vladi.valvontapoytakirja.model.CustomerSite
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : androidx.fragment.app.FragmentActivity() {
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLanguage.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!BuildConfig.OFFLINE_PREVIEW && (BuildConfig.PREMIUM_CHECKOUT_ENABLED || BuildConfig.PREMIUM_TRIAL_SERVER_ENABLED)) {
            com.google.firebase.appcheck.FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory.getInstance()
            )
        }
        val recovery = runCatching {
            fi.vladi.valvontapoytakirja.cloud.recoverInterruptedRestore(java.io.File(applicationInfo.dataDir, "files"))
        }
        if (recovery.isFailure) {
            setContent {
                SuiteCloudTheme {
                    SuiteCloudSystemBars(window)
                    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                        SuiteCloudContent { RecoveryScreen(File(applicationInfo.dataDir, "files")) { recreate() } }
                    }
                }
            }
            return
        }
        val languageChosen = AppLanguage.hasSelection(this)
        setContent {
            SuiteCloudTheme {
                var greetingDeadline by rememberSaveable {
                    mutableStateOf(CloudLaunchGreeting.deadline(
                        languageChosen, savedInstanceState != null, android.os.SystemClock.elapsedRealtime()
                    ))
                }
                val timeRemaining = CloudLaunchGreeting.remaining(greetingDeadline, android.os.SystemClock.elapsedRealtime())
                if (timeRemaining > 0) {
                    DisposableEffect(window) {
                        val bars = androidx.core.view.WindowCompat.getInsetsController(window, window.decorView)
                        val originalBehavior = bars.systemBarsBehavior
                        val types = androidx.core.view.WindowInsetsCompat.Type.systemBars()
                        bars.systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                        bars.hide(types)
                        onDispose {
                            bars.show(types)
                            bars.systemBarsBehavior = originalBehavior
                        }
                    }
                    CloudWelcomeTheme {
                        CloudLaunchGreetingScreen(AppLanguage.selected(this@MainActivity))
                    }
                    LaunchedEffect(greetingDeadline) {
                        delay(CloudLaunchGreeting.remaining(greetingDeadline, android.os.SystemClock.elapsedRealtime()))
                        greetingDeadline = 0L
                    }
                } else Surface(
                    modifier = Modifier.fillMaxSize().safeDrawingPadding(),
                    color = if (languageChosen) MaterialTheme.colorScheme.background
                        else fi.vladi.tarkastuspoytakirja.TarkastusBlueColors.background,
                ) {
                    if (!languageChosen) {
                        CloudWelcomeTheme {
                            FirstLaunchLanguageScreen { language ->
                                AppLanguage.save(this@MainActivity, language)
                                recreate()
                            }
                        }
                    } else {
                        SuiteCloudSystemBars(window)
                        SuiteCloudContent {
                            // Show after language selection and before auth or advertising UI.
                            // Continue closes it for this session; the opt-out persists across launches.
                            var guideContinued by rememberSaveable { mutableStateOf(false) }
                            val guideAcknowledged = remember { GuideReminderPreferences.isAcknowledged(this@MainActivity) }
                            if (!guideContinued && !guideAcknowledged) {
                                FirstLaunchGuideDialog(onContinue = { guideContinued = true })
                            } else {
                                val consent = remember { if (BuildConfig.OFFLINE_PREVIEW) null else AdConsentManager(this@MainActivity) }
                                if (BuildConfig.OFFLINE_PREVIEW) UnifiedLauncher(onSignOut = {}, consent = consent)
                                else CloudAuthGate { signOut, purchase, startTrialAccount, checkout, finished, declined ->
                                    UnifiedLauncher(onSignOut = signOut, onGuestPurchase = purchase, onGuestTrial = startTrialAccount, registrationCheckout = checkout,
                                        onCheckoutFinished = finished, onCheckoutDeclined = declined, consent = consent)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Preserve the original artwork, text metrics and full-size first-launch surfaces. */
@Composable
private fun CloudWelcomeTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = fi.vladi.tarkastuspoytakirja.TarkastusBlueColors,
    typography = androidx.compose.material3.Typography(),
    shapes = androidx.compose.material3.Shapes(),
    content = content,
)

@Composable
private fun FirstLaunchLanguageScreen(onContinue: (String) -> Unit) {
    val languages = AppLanguage.options
    val context = LocalContext.current
    var selected by remember { mutableStateOf("en") }
    var expanded by remember { mutableStateOf(false) }
    androidx.compose.foundation.layout.BoxWithConstraints(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        val pictureWidth = minOf(maxWidth, maxHeight * (2f / 3f))
        val pictureHeight = pictureWidth * 1.5f
        Box(modifier = Modifier.width(pictureWidth).height(pictureHeight)) {
            Image(
                painter = androidx.compose.ui.res.painterResource(R.drawable.tarkastuscloud),
                contentDescription = "Tarkastus Cloud — Inspect. Document. Share.",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
            Column(
                modifier = Modifier.align(Alignment.BottomCenter)
                    .width(pictureWidth * 0.78f)
                    .padding(bottom = pictureHeight * 0.035f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box {
                    androidx.compose.material3.OutlinedButton(
                        onClick = { expanded = true },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = androidx.compose.ui.graphics.Color.White
                        )
                    ) {
                        Text(AppLanguage.flaggedLabel(selected) + " ▾")
                    }
                    DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                        languages.forEach { (code, label) ->
                            DropdownMenuItem(text = { Text(AppLanguage.flaggedLabel(code)) }, onClick = {
                                selected = code
                                expanded = false
                            })
                        }
                    }
                }
                androidx.compose.material3.Button(onClick = { onContinue(selected) }, modifier = Modifier.fillMaxWidth()) {
                    Text(remember(context, selected) { AppLanguage.wrap(context, selected).getString(R.string.cloud_welcome_start) })
                }
            }
        }
    }
}

@Composable
private fun UnifiedLauncher(onSignOut: () -> Unit, onGuestPurchase: () -> Unit = {}, onGuestTrial: (Long) -> Unit = {}, registrationCheckout: Boolean = false, onCheckoutFinished: () -> Unit = {}, onCheckoutDeclined: () -> Unit = {}, consent: AdConsentManager?) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { SharedDocumentsArchive.ensureFolder(context) }
    }
    val premium = rememberPremiumController()
    val trial = rememberPremiumTrial()
    val cloudTrial = rememberTrialCloudController()
    val work = rememberLocalWorkGate(premium, trial, cloudTrial)
    // Ads/consent are never a prerequisite for starting local work or reads.
    LaunchedEffect(consent, work.validated, cloudTrial) {
        if (work.validated) {
            consent?.requestForLaunch {}
            cloudTrial.refresh()
        }
    }
    val trialAvailable = !registrationCheckout && !premium.active && !premium.offlineActive && !isDeveloperTestAccount()
    val guestAccount = BuildConfig.OFFLINE_PREVIEW || com.google.firebase.auth.FirebaseAuth.getInstance().currentUser == null
    val holdTrialAds = !isDeveloperTestAccount()
    val installTrialActive = holdTrialAds && (trial.status.active || cloudTrial.localActive)
    val joinTrialDrive: () -> Unit = {
        trial.proposedCloudEnd()?.let { proposed ->
            if (guestAccount) onGuestTrial(proposed) else cloudTrial.start(proposed)
        }
    }
    var offlinePremiumDetails by rememberSaveable { mutableStateOf(false) }
    var showPremium by rememberSaveable { mutableStateOf(registrationCheckout) }
    LaunchedEffect(registrationCheckout, premium.active) {
        if (registrationCheckout) {
            showPremium = true
            if (premium.active) onCheckoutFinished()
        }
    }
    val closePremium: () -> Unit = {
        showPremium = false
        if (registrationCheckout && !premium.active) onCheckoutDeclined()
    }
    var showLocalBackup by rememberSaveable { mutableStateOf(false) }
    val checkoutState = androidx.compose.runtime.rememberUpdatedState(registrationCheckout)
    val trialAdBlock = androidx.compose.runtime.rememberUpdatedState(holdTrialAds)
    val interstitial = remember(context, premium, consent, trial) {
        PdfInterstitialManager(context as ComponentActivity) {
            !(trialAdBlock.value && (trial.activeNow() || cloudTrial.localNow())) && !premium.offlineActive && pdfAdsAllowed(premium, consent, checkoutState.value)
        }
    }
    val pdfAdsEnabled = !installTrialActive && !premium.offlineActive && pdfAdsAllowed(premium, consent, registrationCheckout)
    androidx.compose.runtime.SideEffect { interstitial.updateAllowed(pdfAdsEnabled) }
    DisposableEffect(interstitial) { onDispose { interstitial.close() } }
    var showSharedSettings by rememberSaveable { mutableStateOf(false) }
    var showManagement by rememberSaveable { mutableStateOf(false) }
    var showCloudBackup by rememberSaveable { mutableStateOf(false) }
    val driveEntitled = !guestAccount && (premium.active || cloudTrial.cloudActive)
    LaunchedEffect(driveEntitled) {
        if (!driveEntitled) showCloudBackup = false
    }
    var showUserGuide by rememberSaveable { mutableStateOf(false) }

    androidx.activity.compose.BackHandler(enabled = (showLocalBackup || showPremium || showUserGuide || showCloudBackup || showSharedSettings || showManagement)) {
        when {
            showLocalBackup -> showLocalBackup = false
            showPremium -> closePremium()
            showUserGuide -> showUserGuide = false
            showCloudBackup -> showCloudBackup = false
            showSharedSettings -> showSharedSettings = false
            showManagement -> showManagement = false
        }
    }
    if (trialAvailable && !installTrialActive && (trial.status.needsOffer || cloudTrial.expiryOffer)) {
        fun dismissTrialOffer() { trial.dismissOffer(); cloudTrial.dismissOffer() }
        PremiumTrialOffer(
            onBuy = { dismissTrialOffer(); if (guestAccount) { showPremium = false; onGuestPurchase() } else showPremium = true },
            onFree = ::dismissTrialOffer,
            purchaseAvailable = BuildConfig.PREMIUM_CHECKOUT_ENABLED
        )
    }
    androidx.compose.runtime.CompositionLocalProvider(
        fi.vladi.tarkastuspoytakirja.LocalRequestWork provides (work::request),
        fi.vladi.tarkastuspoytakirja.LocalWorkAvailable provides work.allowed
    ) {
    Column(Modifier.fillMaxSize()) {
    if (!work.allowed && !showPremium) OfflineWorkNotice(retry = work::refresh, onLearn = { offlinePremiumDetails = true })
    if (offlinePremiumDetails) {
        androidx.compose.ui.window.Dialog(onDismissRequest = { offlinePremiumDetails = false }) {
            Surface(modifier = Modifier.fillMaxSize(.88f), shape = MaterialTheme.shapes.extraLarge) {
                PremiumManagementScreen(premium, onBack = { offlinePremiumDetails = false }, onSignIn = onSignOut,
                    trial = trial.takeIf { trialAvailable }, verifiedTrialActive = cloudTrial.localActive,
                    trialDriveConnected = cloudTrial.cloudActive, onTrialDrive = joinTrialDrive,
                    onGuestPurchase = onGuestPurchase, online = work.validated)
            }
        }
    }
    Box(Modifier.weight(1f).fillMaxWidth()) {
    if (showLocalBackup) {
        LocalBackupScreen(onBack = { showLocalBackup = false })
    } else if (showPremium) {
        PremiumManagementScreen(premium, onBack = closePremium, onSignIn = onSignOut,
            registrationCheckout = registrationCheckout, trial = trial.takeIf { trialAvailable },
            verifiedTrialActive = cloudTrial.localActive, trialDriveConnected = cloudTrial.cloudActive,
            onTrialDrive = joinTrialDrive, onGuestPurchase = onGuestPurchase, online = work.validated)
    } else if (showUserGuide) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f)) { UserGuideScreen(onBack = { showUserGuide = false }) }
            if ((pdfAdsEnabled)) CloudAdMobBanner()
        }
    } else if (showCloudBackup && driveEntitled) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f)) {
                CloudBackupScreen(
                    hasDriveEntitlement = { premium.active || cloudTrial.cloudActive },
                    onBack = { showCloudBackup = false }
                )
            }
            if ((pdfAdsEnabled)) CloudAdMobBanner()
        }
    } else if (showSharedSettings) {
        SharedSettingsApp(onBack = { showSharedSettings = false }, onLocalBackup = { showLocalBackup = true })
    } else if (showManagement) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f)) {
                ManagementScreen(
            onSettings = {
                showSharedSettings = true
            },
            onCloudBackup = { if (driveEntitled && hasValidatedWorkConnection(context)) showCloudBackup = true else showPremium = true },
            onPremium = { showPremium = true },
            onUserGuide = { showUserGuide = true },
            onBack = { showManagement = false },
            onSignOut = onSignOut,
            consent = consent
                )
            }
            if ((pdfAdsEnabled)) CloudAdMobBanner()
        }
    } else {
        fi.vladi.tarkastuspoytakirja.TarkastusApp(
            onManagement = { showManagement = true },
            homeFooter = {
                PdfInterstitialReportList(interstitial)
                if (pdfAdsEnabled) CloudAdMobBanner()
            }
        )
    }
    }
    }
    }
}

@Composable
private fun UnifiedStartScreen(
    onTarkastus: () -> Unit,
    onManagement: () -> Unit,
    showAds: Boolean
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Tarkastus Cloud",
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            androidx.compose.material3.IconButton(onClick = onManagement) {
                Text("⚙", style = MaterialTheme.typography.headlineMedium)
            }
        }
        Spacer(Modifier.height(20.dp))
        Text(stringResource(R.string.choose_report))
        Button(onClick = onTarkastus, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.report_tarkastus))
        }
        Spacer(modifier = Modifier.weight(1f))
        if (showAds) CloudAdMobBanner()
    }
}

@Composable
private fun CloudAdMobBanner() {
    val context = LocalContext.current
    val adView = remember(context) {
        AdView(context).apply {
            setAdSize(AdSize.BANNER)
            // Production IDs require explicit productionAds opt-in.
            adUnitId = BuildConfig.CLOUD_BANNER_ID
            loadAd(AdRequest.Builder().build())
        }
    }
    DisposableEffect(adView) {
        onDispose { adView.destroy() }
    }
    AndroidView(factory = { adView }, modifier = Modifier.fillMaxWidth())
}

@Composable
private fun ManagementScreen(
    onSettings: () -> Unit,
    onCloudBackup: () -> Unit,
    onPremium: () -> Unit,
    onUserGuide: () -> Unit,
    onBack: () -> Unit,
    onSignOut: () -> Unit,
    consent: AdConsentManager?
) {
    val context = LocalContext.current
    val guestMode = BuildConfig.OFFLINE_PREVIEW || com.google.firebase.auth.FirebaseAuth.getInstance().currentUser == null
    var languageMenu by remember { mutableStateOf(false) }
    var confirmSignOut by remember { mutableStateOf(false) }
    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text(stringResource(R.string.sign_out)) },
            text = { Text(stringResource(R.string.logout_confirm)) },
            confirmButton = { TextButton(onClick = { confirmSignOut = false; onSignOut() }) { Text(stringResource(R.string.confirm)) } },
            dismissButton = { TextButton(onClick = { confirmSignOut = false }) { Text(stringResource(R.string.cancel)) } }
        )
    }
    SuiteCloudPage {
        Text(stringResource(R.string.settings_sync), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(stringResource(R.string.language), fontWeight = FontWeight.Bold)
        Box {
            SuiteSelector(AppLanguage.flaggedLabel(AppLanguage.selected(context)), { languageMenu = true }, Modifier.fillMaxWidth())
            DropdownMenu(expanded = languageMenu, onDismissRequest = { languageMenu = false }) {
                AppLanguage.options.forEach { (code, label) ->
                    DropdownMenuItem(text = { Text(AppLanguage.flaggedLabel(code)) }, onClick = {
                        languageMenu = false
                        if (AppLanguage.selected(context) != code) {
                            AppLanguage.save(context, code)
                            (context as? android.app.Activity)?.recreate()
                        }
                    })
                }
            }
        }
        PdfPhotoQualitySetting()
        SuiteCloudMenuCard("Premium", SuiteCloudSymbol.Premium, onPremium)
        if (!guestMode) BiometricSettingsControl()
        else {
            Text(stringResource(R.string.bio_title))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.bio_disabled), Modifier.weight(1f).padding(end = 8.dp))
                Switch(checked = false, onCheckedChange = {}, enabled = false)
            }
        }
        SuiteCloudMenuCard(stringResource(R.string.shared_settings), SuiteCloudSymbol.Settings, onSettings)
        SuiteCloudMenuCard(stringResource(R.string.user_guide_title), SuiteCloudSymbol.Guide, onUserGuide)
        SuiteCloudMenuCard(CloudDriveTitle, SuiteCloudSymbol.Drive,
            onClick = { if (guestMode) onSignOut() else onCloudBackup() }, enabled = !BuildConfig.OFFLINE_PREVIEW)
        if (guestMode) Text(stringResource(R.string.guest_local_notice))
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
            Text("← " + stringResource(R.string.back))
        }
        OutlinedButton(onClick = { if (guestMode) onSignOut() else confirmSignOut = true },
            enabled = !BuildConfig.OFFLINE_PREVIEW, modifier = Modifier.fillMaxWidth()) {
            Text(if (guestMode) stringResource(R.string.guest_sign_in) else stringResource(R.string.sign_out))
        }
        val policyUri = androidx.compose.ui.platform.LocalUriHandler.current
        OutlinedButton(onClick = { policyUri.openUri("https://vladi.fi/tarkastus-cloud/privacy/") },
            modifier = Modifier.fillMaxWidth()) { Text(privacyPolicyLabel(fi.vladi.tarkastuspoytakirja.AppLanguage.selected(context))) }
        AdPrivacySettingsButton(consent)
        if (!guestMode) DeleteAccountControl(onDeleted = onSignOut)
    }
}

@Composable
private fun SharedSettingsApp(onBack: () -> Unit, onLocalBackup: () -> Unit) {
    val context = LocalContext.current
    val repository = remember { ReportRepository(context) }
    var appSettings by remember { mutableStateOf(repository.loadSettings()) }
    var customers by remember { mutableStateOf(repository.listCustomers()) }
    var inspectors by remember { mutableStateOf(repository.listInspectors()) }
    var sites by remember { mutableStateOf(repository.listSites()) }
    fun saveAppSettings(settings: AppSettings) {
        appSettings = settings
        repository.saveSettings(settings)
    }

    var pendingSettingsLogo by remember { mutableStateOf<((String) -> Unit)?>(null) }
    val settingsLogoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val onImported = pendingSettingsLogo
        pendingSettingsLogo = null
        if (uri != null && onImported != null) {
            repository.importSettingsLogo(uri)?.let { logo -> onImported(logo.absolutePath) }
        }
    }

    var pendingInspectorSignature by remember { mutableStateOf<Pair<String, (String) -> Unit>?>(null) }
    val inspectorSignatureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val pending = pendingInspectorSignature
        pendingInspectorSignature = null
        if (uri != null && pending != null) {
            repository.importInspectorSignature(pending.first, uri)?.let { image ->
                pending.second(image.absolutePath)
            }
        }
    }

    var pendingSettingsSignature by remember { mutableStateOf<((String) -> Unit)?>(null) }
    val settingsSignatureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val onImported = pendingSettingsSignature
        pendingSettingsSignature = null
        if (uri != null && onImported != null) {
            repository.importSettingsSignature(uri)?.let { signature -> onImported(signature.absolutePath) }
        }
    }

        SettingsScreen(
            settings = appSettings,
            customers = customers,
            inspectors = inspectors,
            onSaveInspector = { inspector ->
                repository.saveInspector(inspector)
                inspectors = repository.listInspectors()
            },
            onPickInspectorSignature = { inspector, onImported ->
                pendingInspectorSignature = inspector.id to onImported
                inspectorSignatureLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onDeleteInspector = { id ->
                repository.deleteInspector(id)
                inspectors = repository.listInspectors()
            },
            sites = sites,
            onSettingsChange = ::saveAppSettings,
            onSaveCustomer = { customer ->
                repository.saveCustomer(customer)
                customers = repository.listCustomers()
            },
            onDeleteCustomer = { id ->
                repository.deleteCustomer(id)
                customers = repository.listCustomers()
                sites = repository.listSites()
            },
            onSaveSite = { site ->
                repository.saveSite(site)
                sites = repository.listSites()
            },
            onDeleteSite = { id ->
                repository.deleteSite(id)
                sites = repository.listSites()
            },
            onPickLogo = { onImported ->
                pendingSettingsLogo = onImported
                settingsLogoLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onPickSignature = { onImported ->
                pendingSettingsSignature = onImported
                settingsSignatureLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onBack = onBack,
            localBackup = {
                SuiteCloudMenuCard(localBackupLabels(AppLanguage.selected(context))[0], SuiteCloudSymbol.Backup, onLocalBackup)
            }
        )

}

@Composable
private fun PdfPhotoQualitySetting() {
    val context = LocalContext.current
    var quality by remember { mutableStateOf(PdfPhotoQuality.selected(context)) }
    var expanded by remember { mutableStateOf(false) }
    fun label(value: PdfPhotoQuality) = when (value) {
        PdfPhotoQuality.ORDINARY -> R.string.pdf_photo_quality_standard
        PdfPhotoQuality.HIGH -> R.string.pdf_photo_quality_high
    }

    Text(stringResource(R.string.pdf_photo_quality), fontWeight = FontWeight.Bold)
    Box {
        SuiteSelector(stringResource(label(quality)), { expanded = true }, Modifier.fillMaxWidth())
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            PdfPhotoQuality.entries.forEach { option ->
                DropdownMenuItem(text = { Text(stringResource(label(option))) }, onClick = {
                    PdfPhotoQuality.save(context, option)
                    quality = option
                    expanded = false
                })
            }
        }
    }
}
