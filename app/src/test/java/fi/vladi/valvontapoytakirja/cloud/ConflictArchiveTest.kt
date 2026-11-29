package fi.vladi.valvontapoytakirja.cloud

import org.junit.Assert.*
import org.junit.Test
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.security.MessageDigest
import java.util.zip.ZipFile

class ConflictArchiveTest {
    @get:Rule val folder = TemporaryFolder()
    private fun hash(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    @Test fun archiveRetainsBothReportAndPhotoVersions() {
        val report = "tarkastus_reports/report.json"
        val photo = "tarkastus_reports/report/photos/photo.jpg"
        val local = mapOf(report to "local report".toByteArray(), photo to byteArrayOf(1,2))
        val remote = mapOf(report to "remote report".toByteArray(), photo to byteArrayOf(3,4))
        val archive = folder.newFile("conflict.zip")
        CloudSyncManager.writeConflictArchive(archive, local.mapValues { hash(it.value) }, remote.mapValues { hash(it.value) },
            { local.getValue(it).inputStream() }, { remote.getValue(it).inputStream() })
        ZipFile(archive).use { zip ->
            for ((side, files) in listOf("local" to local, "remote" to remote)) {
                for ((path, bytes) in files) {
                    assertArrayEquals(bytes, zip.getInputStream(zip.getEntry("$side/$path")).use { it.readBytes() })
                }
            }
        }
    }

    @Test fun changedSourceDiscardsIncompleteArchive() {
        val archive = folder.newFile("conflict.zip")
        val path = "tarkastus_reports/report.json"
        try {
            CloudSyncManager.writeConflictArchive(archive, mapOf(path to hash(byteArrayOf(1))), emptyMap(),
                { byteArrayOf(2).inputStream() }, { error("Unexpected remote read") })
            fail("Expected checksum failure")
        } catch (_: IllegalStateException) {
            assertFalse(archive.exists())
        }
    }
}
