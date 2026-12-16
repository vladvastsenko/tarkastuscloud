package fi.vladi.valvontapoytakirja

import fi.vladi.tarkastuspoytakirja.model.AppSettings
import fi.vladi.tarkastuspoytakirja.model.InspectionReport
import fi.vladi.tarkastuspoytakirja.model.PdfDetail
import fi.vladi.tarkastuspoytakirja.model.PdfPages
import fi.vladi.tarkastuspoytakirja.model.PdfPlacement
import fi.vladi.tarkastuspoytakirja.model.PdfPlacementSettings
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test

class CloudPdfPlacementTest {
    @Test fun legacyJsonUsesNullAndIndependentDetailsSurviveSerialization() {
        val json = Json { ignoreUnknownKeys = true }
        assertNull(json.decodeFromString<AppSettings>("{}").pdfPlacement)
        assertNull(json.decodeFromString<InspectionReport>("{}").pdfPlacementOverride)
        val parent = PdfPlacementSettings().with(PdfDetail.FOOTER, PdfPlacement(top = true, right = true, pages = PdfPages.FIRST))
        val child = parent.with(PdfDetail.LOGO, PdfPlacement(visible = false))
        assertEquals(parent, json.decodeFromString<AppSettings>(json.encodeToString(AppSettings(pdfPlacement = parent))).pdfPlacement)
        assertEquals(child, json.decodeFromString<InspectionReport>(json.encodeToString(InspectionReport(pdfPlacementOverride = child))).pdfPlacementOverride)
        assertTrue(parent[PdfDetail.LOGO].visible)
        assertFalse(child[PdfDetail.LOGO].visible)
        assertEquals(parent[PdfDetail.FOOTER], child[PdfDetail.FOOTER])
    }

    @Test fun firstAndLastBothMatchAOnePageReport() {
        for (scope in PdfPages.entries) assertTrue(scope.shows(first = true, last = true))
        assertFalse(PdfPages.FIRST.shows(first = false, last = true))
        assertFalse(PdfPages.LAST.shows(first = true, last = false))
        assertTrue(PdfPages.ALL.shows(first = false, last = false))
    }
}
