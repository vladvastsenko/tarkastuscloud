package fi.vladi.valvontapoytakirja.cloud

import fi.vladi.tarkastuspoytakirja.model.*
import fi.vladi.tarkastuspoytakirja.plans.ReportPlanPage
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.UUID
import java.util.zip.ZipFile

class ScopedBackupTest {
    private val customer = "customer-1"
    private val site = "site-1"
    private val snapshot = "${UUID.randomUUID()}_0.png"
    private val photoPath = "tarkastus_reports/report-1/photos/source.jpg"
    private val editedPath = "tarkastus_reports/report-1/photos/annotation.png"
    private val signature = "settings/signature_1.png"
    private val logo = "settings/logo_1.png"

    private fun File.write(path: String, data: String): File = File(this, path).apply {
        parentFile?.mkdirs()
        writeText(data)
    }

    private fun fixture(root: File): List<InspectionReport> {
        val image = root.write(photoPath, "photo bytes")
        val edited = root.write(editedPath, "annotated bytes")
        val inspector = root.write(signature, "signature bytes")
        val logoFile = root.write(logo, "logo bytes")
        root.write("tarkastus_reports/report-1/plans/$snapshot", "plan attachment bytes")
        root.write("tarkastus_reports/stray.json", "{}")
        root.write("app_settings.json", Json.encodeToString(AppSettings(
            signatureImagePath = inspector.path, logoPath = logoFile.path, inspectorName = "Inspector A"
        )))
        root.write("settings/never-copy.png", "unrelated media")
        root.write("customers/$customer.json", Json.encodeToString(CustomerProfile(id = customer, name = "Duplicate name")))
        root.write("customers/customer-2.json", Json.encodeToString(CustomerProfile(id = "customer-2", name = "Duplicate name")))
        root.write("customer_sites/$site.json", Json.encodeToString(CustomerSite(id = site, customerId = customer, name = "Same object")))
        val report = InspectionReport(id = "report-1", customerId = customer, siteId = site,
            customerName = "Duplicate name", siteName = "Same object", siteAddress = "Street 1",
            observations = listOf(InspectionObservation(photos = listOf(ReportPhoto(filePath = image.path, annotatedPath = edited.path)))),
            planPages = listOf(ReportPlanPage(snapshot, "Floor plan", 0)))
        val oldSameSite = InspectionReport(id = "report-legacy", customerId = customer,
            customerName = report.customerName, siteAddress = report.siteAddress, reportType = "handover")
        val other = InspectionReport(id = "report-2", customerId = "customer-2", siteId = "site-2",
            customerName = report.customerName, siteName = report.siteName, siteAddress = report.siteAddress)
        val rows = listOf(report, oldSameSite, other)
        rows.forEach { root.write("tarkastus_reports/${it.id}.json",Json.encodeToString(it)) }
        return rows
    }

    @Test fun archiveContainsOnlySelectedClosureAndIsRejectedByLegacyExtractors() {
        val base = Files.createTempDirectory("cloud-group-backup").toFile()
        try {
            val src = File(base, "origin/files")
            val candidates = fixture(src)
            val group = ReportCollection.key(candidates.first())
            val stage = File(base, "scoped").apply { mkdirs() }
            val zip = File(base,"scope.zip")
            writeScopedReportFiles(src, stage, group, candidates)
            writeBackupArchive(stage, zip, scope = BackupScope.GROUP)
            val filenames = ZipFile(zip).use { it.entries().toList().map { entry -> entry.name }.toSet() }
            assertTrue("files/$SCOPE_MANIFEST" in filenames)
            assertTrue("files/tarkastus_reports/report-legacy.json" in filenames)
            assertTrue("files/customers/$customer.json" in filenames)
            assertTrue("files/customer_sites/$site.json" in filenames)
            assertTrue("files/$photoPath" in filenames)
            assertTrue("files/$editedPath" in filenames)
            assertTrue("files/$signature" in filenames)
            assertTrue("files/$logo" in filenames)
            assertTrue("files/tarkastus_reports/report-1/plans/$snapshot" in filenames)
            assertFalse(filenames.any { it.contains("never-copy") || it.contains("customer-2") ||
                it.contains("report-2") || it.contains("stray") || it.endsWith("app_settings.json") })
            assertThrows(IllegalArgumentException::class.java) {
                extractBackup(zip.inputStream(), File(base, "legacy-reject").apply { mkdirs() })
            }
            val restored = File(base, "restore").apply { mkdirs() }
            assertEquals(BackupScope.GROUP, extractBackup(zip.inputStream(), restored, allowScoped = true))
            val current = File(base, "destination/files")
            current.write("tarkastus_reports/preserve.json", "unrelated report")
            current.write("app_settings.json", "{}")
            val merged = File(base, "merged").apply { mkdirs() }
            stageScopedMerge(restored, current, merged)
            assertEquals("unrelated report", File(merged,"tarkastus_reports/preserve.json").readText())
            assertEquals("{}", File(merged,"app_settings.json").readText())
            assertFalse(File(merged,SCOPE_MANIFEST).exists())
            val report = Json.decodeFromString<InspectionReport>(File(merged, "tarkastus_reports/report-1.json").readText())
            assertEquals("Inspector A", report.inspectorName)
            assertEquals(File(current, photoPath).path, report.observations.first().photos.first().filePath)
            assertEquals("annotated bytes", File(merged, editedPath).readText())
            assertFalse(File(current, "tarkastus_reports/report-1.json").exists())
            current.write("tarkastus_reports/report-1.json", "different local report")
            val fresh = File(base,"restore2").apply { mkdirs() }
            extractBackup(zip.inputStream(), fresh, allowScoped = true)
            assertThrows(ScopedBackupConflict::class.java) {
                stageScopedMerge(fresh, current, File(base, "conflict").apply { mkdirs() })
            }
            assertEquals("different local report", File(current,"tarkastus_reports/report-1.json").readText())
            assertEquals("unrelated report", File(current,"tarkastus_reports/preserve.json").readText())
        } finally { base.deleteRecursively() }
    }

    @Test fun rejectsExtraAssetsAndMissingPhotosWithoutFallingBackToFullArchive() {
        val base = Files.createTempDirectory("cloud-bad-scope").toFile()
        try {
            val src = File(base, "origin/files")
            val candidates = fixture(src)
            val stage = File(base, "scope").apply { mkdirs() }
            val key = ReportCollection.key(candidates.first())
            writeScopedReportFiles(src, stage, key, candidates)
            stage.write("settings/unrelated.png", "never import me")
            assertThrows(IllegalArgumentException::class.java) { validateScopedReportFiles(stage) }
            val spoof = File(base, "fake-legacy.zip")
            writeBackupArchive(stage, spoof, scope = BackupScope.FULL)
            assertThrows(IllegalStateException::class.java) {
                extractBackup(spoof.inputStream(), File(base,"fake-restore").apply { mkdirs() }, allowScoped = true)
            }
            val cross = candidates.first().copy(id = "foreign-owner", customerId = "customer-2")
            assertThrows(ScopedBackupCrossCustomer::class.java) {
                writeScopedReportFiles(src, File(base, "owner-conflict").apply { mkdirs() }, key, candidates + cross)
            }
            File(src, photoPath).delete()
            assertThrows(IllegalArgumentException::class.java) {
                writeScopedReportFiles(src, File(base, "scope2").apply { mkdirs() }, key, candidates)
            }
        } finally { base.deleteRecursively() }
    }

    @Test fun scopeRetainsPhotoOnlyPlanAndSeparatePhotoPageWithoutDuplicatingAssetsOnRestore() {
        val base = Files.createTempDirectory("cloud-photo-scope").toFile()
        try {
            val src = File(base, "origin/files")
            val candidates = fixture(src)
            val report = candidates.first()
            val item = report.observations.single()
            val first = report.planPages!!.single()
            val second = ReportPlanPage("${UUID.randomUUID()}_1.png", "Second page", 1)
            val secondPath = "tarkastus_reports/${report.id}/plans/${second.snapshotName}"
            src.write(secondPath, "photo plan bytes")
            val pinnedPhoto = item.photos.single().copy(planPin = second.pin(0.7f, 0.6f))
            val variants = listOf(
                report.copy(planPages = null, observations = listOf(item.copy(photos = listOf(pinnedPhoto)))),
                report.copy(planPages = listOf(first, second),
                    observations = listOf(item.copy(planPin = first.pin(0.2f, 0.4f), photos = listOf(pinnedPhoto))))
            )
            variants.forEachIndexed { index, value ->
                src.write("tarkastus_reports/${report.id}.json", Json.encodeToString(value))
                val stage = File(base, "stage-$index").apply { mkdirs() }
                val destination = File(base, "dest-$index/files").apply { mkdirs() }
                val candidatesWithPin = listOf(value) + candidates.drop(1)
                writeScopedReportFiles(src, stage, ReportCollection.key(value), candidatesWithPin)
                assertEquals("photo plan bytes", File(stage, secondPath).readText())
                assertEquals(index == 1, File(stage, "tarkastus_reports/${report.id}/plans/${first.snapshotName}").isFile)
                val zip = File(base, "scoped-$index.zip")
                writeBackupArchive(stage, zip, scope = BackupScope.GROUP)
                fun restoreAgain(name: String, current: File): File {
                    val decoded = File(base, "$name-decoded").apply { mkdirs() }
                    extractBackup(zip.inputStream(), decoded, allowScoped = true)
                    return File(base, "$name-merged").apply { mkdirs(); stageScopedMerge(decoded, current, this) }
                }
                val merged = restoreAgain("first-$index", destination)
                assertTrue(merged.copyRecursively(destination, overwrite = true))
                val again = restoreAgain("repeat-$index", destination)
                assertEquals(1, again.walkTopDown().count { it.isFile && it.name == second.snapshotName })
                val data = Json.decodeFromString<InspectionReport>(File(again, "tarkastus_reports/${report.id}.json").readText())
                assertEquals(pinnedPhoto.planPin, data.observations.single().photos.single().planPin)
                assertEquals(value.observations.single().planPin, data.observations.single().planPin)
            }
        } finally { base.deleteRecursively() }
    }

    @Test fun groupNavigationKeepsChoicesAndIdenticallyNamedCustomerIdsStaySeparate() {
        val a = InspectionReport(id = "a", customerId = "first", customerName = "Same",
            siteId = "first-object", siteName = "Same")
        val b = a.copy(id = "b", customerId = "second", siteId = "second-object", reportType = "handover")
        val source = listOf(a,b)
        val groups = ReportCollection.groups(source)
        assertEquals(2, groups.size)
        assertEquals(source, ReportCollection.filtered(groups, null, null))
        assertEquals(listOf(a), ReportCollection.filtered(groups, ReportCollection.key(a).customer, null))
        assertEquals(listOf("b", "a"), ReportCollection.replaceSelection(listOf("a", "b"), listOf(a), listOf("a")))
        assertEquals(listOf("a"), ReportCollection.replaceSelection(listOf("b", "a"), listOf(b), emptyList()))
        assertFalse(ReportCollection.canCombine(source, source))
    }
}
