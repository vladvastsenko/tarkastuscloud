package fi.vladi.valvontapoytakirja.cloud

import androidx.documentfile.provider.DocumentFile
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File
import java.security.MessageDigest

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DocumentTransferIntegrationTest {
    @Test fun roundTripAndRejectChangedOrMissingSource() {
        val context = RuntimeEnvironment.getApplication()
        val root = java.nio.file.Files.createTempDirectory("document-transfer").toFile()
        try {
            val a = File(root,"a.json").apply { writeText("first version") }
            val b = File(root,"b.json")
            val c = File(root,"c.json")
            fun hash(file: File) = MessageDigest.getInstance("SHA-256")
                .digest(file.readBytes()).joinToString("") { "%02x".format(it) }
            CloudSyncManager.readVerifiedDocument(context, DocumentFile.fromFile(a), b, hash(a))
            assertArrayEquals(a.readBytes(), b.readBytes())
            b.writeText("second version")
            CloudSyncManager.readVerifiedDocument(context, DocumentFile.fromFile(b), c, hash(b))
            assertArrayEquals(b.readBytes(), c.readBytes())
            val oldHash = hash(b)
            b.writeText("concurrent change")
            val staging = File(root,"stage.tmp")
            assertTrue(runCatching {
                CloudSyncManager.readVerifiedDocument(context, DocumentFile.fromFile(b), staging, oldHash)
            }.isFailure)
            assertFalse(staging.exists())
            assertEquals("second version", c.readText())
            b.delete()
            assertTrue(runCatching {
                CloudSyncManager.readVerifiedDocument(context, DocumentFile.fromFile(b), staging, oldHash)
            }.isFailure)
            assertFalse(staging.exists())
        } finally { root.deleteRecursively() }
    }
}
