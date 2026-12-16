package fi.vladi.tarkastuspoytakirja.model

import kotlinx.serialization.Serializable

@Serializable
enum class PdfDetail {
    INSPECTOR, CERTIFICATE, PHONE, EMAIL, LOGO, SIGNATURE, HEADER, FOOTER;

    fun defaultPlacement() = when (this) {
        LOGO -> PdfPlacement(top = true, pages = PdfPages.FIRST)
        HEADER -> PdfPlacement(top = true)
        FOOTER -> PdfPlacement()
        else -> PdfPlacement(pages = PdfPages.LAST)
    }
}

@Serializable
enum class PdfPages {
    FIRST, LAST, ALL;

    fun shows(first: Boolean, last: Boolean) = when (this) {
        FIRST -> first
        LAST -> last
        ALL -> true
    }
}

@Serializable
data class PdfPlacement(
    val visible: Boolean = true,
    val right: Boolean = false,
    val top: Boolean = false,
    val pages: PdfPages = PdfPages.ALL
)

/** Only entries present in the map replace legacy formatting. Null report settings inherit defaults. */
@Serializable
data class PdfPlacementSettings(val details: Map<PdfDetail, PdfPlacement> = emptyMap()) {
    operator fun get(detail: PdfDetail): PdfPlacement = details[detail] ?: detail.defaultPlacement()
    fun with(detail: PdfDetail, placement: PdfPlacement) = copy(details = details + (detail to placement))
    fun without(detail: PdfDetail) = copy(details = details - detail)
}
