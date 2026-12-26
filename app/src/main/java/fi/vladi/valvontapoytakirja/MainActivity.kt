package fi.vladi.valvontapoytakirja

import fi.vladi.tarkastuspoytakirja.SuiteSelector
import fi.vladi.tarkastuspoytakirja.pdf.PdfPhotoQuality
import fi.vladi.tarkastuspoytakirja.SuiteCloudTheme
import fi.vladi.tarkastuspoytakirja.SuiteCloudSystemBars
import fi.vladi.tarkastuspoytakirja.SuiteCloudContent
import fi.vladi.tarkastuspoytakirja.SuiteCloudHeaderBrand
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
                                val consent = remember {
                                    if (BuildConfig.OFFLINE_PREVIEW ||
                                        (BuildConfig.CLOUD_BANNER_ID.isBlank() && BuildConfig.PDF_INTERSTITIAL_ID.isBlank())
                                    ) null else AdConsentManager(this@MainActivity)
                                }
                                if (BuildConfig.OFFLINE_PREVIEW) UnifiedLauncher(consent)
                                else BiometricSessionGate { UnifiedLauncher(consent) }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Keep the first-launch typography distinct from the main interface. */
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
    var selected by rememberSaveable { mutableStateOf("en") }
    var expanded by remember { mutableStateOf(false) }
    CloudBrandWelcome {
        Column(
            modifier = Modifier.fillMaxWidth(),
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
                    languages.forEach { (code, _) ->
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

@Composable
private fun UnifiedLauncher(consent: AdConsentManager?) {
    val context = LocalContext.current
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { SharedDocumentsArchive.ensureFolder(context) }
    }
    val premium = rememberPremiumController()
    val trial = rememberPremiumTrial()
    val work = rememberLocalWorkGate(premium, trial)
    // Ads and Play are separate; consent is not a prerequisite for using local editors.
    val localTrialEnabled = !isDeveloperTestAccount()
    DisposableEffect(trial) {
        PremiumAccess.attachTrial(trial)
        onDispose { PremiumAccess.detachTrial(trial) }
    }
    val localTrialActive = localTrialEnabled && trial.status.active
    val hasLocalBackupAccess = { premium.localWorkEntitled() || (localTrialEnabled && trial.activeNow()) }
    LaunchedEffect(work.validated) { if (work.validated) premium.refresh() }
    val automaticConsentEligible = work.validated && !(localTrialEnabled && trial.status.active) &&
        permitsCloudAds(BuildConfig.OFFLINE_PREVIEW, premium.active || premium.offlineActive,
            premium.adsStatusKnown, premium.subscriptionState)
    LaunchedEffect(consent, automaticConsentEligible) {
        if (automaticConsentEligible) consent?.requestForLaunch {}
    }
    val trialAvailable = !premium.active && !premium.offlineActive && localTrialEnabled
    var offlinePremiumDetails by rememberSaveable { mutableStateOf(false) }
    var showPremium by rememberSaveable { mutableStateOf(false) }
    val closePremium: () -> Unit = { showPremium = false }
    var showLocalBackup by rememberSaveable { mutableStateOf(false) }
    val interstitial = remember(context, premium, consent, trial) {
        PdfInterstitialManager(context as ComponentActivity) {
            hasValidatedWorkConnection(context) && !(localTrialEnabled && trial.activeNow()) &&
                pdfAdsAllowed(premium, consent)
        }
    }
    val pdfAdsEnabled = work.validated && !(localTrialEnabled && trial.status.active) && pdfAdsAllowed(premium, consent)
    androidx.compose.runtime.SideEffect { interstitial.updateAllowed(pdfAdsEnabled) }
    DisposableEffect(interstitial) { onDispose { interstitial.close() } }
    var showSharedSettings by rememberSaveable { mutableStateOf(false) }
    var showManagement by rememberSaveable { mutableStateOf(false) }
    var showCloudBackup by rememberSaveable { mutableStateOf(false) }
    val localBackupEntitled = premium.localWorkEntitled() || localTrialActive
    LaunchedEffect(localBackupEntitled) {
        if (!localBackupEntitled) showLocalBackup = false
    }
    val driveEntitled = (premium.active || localTrialActive) && work.validated && PremiumAccess.canUseDrive()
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
    if (trialAvailable && trial.status.needsOffer) {
        PremiumTrialOffer(
            onBuy = { trial.dismissOffer(); showPremium = true },
            onFree = trial::dismissOffer,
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
                PremiumManagementScreen(premium, onBack = { offlinePremiumDetails = false },
                    trial = trial.takeIf { trialAvailable }, online = work.validated)
            }
        }
    }
    Box(Modifier.weight(1f).fillMaxWidth()) {
    if (showLocalBackup && localBackupEntitled) {
        LocalBackupScreen(onBack = { showLocalBackup = false }, paidAccess = hasLocalBackupAccess)
    } else if (showPremium) {
        PremiumManagementScreen(premium, onBack = closePremium,
            trial = trial.takeIf { trialAvailable }, online = work.validated)
    } else if (showUserGuide) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f)) { UserGuideScreen(onBack = { showUserGuide = false }) }
            if ((pdfAdsEnabled)) CloudAdMobBanner()
        }
    } else if (showCloudBackup) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f)) {
                CloudBackupScreen(
                    driveAvailable = driveEntitled,
                    hasDriveEntitlement = PremiumAccess::canUseDrive,
                    onBack = { showCloudBackup = false }
                )
            }
            if ((pdfAdsEnabled)) CloudAdMobBanner()
        }
    } else if (showSharedSettings) {
        SharedSettingsApp(onBack = { showSharedSettings = false })
    } else if (showManagement) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f)) {
                ManagementScreen(
            onSettings = {
                showSharedSettings = true
            },
            localBackupAvailable = localBackupEntitled,
            paidPremiumActive = premium.paidActive,
            trialPremiumActive = localTrialActive,
            onLocalBackup = { if (hasLocalBackupAccess()) showLocalBackup = true },
            onCloudBackup = { if (driveEntitled && hasValidatedWorkConnection(context)) showCloudBackup = true else showPremium = true },
            onPremium = { showPremium = true },
            onUserGuide = { showUserGuide = true },
            onBack = { showManagement = false },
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
            Box(Modifier.weight(1f)) { SuiteCloudHeaderBrand() }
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
    localBackupAvailable: Boolean,
    paidPremiumActive: Boolean,
    trialPremiumActive: Boolean,
    onLocalBackup: () -> Unit,
    onCloudBackup: () -> Unit,
    onPremium: () -> Unit,
    onUserGuide: () -> Unit,
    onBack: () -> Unit,
    consent: AdConsentManager?
) {
    val context = LocalContext.current
    var languageMenu by remember { mutableStateOf(false) }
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
        val selectedLanguage = AppLanguage.selected(context)
        val premiumLabel = when {
            paidPremiumActive -> "Premium · " + subscriptionLabel(selectedLanguage, SubscriptionState.ACTIVE)
            trialPremiumActive -> trialFullWords(selectedLanguage).active
            else -> "Premium"
        }
        SuiteCloudMenuCard(premiumLabel, SuiteCloudSymbol.Premium, onPremium,
            iconTint = if (paidPremiumActive) androidx.compose.ui.graphics.Color(0xFFA8750A) else null)
        if (!BuildConfig.OFFLINE_PREVIEW) BiometricSettingsControl()
        SuiteCloudMenuCard(stringResource(R.string.shared_settings), SuiteCloudSymbol.Settings, onSettings)
        SuiteCloudMenuCard(stringResource(R.string.user_guide_title), SuiteCloudSymbol.Guide, onUserGuide)
        if (localBackupAvailable) {
            SuiteCloudMenuCard(localBackupLabels(AppLanguage.selected(context))[0], SuiteCloudSymbol.Backup, onLocalBackup)
        }
        SuiteCloudMenuCard(CloudDriveTitle, SuiteCloudSymbol.Drive,
            onClick = onCloudBackup, enabled = !BuildConfig.OFFLINE_PREVIEW)
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
            Text("← " + stringResource(R.string.back))
        }
        val policyUri = androidx.compose.ui.platform.LocalUriHandler.current
        OutlinedButton(onClick = { policyUri.openUri("https://vladi.fi/tarkastus-cloud/privacy/") },
            modifier = Modifier.fillMaxWidth()) { Text(privacyPolicyLabel(fi.vladi.tarkastuspoytakirja.AppLanguage.selected(context))) }
        AdPrivacySettingsButton(consent)
        TextButton(
            onClick = {
                runCatching { policyUri.openUri("https://vladi.fi/") }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "VLADI Mobile Tools & Vision · vladi.fi",
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun SharedSettingsApp(onBack: () -> Unit) {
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
            onBack = onBack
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
