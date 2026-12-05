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
            assertTrue(listOf(it.title, it.message, it.open, it.proceed, it.linkError).all(String::isNotBlank))
        }
        assertEquals("https://vladi.fi/tarkastus/manual/", USER_GUIDE_URL)
    }

    @Test
    fun continueAcknowledgesGuideAcrossLaunchesAndRespectsLegacyOptOut() {
        val context = RuntimeEnvironment.getApplication()
        val prefs = context.getSharedPreferences("tarkastus_guide_reminder", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        try {
            assertFalse(GuideReminderPreferences.isAcknowledged(context))
            GuideReminderPreferences.acknowledge(context)
            assertTrue(GuideReminderPreferences.isAcknowledged(context))

            prefs.edit().clear().putBoolean("dont_show_again", true).commit()
            assertTrue(GuideReminderPreferences.isAcknowledged(context))
        } finally {
            prefs.edit().clear().commit()
        }
    }
}
