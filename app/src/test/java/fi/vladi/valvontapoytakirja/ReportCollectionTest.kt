package fi.vladi.valvontapoytakirja

import fi.vladi.tarkastuspoytakirja.AppLanguage
import fi.vladi.tarkastuspoytakirja.reportCollectionLabels
import fi.vladi.tarkastuspoytakirja.model.InspectionReport
import fi.vladi.tarkastuspoytakirja.model.ReportCollection
import org.junit.Assert.*
import org.junit.Test

class ReportCollectionTest {
    @Test fun searchesNameAddressDateAndLocalizedTitle() {
        val report = InspectionReport(customerName = "Rakennus Oy", siteAddress = "Katu 12 A 3",
            inspectionDate = "2026-12-03", reportType = "defects")
        assertTrue(ReportCollection.matches(report, "OY katu 03.12.2026", "fi"))
        assertTrue(ReportCollection.matches(report, "перечень дефектов", "ru"))
        assertTrue(ReportCollection.matches(report, "", "fi"))
        assertFalse(ReportCollection.matches(report, "Katu 13", "fi"))
    }
    @Test fun groupsOnlySameCustomerAndSite() {
        val first = InspectionReport(customerId = "customer", siteId = "site")
        assertEquals(ReportCollection.key(first), ReportCollection.key(first.copy(id = "another")))
        assertNotEquals(ReportCollection.key(first), ReportCollection.key(first.copy(customerId = "other")))
        assertNotEquals(ReportCollection.key(first), ReportCollection.key(first.copy(siteId = "other")))
        val manual = InspectionReport(customerName = " Customer ", siteAddress = " Street 1 ")
        assertEquals(ReportCollection.key(manual), ReportCollection.key(manual.copy(id = "new", customerName = "customer", siteAddress = "street 1")))
        assertNotEquals(ReportCollection.key(InspectionReport()), ReportCollection.key(InspectionReport()))
    }
    @Test fun computesContinuousPageNumbersIncludingMultiPageContents() {
        assertEquals(listOf(3, 5, 6), ReportCollection.startPages(listOf(2, 1, 4)))
        assertEquals(4, ReportCollection.startPages(List(21) { 1 }).first())
        assertEquals(24, ReportCollection.startPages(List(21) { 1 }).last())
    }
    @Test fun allUiLanguagesHaveCollectionLabels() {
        val values = AppLanguage.supported.map { reportCollectionLabels(it) }
        assertEquals(14, values.toSet().size)
        assertTrue(values.all { it.search.isNotBlank() && it.create.isNotBlank() && it.currentData.isNotBlank() })
    }
}
