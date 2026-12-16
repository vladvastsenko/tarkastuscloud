package fi.vladi.valvontapoytakirja

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import fi.vladi.tarkastuspoytakirja.AppLanguage
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CloudPlayOnlyFlowTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun inspectorSettingsExposePdfOnFirstScreenAndBackupIsPremiumFromMainSettings() {
        assumeTrue(BuildConfig.CLOUD_DEVELOPER_TEST && !BuildConfig.OFFLINE_PREVIEW)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val language = context.getSharedPreferences("tarkastus_cloud_language", Context.MODE_PRIVATE)
        val guide = context.getSharedPreferences("tarkastus_guide_reminder", Context.MODE_PRIVATE)
        val previousLanguage = language.getString("ui_language", null)
        val previousGuide = guide.getBoolean("acknowledged", false)
        val repository = fi.vladi.valvontapoytakirja.data.ReportRepository(context)
        val before = repository.loadSettings()
        val local = localBackupLabels("en")
        AppLanguage.save(context, "en")
        GuideReminderPreferences.acknowledge(context)
        PremiumAccess.setDeveloperFree(true)
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                compose.waitUntil(20_000) {
                    compose.onAllNodesWithTag("suite-management").fetchSemanticsNodes().isNotEmpty()
                }
                compose.onNodeWithTag("suite-management").performClick()
                compose.onNodeWithText(local[0]).assertDoesNotExist()
                compose.onNodeWithText("Shared settings").performScrollTo().performClick()
                compose.onNodeWithText(local[0]).assertDoesNotExist()
                // No scrolling past contact fields, signature or logo.
                compose.onNodeWithTag("pdf-placement-button").assertIsDisplayed().assertIsEnabled().performClick()
                val customize = compose.onNodeWithTag("pdf-placement-customize")
                if (before.pdfPlacement?.details?.containsKey(fi.vladi.tarkastuspoytakirja.model.PdfDetail.INSPECTOR) != true) {
                    customize.performClick()
                }
                compose.onNodeWithTag("pdf-placement-show").performClick()
                compose.onNodeWithTag("pdf-placement-save").performClick()
                compose.runOnIdle {
                    val field = fi.vladi.tarkastuspoytakirja.model.PdfDetail.INSPECTOR
                    val original = before.pdfPlacement?.get(field)?.visible ?: true
                    assertEquals(!original, requireNotNull(repository.loadSettings().pdfPlacement)[field].visible)
                }
                compose.onNodeWithText("← Back").performClick()
                compose.onNodeWithText("Premium").performScrollTo().performClick()
                compose.onNodeWithText("Premium").performScrollTo().performClick()
                compose.onNodeWithText("Back").performScrollTo().performClick()
                compose.onNodeWithText(local[0]).performScrollTo().performClick()
                compose.onNodeWithText(local[1]).assertIsEnabled()
                compose.onNodeWithText("Back").performScrollTo().performClick()
                compose.onNodeWithText("Shared settings").performScrollTo().performClick()
                compose.onNodeWithText(local[0]).assertDoesNotExist()
            }
        } finally {
            repository.saveSettings(before)
            PremiumAccess.setDeveloperFree(false)
            if (previousLanguage == null) language.edit().remove("ui_language").commit()
            else language.edit().putString("ui_language", previousLanguage).commit()
            guide.edit().putBoolean("acknowledged", previousGuide).commit()
        }
    }

    @Test fun noRegistrationPrivateFreeAndPremiumAndDriveAreRealSettingsRoutes() {
        assumeTrue(BuildConfig.CLOUD_DEVELOPER_TEST && !BuildConfig.OFFLINE_PREVIEW)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val language = context.getSharedPreferences("tarkastus_cloud_language", Context.MODE_PRIVATE)
        val guide = context.getSharedPreferences("tarkastus_guide_reminder", Context.MODE_PRIVATE)
        val previousLanguage = language.getString("ui_language", null)
        val previousGuide = guide.getBoolean("acknowledged", false)
        AppLanguage.save(context, "en")
        GuideReminderPreferences.acknowledge(context)
        try {
            assertFalse(BuildConfig.PREMIUM_CHECKOUT_ENABLED)
            ActivityScenario.launch(MainActivity::class.java).use {
                compose.waitUntil(20_000) {
                    compose.onAllNodesWithTag("suite-management").fetchSemanticsNodes().isNotEmpty()
                }
                compose.onNodeWithTag("suite-cloud-brand").assertContentDescriptionEquals("Tarkastus Cloud").assertIsDisplayed().assertWidthIsEqualTo(32.dp).assertHeightIsEqualTo(32.dp)
                compose.onNodeWithTag("suite-management").performClick()
                compose.onNodeWithTag("suite-cloud-brand").assertContentDescriptionEquals("Tarkastus Cloud").assertIsDisplayed().assertWidthIsEqualTo(32.dp).assertHeightIsEqualTo(32.dp)
                compose.onNodeWithText("Sign in").assertDoesNotExist()
                compose.onNodeWithText("Premium").performScrollTo().performClick()
                compose.onNodeWithText("DEVELOPER · TEST").assertExists()
                compose.onNodeWithText("Subscribe").assertDoesNotExist()
                compose.onNodeWithText("Restore subscription").assertDoesNotExist()
                val transfer = PremiumAccess.beginTransfer()
                PremiumAccess.clear()
                PremiumAccess.requireTransfer(transfer)
                compose.onNodeWithText("Free").performScrollTo().performClick()
                assertFalse(PremiumAccess.canUseDrive())
                assertTrue(runCatching { PremiumAccess.requireTransfer(transfer) }.isFailure)
                compose.onNodeWithText("Premium").performScrollTo().performClick()
                assertTrue(PremiumAccess.canUseDrive())
            }
        } finally {
            PremiumAccess.setDeveloperFree(false)
            if (previousLanguage == null) language.edit().remove("ui_language").commit()
            else language.edit().putString("ui_language", previousLanguage).commit()
            guide.edit().putBoolean("acknowledged", previousGuide).commit()
        }
    }
}
