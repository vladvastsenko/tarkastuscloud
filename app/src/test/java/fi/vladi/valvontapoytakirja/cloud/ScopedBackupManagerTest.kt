package fi.vladi.valvontapoytakirja.cloud

import android.net.Uri
import fi.vladi.tarkastuspoytakirja.data.ReportRepository
import fi.vladi.tarkastuspoytakirja.model.InspectionReport
import fi.vladi.tarkastuspoytakirja.model.ReportCollection
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ScopedBackupManagerTest {
    @Test fun prohibitsFreeGroupedWriteAndRestoresWithoutReplacingOtherReports() {
        val context = RuntimeEnvironment.getApplication()
        val repo = ReportRepository(context)
        val a = InspectionReport(customerId = "client-a", siteId = "site-a", documentTitle = "Original inspection", settingsSnapshotCreated = true)
        val b = InspectionReport(customerId = "client-b", siteId = "site-b", documentTitle = "Unrelated handover")
        repo.save(a)
        repo.save(b)
        val target = File(context.cacheDir, "manager-group.zip")
        val uri = Uri.fromFile(target)
        val group = ReportCollection.key(a)
        assertThrows(IllegalStateException::class.java) {
            CloudBackupManager.backupGroupToDocument(context, uri, group) { false }
        }
        assertFalse(target.exists())
        CloudBackupManager.backupGroupToDocument(context, uri, group) { true }
        assertTrue(target.length() > 0)
        repo.deleteReport(a.id)
        CloudBackupManager.restoreFromUri(context, uri, beforeFullRestore = { fail("Scoped restore must not replace all data") })
        assertEquals(setOf(a, b), repo.listReports().toSet())
    }
}
