package fi.vladi.valvontapoytakirja

import fi.vladi.tarkastuspoytakirja.AppLanguage
import fi.vladi.tarkastuspoytakirja.reportCollectionLabels
import fi.vladi.tarkastuspoytakirja.model.InspectionReport
import fi.vladi.tarkastuspoytakirja.model.ReportCollection
import fi.vladi.tarkastuspoytakirja.model.ReportTypes
import org.junit.Assert.*
import org.junit.Test

class ReportCollectionTest {
    @Test fun searchesNameAddressDateAndLocalizedTitle() {
        val report = InspectionReport(customerName = "Rakennus Oy", siteAddress = "Katu 12 A 3",
            createdAt = "2026-12-02", inspectionDate = "2026-12-03", reportType = "defects")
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
    @Test fun linksManuallyEnteredReportsOnlyToALinkedSiteWithCorroboratingDetails() {
        val linked = InspectionReport(id = "linked", customerId = "customer", siteId = "site",
            customerName = "Customer", siteName = "North", siteAddress = "Katu 1", reportType = "inspection")
        val entered = linked.copy(id = "manual", siteId = "",
            customerName = " customer ", siteName = " north ", siteAddress = "KATU  1", reportType = "handover")
        val addressOnly = linked.copy(id = "address-only", siteId = "", siteName = "", reportType = "freeform")
        val sameSiteWithEditedSnapshot = linked.copy(id = "edited", siteAddress = "Changed site address")
        val distinctSite = linked.copy(id = "different", siteId = "other", siteAddress = "Katu 2")
        val source = listOf(entered, linked, addressOnly, sameSiteWithEditedSnapshot, distinctSite)
        val candidates = ReportCollection.groups(source).getValue(ReportCollection.key(linked))
        assertEquals(listOf(entered, linked, addressOnly, sameSiteWithEditedSnapshot), candidates)

        val selected = ReportCollection.orderedSelection(candidates, listOf("manual", "linked", "manual", "different"))
        assertEquals(listOf(entered, linked), selected)
        assertTrue(ReportCollection.canCombine(selected, source))
        assertFalse(ReportCollection.canCombine(listOf(entered, distinctSite), source))
        val noClientId = entered.copy(customerId = "")
        assertFalse(ReportCollection.canCombine(listOf(noClientId, linked), source + noClientId))
        assertFalse(ReportCollection.canCombine(listOf(linked, linked), source))
    }

    @Test fun keepsAmbiguousOrContradictorySitesSeparateEvenWhenOnlyASubsetIsSelected() {
        val linked = InspectionReport(id = "linked", customerId = "customer", siteId = "site",
            customerName = "Customer", siteName = "North", siteAddress = "Katu 1")
        val duplicateLabel = linked.copy(id = "another", siteId = "another-site")
        val manual = linked.copy(id = "manual", customerId = "", siteId = "")
        val otherCustomer = linked.copy(id = "owner-conflict", customerId = "other", siteId = "")
        val otherBuilding = linked.copy(id = "site-conflict", siteId = "", siteName = "South")
        val unassigned = InspectionReport(id = "unassigned")
        val ambiguousList = listOf(linked, duplicateLabel, manual, otherCustomer, otherBuilding, unassigned)
        assertEquals(6, ReportCollection.groups(ambiguousList).size)
        assertFalse(ReportCollection.canCombine(listOf(linked, manual), ambiguousList))
        assertFalse(ReportCollection.canCombine(listOf(linked, otherCustomer), listOf(linked, otherCustomer)))
        assertFalse(ReportCollection.canCombine(listOf(linked, otherBuilding), listOf(linked, otherBuilding)))
        assertFalse(ReportCollection.canCombine(listOf(linked, duplicateLabel), ambiguousList))
    }

    @Test fun aStableSiteIdToleratesIncompleteCustomerSnapshotsButNotConflictingBindings() {
        val linked = InspectionReport(id = "linked", customerId = "customer", siteId = "stable-site",
            customerName = "Previous Customer Name", siteName = "North", siteAddress = "Katu 1")
        val missingCustomer = linked.copy(id = "missing", customerId = "", customerName = "Updated Customer Name")
        val renamed = linked.copy(id = "renamed", customerName = "Updated Customer Name", siteAddress = "New address")
        val conflicts = linked.copy(id = "conflicting", customerId = "other-customer")
        val sameSite = listOf(linked, missingCustomer, renamed)
        assertEquals(1, ReportCollection.groups(sameSite).size)
        assertTrue(ReportCollection.canCombine(sameSite, sameSite))
        assertTrue(ReportCollection.canCombine(listOf(renamed, linked), sameSite))
        assertFalse(ReportCollection.canCombine(listOf(linked, missingCustomer))) // No full source.
        val contested = sameSite + conflicts
        assertEquals(3, ReportCollection.groups(contested).size)
        assertFalse(ReportCollection.canCombine(listOf(linked, missingCustomer), contested))
        assertFalse(ReportCollection.canCombine(listOf(linked, conflicts), contested))
    }

    @Test fun computesContinuousPageNumbersIncludingMultiPageContents() {
        assertEquals(listOf(3, 5, 6), ReportCollection.startPages(listOf(2, 1, 4)))
        assertEquals(4, ReportCollection.startPages(List(21) { 1 }).first())
        assertEquals(24, ReportCollection.startPages(List(21) { 1 }).last())
    }
    @Test fun allUiLanguagesHaveCollectionLabels() {
        val values = AppLanguage.supported.map { reportCollectionLabels(it) }
        assertEquals(25, values.size)
        assertEquals(values.size, values.toSet().size)
        assertTrue(values.all { it.search.isNotBlank() && it.create.isNotBlank() && it.currentData.isNotBlank() })
    }

    @Test fun preparedPresetTitlesCoverEachNewLocaleWithoutChangingUserText() {
        val newLocales = listOf("nl", "pt", "cs", "sk", "hu", "ro", "bg", "hr", "sl", "el", "uk")
        for (locale in newLocales) {
            for (id in ReportTypes.ids) {
                val title = ReportTypes.title(id, locale)
                assertTrue("$locale/$id", title.isNotBlank())
                assertNotEquals("$locale/$id", ReportTypes.title(id, "fi"), title)
                assertNotEquals("$locale/$id", ReportTypes.title(id, "en"), title)
            }
            assertEquals(ReportTypes.title("inspection", locale), ReportTypes.title("unknown-legacy-id", locale))
            assertEquals("Oma otsikko Δ", ReportTypes.title(InspectionReport(documentTitle = "Oma otsikko Δ"), locale))
        }
    }
}
