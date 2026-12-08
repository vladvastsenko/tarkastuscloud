package fi.vladi.valvontapoytakirja.cloud

import java.io.InputStream
import java.io.OutputStream

internal const val COMMON_PDF_FOLDER = "Tarkastus_PDF"
internal const val SHARED_PDF_TYPE = "application/pdf"
internal const val COMMON_PDF_MAX_BYTES = 64L * 1024 * 1024

internal class SharedPdfTooLarge : java.io.IOException()

internal fun isSharedPdf(name: String, mime: String?): Boolean =
    !name.startsWith(".suite-", true) && !name.startsWith("tarkastus-pdf-upload-", true) &&
        !name.endsWith(".part", true) &&
        (mime.equals(SHARED_PDF_TYPE, true) || name.endsWith(".pdf", true))

// External uploads may use arbitrary folders. Keep technical and backup folders out of the viewer.
internal fun showSharedPdfFolder(name: String, underCommonRoot: Boolean = false): Boolean {
    if (name.isBlank() || name == "." || name == "..") return false
    if (underCommonRoot && " — " in name) return true // Preserve previously published project folders.
    return !name.startsWith("_") && !name.endsWith("_Sync", true) &&
        !name.contains("backup", true) && !name.endsWith("_Workspace", true)
}

internal fun isLocalPdfCopyAuthority(authority: String?): Boolean = authority in setOf(
    "com.android.externalstorage.documents",
    "com.android.providers.downloads.documents",
    "com.android.providers.media.documents",
)

internal suspend fun copySharedPdf(input: InputStream, output: OutputStream, authorize: suspend () -> Unit) {
    val magic = "%PDF-".toByteArray(Charsets.US_ASCII)
    val header = ByteArray(magic.size)
    var position = 0
    while (position < header.size) {
        authorize()
        val n = input.read(header, position, header.size - position)
        require(n > 0) { "Missing PDF header" }
        position += n
    }
    require(header.contentEquals(magic)) { "Not a PDF" }
    output.write(header)
    val buffer = ByteArray(64 * 1024)
    var size = header.size.toLong()
    while (true) {
        authorize()
        val n = input.read(buffer)
        if (n < 0) break
        size += n
        if (size > COMMON_PDF_MAX_BYTES) throw SharedPdfTooLarge()
        authorize()
        output.write(buffer, 0, n)
    }
    authorize()
    output.flush()
}

