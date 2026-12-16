package fi.vladi.valvontapoytakirja

import fi.vladi.tarkastuspoytakirja.model.CustomReportField
import fi.vladi.tarkastuspoytakirja.model.SiteFieldDefinition
import fi.vladi.tarkastuspoytakirja.model.SiteFieldSnapshots
import org.junit.Assert.*
import org.junit.Test

class SiteFieldSnapshotsTest {
    @Test fun mergesStableIdsWithoutReplacingReportSnapshots() {
        val original = listOf(
            CustomReportField(id = "manual", label = "Floor", value = "manual 3"),
            CustomReportField(id = "linked", label = "Old room label", value = "11", sourceDefinitionId = "room"),
            CustomReportField(id = "historical", label = "Removed definition", value = "10", sourceDefinitionId = "old")
        )
        val catalog = listOf(SiteFieldDefinition("room", "Renamed room"), SiteFieldDefinition("floor", "Floor"),
            SiteFieldDefinition("floor", "Duplicate id"), SiteFieldDefinition("empty", ""), SiteFieldDefinition("", "Invalid"))
        assertTrue(SiteFieldSnapshots.hasMissing(original, catalog))
        val merged = SiteFieldSnapshots.addMissing(original, catalog)
        assertEquals(original, merged.take(3))
        assertEquals("floor", merged.last().sourceDefinitionId)
        assertEquals("Floor", merged.last().label)
        assertEquals("", merged.last().value)
        assertEquals(4, merged.size)
        assertFalse(SiteFieldSnapshots.hasMissing(merged, catalog))
        assertSame(merged, SiteFieldSnapshots.addMissing(merged, catalog))
    }

    @Test fun onlySiteSnapshotsProtectAgainstChangingObject() {
        val independent = CustomReportField(label = "Manual", value = "Do not remove")
        val link = CustomReportField(label = "Room", sourceDefinitionId = "room")
        assertFalse(SiteFieldSnapshots.hasFilledSiteFields(listOf(independent, link)))
        assertTrue(SiteFieldSnapshots.hasFilledSiteFields(listOf(independent, link.copy(value = "11"))))
        assertEquals(listOf(independent), SiteFieldSnapshots.independentFields(listOf(independent, link)))
    }
}
