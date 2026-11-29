package fi.vladi.valvontapoytakirja.cloud

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class InterruptedSyncRecoveryTest {
    @get:Rule val folder = TemporaryFolder()

    @Test fun interruptedReplacementRestoresOriginalPhoto() {
        val backup = folder.newFile("photo.jpg.sync_backup")
        val bytes = byteArrayOf(1, 2, 3, 4)
        backup.writeBytes(bytes)
        val target = File(folder.root, "photo.jpg")
        assertTrue(CloudSyncManager.restoreInterruptedLocalFile(backup, target))
        assertArrayEquals(bytes, target.readBytes())
        assertFalse(backup.exists())
    }

    @Test fun recoveryNeverOverwritesNewerPhoto() {
        val backup = folder.newFile("photo.jpg.sync_backup").apply { writeText("old") }
        val target = folder.newFile("photo.jpg").apply { writeText("new") }
        assertFalse(CloudSyncManager.restoreInterruptedLocalFile(backup, target))
        assertEquals("new", target.readText())
        assertEquals("old", backup.readText())
    }

    @Test fun missingBackupDoesNotCreateEmptyReport() {
        val backup = File(folder.root, "report.json.sync_backup")
        val target = File(folder.root, "report.json")
        assertFalse(CloudSyncManager.restoreInterruptedLocalFile(backup, target))
        assertFalse(target.exists())
    }
}
