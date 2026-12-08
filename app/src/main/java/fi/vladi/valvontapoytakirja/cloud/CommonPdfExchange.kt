package fi.vladi.valvontapoytakirja.cloud

import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

internal const val COMMON_PDF_FOLDER = "Tarkastus_PDF"
internal const val SHARED_PDF_TYPE = "application/pdf"
internal const val COMMON_PDF_MAX_BYTES = 64L * 1024 * 1024

internal class SharedPdfTooLarge : java.io.IOException()

internal fun isSharedPdf(name: String, mime: String?): Boolean =
    !name.startsWith(".suite-", true) && !name.startsWith("tarkastus-pdf-upload-", true) &&
        !name.endsWith(".part", true) &&
        (mime.equals(SHARED_PDF_TYPE, true) || name.endsWith(".pdf", true))

internal fun showSharedPdfFolder(name: String, root: Boolean): Boolean {
    if (name.startsWith("_") || name.endsWith("_Sync", true) ||
        name.contains("backup", true) || name.endsWith("_Workspace", true)) return false
    return !root || name.equals(COMMON_PDF_FOLDER, true) ||
        name.equals("TarkastusCloud_PDF", true) || name.equals("TarkastusPro_PDF", true) ||
        name.equals("TarkastusSite_PDF", true)
}

// The same rules are used by Cloud, Pro and Site so a customer/object pair has one path.
private fun commonFolderComponent(raw: String?): String? {
    val nfc = java.text.Normalizer.normalize(raw.orEmpty(), java.text.Normalizer.Form.NFC)
    val clean = StringBuilder(nfc.length)
    var pendingSpace = false
    var i = 0
    while (i < nfc.length) {
        val cp = nfc.codePointAt(i)
        i += Character.charCount(cp)
        val replacement = cp == '/'.code || cp == '\\'.code || cp in 0..31 || cp == 127
        if (!replacement && (Character.isWhitespace(cp) || Character.isSpaceChar(cp))) {
            if (clean.isNotEmpty()) pendingSpace = true
        } else {
            if (pendingSpace) clean.append(' ')
            pendingSpace = false
            clean.appendCodePoint(if (replacement) '_'.code else cp)
        }
    }
    val count = clean.codePointCount(0, clean.length)
    return clean.substring(0, clean.offsetByCodePoints(0, minOf(count, 70))).trimEnd(' ')
        .takeUnless { it.isEmpty() || it == "." || it == ".." }
}

internal fun commonPdfObjectFolder(customer: String?, site: String?): String? {
    val client = commonFolderComponent(customer) ?: return null
    val job = commonFolderComponent(site) ?: return null
    return "$client — $job"
}

internal fun publishedPdfName(raw: String, suffix: String = UUID.randomUUID().toString().take(12)): String {
    val safe = raw.replace(Regex("(?i)\\.pdf$"), "")
        .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}\\p{Cf}]"), "_").trim(' ', '.').take(110).trim()
    return (safe.ifBlank { "Report" }) + " - " + suffix + ".pdf"
}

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

// A provider must return a fresh identifier. An existing item is never opened for writing or removed.
internal suspend fun <T> publishSharedPdf(
    name: String,
    previous: Set<T>,
    source: InputStream,
    authorize: suspend () -> Unit,
    create: suspend (String) -> T,
    open: suspend (T) -> OutputStream,
    removePartial: suspend (T) -> Unit,
    verify: suspend (T) -> Unit = {}
): T {
    authorize()
    val item = create(name)
    check(item !in previous) { "Provider returned an existing PDF" }
    try {
        authorize()
        open(item).use { copySharedPdf(source, it, authorize) }
        authorize()
        verify(item)
        return item
    } catch (failure: Exception) {
        runCatching { removePartial(item) }
        throw failure
    }
}

internal data class SharedPdfChild<T>(val id: T, val name: String, val directory: Boolean)

internal suspend fun <T> resolveCommonPdfFolder(
    children: () -> List<SharedPdfChild<T>>,
    createFolder: suspend (String) -> T,
    reload: suspend () -> List<SharedPdfChild<T>>,
    folderName: String = COMMON_PDF_FOLDER
): T {
    val entries = children().toList()
    val same = entries.filter { it.name == folderName }
    check(same.size <= 1 && same.all { it.directory }) { "Ambiguous common PDF folder" }
    same.singleOrNull()?.let { return it.id }
    val created = createFolder(folderName)
    check(entries.none { it.id == created }) { "Provider returned an existing folder" }
    val matching = reload().filter { it.name == folderName }
    check(matching.size == 1 && matching.single().directory && matching.single().id == created) {
        "Common folder not ready"
    }
    return created
}

internal suspend fun sharedPdfDigest(input: InputStream, authorize: suspend () -> Unit): ByteArray {
    val digest = java.security.MessageDigest.getInstance("SHA-256")
    val bytes = ByteArray(64 * 1024)
    var size = 0L
    while (true) {
        authorize()
        val count = input.read(bytes)
        if (count < 0) break
        size += count
        if (size > COMMON_PDF_MAX_BYTES) throw SharedPdfTooLarge()
        digest.update(bytes, 0, count)
    }
    return digest.digest()
}
