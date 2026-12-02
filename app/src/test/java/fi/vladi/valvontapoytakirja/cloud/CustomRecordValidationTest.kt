package fi.vladi.valvontapoytakirja.cloud

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import fi.vladi.valvontapoytakirja.*
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
class CustomRecordValidationTest {
    @Test fun planImagesAndCommentSurviveCustomBackup() {
        val root = java.nio.file.Files.createTempDirectory("custom-plan-backup").toFile()
        try {
            val source = File(root, "source").apply { mkdirs() }
            val restored = File(root, "restored").apply { mkdirs() }
            val plan = fi.vladi.tarkastuspoytakirja.plans.ReportPlanPage(
                "12345678-1234-1234-1234-123456789abc_0.png", "Floor", 0,
                standalone = true, annotatedSnapshotName = "22345678-1234-1234-1234-123456789abc_0.png", comment = "Door")
            val doc = CustomDocument(planPages = listOf(plan))
            val dir = File(source, "custom_reports/${doc.id}/plans").apply { mkdirs() }
            val image = android.graphics.Bitmap.createBitmap(32, 16, android.graphics.Bitmap.Config.ARGB_8888)
            try {
                image.eraseColor(android.graphics.Color.WHITE)
                File(dir, plan.snapshotName).outputStream().use { assertTrue(image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)) }
                image.eraseColor(android.graphics.Color.RED)
                File(dir, plan.annotatedSnapshotName).outputStream().use { assertTrue(image.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)) }
            } finally { image.recycle() }
            CustomStore(File(source, "custom_reports")).saveDocument(doc)
            val paths = CloudSyncManager.referencedCustomPaths(source)
            assertEquals(3, paths.size)
            val record = paths.single { CloudSyncManager.customDocumentPath(it) }
            CloudSyncManager.validateCustomRecord(record, File(source, record).readBytes(), source)
            val zip = File(root, "backup.zip")
            writeBackupArchive(source, zip)
            extractBackup(zip.inputStream(), restored)
            assertEquals(doc, CustomStore(File(restored, "custom_reports")).load().documents.single())
            paths.forEach { assertArrayEquals(File(source, it).readBytes(), File(restored, it).readBytes()) }
            CloudSyncManager.validateCustomRecord(record, File(restored, record).readBytes(), restored)
            val annotationPath = "custom_reports/${doc.id}/plans/${plan.annotatedSnapshotName}"
            assertTrue(File(restored, annotationPath).delete())
            assertTrue(runCatching { CloudSyncManager.validateCustomRecord(record, File(restored, record).readBytes(), restored) }.isFailure)
        } finally { root.deleteRecursively() }
    }

    @Test fun validatesIdentityAndRejectsMissingAttachments() {
        val root = java.nio.file.Files.createTempDirectory("custom-validation").toFile()
        try {
            val store = CustomStore(File(root, "custom_reports"))
            val doc = CustomDocument()
            store.saveDocument(doc)
            val path = CloudSyncManager.referencedCustomPaths(root).single()
            val bytes = File(root,path).readBytes()
            CloudSyncManager.validateCustomRecord(path,bytes,root)
            assertTrue(runCatching {
                CloudSyncManager.validateCustomRecord("custom_reports/records/d-" + "0".repeat(64) + ".json",bytes,root)
            }.isFailure)
            store.saveDocument(doc.copy(attachments = mapOf("photo" to listOf("12345678-1234-1234-1234-123456789abc.png"))))
            assertTrue(runCatching {
                CloudSyncManager.validateCustomRecord(path,File(root,path).readBytes(),root)
            }.isFailure)
        } finally { root.deleteRecursively() }
    }
}
