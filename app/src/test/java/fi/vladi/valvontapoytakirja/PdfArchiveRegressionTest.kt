package fi.vladi.valvontapoytakirja

import fi.vladi.tarkastuspoytakirja.pdf.PdfFileNames
import fi.vladi.tarkastuspoytakirja.storage.SharedDocumentsArchive
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

class PdfFileNameRegressionTest {
    @Test fun sameSiteNeverReusesAnExportNameAndEveryLanguageHasAFallback() {
        val names = (1..100).map { PdfFileNames.name("en", "Inspection", "Main Street") }
        assertEquals(100, names.toSet().size)
        val expected = mapOf(
            "en" to "site", "fi" to "kohde", "sv" to "objekt", "nb" to "objekt",
            "da" to "objekt", "et" to "objekt", "lv" to "objekts", "lt" to "objektas",
            "ru" to "объект", "fr" to "site", "es" to "obra", "it" to "sito",
            "de" to "objekt", "pl" to "obiekt"
        )
        expected.forEach { (language, fallback) ->
            assertTrue(PdfFileNames.name(language, "", "").startsWith("${fallback}_${fallback}_"))
        }
        val unicode = "😀".repeat(120)
        assertTrue(PdfFileNames.name("en", unicode, unicode).toByteArray().size <= 255)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 27, 28])
class PdfArchiveRegressionTest {
    @Test fun legacyArchiveWriterRejectsDuplicateAndEmptySource() {
        val context = RuntimeEnvironment.getApplication()
        val source = File(context.cacheDir, "source.pdf").apply { writeText("%PDF-original") }
        val folder = File(SharedDocumentsArchive.legacyPdfRoot(context), "Raportit/PDF").apply { mkdirs() }
        val original = File(folder, "report.pdf")
        SharedDocumentsArchive.publishPdfFile(source, original)
        source.writeText("%PDF-new")
        assertThrows(java.nio.file.FileAlreadyExistsException::class.java) {
            SharedDocumentsArchive.publishPdfFile(source, original)
        }
        source.writeText("")
        assertThrows(IllegalStateException::class.java) {
            SharedDocumentsArchive.publishPdfFile(source, File(folder, "empty.pdf"))
        }
        assertEquals(listOf("report.pdf"), folder.list()!!.toList())
        assertEquals("%PDF-original", original.readText())
    }

    @Test fun incompleteCopyLeavesOnlyThePreviouslyPublishedPdf() {
        val context = RuntimeEnvironment.getApplication()
        val source = File(context.cacheDir, "copy-source.pdf").apply { writeText("%PDF-original") }
        val folder = File(SharedDocumentsArchive.legacyPdfRoot(context), "Raportit/PDF").apply { mkdirs() }
        val original = File(folder, "previous.pdf")
        SharedDocumentsArchive.publishPdfFile(source, original)
        val incomplete = object : File(source.path) {
            override fun length(): Long = super.length() + 1
        }
        assertThrows(IllegalStateException::class.java) {
            SharedDocumentsArchive.publishPdfFile(incomplete, File(folder, "incomplete.pdf"))
        }
        assertEquals(listOf("previous.pdf"), folder.list()!!.toList())
        assertEquals("%PDF-original", original.readText())
    }
}
