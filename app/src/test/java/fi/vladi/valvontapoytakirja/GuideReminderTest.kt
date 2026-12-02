package fi.vladi.valvontapoytakirja

import android.content.Context
import fi.vladi.tarkastuspoytakirja.AppLanguage
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class GuideReminderTest {
    @Test
    fun allSupportedLanguagesHaveCompleteGuideReminderLabels() {
        assertEquals(AppLanguage.supported, guideReminderTranslations.keys)
        assertEquals(14, guideReminderTranslations.size)
        guideReminderTranslations.values.forEach {
            assertTrue(listOf(it.title, it.message, it.open, it.dontShowAgain, it.proceed, it.linkError).all(String::isNotBlank))
        }
        assertEquals("https://vladi.fi/tarkastus/manual/", USER_GUIDE_URL)
    }

    @Test
    fun onlyExplicitOptOutSuppressesReminderOnNextLaunch() {
        val context = RuntimeEnvironment.getApplication()
        val prefs = context.getSharedPreferences("tarkastus_guide_reminder", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        try {
            assertFalse(GuideReminderPreferences.isSuppressed(context))
            GuideReminderPreferences.continueAfterReminder(context, false)
            assertFalse(GuideReminderPreferences.isSuppressed(context))
            GuideReminderPreferences.continueAfterReminder(context, true)
            assertTrue(GuideReminderPreferences.isSuppressed(context))
            GuideReminderPreferences.continueAfterReminder(context, false)
            assertTrue(GuideReminderPreferences.isSuppressed(context))
        } finally {
            prefs.edit().clear().commit()
        }
    }
}
