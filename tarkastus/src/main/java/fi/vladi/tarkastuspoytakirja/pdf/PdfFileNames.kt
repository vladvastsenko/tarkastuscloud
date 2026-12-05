package fi.vladi.tarkastuspoytakirja.pdf

import java.util.UUID

/** Export names are unique even for repeated exports of the same report. */
object PdfFileNames {
    private val fallback = mapOf(
        "en" to "site", "fi" to "kohde", "sv" to "objekt", "nb" to "objekt",
        "da" to "objekt", "et" to "objekt", "lv" to "objekts", "lt" to "objektas",
        "ru" to "объект", "fr" to "site", "es" to "obra", "it" to "sito",
        "de" to "objekt", "pl" to "obiekt"
    )
    private val forbidden = Regex("""[\\/:*?"<>|\p{Cntrl}]+""")
    private val whitespace = Regex("""\s+""")

    fun name(language: String, kind: String, site: String): String {
        val safeKind = part(kind, language, 20)
        val safeSite = part(site, language, 26)
        return "${safeKind}_${safeSite}_${UUID.randomUUID()}.pdf"
    }

    private fun part(value: String, language: String, limit: Int): String {
        val clean = value.replace(forbidden, "_").trim().trim('_', '.', ' ').replace(whitespace, "_")
        return clean.substring(0, clean.offsetByCodePoints(0, minOf(clean.codePointCount(0, clean.length), limit)))
            .ifBlank { fallback[language] ?: fallback.getValue("en") }
    }
}
