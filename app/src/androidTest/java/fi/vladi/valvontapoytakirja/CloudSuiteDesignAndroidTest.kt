package fi.vladi.valvontapoytakirja

import android.content.Context
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import fi.vladi.tarkastuspoytakirja.AppLanguage
import fi.vladi.valvontapoytakirja.cloud.CloudBackupManager
import fi.vladi.valvontapoytakirja.cloud.isGoogleDriveZipDestination
import fi.vladi.tarkastuspoytakirja.pdf.PdfPhotoQuality
import fi.vladi.tarkastuspoytakirja.model.ReportTypes
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CloudSuiteDesignAndroidTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun realRussianLauncherSettingsAndReportEditorRemainReachable() {
        assumeTrue(BuildConfig.OFFLINE_PREVIEW)
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val language = context.getSharedPreferences("tarkastus_cloud_language", Context.MODE_PRIVATE)
        val guide = context.getSharedPreferences("tarkastus_guide_reminder", Context.MODE_PRIVATE)
        val previousQuality = PdfPhotoQuality.selected(context)
        PdfPhotoQuality.save(context, PdfPhotoQuality.ORDINARY)
        val previousLanguage = language.getString("ui_language", null)
        val previousOptOut = guide.all["dont_show_again"] as? Boolean
        AppLanguage.save(context, "ru")
        check(guide.edit().putBoolean("dont_show_again", true).commit())
        fun screenshot(name: String) {
            compose.waitForIdle()
            // Run a bare command: UiAutomation uses Runtime.exec, not a shell parser.
            // Connected tests uninstall the app before the workflow resumes.
            val capture = instrumentation.uiAutomation.executeShellCommand(
                "screencap -p /data/local/tmp/suite-cloud-$name.png"
            )
            android.os.ParcelFileDescriptor.AutoCloseInputStream(capture).use { it.readBytes() }
        }
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                fun home() = compose.waitUntil(20_000) {
                    compose.onAllNodesWithTag("suite-management").fetchSemanticsNodes().isNotEmpty()
                }
                home()
                fun assertSystemBarContrast() {
                    scenario.onActivity { activity ->
                        val bars = androidx.core.view.WindowCompat.getInsetsController(activity.window, activity.window.decorView)
                        assertTrue("Dark status icons on light Suite canvas", bars.isAppearanceLightStatusBars)
                        assertTrue("Dark navigation indicators on light Suite canvas", bars.isAppearanceLightNavigationBars)
                    }
                }
                fun assertBrandBar() {
                    compose.onNodeWithTag("suite-cloud-brand").assertContentDescriptionEquals("Tarkastus Cloud").assertIsDisplayed().assertWidthIsEqualTo(32.dp).assertHeightIsEqualTo(32.dp)
                }
                assertSystemBarContrast()
                assertBrandBar()
                var newReport = ""
                var settings = ""
                scenario.onActivity { activity ->
                    newReport = activity.getString(R.string.ui_new_report) + " ▾"
                    settings = activity.getString(R.string.settings_sync)
                }
                compose.onNodeWithTag("suite-management").assertHasClickAction().assertIsDisplayed()
                compose.onNodeWithText(newReport).assertIsDisplayed()
                screenshot("home")
                compose.onNodeWithTag("suite-management").performClick()
                compose.onAllNodesWithText(settings).onFirst().assertIsDisplayed()
                assertBrandBar()
                compose.onNodeWithText("Качество фотографий в PDF").performScrollTo().assertIsDisplayed()
                compose.onNodeWithText("Обычный PDF").performScrollTo().performClick()
                compose.onNodeWithText("Высокое качество").performClick()
                compose.onNodeWithText("Высокое качество").assertIsDisplayed()
                assertEquals(PdfPhotoQuality.HIGH, PdfPhotoQuality.selected(context))
                scenario.recreate()
                compose.onNodeWithText("Высокое качество").performScrollTo().assertIsDisplayed()
                screenshot("settings")
                val localBackup = localBackupLabels("ru")
                var sharedSettings = ""
                scenario.onActivity { sharedSettings = it.getString(R.string.shared_settings) }
                compose.onNodeWithText("Google Drive").performScrollTo().assertIsDisplayed()
                compose.onNodeWithText("Google Drive · PDF").assertDoesNotExist()
                compose.onNodeWithText(localBackup[0]).assertDoesNotExist()
                compose.onNodeWithText(sharedSettings).performScrollTo().performClick()
                compose.onNodeWithText(localBackup[0]).performScrollTo().performClick()
                compose.onNodeWithText(localBackup[1]).assertIsDisplayed().assertIsEnabled()
                compose.onNodeWithText(localBackup[2]).assertIsDisplayed().assertIsEnabled()
                compose.onNodeWithText("Google Drive").assertDoesNotExist()
                val create = CreateLocalZip().createIntent(context, "local.zip")
                assertEquals(android.content.Intent.ACTION_CREATE_DOCUMENT, create.action)
                assertEquals("application/zip", create.type)
                assertTrue(create.getBooleanExtra(android.content.Intent.EXTRA_LOCAL_ONLY, false))
                val driveUri = android.net.Uri.parse("content://com.google.android.apps.docs.storage/document/remote")
                assertTrue(isGoogleDriveZipDestination(driveUri))
                assertTrue(runCatching { CloudBackupManager.backupToDocument(context, driveUri) }.exceptionOrNull() is IllegalArgumentException)
                val denied = runCatching { CloudBackupManager.backupToFolder(context, driveUri) }.exceptionOrNull()
                assertEquals("Premium required", denied?.message)
                assertFalse(isGoogleDriveZipDestination(android.net.Uri.parse("content://com.android.externalstorage.documents/document/primary:local.zip")))
                scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
                compose.onNodeWithText(localBackup[0]).performScrollTo().assertIsDisplayed()
                scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
                compose.onNodeWithText(sharedSettings).performScrollTo().assertIsDisplayed()
                scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
                home()
                fun openReport() {
                    compose.onNodeWithText(newReport).performClick()
                    compose.onNodeWithText(ReportTypes.title("inspection", "ru")).performClick()
                    compose.onNodeWithTag("report-work-title").performScrollTo().assertIsDisplayed()
                }
                openReport()
                // Capture the top of the editor first; retain the field for navigation checks.
                assertBrandBar()
                screenshot("editor")
                scenario.onActivity { it.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
                var landscape = false
                repeat(40) {
                    if (!landscape) {
                        scenario.onActivity { landscape = it.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE }
                        if (!landscape) Thread.sleep(100)
                    }
                }
                assertTrue("Android did not enter landscape", landscape)
                compose.waitUntil(20_000) {
                    compose.onAllNodesWithTag("suite-management").fetchSemanticsNodes().isNotEmpty() ||
                        compose.onAllNodesWithTag("report-work-title").fetchSemanticsNodes().isNotEmpty()
                }
                if (compose.onAllNodesWithTag("suite-management").fetchSemanticsNodes().isNotEmpty()) openReport()
                compose.onNodeWithTag("report-work-title").performScrollTo().assertIsDisplayed()
                assertSystemBarContrast()
                assertBrandBar()
                screenshot("landscape")
            }
        } finally {
            PdfPhotoQuality.save(context, previousQuality)
            language.edit().apply {
                if (previousLanguage == null) remove("ui_language") else putString("ui_language", previousLanguage)
            }.commit()
            guide.edit().apply {
                if (previousOptOut == null) remove("dont_show_again") else putBoolean("dont_show_again", previousOptOut)
            }.commit()
        }
    }
}
