package fi.vladi.valvontapoytakirja

import android.content.Context
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import fi.vladi.tarkastuspoytakirja.AppLanguage
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GuideReminderFlowTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun startupOffersAnExplicitPersistentOptOut() {
        assumeTrue(BuildConfig.OFFLINE_PREVIEW)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val guide = context.getSharedPreferences("tarkastus_guide_reminder", Context.MODE_PRIVATE)
        val language = context.getSharedPreferences("tarkastus_cloud_language", Context.MODE_PRIVATE)
        val originalLanguage = language.getString("ui_language", null)
        val originalChoices = listOf("acknowledged", "dont_show_again")
            .associateWith { key -> if (guide.contains(key)) guide.getBoolean(key, false) else null }
        val checkbox = "Больше не показывать"
        val proceed = "Продолжить"
        guide.edit().clear().commit()
        AppLanguage.save(context, "ru")
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                compose.waitUntil(15_000) { compose.onAllNodesWithText(checkbox).fetchSemanticsNodes().isNotEmpty() }
                compose.onNodeWithText(checkbox).assertIsDisplayed().assertIsOff()
                compose.onNodeWithText(proceed).performClick()
                compose.onNodeWithText(checkbox).assertDoesNotExist()
                assertFalse(GuideReminderPreferences.isAcknowledged(context))
            }
            ActivityScenario.launch(MainActivity::class.java).use {
                compose.waitUntil(15_000) { compose.onAllNodesWithText(checkbox).fetchSemanticsNodes().isNotEmpty() }
                compose.onNodeWithText(checkbox).performClick().assertIsOn()
                compose.onNodeWithText(proceed).performClick()
                compose.onNodeWithText(checkbox).assertDoesNotExist()
                assertTrue(GuideReminderPreferences.isAcknowledged(context))
            }
            ActivityScenario.launch(MainActivity::class.java).use {
                compose.waitUntil(15_000) { compose.onAllNodesWithTag("suite-management").fetchSemanticsNodes().isNotEmpty() }
                compose.onNodeWithText(checkbox).assertDoesNotExist()
            }
        } finally {
            guide.edit().also { editor ->
                originalChoices.forEach { (key, value) ->
                    if (value == null) editor.remove(key) else editor.putBoolean(key, value)
                }
            }.commit()
            if (originalLanguage == null) language.edit().remove("ui_language").commit()
            else AppLanguage.save(context, originalLanguage)
        }
    }
}
