package fi.vladi.valvontapoytakirja

import android.content.Context
import android.content.res.Resources
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import fi.vladi.tarkastuspoytakirja.AppLanguage
import java.util.Locale
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CloudFirstLaunchLanguageTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun resolvesSupportedLocalesAndEnglishFallback() {
        for ((code, _) in AppLanguage.options) {
            assertEquals(code, AppLanguage.suggestedForFirstLaunch(Locale.forLanguageTag(code)))
        }
        assertEquals("ru", AppLanguage.suggestedForFirstLaunch(Locale.forLanguageTag("ru-RU")))
        assertEquals("fr", AppLanguage.suggestedForFirstLaunch(Locale.forLanguageTag("fr-CA")))
        assertEquals("nb", AppLanguage.suggestedForFirstLaunch(Locale.forLanguageTag("no-NO")))
        assertEquals("en", AppLanguage.suggestedForFirstLaunch(Locale.forLanguageTag("ja-JP")))
    }

    @Test fun freshLaunchSuggestsPhoneLocaleAndManualChoiceWinsAfterRestart() {
        assumeTrue(BuildConfig.OFFLINE_PREVIEW)
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val language = context.getSharedPreferences("tarkastus_cloud_language", Context.MODE_PRIVATE)
        val originalLanguage = language.getString("ui_language", null)
        val phoneCode = Resources.getSystem().configuration.locales[0].language
        val suggested = when {
            phoneCode == "no" -> "nb"
            phoneCode in AppLanguage.supported -> phoneCode
            else -> "en"
        }
        val manuallyChosen = if (suggested == "ru") "fi" else "ru"
        val initialPickerLabel = AppLanguage.flaggedLabel(suggested) + " ▾"
        val continueLabel = AppLanguage.wrap(context, manuallyChosen).getString(R.string.cloud_welcome_start)
        check(language.edit().remove("ui_language").commit())
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                compose.waitUntil(15_000) {
                    compose.onAllNodesWithText(initialPickerLabel).fetchSemanticsNodes().isNotEmpty()
                }
                assertFalse(AppLanguage.hasSelection(context))
                compose.onNodeWithText(initialPickerLabel).assertIsDisplayed().performClick()
                compose.onNodeWithText(AppLanguage.flaggedLabel(manuallyChosen)).performClick()
                assertFalse(AppLanguage.hasSelection(context))
                compose.onNodeWithText(continueLabel).performClick()
                compose.waitUntil(15_000) {
                    AppLanguage.hasSelection(context) && AppLanguage.selected(context) == manuallyChosen
                }
            }
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                scenario.onActivity {
                    assertEquals(manuallyChosen, it.resources.configuration.locales[0].language)
                    assertEquals(manuallyChosen, AppLanguage.selected(it))
                }
                compose.onNodeWithText(initialPickerLabel).assertDoesNotExist()
            }
        } finally {
            check(language.edit().also {
                if (originalLanguage == null) it.remove("ui_language") else it.putString("ui_language", originalLanguage)
            }.commit())
        }
    }
}
