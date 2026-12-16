package fi.vladi.valvontapoytakirja

import android.content.Context
import android.os.ParcelFileDescriptor
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import fi.vladi.tarkastuspoytakirja.AppLanguage
import fi.vladi.tarkastuspoytakirja.TarkastusApp
import fi.vladi.tarkastuspoytakirja.model.AppSettings
import fi.vladi.tarkastuspoytakirja.model.InspectionReport
import fi.vladi.tarkastuspoytakirja.pdf.ReportPdfGenerator
import fi.vladi.tarkastuspoytakirja.reportCollectionLabels
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReportCollectionFlowTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun opensCombinedReportFromHomeAndTogglesTwoReportRows() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val reportsDir = java.io.File(context.filesDir, "tarkastus_reports").apply { mkdirs() }
        val prefs = context.getSharedPreferences("tarkastus_cloud_language", Context.MODE_PRIVATE)
        val previous = prefs.getString("ui_language", null)
        val linked = InspectionReport(customerId = "collection-customer", siteId = "collection-north",
            customerName = "Combined QA Client", siteName = "Combined QA North", siteAddress = "Combined QA 42",
            pdfLanguage = "en", documentTitle = "North inspection QA", reportType = "inspection")
        val manual = InspectionReport(customerId = linked.customerId, customerName = linked.customerName,
            siteAddress = linked.siteAddress, pdfLanguage = "en", documentTitle = "North handover QA", reportType = "handover")
        val outside = InspectionReport(customerId = linked.customerId, siteId = "collection-south",
            customerName = linked.customerName, siteName = "Combined QA South", siteAddress = "Combined QA 43",
            pdfLanguage = "en", documentTitle = "Unrelated report QA")
        val l = reportCollectionLabels("en")
        try {
            AppLanguage.save(context, "en")
            listOf(linked, manual, outside).forEach {
                java.io.File(reportsDir, "${it.id}.json").writeText(
                    kotlinx.serialization.json.Json.encodeToString(InspectionReport.serializer(), it))
            }
            compose.setContent {
                androidx.compose.runtime.CompositionLocalProvider(
                    fi.vladi.tarkastuspoytakirja.LocalRequestWork provides { false },
                    fi.vladi.tarkastuspoytakirja.LocalWorkAvailable provides false
                ) { MaterialTheme { TarkastusApp() } }
            }
            // The folder view is available even when no work/Premium access is granted.
            compose.onNodeWithTag("report-group-customer").performScrollTo().performClick()
            compose.onNodeWithTag("report-group-customer-option-id:collection-customer").performClick()
            compose.onNodeWithTag("report-group-site").performScrollTo().performClick()
            compose.onNodeWithTag("report-group-site-option-id:collection-north").performClick()
            compose.onNodeWithText("Unrelated report QA").assertDoesNotExist()
            compose.onNodeWithText("North inspection QA").assertExists()
            compose.onNodeWithText(l.bundle).performScrollTo().performClick()
            compose.onNodeWithTag("report-group-customer").performScrollTo().performClick()
            compose.onNodeWithTag("report-group-customer-option-id:collection-customer").performClick()
            compose.onNodeWithTag("report-group-site").performScrollTo().performClick()
            compose.onNodeWithTag("report-group-site-option-id:collection-north").performClick()
            fun row(report: InspectionReport) = compose.onNodeWithTag("report-collection-choice-${report.id}")
            row(outside).assertDoesNotExist()
            row(linked).performScrollTo().assertIsOff().performTouchInput { click(center) }
            row(manual).performScrollTo().assertIsOff().performTouchInput { click(center) }
            row(linked).assertIsOn()
            row(manual).assertIsOn()
            compose.onNodeWithText(l.create + " (2)").performScrollTo().assertIsEnabled()
            compose.onNodeWithTag("report-group-site").performScrollTo().performClick()
            compose.onNodeWithTag("report-group-site-option-id:collection-south").performClick()
            row(linked).assertDoesNotExist()
            row(outside).performScrollTo().assertIsOff().performTouchInput { click(center) }
            compose.onNodeWithText(l.create + " (1)").performScrollTo().assertIsEnabled()
            compose.onNodeWithTag("report-group-site").performScrollTo().performClick()
            compose.onNodeWithTag("report-group-site-option-id:collection-north").performClick()
            row(linked).assertIsOn()
            row(manual).assertIsOn()
            compose.onNodeWithText(l.create + " (2)").performScrollTo().assertIsEnabled()
        } finally {
            listOf(linked, manual, outside).forEach { java.io.File(reportsDir, "${it.id}.json").delete() }
            if (previous == null) prefs.edit().remove("ui_language").commit()
            else prefs.edit().putString("ui_language", previous).commit()
        }
    }

    @Test fun generatedPdfContainsBothReportsInSelectedOrder() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val linked = InspectionReport(customerId = "pdf-customer", siteId = "pdf-site",
            customerName = "PDF QA Client", siteName = "PDF QA North", siteAddress = "PDF QA 42",
            pdfLanguage = "en", documentTitle = "LinkQAToken", reportType = "inspection")
        val manual = InspectionReport(customerId = linked.customerId, siteAddress = linked.siteAddress,
            pdfLanguage = "en", documentTitle = "ManualQAToken", reportType = "handover")
        val other = linked.copy(id = "different-pdf", siteAddress = "PDF QA 43", siteId = "different-site")
        val source = listOf(linked, manual, other)
        val file = ReportPdfGenerator.generateCollection(context, listOf(manual, linked), AppSettings(), "en", source)
        try {
            val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            android.graphics.pdf.PdfRenderer(descriptor).use { renderer ->
                assertTrue(renderer.pageCount >= 4)
                if (android.os.Build.VERSION.SDK_INT >= 35) {
                    PdfCollectionTextApi35.assertOrder(renderer)
                }
            }
        } finally {
            file.delete()
        }
    }
}

@android.annotation.TargetApi(35)
private object PdfCollectionTextApi35 {
    fun assertOrder(renderer: android.graphics.pdf.PdfRenderer) {
        val pages = List(renderer.pageCount) { index ->
            renderer.openPage(index).use { page -> page.textContents.joinToString(" ") { it.text } }
        }
        assertTrue(pages[1].contains("ManualQAToken"))
        assertTrue(pages[1].contains("LinkQAToken"))
        assertTrue(pages[2].contains("ManualQAToken"))
        assertTrue(pages.drop(3).any { it.contains("LinkQAToken") })
    }
}
