package fi.vladi.valvontapoytakirja

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import fi.vladi.tarkastuspoytakirja.data.ReportRepository
import fi.vladi.tarkastuspoytakirja.model.AppSettings
import fi.vladi.tarkastuspoytakirja.model.InspectionObservation
import fi.vladi.tarkastuspoytakirja.model.InspectionReport
import fi.vladi.tarkastuspoytakirja.model.PdfDetail
import fi.vladi.tarkastuspoytakirja.model.PdfPages
import fi.vladi.tarkastuspoytakirja.model.PdfPlacement
import fi.vladi.tarkastuspoytakirja.model.PdfPlacementSettings
import fi.vladi.tarkastuspoytakirja.model.ReportPhoto
import fi.vladi.tarkastuspoytakirja.pdf.ReportPdfGenerator
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 35)
@android.annotation.TargetApi(35)
class CloudPdfPlacementAndroidTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test fun defaultsAndReportOverridePersistAcrossTheTwoSettingsEntryPoints() {
        val settingsRepo = fi.vladi.valvontapoytakirja.data.ReportRepository(context)
        val reportRepo = ReportRepository(context)
        val previous = settingsRepo.loadSettings()
        val defaults = PdfPlacementSettings().with(PdfDetail.INSPECTOR, PdfPlacement(top = true, right = true))
        val local = defaults.with(PdfDetail.INSPECTOR, PdfPlacement(visible = false))
        val report = InspectionReport(pdfPlacementOverride = local)
        try {
            settingsRepo.saveSettings(previous.copy(pdfPlacement = defaults))
            reportRepo.save(report)
            assertEquals(defaults, ReportRepository(context).loadSettings().pdfPlacement)
            assertEquals(local, reportRepo.listReports().first { it.id == report.id }.pdfPlacementOverride)
            assertEquals(defaults, settingsRepo.loadSettings().pdfPlacement)
        } finally {
            reportRepo.deleteReport(report.id)
            settingsRepo.saveSettings(previous)
        }
    }

    @Test fun nameAndFooterFollowRealPageScopesAndOverrideDoesNotLeakIntoNextReport() {
        val photo = bitmap(Color.BLUE, false)
        val signature = bitmap(Color.TRANSPARENT, true)
        val scannedSignature = bitmap(Color.rgb(250, 195, 205), true)
        val settings = AppSettings(
            inspectorName = "CloudNameMarker", inspectorCertificateNumber = "CloudHiddenCert",
            headerText = "CloudFirst", footerText = "CloudLast · Footer placement test",
            signatureImagePath = signature.absolutePath,
            pdfPlacement = PdfPlacementSettings()
                .with(PdfDetail.INSPECTOR, PdfPlacement(top = true, right = true, pages = PdfPages.ALL))
                .with(PdfDetail.PHONE, PdfPlacement(right = true, pages = PdfPages.LAST))
                .with(PdfDetail.HEADER, PdfPlacement(top = true, pages = PdfPages.FIRST))
                .with(PdfDetail.FOOTER, PdfPlacement(pages = PdfPages.LAST))
                .with(PdfDetail.SIGNATURE, PdfPlacement(right = true, pages = PdfPages.LAST))
        )
        val defaults = requireNotNull(settings.pdfPlacement)
        val local = defaults.with(PdfDetail.CERTIFICATE, PdfPlacement(visible = false))
        val full = InspectionReport(
            pdfLanguage = "en", photosPerPdfPage = 1, inspectorPhone = "CloudPhoneMarker",
            pdfPlacementOverride = local, observations = listOf(InspectionObservation(
                location = "Photo check", photos = List(3) { ReportPhoto(filePath = photo.absolutePath) }
            ))
        )
        try {
            checkPages(full, settings, expectedMulti = true, certificateVisible = false)
            checkPages(full.copy(observations = emptyList(), pdfPlacementOverride = null),
                settings.copy(signatureImagePath = scannedSignature.absolutePath), expectedMulti = false, certificateVisible = true)
        } finally {
            listOf(photo, signature, scannedSignature).forEach { it.delete() }
        }
    }

    private fun checkPages(report: InspectionReport, settings: AppSettings, expectedMulti: Boolean,
        certificateVisible: Boolean) {
        val pdf = ReportPdfGenerator.generate(context, report, settings)
        try {
            PdfRenderer(ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY)).use { renderer ->
                if (expectedMulti) assertTrue(renderer.pageCount >= 3) else assertEquals(1, renderer.pageCount)
                repeat(renderer.pageCount) { index ->
                    renderer.openPage(index).use { page ->
                        val content = page.textContents
                        val joined = content.joinToString(" ") { it.text }
                        assertEquals(index == 0, "CloudFirst" in joined)
                        val last = index == renderer.pageCount - 1
                        assertEquals(last, "CloudLast" in joined)
                        assertTrue("CloudNameMarker" in joined)
                        assertEquals(last && certificateVisible, "CloudHiddenCert" in joined)
                        assertEquals(last, "CloudPhoneMarker" in joined)
                        // PdfRenderer text boxes can describe merged lines. Check the actual raster
                        // for placement and keep text extraction for page-scoping assertions.
                        val raster = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
                        try {
                            raster.eraseColor(Color.WHITE)
                            page.render(raster, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            fun dark(x: IntRange, y: IntRange, threshold: Int = 100) = y.sumOf { row ->
                                x.count { col ->
                                    val c = raster.getPixel(col, row)
                                    Color.red(c) < threshold && Color.green(c) < threshold && Color.blue(c) < threshold
                                }
                            }
                            assertTrue("Expected inspector at upper right on page ${index + 1}",
                                dark(325..553, 20..37) > 20)
                            if (last) {
                                // The body ends above y=735, the page rule is at y=808 and
                                // all other placed details are at the right of this fixture.
                                val footerInk = dark(40..245, 735..805, threshold = 225)
                                assertTrue("Expected anti-aliased footer ink at lower left; found $footerInk pixels",
                                    footerInk > 12)
                                assertTrue("Expected signature ink at lower right on the last page",
                                    dark(460..550, 745..799) > 30)
                                val pixels = (745..799).flatMap { y -> (460..550).map { x -> raster.getPixel(x, y) } }
                                assertTrue("Signature must not have a pink background", pixels.none {
                                    Color.red(it) > 185 && Color.red(it) - Color.green(it) > 18 &&
                                        Color.red(it) - Color.blue(it) > 12
                                })
                            }
                        } finally { raster.recycle() }
                    }
                }
            }
        } finally { pdf.delete() }
    }

    private fun bitmap(background: Int, ink: Boolean): File {
        val bitmap = Bitmap.createBitmap(120, 60, Bitmap.Config.ARGB_8888)
        return File.createTempFile("placed-pdf-fixture", ".png", context.cacheDir).also { file ->
            try {
                bitmap.eraseColor(background)
                if (ink) Canvas(bitmap).drawRect(38f, 18f, 95f, 42f, Paint().apply { color = Color.BLACK })
                file.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            } finally { bitmap.recycle() }
        }
    }
}
