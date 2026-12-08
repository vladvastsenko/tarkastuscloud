package fi.vladi.valvontapoytakirja.cloud

import fi.vladi.tarkastuspoytakirja.model.InspectionReport
import fi.vladi.tarkastuspoytakirja.model.InspectionObservation
import fi.vladi.tarkastuspoytakirja.plans.ReportPlanPage
import fi.vladi.tarkastuspoytakirja.plans.selectedPlanPages
import fi.vladi.tarkastuspoytakirja.plans.withPlanPages
import fi.vladi.tarkastuspoytakirja.plans.withoutSitePlanPages
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class OptionalReportPlanTest {
    private val page = ReportPlanPage("12345678-1234-1234-1234-123456789abc_0.png", "Floor 1", 0)

    @Test fun noPlanByDefaultAndAttachmentDoesNotRequirePin() {
        val report = InspectionReport(siteId = "12345678-1234-1234-1234-123456789abc")
        assertTrue(report.selectedPlanPages().isEmpty())
        val attached = report.withPlanPages(listOf(page, page))
        assertEquals(listOf(page), attached.selectedPlanPages())
        assertTrue(attached.observations.none { it.planPin != null })
        assertEquals(attached, Json.decodeFromString(InspectionReport.serializer(),
            Json.encodeToString(InspectionReport.serializer(), attached)))
    }

    @Test fun commentSurvivesLegacyDecodeAndReportUpdate() {
        val old = Json.decodeFromString(ReportPlanPage.serializer(),
            """{"snapshotName":"12345678-1234-1234-1234-123456789abc_0.png","title":"Floor 1","page":0}""")
        assertEquals("", old.comment)
        val pin = old.pin(0.2f, 0.3f)
        val report = InspectionReport(observations = listOf(InspectionObservation(planPin = pin)))
        val updated = report.withPlanPages(listOf(old.copy(comment = "Door threshold")))
        val restored = Json.decodeFromString(InspectionReport.serializer(),
            Json.encodeToString(InspectionReport.serializer(), updated))
        assertEquals("Door threshold", restored.selectedPlanPages().single().comment)
        assertEquals(pin, restored.observations.single().planPin)
    }

    @Test fun planCardLabelsCoverAllLanguages() {
        val languages = fi.vladi.tarkastuspoytakirja.AppLanguage.supported
        val labels = languages.map { fi.vladi.tarkastuspoytakirja.plans.planCardLabels(it) }
        assertEquals(25, labels.size)
        assertEquals(labels.size, labels.distinct().size)
        assertTrue(labels.all { it.edit.isNotBlank() && it.commentField.isNotBlank() && it.open.isNotBlank() })
    }

    @Test fun detachingClearsOnlyPlanReferences() {
        val item = InspectionObservation(description = "Defect", planPin = page.pin(0.5f, 0.7f))
        val report = InspectionReport(observations = listOf(item))
        assertEquals(listOf(page), report.selectedPlanPages())
        val detached = report.withPlanPages(emptyList())
        assertTrue(detached.selectedPlanPages().isEmpty())
        assertEquals(item.copy(planPin = null), detached.observations.single())
        assertTrue(detached.planPages!!.isEmpty())
    }

    @Test fun explicitEmptySelectionNeverInfersPlansFromPins() {
        val stale = InspectionReport(planPages = emptyList(), observations =
            listOf(InspectionObservation(planPin = page.pin(0.1f, 0.2f))))
        assertTrue(stale.selectedPlanPages().isEmpty())
    }
    @Test fun standalonePlanNeedsNoCustomerAndSurvivesSiteChange() {
        val direct = page.copy(snapshotName = "22345678-1234-1234-1234-123456789abc_0.png", standalone = true)
        val report = InspectionReport().withPlanPages(listOf(direct, page))
        val marked = report.copy(observations = listOf(
            InspectionObservation(planPin = direct.pin(0.3f, 0.4f)),
            InspectionObservation(planPin = page.pin(0.1f, 0.2f))
        ))
        assertTrue(marked.customerId.isBlank())
        assertTrue(marked.siteId.isBlank())
        val changed = marked.withoutSitePlanPages()
        assertEquals(listOf(direct), changed.selectedPlanPages())
        assertEquals(marked.observations[0].planPin, changed.observations[0].planPin)
        assertNull(changed.observations[1].planPin)
    }
}
