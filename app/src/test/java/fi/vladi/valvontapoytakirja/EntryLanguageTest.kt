package fi.vladi.valvontapoytakirja

import fi.vladi.tarkastuspoytakirja.AppLanguage
import org.junit.Assert.*
import org.junit.Test

class EntryLanguageTest {
    private val planned = setOf("nl", "pt", "cs", "sk", "hu", "ro", "bg", "hr", "sl", "el", "uk")
    private val existing = setOf("en", "fi", "sv", "nb", "da", "et", "lv", "lt", "ru", "fr", "es", "it", "de", "pl")

    @Test fun plannedLanguagesHaveCompleteGuideAndPrivacyText() {
        assertEquals(existing, AppLanguage.supported)
        assertEquals(existing + planned, guideReminderTranslations.keys)
        assertEquals(existing + planned, adPrivacyUnavailable.keys)
        for (locale in existing + planned) {
            val guide = guideReminderLabel(locale)
            assertTrue(locale, listOf(guide.title, guide.message, guide.open, guide.proceed, guide.linkError).all { it.isNotBlank() })
            assertTrue(locale, adPrivacyUnavailableLabel(locale).isNotBlank())
            if (locale in planned) {
                assertNotEquals(locale, guideReminderLabel("en"), guide)
                assertNotEquals(locale, adPrivacyUnavailableLabel("en"), adPrivacyUnavailableLabel(locale))
            }
        }
        assertEquals("Συνέχεια", guideReminderLabel("el").proceed)
        assertEquals("Продовжити", guideReminderLabel("uk").proceed)
    }

    @Test fun unknownLanguageFallsBackWithoutThrowing() {
        for (locale in listOf("", "und", "not-a-locale")) {
            assertEquals(guideReminderLabel("en"), guideReminderLabel(locale))
            assertEquals(adPrivacyUnavailableLabel("en"), adPrivacyUnavailableLabel(locale))
        }
    }
}
