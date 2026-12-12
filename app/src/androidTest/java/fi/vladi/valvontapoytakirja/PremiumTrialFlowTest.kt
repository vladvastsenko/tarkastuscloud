package fi.vladi.valvontapoytakirja

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import fi.vladi.tarkastuspoytakirja.AppLanguage
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PremiumTrialFlowTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun startsInSettingsContinuesFreeAtExpiryAndKeepsLocalDataAcrossRestart() {
        // The build's offline profile bypasses ads and Play; assert local routing only.
        assumeTrue(BuildConfig.OFFLINE_PREVIEW)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val prefs = context.getSharedPreferences("cloud_installation_trial", Context.MODE_PRIVATE)
        val lang = context.getSharedPreferences("tarkastus_cloud_language", Context.MODE_PRIVATE)
        val guide = context.getSharedPreferences("tarkastus_guide_reminder", Context.MODE_PRIVATE)
        val previousLang = lang.getString("ui_language", null)
        val previousGuide = guide.getBoolean("acknowledged", false)
        val testFile = java.io.File(context.filesDir, "premium_trial_testing_sentinel").apply { writeText("keep local data") }
        prefs.edit().clear().commit()
        AppLanguage.save(context, "en")
        GuideReminderPreferences.acknowledge(context)
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                compose.waitUntil(15_000) { compose.onAllNodesWithTag("suite-management").fetchSemanticsNodes().isNotEmpty() }
                compose.onNodeWithTag("suite-management").performClick()
                compose.onNodeWithText("Premium").performScrollTo().performClick()
                compose.onNodeWithText("Start 7 free days").performScrollTo().performClick()
                compose.onNodeWithText("Premium trial: 7 days left").assertExists()
                assertTrue(prefs.contains("started"))
            }

            val past = System.currentTimeMillis() - TRIAL_DURATION_MS - 1
            prefs.edit().putLong("started", past).putLong("checkpoint", past).commit()
            ActivityScenario.launch(MainActivity::class.java).use {
                compose.waitUntil(15_000) { compose.onAllNodesWithText("Your 7-day trial has ended").fetchSemanticsNodes().isNotEmpty() }
                compose.onNodeWithText("Buy Premium").assertIsNotEnabled()
                compose.onNodeWithText("Continue free with ads").performClick()
                compose.onNodeWithText("Your 7-day trial has ended").assertDoesNotExist()
                compose.onNodeWithTag("suite-management").assertExists()
            }
            ActivityScenario.launch(MainActivity::class.java).use {
                compose.waitUntil(15_000) { compose.onAllNodesWithTag("suite-management").fetchSemanticsNodes().isNotEmpty() }
                compose.onNodeWithText("Your 7-day trial has ended").assertDoesNotExist()
                assertTrue(prefs.getBoolean("dismissed", false))
                assertTrue(testFile.readText() == "keep local data")
            }
        } finally {
            testFile.delete()
            prefs.edit().clear().commit()
            if (previousLang == null) lang.edit().remove("ui_language").commit()
            else lang.edit().putString("ui_language", previousLang).commit()
            guide.edit().putBoolean("acknowledged", previousGuide).commit()
        }
    }
}
