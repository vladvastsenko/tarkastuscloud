package fi.vladi.valvontapoytakirja.cloud

import org.junit.Assert.*
import org.junit.Test

class SharedPathPolicyTest {
    @Test fun permitsReportSnapshotsAndAttachments() {
        for (path in listOf("customers/c.json", "customer_sites/s.json",
            "tarkastus_reports/r.json",
            "tarkastus_reports/r/photos/p.jpeg", "tarkastus_reports/r/logo.png")) {
            assertTrue(path, CloudSyncManager.isSharedPath(path))
        }
    }

    @Test fun excludesPrivateAndIncompleteFiles() {
        for (path in listOf("app_settings.json", "settings/logo.png",
            "inspectors/i.json", "inspectors/signatures/s.png", "templates/t.json",
            "tarkastus_templates/t.json", "tarkastus_reports/r.json.bak", "tarkastus_reports/r/photos/p.jpg.sync_tmp", "reports/r.json",
            "tarkastus_reports/../r.json", "/tarkastus_reports/r.json", "tarkastus_reports//r.json", "tarkastus_reports/r\\x.json")) {
            assertFalse(path, CloudSyncManager.isSharedPath(path))
        }
    }
}
