package fi.vladi.valvontapoytakirja.cloud

import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.net.Uri
import fi.vladi.tarkastuspoytakirja.model.InspectionObservation
import fi.vladi.tarkastuspoytakirja.model.InspectionReport
import fi.vladi.tarkastuspoytakirja.plans.PlanPinStore
import fi.vladi.tarkastuspoytakirja.plans.ReportPlanPage
import fi.vladi.tarkastuspoytakirja.plans.selectedPlanPages
import fi.vladi.tarkastuspoytakirja.plans.SitePlanStore
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.nio.file.Files
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SitePlanRoundTripTest {
    private fun context(dir: File): Context = object : ContextWrapper(RuntimeEnvironment.getApplication()) {
        override fun getFilesDir(): File = dir
    }

    @Test fun oldObservationHasNoPin() {
        assertNull(Json.decodeFromString(InspectionObservation.serializer(), "{}").planPin)
    }

    @Test fun plansAndPinnedPageSurviveBackupAndAreShared() {
        val root = Files.createTempDirectory("site-plan-roundtrip").toFile()
        try {
            val a = File(root, "a").apply { mkdirs() }
            val b = File(root, "b").apply { mkdirs() }
            val source = File(root, "plan.png")
            Bitmap.createBitmap(64, 32, Bitmap.Config.ARGB_8888).apply {
                eraseColor(android.graphics.Color.WHITE)
                source.outputStream().use { assertTrue(compress(Bitmap.CompressFormat.PNG, 100, it)) }
                recycle()
            }
            val site = UUID.randomUUID().toString()
            val plan = SitePlanStore.importPlan(context(a), site, Uri.fromFile(source), "Apartment A 12")
            assertEquals(1, SitePlanStore.pages(plan))
            val report = InspectionReport(siteId = site)
            val image = SitePlanStore.render(plan, 0)
            val pin = try { PlanPinStore.save(context(a), report.id, plan, 0, image, 0.25f, 0.75f) }
                finally { image.recycle() }
            val originalPage = ReportPlanPage(pin.snapshotName, pin.title, pin.page)
            val annotation = PlanPinStore.annotationTarget(context(a), report.id, originalPage)
            val painted = checkNotNull(PlanPinStore.load(context(a), report.id, pin.snapshotName))
            try {
                val mutable = painted.copy(Bitmap.Config.ARGB_8888, true)
                try {
                    mutable.setPixel(0, 0, android.graphics.Color.RED)
                    annotation.outputStream().use { assertTrue(mutable.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                } finally { mutable.recycle() }
            } finally { painted.recycle() }
            val markedPage = originalPage.copy(annotatedSnapshotName = annotation.name, comment = "Defect near entrance")
            assertEquals(annotation.name, markedPage.annotationName())
            assertNull(originalPage.copy(annotatedSnapshotName = "../bad.png").annotationName())
            assertNull(originalPage.copy(annotatedSnapshotName = originalPage.snapshotName).annotationName())
            val annotationPath = annotation.relativeTo(a).invariantSeparatorsPath
            assertTrue(CloudSyncManager.isSharedPath(annotationPath))
            val record = report.copy(planPages = listOf(markedPage), observations = listOf(InspectionObservation(description = "Defect", planPin = pin)))
            val reportFile = File(a, "tarkastus_reports/${report.id}.json")
            val repository = fi.vladi.tarkastuspoytakirja.data.ReportRepository(context(a))
            repository.save(record)
            val originalPhoto = fi.vladi.tarkastuspoytakirja.model.ReportPhoto(filePath = source.absolutePath, planPin = pin)
            val withPhotoPin = record.copy(observations = record.observations.map { it.copy(photos = listOf(originalPhoto)) })
            repository.saveTemplate(withPhotoPin, "No inherited plan pins")
            val template = repository.listTemplates().single()
            assertTrue(template.planPages!!.isEmpty())
            assertNull(template.observations.single().planPin)
            assertTrue(template.observations.single().photos.isEmpty())
            assertTrue(source.isFile)
            assertEquals(record, fi.vladi.tarkastuspoytakirja.data.ReportRepository(context(a)).listReports().single { it.id == report.id })
            val planPath = plan.file.relativeTo(a).invariantSeparatorsPath
            val snapshot = checkNotNull(PlanPinStore.file(context(a), report.id, pin.snapshotName))
            val snapshotPath = snapshot.relativeTo(a).invariantSeparatorsPath
            assertTrue(CloudSyncManager.isSharedPath(planPath))
            assertTrue(CloudSyncManager.isSharedPath(snapshotPath))
            assertFalse(CloudSyncManager.isSharedPath("site_plans/../bad.pdf"))
            assertFalse(CloudSyncManager.isSharedPath("site_plans/$site/private.json"))
            assertFalse(CloudSyncManager.isSharedPath("tarkastus_reports/${report.id}/plans/../../bad.png"))
            assertFalse(CloudSyncManager.isSharedPath("tarkastus_reports/${report.id}/plans/private.png"))
            val zip = File(root, "backup.zip")
            writeBackupArchive(a, zip)
            extractBackup(zip.inputStream(), b)
            assertArrayEquals(plan.file.readBytes(), File(b, planPath).readBytes())
            assertArrayEquals(snapshot.readBytes(), File(b, snapshotPath).readBytes())
            assertArrayEquals(annotation.readBytes(), File(b, annotationPath).readBytes())
            val restored = Json.decodeFromString(InspectionReport.serializer(), File(b, reportFile.relativeTo(a).path).readText())
            assertEquals(record, restored)
            assertEquals(record, fi.vladi.tarkastuspoytakirja.data.ReportRepository(context(b)).listReports().single { it.id == report.id })
            repository.save(record.copy(planPages = emptyList()))
            assertTrue(plan.file.isFile)
            assertTrue(File(b, planPath).delete())
            val restoredImage = checkNotNull(PlanPinStore.load(context(b), report.id, pin.snapshotName))
            assertEquals(64, restoredImage.width)
            assertEquals(32, restoredImage.height)
            assertNotEquals(android.graphics.Color.RED, restoredImage.getPixel(0, 0))
            restoredImage.recycle()
            val display = checkNotNull(PlanPinStore.loadDisplay(context(b), report.id, restored.selectedPlanPages().single()))
            assertEquals(android.graphics.Color.RED, display.getPixel(0, 0))
            display.recycle()
            val restoredAnnotation = File(b, annotationPath)
            restoredAnnotation.writeText("damaged image")
            assertEquals(snapshot.name, PlanPinStore.displayFile(context(b), report.id, markedPage)?.name)
            val fallback = checkNotNull(PlanPinStore.loadDisplay(context(b), report.id, markedPage))
            try { assertNotEquals(android.graphics.Color.RED, fallback.getPixel(0, 0)) } finally { fallback.recycle() }
            val reset = checkNotNull(PlanPinStore.loadDisplay(context(b), report.id, originalPage))
            assertNotEquals(android.graphics.Color.RED, reset.getPixel(0, 0))
            reset.recycle()
        } finally { root.deleteRecursively() }
    }
}
