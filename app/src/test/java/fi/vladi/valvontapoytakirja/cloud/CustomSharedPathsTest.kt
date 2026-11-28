package fi.vladi.valvontapoytakirja.cloud

import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import fi.vladi.valvontapoytakirja.*

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CustomSharedPathsTest {
    @Test fun onlyDocumentAndReferencedAttachmentsAreSelected() {
        val root = java.nio.file.Files.createTempDirectory("custom-sync").toFile()
        try {
            val store = CustomStore(File(root, "custom_reports"))
            val name = "12345678-1234-1234-1234-123456789abc.png"
            val doc = CustomDocument(attachments = mapOf("photo" to listOf(name)))
            store.saveTemplate(CustomTemplate())
            store.saveDocument(doc)
            store.rememberEditor("d:" + doc.id)
            val paths = CloudSyncManager.referencedCustomPaths(root)
            assertEquals(2, paths.size)
            assertTrue(paths.contains("custom_reports/$name"))
            assertTrue(paths.all { CloudSyncManager.isSharedPath(it) })
            assertEquals(1, paths.count { CloudSyncManager.customDocumentPath(it) })
            assertFalse(CloudSyncManager.isSharedPath("custom_reports/library.json"))
            assertFalse(CloudSyncManager.isSharedPath("custom_reports/active-editor"))
            assertFalse(CloudSyncManager.isSharedPath("custom_reports/records/ready"))
            assertFalse(CloudSyncManager.isSharedPath("custom_reports/records/t-" + "a".repeat(64) + ".json"))
            assertFalse(CloudSyncManager.isSharedPath("custom_reports/records/d-" + "a".repeat(64) + ".json.deleted"))
        } finally { root.deleteRecursively() }
    }
}
