package fi.vladi.valvontapoytakirja

import android.graphics.Bitmap
import android.graphics.Color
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
}
