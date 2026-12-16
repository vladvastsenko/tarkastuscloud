package fi.vladi.valvontapoytakirja

import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import fi.vladi.tarkastuspoytakirja.AppLanguage
import fi.vladi.tarkastuspoytakirja.LocalRequestWork
import fi.vladi.tarkastuspoytakirja.LocalWorkAvailable
import fi.vladi.tarkastuspoytakirja.TarkastusApp
import fi.vladi.tarkastuspoytakirja.model.CustomerProfile
import fi.vladi.tarkastuspoytakirja.model.CustomerSite
import fi.vladi.tarkastuspoytakirja.model.CustomReportField
import fi.vladi.tarkastuspoytakirja.model.InspectionReport
import fi.vladi.tarkastuspoytakirja.model.SiteFieldDefinition
import fi.vladi.tarkastuspoytakirja.pdf.ReportPdfGenerator
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class CloudSiteFieldsFlowTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun existingReportAddsNewFieldsWithoutDiscardingSavedValuesOrLeakingOnSwitch() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val customer = CustomerProfile(name = "Field QA Customer")
        val otherCustomer = CustomerProfile(name = "Field QA Other Customer")
        val room = SiteFieldDefinition(label = "NewCatalogLabel")
        val floor = SiteFieldDefinition(label = "BlankFloorField")
        val site = CustomerSite(customerId = customer.id, name = "Field QA North", address = "North 42",
            fieldDefinitions = listOf(room, floor))
        val other = CustomerSite(customerId = customer.id, name = "Field QA South", address = "South 43")
        val manual = CustomReportField(label = "ManualField", value = "ManualValue")
        val old = CustomReportField(label = "HistoricalRoomLabel", value = "RoomValue42", sourceDefinitionId = room.id)
        val report = InspectionReport(reportType = "inspection", pdfLanguage = "en", documentTitle = "Site fields QA inspection",
            customerId = customer.id, customerName = customer.name, siteId = site.id, siteName = site.name,
            siteAddress = site.address, customFields = listOf(manual, old))
        runEditor(customer, otherCustomer, site, other, report) { file ->
            compose.onNodeWithTag("report-add-site-fields").performScrollTo().performClick()
            compose.onNodeWithText(floor.label).assertExists()
            compose.onNodeWithTag("report-add-site-fields").assertDoesNotExist()
            choose("report-site-picker", site.id)
            compose.onNodeWithTag("report-custom-value-${old.id}").assertTextContains(old.value)
            choose("report-customer-picker", customer.id)
            compose.onNodeWithTag("report-custom-value-${manual.id}").assertTextContains(manual.value)
            choose("report-site-picker", other.id)
            assertBlocked()
            choose("report-customer-picker", otherCustomer.id)
            assertBlocked()
            compose.waitUntil(7_000) {
                read(file).customFields.any { it.sourceDefinitionId == floor.id }
            }
            val saved = read(file)
            assertEquals(customer.id, saved.customerId)
            assertEquals(site.id, saved.siteId)
            assertEquals(listOf(manual, old), saved.customFields.take(2))
            assertEquals(listOf(room.id, floor.id), saved.customFields.filter { it.sourceDefinitionId.isNotBlank() }.map { it.sourceDefinitionId })
            if (android.os.Build.VERSION.SDK_INT >= 35) {
                val pdf = ReportPdfGenerator.generate(ctx, saved)
                try {
                    PdfRenderer(ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY)).use { renderer ->
                        val text = (0 until renderer.pageCount).joinToString(" ") { page ->
                            renderer.openPage(page).use { it.textContents.joinToString(" ") { run -> run.text } }
                        }
                        assertTrue(text.contains(old.label) && text.contains(old.value) && text.contains(manual.value))
                        assertFalse(text.contains(floor.label) || text.contains(room.label))
                    }
                } finally { pdf.delete() }
            }
        }
    }

    @Test fun freeformWithSharedSettingsImportsObjectFieldsWithoutReplacingManualRows() {
        val customer = CustomerProfile(name = "Freeform QA Customer")
        val definition = SiteFieldDefinition(label = "NewFreeformSiteField")
        val site = CustomerSite(customerId = customer.id, name = "Freeform QA Site", address = "Site 42",
            fieldDefinitions = listOf(definition))
        val manual = CustomReportField(label = "IndependentField", value = "IndependentValue")
        val report = InspectionReport(reportType = "freeform", pdfLanguage = "en", documentTitle = "Site fields QA freeform",
            useSharedSettings = true, customFields = listOf(manual))
        runEditor(customer, CustomerProfile(name = "Unused QA Customer"), site, site.copy(id = "unused", name = "Unused QA Site"), report) { file ->
            choose("report-customer-picker", customer.id)
            choose("report-site-picker", site.id)
            compose.onNodeWithText(definition.label).assertExists()
            compose.onNodeWithTag("report-custom-value-${manual.id}").assertTextContains(manual.value)
            compose.waitUntil(7_000) { read(file).customFields.any { it.sourceDefinitionId == definition.id } }
            assertEquals(manual, read(file).customFields.first())
        }
    }

    private fun choose(tag: String, option: String) {
        compose.onNodeWithTag(tag).performScrollTo().performClick()
        compose.onNodeWithTag("$tag-option-$option").performClick()
    }

    private fun assertBlocked() {
        compose.onNodeWithTag("report-site-switch-blocked").assertExists()
        compose.onNodeWithTag("report-site-switch-dismiss").performClick()
    }

    private fun read(file: File): InspectionReport = Json.decodeFromString(InspectionReport.serializer(), file.readText())

    private fun runEditor(customer: CustomerProfile, otherCustomer: CustomerProfile, site: CustomerSite, other: CustomerSite,
                          report: InspectionReport, test: (File) -> Unit) {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val prefs = ctx.getSharedPreferences("tarkastus_cloud_language", Context.MODE_PRIVATE)
        val previous = prefs.getString("ui_language", null)
        fun file(dir: String, id: String) = File(File(ctx.filesDir, dir).apply { mkdirs() }, "$id.json")
        val reportFile = file("tarkastus_reports", report.id)
        val customerFiles = listOf(customer, otherCustomer).map { profile ->
            file("customers", profile.id).apply { writeText(Json.encodeToString(CustomerProfile.serializer(), profile)) }
        }
        val sitesFiles = listOf(site, other).map { snapshot ->
            file("customer_sites", snapshot.id).apply { writeText(Json.encodeToString(CustomerSite.serializer(), snapshot)) }
        }
        try {
            AppLanguage.save(ctx, "en")
            reportFile.writeText(Json.encodeToString(InspectionReport.serializer(), report))
            compose.setContent {
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalRequestWork provides { true }, LocalWorkAvailable provides true
                ) { MaterialTheme { TarkastusApp() } }
            }
            compose.onNodeWithText(report.documentTitle).performScrollTo().performClick()
            test(reportFile)
        } finally {
            (customerFiles + sitesFiles + reportFile).forEach { it.delete() }
            if (previous == null) prefs.edit().remove("ui_language").commit()
            else prefs.edit().putString("ui_language", previous).commit()
        }
    }
}
