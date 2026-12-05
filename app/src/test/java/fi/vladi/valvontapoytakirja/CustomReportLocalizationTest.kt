package fi.vladi.valvontapoytakirja

import org.junit.Assert.*
import org.junit.Test

class CustomReportLocalizationTest {
    @Test fun plannedLocalesHaveAllIndexedFieldsRatherThanEnglishFallback() {
        val english = customLabels("en")
        assertEquals(36, english.size)
        val planned = setOf("nl", "pt", "cs", "sk", "hu", "ro", "bg", "hr", "sl", "el", "uk")
        for (locale in planned) {
            val labels = customLabels(locale)
            assertEquals(locale, english.size, labels.size)
            assertTrue(locale, labels.all { it.isNotBlank() && it == it.trim() && '\uFFFD' !in it })
            assertTrue(locale, labels.zip(english).count { (local, fallback) -> local == fallback } <= 4)
            assertTrue(locale, "PDF" in labels[15])
            assertNotEquals(locale, english[22], labels[22]) // Missing required fields.
            assertNotEquals(locale, english[33], labels[33]) // Signature.
        }
        assertEquals(english, customLabels("zz"))
    }

    @Test fun PDFLanguageTransferAndPhotoLayoutLocalesAreComplete() {
        val planned = setOf("nl", "pt", "cs", "sk", "hu", "ro", "bg", "hr", "sl", "el", "uk")
        for (locale in planned) {
            val photos = customPhotoLabels(locale)
            val transfer = transferLabels(locale)
            assertEquals(locale, 4, photos.size)
            assertEquals(locale, 3, transfer.size)
            assertTrue(locale, (photos + transfer).none { it.isBlank() })
            assertNotEquals(locale, customPhotoLabels("en"), photos)
            assertNotEquals(locale, transferLabels("en"), transfer)
            assertTrue(locale, "PDF" in transfer[0])
        }
    }

    @Test fun indexedEditorAndPdfCaptionsStayInOrder() {
        assertEquals("Sjabloon opslaan", customLabels("nl")[12])
        assertEquals("Υπογραφή", customLabels("el")[33])
        assertEquals("Таблиця", customLabels("uk")[35])
    }
}
