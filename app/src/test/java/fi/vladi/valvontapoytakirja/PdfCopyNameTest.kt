package fi.vladi.valvontapoytakirja

import fi.vladi.tarkastuspoytakirja.pdf.PdfFileNames
import org.junit.Assert.*
import org.junit.Test

class PdfCopyNameTest {
    @Test fun siteAndAddressStayReadable() {
        assertEquals("Asunto Oy Äänekoski_Katu 1 A.pdf",
            PdfFileNames.suggestedCopyName(" Asunto Oy Äänekoski ", "Katu\t1 A"))
        assertEquals("Объект А_Греческая 10.pdf",
            PdfFileNames.suggestedCopyName("Объект А", "Греческая 10"))
        assertEquals("Katu 1.pdf", PdfFileNames.suggestedCopyName("", "Katu 1"))
        assertEquals("Δοκιμή.pdf", PdfFileNames.suggestedCopyName("Δοκιμή", ""))
        assertEquals("Katu 1.pdf", PdfFileNames.suggestedCopyName("Katu 1", "Katu 1"))
    }

    @Test fun pathishAndEmptyNamesAreSafe() {
        assertEquals("Kohde A_Katu 1.pdf",
            PdfFileNames.suggestedCopyName("../Kohde/A", """\Katu:1?"""))
        assertEquals("_CON.pdf", PdfFileNames.suggestedCopyName("CON", ""))
        assertEquals("Tarkastus Cloud.pdf", PdfFileNames.suggestedCopyName("..", ":"))
        assertEquals("A B.pdf", PdfFileNames.suggestedCopyName("A\u202EB", ""))
    }

    @Test fun supportsUnicodeWithoutExceedingCommonProviderFilenameLimit() {
        val name = PdfFileNames.suggestedCopyName("😀".repeat(34), "🌲".repeat(43))
        assertEquals("😀".repeat(30) + "_" + "🌲".repeat(30) + ".pdf", name)
        assertTrue(name.toByteArray(Charsets.UTF_8).size < 255)
    }

    @Test fun internalArchiveStillUsesIndependentUniqueNames() {
        val first = PdfFileNames.name("en", "report", "Test")
        val second = PdfFileNames.name("en", "report", "Test")
        assertNotEquals(first, second)
        assertTrue(first.startsWith("report_Test_"))
        assertNotEquals(PdfFileNames.suggestedCopyName("Test", ""), first)
    }
}
