package fi.vladi.valvontapoytakirja

import fi.vladi.tarkastuspoytakirja.AppLanguage
import fi.vladi.tarkastuspoytakirja.pdfProgressText
import org.junit.Assert.*
import org.junit.Test

class PdfProgressTextTest {
    @Test fun allSupportedUiLanguagesHaveDistinctCompleteMessages() {
        val messages = AppLanguage.supported.map { pdfProgressText(it) }
        assertEquals(25, messages.size)
        assertEquals(messages.size, messages.toSet().size)
        messages.forEach {
            assertTrue(it.title.isNotBlank())
            assertTrue(it.detail.isNotBlank())
            assertTrue(it.error.isNotBlank())
        }
        assertEquals("Создание PDF…", pdfProgressText("ru").title)
        assertEquals("Luodaan PDF-tiedostoa…", pdfProgressText("fi").title)
        assertEquals(pdfProgressText("en"), pdfProgressText("unknown"))
    }
}
