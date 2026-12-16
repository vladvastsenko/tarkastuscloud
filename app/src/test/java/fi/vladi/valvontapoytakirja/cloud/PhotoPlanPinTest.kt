package fi.vladi.valvontapoytakirja.cloud

import fi.vladi.tarkastuspoytakirja.model.InspectionObservation
import fi.vladi.tarkastuspoytakirja.model.InspectionReport
import fi.vladi.tarkastuspoytakirja.model.ReportPhoto
import fi.vladi.tarkastuspoytakirja.plans.ReportPlanPage
import fi.vladi.tarkastuspoytakirja.plans.numberedPlanPins
import fi.vladi.tarkastuspoytakirja.plans.selectedPlanPages
import fi.vladi.tarkastuspoytakirja.plans.withInspectionPlanPin
import fi.vladi.tarkastuspoytakirja.plans.withPlanPages
import fi.vladi.tarkastuspoytakirja.plans.withoutSitePlanPages
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class PhotoPlanPinTest {
    private val page = ReportPlanPage("12345678-1234-1234-1234-123456789abc_0.png", "Floor 1", 0)
    private val local = page.copy(snapshotName = "22345678-1234-1234-1234-123456789abc_0.png", standalone = true)

    @Test fun independentlyPersistsPhotoAndObservationByIdAfterReorderAndRestoresLegacyPhoto() {
        val old = Json.decodeFromString(ReportPhoto.serializer(), """{"id":"photo","filePath":"photo.jpg","caption":"Door"}""")
        assertNull(old.planPin)
        val sibling = ReportPhoto(id = "sibling", filePath = "sibling.jpg")
        val item = InspectionObservation(id = "observation", photos = listOf(old, sibling))
        val report = InspectionReport(observations = listOf(item, InspectionObservation())).withPlanPages(listOf(page, local))
        val point = page.pin(0.1f, 0.2f)
        val photoPoint = local.pin(0.8f, 0.7f)
        val marked = report.withInspectionPlanPin(item.id, pin = point).withInspectionPlanPin(item.id, old.id, photoPoint)
        assertSame(marked, marked.withInspectionPlanPin(item.id, sibling.id, page.copy(page = 2).pin(0.2f, 0.4f)))
        assertSame(marked, marked.withInspectionPlanPin("unknown", old.id, photoPoint))
        assertEquals(listOf("1", "1.1"), marked.numberedPlanPins().map { it.label })
        val restored = Json.decodeFromString(InspectionReport.serializer(),
            Json.encodeToString(InspectionReport.serializer(), marked))
        assertEquals(point, restored.observations.first().planPin)
        assertEquals(old.copy(planPin = photoPoint), restored.observations.first().photos.first())
        assertNull(restored.observations.first().photos[1].planPin)
        val reordered = restored.copy(observations = listOf(restored.observations.last(),
            restored.observations.first().copy(photos = restored.observations.first().photos.reversed())))
        assertEquals(listOf("2", "2.2"), reordered.numberedPlanPins().map { it.label })
        assertEquals(old.id, reordered.numberedPlanPins().last().photoId)
        assertEquals(point, restored.withInspectionPlanPin(item.id, old.id, null).observations.first().planPin)
        assertEquals(photoPoint, restored.withInspectionPlanPin(item.id, pin = null).observations.first().photos.first().planPin)
        val photoDeleted = restored.copy(observations = listOf(restored.observations.first().copy(photos = listOf(sibling))))
        assertEquals(listOf("1"), photoDeleted.numberedPlanPins().map { it.label })
    }

    @Test fun pageAndSiteDetachClearBothMarkerTypesWithoutChangingImagesOrCaptions() {
        val photo = ReportPhoto(id = "photo", filePath = "original.jpg", annotatedPath = "fixed.jpg", caption = "Door")
        val sitePhoto = photo.copy(planPin = page.pin(0.25f, 0.3f))
        val report = InspectionReport(observations = listOf(
            InspectionObservation(planPin = local.pin(0.2f, 0.3f), photos = listOf(sitePhoto))
        )).withPlanPages(listOf(page, local))
        assertEquals(listOf(page, local), report.selectedPlanPages())
        val detached = report.withoutSitePlanPages()
        assertEquals(listOf(local), detached.selectedPlanPages())
        assertEquals(photo, detached.observations.single().photos.single())
        assertEquals(1, detached.numberedPlanPins().size)
        val emptied = detached.withPlanPages(emptyList())
        assertEquals(photo, emptied.observations.single().photos.single())
        assertTrue(emptied.numberedPlanPins().isEmpty())
    }
}
