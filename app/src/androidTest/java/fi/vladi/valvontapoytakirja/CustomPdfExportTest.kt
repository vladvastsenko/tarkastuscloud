package fi.vladi.valvontapoytakirja

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import fi.vladi.tarkastuspoytakirja.AppLanguage
import fi.vladi.tarkastuspoytakirja.model.InspectionReport
import fi.vladi.tarkastuspoytakirja.model.ReportTypes
import fi.vladi.tarkastuspoytakirja.pdf.ReportPdfGenerator
import fi.vladi.tarkastuspoytakirja.reportCollectionLabels
import java.text.Normalizer
import fi.vladi.valvontapoytakirja.data.ReportRepository
import fi.vladi.valvontapoytakirja.model.AppSettings
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(androidx.test.ext.junit.runners.AndroidJUnit4::class)
class CustomPdfExportTest {
    @Test fun exportWithAttachmentsAndSettingsPreservesPreviousPdf() {
        val context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val store = CustomStore(context)
        val bitmap = Bitmap.createBitmap(120, 80, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.BLUE)
        val image = store.saveBitmap(bitmap)
        bitmap.recycle()
        ReportRepository(context).saveSettings(AppSettings(
            logoPath = store.image(image).absolutePath,
            signatureImagePath = store.image(image).absolutePath,
            headerText = "Company header", footerText = "Company footer", inspectorName = "Inspector"
        ))
        val photo = CustomField(label = "Photo", kind = CustomKind.PHOTOS)
        val signature = CustomField(label = "Signature", kind = CustomKind.SIGNATURE)
        val report = CustomDocument(
            template = CustomTemplate(title = "Export test", sections = listOf(CustomSection(fields = listOf(photo, signature)))),
            attachments = mapOf(photo.id to listOf(image), signature.id to listOf(image)),
            customerText = "Customer", siteText = "Site", pdfLanguage = "en"
        )
        store.saveDocument(report)
        val first = exportCustomPdf(context, store, report)
        fun read(uri: android.net.Uri): ByteArray = requireNotNull(context.contentResolver.openInputStream(uri)).use { it.readBytes() }
        val bytes = read(first)
        assertTrue(bytes.size > 100)
        assertEquals("%PDF-", bytes.copyOfRange(0,5).decodeToString())
        val second = exportCustomPdf(context, store, report.copy(useSharedSettings = false))
        assertNotEquals(first, second)
        assertArrayEquals(bytes, read(first))
        assertEquals("%PDF-", read(second).copyOfRange(0,5).decodeToString())
    }

    @Test fun exports150PhotosWithoutReplacingThePreviousArchive() {
        val context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val store = CustomStore(context)
        val photo = CustomField(label = "Photo", kind = CustomKind.PHOTOS)
        val bitmap = Bitmap.createBitmap(640, 480, Bitmap.Config.ARGB_8888)
        val attachments = try {
            (1..150).map { index ->
                bitmap.eraseColor(Color.rgb(index, 20, 200))
                store.saveBitmap(bitmap)
            }
        } finally {
            bitmap.recycle()
        }
        val report = CustomDocument(
            template = CustomTemplate(title = "150 photo test", sections = listOf(CustomSection(fields = listOf(photo)))),
            attachments = mapOf(photo.id to attachments), pdfLanguage = "en"
        )
        store.saveDocument(report)
        val first = exportCustomPdf(context, store, report)
        val firstBytes = requireNotNull(context.contentResolver.openInputStream(first)).use { it.readBytes() }
        val second = exportCustomPdf(context, store, report)
        assertNotEquals(first, second)
        assertArrayEquals(firstBytes, requireNotNull(context.contentResolver.openInputStream(first)).use { it.readBytes() })
        val descriptor = requireNotNull(context.contentResolver.openFileDescriptor(second, "r"))
        android.graphics.pdf.PdfRenderer(descriptor).use { assertTrue(it.pageCount >= 17) }
    }

    @Test fun sitePackagePreservesIndividualPdfAndAddsCoverAndContents() {
        val context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        val report = fi.vladi.tarkastuspoytakirja.model.InspectionReport(
            customerId = "package-customer", siteId = "package-site",
            customerName = "Test customer", siteAddress = "Test street 123",
            pdfLanguage = "fi", documentTitle = "Package inspection test",
            observations = listOf(fi.vladi.tarkastuspoytakirja.model.InspectionObservation(
                description = "Inspection content"))
        )
        val second = report.copy(id = java.util.UUID.randomUUID().toString(),
            documentTitle = "Package handover test", reportType = "handover", pdfLanguage = "en")
        val settings = fi.vladi.tarkastuspoytakirja.model.AppSettings()
        val generator = fi.vladi.tarkastuspoytakirja.pdf.ReportPdfGenerator
        fun pages(file: java.io.File): Int {
            val fd = android.os.ParcelFileDescriptor.open(file, android.os.ParcelFileDescriptor.MODE_READ_ONLY)
            return android.graphics.pdf.PdfRenderer(fd).use { it.pageCount }
        }
        val a = generator.generate(context, report, settings)
        val b = generator.generate(context, second, settings)
        val before = a.readBytes()
        val beforeB = b.readBytes()
        val combined = generator.generateCollection(context, listOf(report, second), settings, "ru")
        assertNotEquals(a, combined)
        assertNotEquals(b, combined)
        assertEquals(2 + pages(a) + pages(b), pages(combined))
        assertArrayEquals(before, a.readBytes())
        assertArrayEquals(beforeB, b.readBytes())
        val another = generator.generateCollection(context, listOf(report, second), settings, "ru")
        assertNotEquals(combined, another)
        assertEquals(pages(combined), pages(another))
    }

    @Test
    @SdkSuppress(minSdkVersion = 35)
    fun nativePdfPreservesUnicodeAndUsesExplicitLocaleInAllActiveLanguages() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val probe = "Český Őr Șantier Žilina България Ґанок Єдність Їжак Δοκιμή"
        val tokens = probe.split(" ")
        listOf(Typeface.DEFAULT, Typeface.DEFAULT_BOLD, Typeface.create("sans-serif", Typeface.BOLD)).forEach { font ->
            val paint = Paint().apply { typeface = font }
            for (letter in probe.filterNot(Char::isWhitespace).toSet()) {
                assertTrue("No glyph for $letter in $font", paint.hasGlyph(letter.toString()))
            }
        }
        val store = CustomStore(context)
        val settings = fi.vladi.tarkastuspoytakirja.model.AppSettings()
        val primary = "fi"
        val finnishTitle = ReportTypes.title("inspection", "fi")
        AppLanguage.supported.filter { it != "fi" }.forEach { language ->
            assertNotEquals("$language inspection title fell back to Finnish", finnishTitle, ReportTypes.title("inspection", language))
        }
        for ((language, _) in AppLanguage.options) {
            val report = InspectionReport(
                siteId = "locale-proof",
                customerName = "PDF locale test",
                siteAddress = "Testikatu 25",
                summary = probe,
                pdfLanguage = language,
                useSharedSettings = false,
            )
            val ordinary = ReportPdfGenerator.generate(context, report, settings)
            try {
                val ordinaryText = readText(ParcelFileDescriptor.open(ordinary, ParcelFileDescriptor.MODE_READ_ONLY))
                assertTrue("$language standard heading", ordinaryText.first().contains(normalized(ReportTypes.title(report, language))))
                assertTokens("$language standard", tokens, ordinaryText)

                val cover = if (language == primary) "en" else primary
                val combined = ReportPdfGenerator.generateCollection(context, listOf(report), settings, cover)
                try {
                    val pages = readText(ParcelFileDescriptor.open(combined, ParcelFileDescriptor.MODE_READ_ONLY))
                    assertEquals(2 + ordinaryText.size, pages.size)
                    assertTrue("$language combined cover", pages.first().contains(normalized(reportCollectionLabels(cover).bundle)))
                    assertTrue("$language combined body", pages.drop(2).first().contains(normalized(ReportTypes.title(report, language))))
                    assertTokens("$language combined", tokens, pages.drop(2))
                } finally {
                    combined.delete()
                }
            } finally {
                ordinary.delete()
            }

            val field = CustomField(label = "", kind = CustomKind.TEXT)
            val custom = CustomDocument(
                template = CustomTemplate(title = "Cloud Unicode test", sections = listOf(CustomSection(fields = listOf(field)))),
                values = mapOf(field.id to probe),
                pdfLanguage = language,
                useSharedSettings = false,
            )
            val uri = exportCustomPdf(context, store, custom)
            try {
                val pages = readText(requireNotNull(context.contentResolver.openFileDescriptor(uri, "r")))
                assertTrue("$language custom field caption", pages.first().contains(normalized(customLabels(language)[25])))
                assertTokens("$language custom", tokens, pages)
            } finally {
                runCatching { context.contentResolver.delete(uri, null, null) }
            }
        }
    }

    private fun assertTokens(scope: String, tokens: List<String>, pages: List<String>) {
        val text = pages.joinToString(" ")
        tokens.forEach { assertTrue("$scope: PDF text missing '$it'", text.contains(normalized(it))) }
    }

    @android.annotation.TargetApi(35)
    private fun readText(descriptor: ParcelFileDescriptor): List<String> =
        PdfRenderer(descriptor).use { renderer ->
            List(renderer.pageCount) { index ->
                renderer.openPage(index).use { page ->
                    normalized(page.textContents.joinToString(" ") { it.text })
                }
            }
        }

    private fun normalized(s: String): String =
        Normalizer.normalize(s, Normalizer.Form.NFC).replace(Regex("\\s+"), " ").trim()
}
