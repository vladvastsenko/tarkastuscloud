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
            address.isNotBlank() -> "address:" + address + "|name:" + name
            name.isNotBlank() -> "name:" + name
            else -> "report:" + report.id
        }
        return SiteKey(customer, site)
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
