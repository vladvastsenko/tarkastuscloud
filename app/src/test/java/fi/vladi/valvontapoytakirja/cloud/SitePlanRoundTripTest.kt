package fi.vladi.valvontapoytakirja.cloud

import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.net.Uri
import fi.vladi.tarkastuspoytakirja.model.InspectionObservation
import fi.vladi.tarkastuspoytakirja.model.InspectionReport
import fi.vladi.tarkastuspoytakirja.plans.PlanPinStore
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
            val record = report.copy(observations = listOf(InspectionObservation(description = "Defect", planPin = pin)))
            val reportFile = File(a, "tarkastus_reports/${report.id}.json")
            reportFile.writeText(Json.encodeToString(InspectionReport.serializer(), record))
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
            val restored = Json.decodeFromString(InspectionReport.serializer(), File(b, reportFile.relativeTo(a).path).readText())
            assertEquals(record, restored)
            assertTrue(File(b, planPath).delete())
            val restoredImage = checkNotNull(PlanPinStore.load(context(b), report.id, pin.snapshotName))
            assertEquals(64, restoredImage.width)
            assertEquals(32, restoredImage.height)
            restoredImage.recycle()
        } finally { root.deleteRecursively() }
    }
}
