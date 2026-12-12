package fi.vladi.valvontapoytakirja.cloud

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import fi.vladi.tarkastuspoytakirja.storage.SharedDocumentsArchive
import java.io.File
import java.security.MessageDigest
import java.util.Locale

/**
 * Two-way synchronization for PDFs exported to Documents/TarkastusCloud/Raportit/PDF.
 * The Drive copy is stored in the selected Drive folder's top-level PDF directory.
 */
internal object PdfArchiveSyncManager {
    private const val DOCUMENTS_ROOT = "Documents/TarkastusCloud/"
    private const val PENDING_PREFIX = "tarkastus-pending-"
    private const val PDF_DIRECTORY = "Raportit/PDF"
    private const val REMOTE_FOLDER = "TarkastusCloud_PDF"

    internal val pdfFolderName: String get() = REMOTE_FOLDER

    internal fun openPdfFolder(root: DocumentFile): DocumentFile =
        root.findFile(REMOTE_FOLDER)?.takeIf { it.isDirectory }
            ?: root.createDirectory(REMOTE_FOLDER)
            ?: error("Cannot open shared PDF folder")

    data class Result(
        val uploaded: Int = 0,
        val downloaded: Int = 0,
        val deleted: Int = 0,
        val conflicts: Int = 0,
        val foundLocal: Int = 0,
        val foundDrive: Int = 0
    )

    private data class LocalPdf(val uri: Uri)

    @Synchronized
    fun sync(context: Context, selectedRoot: DocumentFile, syncRoot: DocumentFile, conflictRoot: DocumentFile): Result {
        fi.vladi.valvontapoytakirja.PremiumAccess.requireCloud()
        val remoteRoot = selectedRoot.findFile(REMOTE_FOLDER)
            ?: selectedRoot.createDirectory(REMOTE_FOLDER)
            ?: error("PDF-synkronointikansiota ei voitu luoda Google Driveen.")

        // One-time migration from the previous nested location TarkastusCloud_Sync/PDF.
        // Existing top-level PDFs remain authoritative if a same-path name already exists.
        migrateLegacyFolder(context, syncRoot.findFile(REMOTE_FOLDER), remoteRoot, conflictRoot)

        val localFiles = collectLocalPdfs(context)
        val remoteFiles = linkedMapOf<String, DocumentFile>()
        collectRemoteFiles(remoteRoot, PDF_DIRECTORY, remoteFiles)
        var uploaded = 0
        var downloaded = 0
        var conflicts = 0

        for (path in (localFiles.keys + remoteFiles.keys).sorted()) {
            validatePath(path)
            val local = localFiles[path]
            val remote = remoteFiles[path]
            when {
                local != null && remote == null -> {
                    val remotePath = driveRelativePath(path)
                    val parent = ensureRemoteParent(remoteRoot, remotePath)
                    publishNewPdf(context, parent, remotePath.substringAfterLast('/'), local.uri)
                    uploaded++
                }
                local == null && remote != null -> {
                    download(context, remote, path)
                    downloaded++
                }
                local != null && remote != null && sha256(context, local.uri) != sha256(context, remote) -> {
                    // A PDF is a snapshot. Preserve both originals even if one matched an older baseline.
                    saveConflict(context, conflictRoot, path, local.uri)
                    conflicts++
                }
            }
        }
        return Result(uploaded = uploaded, downloaded = downloaded, conflicts = conflicts,
            foundLocal = localFiles.size, foundDrive = remoteFiles.size)
    }


    private fun migrateLegacyFolder(
        context: Context,
        legacyRoot: DocumentFile?,
        targetRoot: DocumentFile,
        conflictRoot: DocumentFile
    ) {
        if (legacyRoot == null || !legacyRoot.exists() || !legacyRoot.isDirectory) return

        fun copyTree(sourceDir: DocumentFile, targetDir: DocumentFile, prefix: String) {
            sourceDir.listFiles().forEach { source ->
                val name = source.name ?: return@forEach
                if (name.startsWith(PENDING_PREFIX)) return@forEach
                val relative = if (prefix.isEmpty()) name else "$prefix/$name"
                if (source.isDirectory) {
                    val childTarget = targetDir.findFile(name)?.takeIf { it.isDirectory }
                        ?: targetDir.createDirectory(name)
                        ?: error("PDF-kansion siirto epäonnistui: $relative")
                    copyTree(source, childTarget, relative)
                } else if (source.isFile && name.lowercase(Locale.ROOT).endsWith(".pdf")) {
                    val existing = targetDir.findFile(name)?.takeIf { it.isFile && it.exists() }
                    if (existing == null) {
                        publishNewPdf(context, targetDir, name, source.uri)
                    } else if (sha256(context, existing) != sha256(context, source)) {
                        saveConflict(context, conflictRoot, "vanha_sijainti_$relative", source.uri)
                    }
                }
            }
        }

        val legacyPayload = legacyRoot.findFile("Raportit")?.findFile("PDF") ?: legacyRoot
        copyTree(legacyPayload, targetRoot, "")
        // Preserve the original folder: migration must never destroy source PDFs.
    }

    private fun driveRelativePath(localRelativePath: String): String =
        localRelativePath.removePrefix("$PDF_DIRECTORY/")

    private fun collectLocalPdfs(context: Context): Map<String, LocalPdf> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            val root = SharedDocumentsArchive.legacyPdfRoot(context)
            return File(root, PDF_DIRECTORY).walkTopDown()
                .filter { it.isFile && it.extension.equals("pdf", ignoreCase = true) }
                .associate { file ->
                    file.relativeTo(root).invariantSeparatorsPath to LocalPdf(
                        androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                    )
                }
        }
        val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.RELATIVE_PATH
        )
        // Do not filter by MIME_TYPE: some Android/OEM MediaStore providers leave it
        // empty or classify imported PDFs inconsistently. The .pdf extension is checked below.
        val selection = "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
        val args = arrayOf("${DOCUMENTS_ROOT}${PDF_DIRECTORY}/%")
        val result = linkedMapOf<String, LocalPdf>()

        val cursor = context.contentResolver.query(collection, projection, selection, args, null)
            ?: error("PDF-arkistoa ei voitu lukea laitteen tallennustilasta.")
        cursor.use {
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            val pathColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.RELATIVE_PATH)
            while (cursor.moveToNext()) {
                val name = cursor.getString(nameColumn) ?: continue
                val relativeDirectory = cursor.getString(pathColumn) ?: continue
                if (!name.lowercase(Locale.ROOT).endsWith(".pdf")) continue
                val subDirectory = relativeDirectory.removePrefix(DOCUMENTS_ROOT).trim('/')
                if (!subDirectory.startsWith(PDF_DIRECTORY) ||
                    subDirectory.split('/').any { it.isBlank() || it == "." || it == ".." }
                ) continue
                val relativePath = "$subDirectory/$name"
                validatePath(relativePath)
                val uri = ContentUris.withAppendedId(collection, cursor.getLong(idColumn))
                check(result.put(relativePath, LocalPdf(uri)) == null) { "Ambiguous PDF archive path: $relativePath" }
            }
        }
        return result
    }

    private fun collectRemoteFiles(
        directory: DocumentFile,
        prefix: String,
        result: MutableMap<String, DocumentFile>
    ) {
        directory.listFiles().forEach { child ->
            val name = child.name ?: return@forEach
            if (name.startsWith(PENDING_PREFIX)) return@forEach
            val path = if (prefix.isEmpty()) name else "$prefix/$name"
            if (child.isDirectory) collectRemoteFiles(child, path, result)
            else if (child.isFile && name.lowercase(Locale.ROOT).endsWith(".pdf")) {
                check(result.put(path, child) == null) { "Ambiguous Drive PDF path: $path" }
            }
        }
    }

    private fun ensureRemoteParent(root: DocumentFile, path: String): DocumentFile {
        val parts = path.split('/')
        var current = root
        for (part in parts.dropLast(1)) {
            current = current.findFile(part)?.takeIf { it.isDirectory }
                ?: current.createDirectory(part)
                ?: error("PDF-kansiota ei voitu luoda Google Driveen: $part")
        }
        return current
    }

    @Synchronized
    internal fun publishBackupPdf(context: Context, parent: DocumentFile, name: String, source: Uri,
        requireAuthorized: () -> Unit = fi.vladi.valvontapoytakirja.PremiumAccess::requireCloud): Boolean {
        requireAuthorized()
        val expected = sha256(context, source)
        val existing = parent.findFile(name)
        if (existing == null) {
            publishNewPdf(context, parent, name, source, expected, requireAuthorized)
            return true
        }
        if (existing.isFile && sha256(context, existing) == expected) return false

        val nameHash = MessageDigest.getInstance("SHA-256").digest(name.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        val conflictName = "backup_${nameHash}_${expected}.pdf"
        val conflict = parent.findFile(conflictName)
        if (conflict != null) {
            check(conflict.isFile && sha256(context, conflict) == expected) { "Drive backup PDF differs" }
            return false
        }
        publishNewPdf(context, parent, conflictName, source, expected, requireAuthorized)
        return true
    }

    /** Stage and verify the bytes before exposing a new PDF name to another device. */
    private fun publishNewPdf(
        context: Context,
        parent: DocumentFile,
        name: String,
        source: Uri,
        expected: String = sha256(context, source),
        requireAuthorized: () -> Unit = fi.vladi.valvontapoytakirja.PremiumAccess::requireCloud
    ) {
        requireAuthorized()
        check(parent.findFile(name) == null) { "Drive PDF already exists: $name" }
        val target = parent.createFile("application/pdf", "$PENDING_PREFIX${java.util.UUID.randomUUID()}.pdf")
            ?: error("Cannot prepare Drive PDF")
        try {
            context.contentResolver.openInputStream(source)?.use { input ->
                context.contentResolver.openOutputStream(target.uri, "w")?.use { output ->
                    input.copyTo(output)
                } ?: error("Cannot write Drive PDF")
            } ?: error("Cannot read PDF")
            check(sha256(context, target) == expected) { "Drive PDF verification failed" }
            check(parent.findFile(name) == null) { "Drive PDF appeared during transfer: $name" }
            requireAuthorized()
            check(target.renameTo(name)) { "Cannot publish Drive PDF: $name" }
        } catch (error: Throwable) {
            runCatching { target.delete() }
            throw error
        }
    }

    private fun download(context: Context, source: DocumentFile, path: String) {
        fi.vladi.valvontapoytakirja.PremiumAccess.requireCloud()
        val temporary = File.createTempFile("pdf-sync-", ".pdf", context.cacheDir)
        try {
            val expected = sha256(context, source)
            context.contentResolver.openInputStream(source.uri)?.use { input ->
                temporary.outputStream().buffered().use { output -> input.copyTo(output) }
            } ?: error("PDF-tiedostoa ei voitu lukea Google Drivesta: $path")

            check(sha256(context, Uri.fromFile(temporary)) == expected) { "Drive PDF download verification failed" }

            val relativeDirectory = path.substringBeforeLast('/')
            val displayName = path.substringAfterLast('/')
            val saved = SharedDocumentsArchive.archivePdf(context, temporary, relativeDirectory, displayName)
            check(saved != null) { "PDF-tiedostoa ei voitu tallentaa kansioon Documents/TarkastusCloud: $path" }
        } finally {
            temporary.delete()
        }
    }

    private fun saveConflict(context: Context, conflictRoot: DocumentFile, path: String, local: Uri) {
        fi.vladi.valvontapoytakirja.PremiumAccess.requireCloud()
        val digest = sha256(context, local)
        val pathHash = MessageDigest.getInstance("SHA-256").digest(path.toByteArray())
            .joinToString("") { "%02x".format(it) }
        val name = "conflict_${pathHash}_${digest}.pdf"
        val existing = conflictRoot.findFile(name)
        if (existing == null) publishNewPdf(context, conflictRoot, name, local)
        else check(sha256(context, existing) == digest) { "Drive conflict copy differs" }
    }

    private fun sha256(context: Context, uri: Uri): String {
        val digest = MessageDigest.getInstance("SHA-256")
        context.contentResolver.openInputStream(uri)?.buffered()?.use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        } ?: error("PDF-tiedoston tarkistussummaa ei voitu lukea.")
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun sha256(context: Context, file: DocumentFile): String = sha256(context, file.uri)

    private fun validatePath(path: String) {
        require(path.isNotBlank() && !path.startsWith("/") &&
            path.split('/').none { it.isBlank() || it == "." || it == ".." } &&
            !path.contains('\\')
        ) { "PDF-synkronoinnissa havaittiin virheellinen tiedostopolku." }
    }
}
