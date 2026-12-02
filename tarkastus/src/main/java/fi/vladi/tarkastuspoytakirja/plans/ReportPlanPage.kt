package fi.vladi.tarkastuspoytakirja.plans

import fi.vladi.tarkastuspoytakirja.model.InspectionReport
import kotlinx.serialization.Serializable

/** A plan page explicitly attached to a report, independent of whether it has pins. */
@Serializable
data class ReportPlanPage(
    val snapshotName: String,
    val title: String,
    val page: Int,
    val standalone: Boolean = false,
    val annotatedSnapshotName: String = "",
    val comment: String = ""
) {
    fun valid(): Boolean = PlanPinStore.validName(snapshotName) && page in 0..999999 &&
        snapshotName.substringAfter('_').removeSuffix(".png").toIntOrNull() == page
    fun annotationName(): String? = annotatedSnapshotName.takeIf {
        PlanPinStore.validName(it) && it != snapshotName &&
            it.substringAfter('_').removeSuffix(".png").toIntOrNull() == page
    }
    fun pin(x: Float, y: Float) = PlanPin(snapshotName, title, page, x, y)
}

/** Previously saved marked pages remain included when opening an old report. */
fun InspectionReport.selectedPlanPages(): List<ReportPlanPage> =
    (planPages ?: observations.mapNotNull { item ->
        item.planPin?.takeIf { it.valid() }?.let { ReportPlanPage(it.snapshotName, it.title, it.page) }
    }).filter { it.valid() }.distinctBy { it.snapshotName }

fun InspectionReport.withPlanPages(pages: List<ReportPlanPage>): InspectionReport {
    val selected = pages.filter { it.valid() }.distinctBy { it.snapshotName }
    val names = selected.map { it.snapshotName }.toSet()
    return copy(planPages = selected, observations = observations.map {
        if (it.planPin != null && it.planPin.snapshotName !in names) it.copy(planPin = null) else it
    })
}

/** Changing the site detaches site-specific pages, never directly imported pages. */
fun InspectionReport.withoutSitePlanPages(): InspectionReport =
    withPlanPages(selectedPlanPages().filter { it.standalone })
