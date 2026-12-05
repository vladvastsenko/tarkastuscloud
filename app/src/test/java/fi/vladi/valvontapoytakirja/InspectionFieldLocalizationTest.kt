package fi.vladi.valvontapoytakirja

import fi.vladi.tarkastuspoytakirja.model.ChecklistLabels
import fi.vladi.tarkastuspoytakirja.model.FollowUpLabels
import fi.vladi.tarkastuspoytakirja.model.MeasurementLabels
import org.junit.Assert.*
import org.junit.Test

class InspectionFieldLocalizationTest {
    private val languages = listOf("nl", "pt", "cs", "sk", "hu", "ro", "bg", "hr", "sl", "el", "uk")
    private val checklist = listOf("heading", "item", "add", "result", "none", "pass", "fail", "na")
    private val measurements = listOf("heading", "parameter", "value", "unit", "limit", "add")
    private val followUp = listOf("details", "status", "priority", "responsible", "due", "recheck",
        "open", "progress", "resolved", "verified", "low", "normal", "high", "urgent", "none", "clear")

    @Test fun plannedLanguagesReturnEachFieldWithoutFallingBack() {
        for (locale in languages) {
            assertLocalized(checklist, locale, ChecklistLabels::text)
            assertLocalized(measurements, locale, MeasurementLabels::text)
            assertLocalized(followUp, locale, FollowUpLabels::text)
            assertEquals(ChecklistLabels.text("none", locale), FollowUpLabels.text("none", locale))
            assertNotEquals(ChecklistLabels.text("pass", locale), ChecklistLabels.text("fail", locale))
            assertNotEquals(FollowUpLabels.text("resolved", locale), FollowUpLabels.text("verified", locale))
        }
    }

    private fun assertLocalized(keys: List<String>, language: String, text: (String, String) -> String) {
        for (key in keys) {
            val value = text(key, language)
            assertTrue("$language/$key", value.isNotBlank())
            assertNotEquals("$language/$key", key, value)
            assertNotEquals("$language/$key", text(key, "fi"), value)
        }
    }

    @Test fun preciseLocalizedCaptionsPreserveDiacriticsAndStoredIds() {
        assertEquals("Přípustná hodnota", MeasurementLabels.text("limit", "cs"))
        assertEquals("Data reverificării", FollowUpLabels.text("recheck", "ro"))
        assertEquals("Δεν εφαρμόζεται", ChecklistLabels.text("na", "el"))
        assertEquals("Відповідає вимогам", ChecklistLabels.text("pass", "uk"))
        assertEquals(listOf("", "pass", "fail", "na"), ChecklistLabels.results)
        assertEquals(listOf("", "open", "progress", "resolved", "verified"), FollowUpLabels.statuses)
        assertEquals(listOf("", "low", "normal", "high", "urgent"), FollowUpLabels.priorities)
        assertEquals("", FollowUpLabels.value("", "nl"))
        assertEquals("future_key", FollowUpLabels.text("future_key", "nl"))
        assertEquals("Tarkistuslista", ChecklistLabels.text("heading", "unknown"))
    }
}
