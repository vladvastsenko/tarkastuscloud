package fi.vladi.valvontapoytakirja.cloud

import fi.vladi.tarkastuspoytakirja.model.AppSettings
import fi.vladi.tarkastuspoytakirja.model.CustomerProfile
import fi.vladi.tarkastuspoytakirja.model.CustomerSite
import fi.vladi.tarkastuspoytakirja.model.InspectionReport
import fi.vladi.tarkastuspoytakirja.model.ReportCollection
import fi.vladi.tarkastuspoytakirja.plans.PlanPinStore
import fi.vladi.tarkastuspoytakirja.plans.SitePlanStore
import fi.vladi.tarkastuspoytakirja.plans.selectedPlanPages
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

private const val REPORTS = "tarkastus_reports"
internal const val SCOPE_MANIFEST = "tarkastus_group_manifest.json"
private val safeId = Regex("[A-Za-z0-9_-]{1,100}")
private val allowedMedia = setOf("png", "jpg", "jpeg", "webp", "heic", "heif", "gif", "bmp")
private val groupJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

internal class ScopedBackupCrossCustomer : IllegalStateException("Scoped backup crosses customer groups")
internal class ScopedBackupConflict : IllegalStateException("Data conflict in grouped backup")

internal enum class BackupScope(val marker: String) {
    FULL("TARKASTUSCLOUD_BACKUP_V1"),
    GROUP("TARKASTUSCLOUD_GROUP_BACKUP_V1")
}

/** A group bundle contains no app-wide preferences, other customers, or exported PDFs. */
@Serializable
private data class ScopedReportManifest(val customer: String, val site: String, val reportIds: List<String>) {
    fun key() = ReportCollection.SiteKey(customer, site)
}

private fun File.inside(relative: String): File {
    require(relative.split('/').none { it.isBlank() || it == "." || it == ".." || '\\' in it })
    val path = File(this, relative).canonicalFile
    require(path.path.startsWith(canonicalPath + File.separator))
    return path
}

private fun id(value: String): String = value.also { require(safeId.matches(it)) { "Invalid archive record ID" } }

private inline fun <reified T> File.model(relative: String): T? =
    inside(relative).takeIf { it.isFile }?.let { groupJson.decodeFromString<T>(it.readText()) }

private fun File.copyEntry(relative: String, target: File) {
    val source = inside(relative)
    require(source.isFile) { "A report attachment is missing" }
    source.copyTo(target.inside(relative), overwrite = false)
}

private fun InspectionReport.withLegacyDefaults(settings: AppSettings): InspectionReport {
    if (settingsSnapshotCreated || (reportType == "freeform" && !useSharedSettings)) return this
    return copy(logoPath = logoPath.ifBlank { settings.logoPath },
        signatureImagePath = signatureImagePath.ifBlank { settings.signatureImagePath },
        signatureStrokes = signatureStrokes.ifEmpty { settings.signatureStrokes },
        inspectorName = inspectorName.ifBlank { settings.inspectorName },
        inspectorCertificateNumber = inspectorCertificateNumber.ifBlank { settings.inspectorCertificateNumber },
        inspectorPhone = inspectorPhone.ifBlank { settings.inspectorPhone },
        inspectorEmail = inspectorEmail.ifBlank { settings.inspectorEmail },
        headerText = headerText.ifBlank { settings.headerText }, footerText = footerText.ifBlank { settings.footerText },
        settingsSnapshotCreated = true)
}

private fun InspectionReport.mapMedia(path: (String) -> String): InspectionReport = copy(
    logoPath = path(logoPath),
    signatureImagePath = path(signatureImagePath),
    observations = observations.map { observation ->
        observation.copy(photos = observation.photos.map { it.copy(filePath = path(it.filePath), annotatedPath = path(it.annotatedPath)) })
    }
)

private fun mediaRelative(report: InspectionReport, path: String, source: File?): String {
    val relative = if (source != null) {
        File(path).canonicalFile.relativeTo(source.canonicalFile).invariantSeparatorsPath
    } else {
        require(path.startsWith("/files/")) { "Invalid portable attachment path" }
        path.removePrefix("/files/")
    }
    val parts = relative.split('/')
    require(parts.none { it.isBlank() || it == "." || it == ".." || '\\' in it } &&
        parts.last().substringAfterLast('.', "").lowercase(java.util.Locale.ROOT) in allowedMedia)
    val sourceReport = parts[0] == REPORTS && parts.size >= 3 && parts[1] == report.id
    val reusableArtwork = parts[0] in setOf("settings", "inspectors") && parts.size >= 2
    require(sourceReport || reusableArtwork) { "Attachment does not belong to this report" }
    return relative
}

private fun File.namedReports(ids: List<String>): List<InspectionReport> {
    require(ids.isNotEmpty() && ids.distinct().size == ids.size)
    return ids.map { value ->
        model<InspectionReport>("$REPORTS/${id(value)}.json")?.also { require(it.id == value) }
            ?: error("Report no longer exists")
    }
}

private fun profileAndPlanEntries(root: File, reports: List<InspectionReport>): Set<String> = buildSet {
    val sites = reports.map { it.siteId }.filter(String::isNotBlank).distinct()
    val customerIds = reports.map { it.customerId }.filter(String::isNotBlank).toMutableSet()
    sites.forEach { siteId ->
        val relative = "customer_sites/${id(siteId)}.json"
        root.model<CustomerSite>(relative)?.let { site ->
            require(site.id == siteId)
            add(relative)
            if (site.customerId.isNotBlank()) {
                if (reports.any { it.siteId == siteId && it.customerId.isNotBlank() && it.customerId != site.customerId })
                    throw ScopedBackupCrossCustomer()
                customerIds += site.customerId
            }
        }
        root.inside("site_plans/${id(siteId)}").listFiles().orEmpty().filter {
            it.isFile && SitePlanStore.validName(it.name)
        }.forEach { add("site_plans/$siteId/${it.name}") }
    }
    customerIds.forEach { customerId ->
        val relative = "customers/${id(customerId)}.json"
        root.model<CustomerProfile>(relative)?.let {
            require(it.id == customerId)
            add(relative)
        }
    }
    reports.forEach { report ->
        report.selectedPlanPages().forEach { plan ->
            require(PlanPinStore.validName(plan.snapshotName))
            add("$REPORTS/${report.id}/plans/${plan.snapshotName}")
            plan.annotationName()?.let { add("$REPORTS/${report.id}/plans/$it") }
        }
    }
}

internal fun writeScopedReportFiles(root: File, stage: File, key: ReportCollection.SiteKey,
    candidateReports: List<InspectionReport>) {
    val chosen = ReportCollection.groups(candidateReports)[key].orEmpty()
    val reports = root.namedReports(chosen.map { it.id })
    require(ReportCollection.groups(reports).keys.singleOrNull() == key) { "Report group changed" }
    val siteIds = reports.map { it.siteId }.filter(String::isNotBlank).toSet()
    val owners = candidateReports.filter { it.siteId in siteIds && it.customerId.isNotBlank() }.groupBy { it.siteId }
    if (owners.values.any { rows -> rows.map { it.customerId }.distinct().size > 1 })
        throw ScopedBackupCrossCustomer()
    val defaults = root.model<AppSettings>("app_settings.json") ?: AppSettings()
    val assets = profileAndPlanEntries(root, reports).toMutableSet()
    reports.forEach { raw ->
        val snapshot = raw.withLegacyDefaults(defaults).copy(
            pdfPlacementOverride = raw.pdfPlacementOverride ?: defaults.pdfPlacement
        ).mapMedia { path ->
            if (path.isBlank()) "" else {
                val relative = mediaRelative(raw, path, source = root)
                assets += relative
                "/files/$relative"
            }
        }
        val record = stage.inside("$REPORTS/${raw.id}.json")
        record.parentFile?.mkdirs()
        record.writeText(groupJson.encodeToString(snapshot))
    }
    var bytes = stage.walkTopDown().filter(File::isFile).sumOf(File::length)
    require(assets.size + reports.size + 2 <= 20_000)
    assets.forEach {
        val size = root.inside(it).length()
        require(size <= 2L * 1024 * 1024 * 1024 - bytes) { "Scoped backup exceeds size limit" }
        bytes += size
        root.copyEntry(it, stage)
    }
    stage.inside(SCOPE_MANIFEST).writeText(groupJson.encodeToString(ScopedReportManifest(key.customer, key.site, reports.map { it.id })))
    validateScopedReportFiles(stage)
}

/** Verify referential closure and reject unrelated files before publishing or restoring anything. */
internal fun validateScopedReportFiles(stage: File) {
    val manifest = stage.model<ScopedReportManifest>(SCOPE_MANIFEST) ?: error("Scoped report manifest missing")
    val reports = stage.namedReports(manifest.reportIds)
    require(ReportCollection.groups(reports).keys.singleOrNull() == manifest.key())
    val expected = profileAndPlanEntries(stage, reports).toMutableSet()
    expected += SCOPE_MANIFEST
    reports.forEach { report ->
        expected += "$REPORTS/${report.id}.json"
        report.mapMedia { path ->
            if (path.isNotBlank()) expected += mediaRelative(report, path, source = null)
            path
        }
    }
    val actual = stage.walkTopDown().filter(File::isFile).map { it.relativeTo(stage).invariantSeparatorsPath }.toSet()
    require(expected == actual) { "Incomplete or unrelated data in scoped backup" }
}

/** Build a complete replacement in staging without touching current data. Any conflict aborts. */
internal fun stageScopedMerge(scoped: File, current: File, merged: File) {
    validateScopedReportFiles(scoped)
    relocateBackupPaths(scoped, current)
    check(current.copyRecursively(merged, overwrite = true))
    scoped.walkTopDown().filter { it.isFile && it.name != SCOPE_MANIFEST }.forEach { from ->
        val relative = from.relativeTo(scoped).invariantSeparatorsPath
        val to = merged.inside(relative)
        if (to.exists()) {
            if (!to.isFile || !sameBytes(from, to)) throw ScopedBackupConflict()
        } else {
            from.copyTo(to, overwrite = false)
        }
    }
}

private fun sameBytes(first: File, second: File): Boolean {
    if (first.length() != second.length()) return false
    return first.inputStream().buffered().use { a -> second.inputStream().buffered().use { b ->
        val ap = ByteArray(65536)
        val bp = ByteArray(ap.size)
        fun java.io.InputStream.fill(buffer: ByteArray): Int {
            var bytes = 0
            while (bytes < buffer.size) {
                val n = read(buffer, bytes, buffer.size - bytes)
                if (n < 0) break
                bytes += n
            }
            return bytes
        }
        fun equal(): Boolean {
            while (true) {
                val n = a.fill(ap)
                if (b.fill(bp) != n) return false
                if (n == 0) return true
                for (i in 0 until n) if (ap[i] != bp[i]) return false
            }
        }
        equal()
    } }
}
