package fi.vladi.tarkastuspoytakirja.pdf

import java.util.UUID

/** Export names are unique even for repeated exports of the same report. */
object PdfFileNames {
    private val fallback = mapOf(
        "en" to "site", "fi" to "kohde", "sv" to "objekt", "nb" to "objekt",
        "da" to "objekt", "et" to "objekt", "lv" to "objekts", "lt" to "objektas",
        "ru" to "объект", "fr" to "site", "es" to "obra", "it" to "sito",
        "de" to "objekt", "pl" to "obiekt",
        "nl" to "locatie", "pt" to "obra", "cs" to "objekt", "sk" to "objekt",
        "hu" to "helyszín", "ro" to "obiectiv", "bg" to "обект", "hr" to "lokacija",
        "sl" to "objekt", "el" to "έργο", "uk" to "об’єкт"
    )
    private val forbidden = Regex("""[\\/:*?"<>|\p{Cntrl}]+""")
    private val whitespace = Regex("""\s+""")

    fun name(language: String, kind: String, site: String): String {
        val safeKind = part(kind, language, 20)
        val safeSite = part(site, language, 26)
        return "${safeKind}_${safeSite}_${UUID.randomUUID()}.pdf"
    }


    private val unsafeCopyChars = Regex("""[\\/:*?"<>|\p{C}]+""")
    private val copyWhitespace = Regex("""[\s\p{Z}]+""")
    private val reservedWindowsName = Regex("""(?i)(CON|PRN|AUX|NUL|COM[1-9]|LPT[1-9])(?:\..*)?""")

    /** Human-readable suggestion only; internal archives keep their unique names and IDs. */
    fun suggestedCopyName(siteName: String, siteAddress: String): String {
        val parts = listOf(siteName, siteAddress).map(::copyPart).filter { it.isNotBlank() }.distinct()
        val name = parts.joinToString("_").ifBlank { "Tarkastus Cloud" }
        return (if (reservedWindowsName.matches(name)) "_$name" else name) + ".pdf"
    }

    private fun copyPart(value: String): String {
        val clean = value.replace(unsafeCopyChars, " ").replace(copyWhitespace, " ").trim(' ', '.')
        // Two components at most: 60 code points / 240 UTF-8 bytes plus separator and suffix.
        val end = clean.offsetByCodePoints(0, minOf(clean.codePointCount(0, clean.length), 30))
        return clean.substring(0, end).trimEnd(' ', '.')
    }

    private fun part(value: String, language: String, limit: Int): String {
        val clean = value.replace(forbidden, "_").trim().trim('_', '.', ' ').replace(whitespace, "_")
        return clean.substring(0, clean.offsetByCodePoints(0, minOf(clean.codePointCount(0, clean.length), limit)))
            .ifBlank { fallback[language] ?: fallback.getValue("en") }
    }
}
