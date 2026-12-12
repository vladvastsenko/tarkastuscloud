package fi.vladi.valvontapoytakirja

import fi.vladi.tarkastuspoytakirja.AppLanguage
import org.junit.Assert.*
import org.junit.Test

class CloudAdditionalGuideTextsTest {
    @Test fun everySupportedLanguageHasNineteenCompleteOfflineChapters() {
        val added = setOf("nl", "pt", "cs", "sk", "hu", "ro", "bg", "hr", "sl", "el", "uk")
        assertEquals(added, CloudAdditionalGuideTexts.content.keys)
        assertEquals(added, CloudAdditionalGuideTexts.headings.keys)
        assertEquals(25, UserGuideTexts.content.size)
        assertTrue(UserGuideTexts.content.keys.containsAll(AppLanguage.supported))
        val english = UserGuideTexts.content.getValue("en")
        UserGuideTexts.content.forEach { (language, copy) ->
            val chapters = copy.lineSequence().filter(String::isNotBlank).toList()
            assertEquals(language, 19, chapters.size)
            val titles = mutableSetOf<String>()
            chapters.forEach { chapter ->
                val parts = chapter.split('|')
                assertEquals(language, 2, parts.size)
                assertTrue(language, parts.all(String::isNotBlank))
                assertTrue(language, titles.add(parts.first()))
            }
            if (language in added) {
                val headings = CloudAdditionalGuideTexts.headings.getValue(language)
                assertTrue(language, headings.full.isNotBlank() && headings.quick.isNotBlank())
                assertNotEquals(language, "Full user guide", headings.full)
                assertNotEquals(language, "Quick guide", headings.quick)
                assertNotEquals(language, english, copy)
                assertTrue(language, chapters[12].contains("PDF"))
                assertTrue(language, chapters[13].contains("ZIP"))
            }
        }
    }
}
