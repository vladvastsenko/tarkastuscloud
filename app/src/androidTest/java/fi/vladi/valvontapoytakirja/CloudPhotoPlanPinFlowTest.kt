package fi.vladi.valvontapoytakirja

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import fi.vladi.tarkastuspoytakirja.AppLanguage
import fi.vladi.tarkastuspoytakirja.LocalRequestWork
import fi.vladi.tarkastuspoytakirja.LocalWorkAvailable
import fi.vladi.tarkastuspoytakirja.TarkastusApp
import fi.vladi.tarkastuspoytakirja.model.InspectionObservation
import fi.vladi.tarkastuspoytakirja.model.InspectionReport
import fi.vladi.tarkastuspoytakirja.model.ReportPhoto
import fi.vladi.tarkastuspoytakirja.pdf.ReportPdfGenerator
import fi.vladi.tarkastuspoytakirja.plans.PlanPinStore
import fi.vladi.tarkastuspoytakirja.plans.ReportPlanPage
import fi.vladi.tarkastuspoytakirja.plans.SitePlanStore
import fi.vladi.tarkastuspoytakirja.plans.withPlanPages
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class CloudPhotoPlanPinFlowTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun realEditorOpensPlanAttachmentFromUnmarkedItemAndExistingPhotoGetsItsOwnPdfReference() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val matching = "Pin fixture " + UUID.randomUUID().toString().take(6)
        val prefs = context.getSharedPreferences("tarkastus_cloud_language", Context.MODE_PRIVATE)
        val previous = prefs.getString("ui_language", null)
        val reportsDir = File(context.filesDir, "tarkastus_reports").apply { mkdirs() }
        val emptyItem = InspectionObservation(id = "empty-observation")
        val legacySite = UUID.randomUUID().toString()
        val empty = InspectionReport(documentTitle = "$matching empty", reportType = "inspection", siteId = legacySite,
            pdfLanguage = "en", observations = listOf(emptyItem))
        val plan = ReportPlanPage("${UUID.randomUUID()}_0.png", "Test plan", 0, standalone = true)
        val withPlan = InspectionReport(documentTitle = "$matching attached", siteAddress = matching,
            reportType = "inspection", pdfLanguage = "en")
        val file = requireNotNull(PlanPinStore.file(context, withPlan.id, plan.snapshotName))
        requireNotNull(file.parentFile).mkdirs()
        val photoFile = File(reportsDir, "${withPlan.id}/photos/fixture.jpg").apply { parentFile!!.mkdirs() }
        val photo = ReportPhoto(id = "photo-marker-target", filePath = photoFile.absolutePath, caption = "Linked QA photo")
        val item = InspectionObservation(id = "observation-marker-target", description = "Linked QA item", photos = listOf(photo))
        val report = withPlan.copy(observations = listOf(item)).withPlanPages(listOf(plan))
        val bitmap = Bitmap.createBitmap(480, 640, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(android.graphics.Color.WHITE)
        try {
            AppLanguage.save(context, "en")
            file.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            photoFile.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it)) }
            val legacyPlan = SitePlanStore.importPlan(context, legacySite, Uri.fromFile(photoFile), "Existing stored QA plan")
            listOf(empty, report).forEach {
                File(reportsDir, "${it.id}.json").writeText(Json.encodeToString(InspectionReport.serializer(), it))
            }
            compose.setContent {
                CompositionLocalProvider(LocalRequestWork provides { true }, LocalWorkAvailable provides true) {
                    MaterialTheme { TarkastusApp() }
                }
            }
            fun openSaved(id: String) {
                val entry = hasTestTag("cloud-saved-report-$id") and hasClickAction()
                compose.waitUntil(15000) { compose.onAllNodes(entry).fetchSemanticsNodes().size == 1 }
                compose.onNode(entry).performScrollTo().performClick()
            }
            openSaved(empty.id)
            compose.onNodeWithTag("cloud-observation-plan-pin-${emptyItem.id}").performScrollTo().performClick()
            compose.onNodeWithText("PDF / JPG / PNG").assertIsDisplayed()
            compose.onNodeWithText(legacyPlan.title).performScrollTo().performClick()
            val attachPage = hasTestTag("report-plan-attach-page") and isEnabled()
            compose.waitUntil(15000) { compose.onAllNodes(attachPage).fetchSemanticsNodes().isNotEmpty() }
            compose.onNode(attachPage).performClick()
            compose.waitUntil(15000) {
                val json = File(reportsDir, "${empty.id}.json").readText()
                Json.decodeFromString(InspectionReport.serializer(), json).planPages?.isNotEmpty() == true
            }
            val existing = Json.decodeFromString(InspectionReport.serializer(), File(reportsDir, "${empty.id}.json").readText())
            assertEquals(legacyPlan.title, existing.planPages!!.single().title)
            assertTrue(legacyPlan.file.isFile)
            val oldPdf = ReportPdfGenerator.generate(context, existing)
            try {
                PdfRenderer(ParcelFileDescriptor.open(oldPdf, ParcelFileDescriptor.MODE_READ_ONLY)).use { renderer ->
                    renderer.openPage(renderer.pageCount - 1).use { page ->
                        assertTrue(page.textContents.joinToString(" ") { it.text }.contains(legacyPlan.title))
                    }
                }
            } finally { oldPdf.delete() }
            compose.onNodeWithTag("cloud-observation-plan-pin-${emptyItem.id}").assertExists()
            InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK)
            openSaved(report.id)
            fun mark(tag: String, x: Float) {
                compose.onNodeWithTag(tag).performScrollTo().performClick()
                try {
                    compose.waitUntil(15000) {
                        compose.onAllNodesWithTag("plan-pin-canvas", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
                    }
                } catch (failure: androidx.compose.ui.test.ComposeTimeoutException) {
                    val dialog = runCatching { compose.onNode(isDialog(), useUnmergedTree = true).printToString(10) }
                    throw AssertionError("Picker not ready for $tag; plan snapshot exists=${file.isFile}; dialog=$dialog", failure)
                }
                compose.onNodeWithTag("plan-pin-canvas", useUnmergedTree = true).performTouchInput { click(Offset(width * x, height * 0.5f)) }
                compose.onNodeWithTag("plan-pin-save").assertIsEnabled().performClick()
            }
            mark("cloud-observation-plan-pin-${item.id}", 0.25f)
            mark("cloud-photo-plan-pin-${photo.id}", 0.75f)
            compose.waitUntil(15000) {
                val saved = Json.decodeFromString(InspectionReport.serializer(), File(reportsDir, "${report.id}.json").readText())
                saved.observations.single().photos.single().planPin != null
            }
            val stored = Json.decodeFromString(InspectionReport.serializer(), File(reportsDir, "${report.id}.json").readText())
            val storedItem = stored.observations.single()
            assertEquals(0.25f, requireNotNull(storedItem.planPin).x, 0.06f)
            assertEquals(0.75f, requireNotNull(storedItem.photos.single().planPin).x, 0.06f)
            assertEquals(photo.filePath, storedItem.photos.single().filePath)
            assertEquals(photo.caption, storedItem.photos.single().caption)
            val pdf = ReportPdfGenerator.generate(context, stored)
            try {
                PdfRenderer(ParcelFileDescriptor.open(pdf, ParcelFileDescriptor.MODE_READ_ONLY)).use { renderer ->
                    val pages = List(renderer.pageCount) { index ->
                        renderer.openPage(index).use { page -> page.textContents.joinToString(" ") { it.text } }
                    }
                    // Android PDF text extraction may omit synthetic word spacing in bold runs.
                    val planPage = pages.indexOfFirst { Regex("""Test\s*plan\s*·\s*1""").containsMatchIn(it) }
                    assertTrue("The attached plan needs its own page: $pages", planPage > 0)
                    assertTrue(pages.take(planPage).any { it.contains("Linked QA item") && Regex("#1([^.]|$)").containsMatchIn(it) })
                    assertTrue(pages.take(planPage).any { it.contains("Linked QA photo") && it.contains("#1.1") })
                    // A legend can flow to the next page. Confirm that there is a separate photo
                    // legend AND that both pins are printed on opposite sides of the actual plan image.
                    val appendix = pages.drop(planPage).joinToString(" ")
                    assertTrue("Photo marker missing from plan legend: $appendix",
                        Regex("#\\s*1\\s*\\.\\s*1\\s*·\\s*Linked QA photo").containsMatchIn(appendix))
                    renderer.openPage(planPage).use { page ->
                        val rendered = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
                        try {
                            rendered.eraseColor(android.graphics.Color.WHITE)
                            page.render(rendered, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            fun pinPixels(fromX: Int, toX: Int): Int {
                                return (fromX until toX).sumOf { x ->
                                    (page.height / 4 until page.height * 3 / 4).count { y ->
                                        val pixel = rendered.getPixel(x, y)
                                        android.graphics.Color.red(pixel) in 185..205 &&
                                            android.graphics.Color.green(pixel) in 25..48 &&
                                            android.graphics.Color.blue(pixel) in 33..55
                                    }
                                }
                            }
                            assertTrue("Item pin not painted on the left side of the plan", pinPixels(page.width / 8, page.width / 2) > 40)
                            assertTrue("Photo pin not painted on the right side of the plan", pinPixels(page.width / 2, page.width * 7 / 8) > 40)
                        } finally { rendered.recycle() }
                    }
                }
            } finally { pdf.delete() }
        } finally {
            bitmap.recycle()
            listOf(empty, report).forEach {
                File(reportsDir, "${it.id}.json").delete()
                File(reportsDir, "${it.id}").deleteRecursively()
            }
            File(context.filesDir, "site_plans/$legacySite").deleteRecursively()
            if (previous == null) prefs.edit().remove("ui_language").commit()
            else prefs.edit().putString("ui_language", previous).commit()
        }
    }
}
