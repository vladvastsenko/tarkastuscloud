package fi.vladi.tarkastuspoytakirja.model

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Search current saved reports, not the public PDF archive. */
object ReportCollection {
    private fun normalize(value: String) = value.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), " ")

    fun matches(report: InspectionReport, query: String, language: String): Boolean {
        val fields = mutableListOf(report.customerName, report.siteName, report.siteAddress,
            report.documentTitle, report.inspectorName, report.customerAddress, report.folderPath,
            report.createdAt, report.inspectionDate, ReportTypes.title(report, language),
            ReportTypes.title(report.reportType, language))
        for (date in listOf(report.createdAt, report.inspectionDate)) {
            runCatching { LocalDate.parse(date) }.getOrNull()?.let {
                fields += it.format(DateTimeFormatter.ofPattern("d.M.uuuu"))
                fields += it.format(DateTimeFormatter.ofPattern("dd.MM.uuuu"))
                fields += it.format(DateTimeFormatter.ofPattern("dd/MM/uuuu"))
            }
        }
        val text = normalize(fields.joinToString(" "))
        return normalize(query).split(" ").all { it in text }
    }

    /** Stable identifiers take priority. Manual sites require a nonempty address or name.
     * Unidentified sites are deliberately isolated rather than silently mixed. */
    data class SiteKey(val customer: String, val site: String)
    fun key(report: InspectionReport): SiteKey {
        val customer = if (report.customerId.isNotBlank()) "id:" + report.customerId
            else "manual:" + normalize(report.customerName)
        val address = normalize(report.siteAddress)
        val name = normalize(report.siteName)
        val site = when {
            report.siteId.isNotBlank() -> "id:" + report.siteId
            report.customerId.isBlank() && report.customerName.isBlank() -> "report:" + report.id
            address.isNotBlank() -> "address:" + address + "|name:" + name
            name.isNotBlank() -> "name:" + name
            else -> "report:" + report.id
        }
        return SiteKey(customer, site)
    }

    /**
     * A report entered manually may still refer to a saved site. Attach it only to an
     * unambiguous linked group, never compare different explicit IDs by labels.
     * Check the full report list; selecting a subset must not resolve ambiguity.
     */
    fun groups(reports: List<InspectionReport>): Map<SiteKey, List<InspectionReport>> {
        val linked = reports.filter { it.siteId.isNotBlank() }
        val customerBindings = linked.groupBy { it.siteId }.mapValues { (_, rows) ->
            rows.map { it.customerId }.filter { it.isNotBlank() }.distinct()
        }
        fun linkedKey(report: InspectionReport): SiteKey {
            val customers = customerBindings.getValue(report.siteId)
            // A stable site ID survives older snapshots with no customer selection/name changes.
            // If it is attached to multiple actual customers, don't use an incomplete row to bridge them.
            return when (customers.size) {
                0 -> SiteKey("unbound-site", "id:" + report.siteId)
                1 -> SiteKey("id:" + customers.single(), "id:" + report.siteId)
                else -> key(report)
            }
        }
        val linkedByAddress = linked.filter { it.siteAddress.isNotBlank() }.groupBy { normalize(it.siteAddress) }
        return reports.groupBy { report ->
            when {
                report.siteId.isNotBlank() -> linkedKey(report)
                report.siteAddress.isBlank() -> key(report)
                else -> linkedByAddress[normalize(report.siteAddress)].orEmpty()
                    .filter { sameManualSite(report, it) }
                    .map(::linkedKey).distinct().singleOrNull() ?: key(report)
            }
        }
    }

    private fun sameManualSite(manual: InspectionReport, linked: InspectionReport): Boolean {
        val name = normalize(manual.siteName)
        val linkedName = normalize(linked.siteName)
        if (name.isNotBlank() && linkedName.isNotBlank() && name != linkedName) return false
        // A text-only name never proves the customer ID. Keep those legacy rows
        // in a separate manual group, even when a registered group looks identical.
        return manual.customerId.isNotBlank() && manual.customerId == linked.customerId
    }

    fun filtered(
        groups: Map<SiteKey, List<InspectionReport>>,
        customer: String?,
        site: String?
    ): List<InspectionReport> = groups.asSequence()
        .filter { (key, _) -> (customer == null || key.customer == customer) && (site == null || key.site == site) }
        .flatMap { it.value.asSequence() }.toList()

    fun replaceSelection(
        prior: List<String>,
        candidates: List<InspectionReport>,
        chosen: List<String>
    ): List<String> {
        val candidateIds = candidates.mapTo(hashSetOf()) { it.id }
        return (prior.filterNot { it in candidateIds } + chosen.filter { it in candidateIds }).distinct()
    }

    fun orderedSelection(candidates: List<InspectionReport>, ids: List<String>): List<InspectionReport> {
        val reportsById = candidates.associateBy { it.id }
        return ids.distinct().mapNotNull(reportsById::get)
    }

    fun canCombine(selected: List<InspectionReport>, available: List<InspectionReport>? = null): Boolean {
        if (selected.isEmpty() || selected.map { it.id }.distinct().size != selected.size) return false
        // Without the complete source, do not reconcile labels or incomplete customer bindings.
        return if (available == null) selected.map(::key).distinct().size == 1
        else groups(available).values.any { group -> selected.all { it in group } }
    }

    const val CONTENTS_ROWS = 20
    fun frontPages(reportCount: Int): Int {
        require(reportCount > 0)
        return 1 + (reportCount + CONTENTS_ROWS - 1) / CONTENTS_ROWS
    }
    fun startPages(pageCounts: List<Int>): List<Int> {
        require(pageCounts.isNotEmpty() && pageCounts.all { it > 0 })
        var next = frontPages(pageCounts.size) + 1
        return pageCounts.map { count -> next.also { next += count } }
    }
}
