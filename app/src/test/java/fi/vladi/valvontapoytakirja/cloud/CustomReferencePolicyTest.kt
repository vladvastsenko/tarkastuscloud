package fi.vladi.valvontapoytakirja.cloud

import org.junit.Assert.*
import org.junit.Test
import fi.vladi.valvontapoytakirja.CustomDocument
import kotlinx.serialization.json.Json
import java.security.MessageDigest

class CustomReferencePolicyTest {
    @Test fun onlyExplicitReferencesAreReturned() {
        val name = "12345678-1234-1234-1234-123456789abc.png"
        val doc = CustomDocument(attachments = mapOf("photo" to listOf(name)))
        val hash = MessageDigest.getInstance("SHA-256").digest(doc.id.toByteArray())
            .joinToString("") { "%02x".format(it.toInt() and 255) }
        val path = "custom_reports/records/d-$hash.json"
        fun bytes(value: CustomDocument) = Json.encodeToString(CustomDocument.serializer(), value).encodeToByteArray()
        assertEquals(setOf("custom_reports/$name"), CloudSyncManager.customReferences(path, bytes(doc)))
        val plan = fi.vladi.tarkastuspoytakirja.plans.ReportPlanPage(
            "12345678-1234-1234-1234-123456789abc_0.png", "Floor", 0,
            standalone = true, annotatedSnapshotName = "22345678-1234-1234-1234-123456789abc_0.png", comment = "Door")
        val prefix = "custom_reports/${doc.id}/plans/"
        val planned = doc.copy(planPages = listOf(plan))
        assertEquals(setOf("custom_reports/$name", prefix + plan.snapshotName, prefix + plan.annotatedSnapshotName),
            CloudSyncManager.customReferences(path, bytes(planned)))
        assertTrue(CloudSyncManager.isSharedPath(prefix + plan.snapshotName))
        assertFalse(CloudSyncManager.isSharedPath(prefix + "../invalid.png"))
        assertTrue(runCatching { CloudSyncManager.customReferences(path, bytes(planned.copy(
            planPages = listOf(plan.copy(annotatedSnapshotName = "../bad.png"))))) }.isFailure)
        assertTrue(runCatching { CloudSyncManager.customReferences(path, bytes(doc.copy(attachments = mapOf("photo" to listOf("../settings/logo.png"))))) }.isFailure)
    }
}
