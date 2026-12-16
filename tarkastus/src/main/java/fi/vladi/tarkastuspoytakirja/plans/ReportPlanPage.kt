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
    (planPages ?: observations.flatMap { item ->
        (listOfNotNull(item.planPin) + item.photos.mapNotNull { it.planPin }).filter { it.valid() }
            .map { ReportPlanPage(it.snapshotName, it.title, it.page) }
    }).filter { it.valid() }.distinctBy { it.snapshotName }

fun InspectionReport.withPlanPages(pages: List<ReportPlanPage>): InspectionReport {
    val selected = pages.filter { it.valid() }.distinctBy { it.snapshotName }
    val names = selected.map { it.snapshotName }.toSet()
    return copy(planPages = selected, observations = observations.map {
        it.copy(planPin = it.planPin?.takeIf { pin -> pin.snapshotName in names },
            photos = it.photos.map { photo -> photo.copy(planPin = photo.planPin?.takeIf { pin -> pin.snapshotName in names }) })
    })
}

/** Changing the site detaches site-specific pages, never directly imported pages. */
fun InspectionReport.withoutSitePlanPages(): InspectionReport =
    withPlanPages(selectedPlanPages().filter { it.standalone })

/** Write only to the exact observation and, if supplied, exact photo UUID. */
fun InspectionReport.withInspectionPlanPin(observationId: String, photoId: String? = null, pin: PlanPin?): InspectionReport {
    if (pin != null && (!pin.valid() || selectedPlanPages().none { it.snapshotName == pin.snapshotName && it.page == pin.page })) return this
    val item = observations.singleOrNull { it.id == observationId } ?: return this
    if (photoId != null && item.photos.count { it.id == photoId } != 1) return this
    return copy(observations = observations.map { observation ->
        if (observation.id != observationId) observation
        else if (photoId == null) observation.copy(planPin = pin)
        else observation.copy(photos = observation.photos.map { if (it.id == photoId) it.copy(planPin = pin) else it })
    })
}

/** Both the editor and rendered PDF use identical numbering; storage uses UUIDs, not positions. */
fun InspectionReport.numberedPlanPins(pages: List<ReportPlanPage> = selectedPlanPages()): List<NumberedPlanPin> {
    val allowed = pages.associateBy { it.snapshotName }
    fun accepted(pin: PlanPin?): PlanPin? = pin?.takeIf { it.valid() && allowed[it.snapshotName]?.page == it.page }
    return observations.flatMapIndexed { i, item ->
        buildList {
            accepted(item.planPin)?.let { add(NumberedPlanPin(i + 1, it, item.status, item.description)) }
            item.photos.forEachIndexed { index, photo ->
                accepted(photo.planPin)?.let { add(NumberedPlanPin(i + 1, it, item.status, photo.caption, index + 1, photo.id)) }
            }
        }
    }
}
