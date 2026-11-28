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
class CustomRecordValidationTest {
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
