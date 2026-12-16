package fi.vladi.valvontapoytakirja.cloud

import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.documentfile.provider.DocumentFile
import fi.vladi.valvontapoytakirja.PremiumAccess
import fi.vladi.tarkastuspoytakirja.model.ReportCollection.SiteKey
import fi.vladi.tarkastuspoytakirja.data.ReportRepository
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun isGoogleDriveZipDestination(uri: Uri): Boolean =
    uri.authority == "com.google.android.apps.docs" ||
        uri.authority?.startsWith("com.google.android.apps.docs.") == true

/**
 * Local-first backup of the complete app-private files directory.
 * The archive is portable between installs of the same Tarkastus application id.
 */
object CloudBackupManager {
    data class BackupFile(val uri: Uri, val name: String, val sizeBytes: Long, val lastModified: Long)

    fun listBackups(context: Context, treeUri: Uri): List<BackupFile> {
        fi.vladi.valvontapoytakirja.PremiumAccess.requireCloud()
        val folder = DocumentFile.fromTreeUri(context, treeUri)
            ?: error("Valittua Google Drive -kansiota ei voi avata.")
        check(folder.isDirectory && folder.canRead()) { "Valitun Google Drive -kansion sisältöä ei voi lukea." }
        return folder.listFiles()
            .filter { it.isFile && it.name?.startsWith("TarkastusCloud_backup_") == true && it.name?.endsWith(".zip") == true }
            .map { BackupFile(it.uri, it.name.orEmpty(), it.length(), it.lastModified()) }
            .sortedByDescending { backupTimestamp(it.name) ?: it.lastModified }
    }

    private fun backupTimestamp(name: String): Long? {
        val stamp = name.removePrefix("TarkastusCloud_backup_").removePrefix("group_").removeSuffix(".zip")
        return listOf("yyyyMMdd_HHmmss_SSS", "yyyyMMdd_HHmmss").firstNotNullOfOrNull { pattern ->
            runCatching { SimpleDateFormat(pattern, Locale.US).parse(stamp)?.time }.getOrNull()
        }
    }
    private const val MAX_ENTRIES = 20_000
    private const val MAX_UNPACKED_BYTES = 2L * 1024L * 1024L * 1024L

    @Synchronized
    private fun writeArchive(context: Context, tempZip: File, group: SiteKey? = null) {
        fi.vladi.valvontapoytakirja.CustomStore.withStorageLock {
            if (group == null) writeBackupArchive(context.filesDir, tempZip, MAX_ENTRIES, MAX_UNPACKED_BYTES)
            else {
                val stage = java.nio.file.Files.createTempDirectory(context.cacheDir.toPath(), "group-source-").toFile()
                try {
                    writeScopedReportFiles(context.filesDir, stage, group, ReportRepository(context).listReports())
                    writeBackupArchive(stage, tempZip, MAX_ENTRIES, MAX_UNPACKED_BYTES, BackupScope.GROUP)
                } finally { stage.deleteRecursively() }
            }
        }
    }

    fun retainedCopies(context: Context): List<File> =
        File(context.applicationInfo.dataDir).listFiles()?.filter {
            it.isDirectory && it.name.matches(Regex("tarkastus_retained_[0-9a-f-]{36}")) &&
                it.canonicalFile.parentFile == File(context.applicationInfo.dataDir).canonicalFile
        }?.sortedByDescending { it.lastModified() }.orEmpty()

    fun exportRetainedCopy(context: Context, name: String, uri: Uri, paidAccess: () -> Boolean) {
        require(!isGoogleDriveZipDestination(uri)) { "Use the Premium Google Drive backup" }
        check(paidAccess()) { "Premium required" }
        val root = retainedCopies(context).firstOrNull { it.name == name } ?: error("Copy not found")
        val temp = File.createTempFile("retained-", ".zip", context.cacheDir)
        try {
            writeBackupArchive(root, temp, MAX_ENTRIES, MAX_UNPACKED_BYTES)
            check(paidAccess()) { "Premium required" }
            writeVerifiedBackup(context, temp, uri)
        } finally { temp.delete() }
    }

    fun backupToDocument(context: Context, uri: Uri, paidAccess: () -> Boolean) {
        require(!isGoogleDriveZipDestination(uri)) { "Use the Premium Google Drive backup" }
        check(paidAccess()) { "Premium required" }
        val temp = File.createTempFile("local-backup-", ".zip", context.cacheDir)
        try {
            writeArchive(context, temp)
            check(paidAccess()) { "Premium required" }
            writeVerifiedBackup(context, temp, uri)
        } finally { temp.delete() }
    }

    fun backupGroupToDocument(context: Context, uri: Uri, group: SiteKey, paidAccess: () -> Boolean) {
        require(!isGoogleDriveZipDestination(uri)) { "Use the Premium Google Drive backup" }
        check(paidAccess()) { "Premium required" }
        val temp = File.createTempFile("local-group-backup-", ".zip", context.cacheDir)
        try {
            writeArchive(context, temp, group)
            check(paidAccess()) { "Premium required" }
            writeVerifiedBackup(context, temp, uri)
        } finally { temp.delete() }
    }

    private fun writeVerifiedBackup(context: Context, archive: File, target: Uri) {
        val expected = archive.inputStream().use(::digestStream)
        val resolver = context.contentResolver
        checkNotNull(resolver.openOutputStream(target, "wt")).use { output ->
            archive.inputStream().buffered().use { input -> input.copyTo(output) }
        }
        val actual = checkNotNull(resolver.openInputStream(target)).use(::digestStream)
        check(expected.contentEquals(actual)) { "ZIP checksum mismatch" }
    }

    private fun digestStream(input: java.io.InputStream): ByteArray {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(65536)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            digest.update(buffer, 0, count)
        }
        return digest.digest()
    }

    fun backupToFolder(context: Context, treeUri: Uri, group: SiteKey? = null): String {
        val transfer = PremiumAccess.beginTransfer()
        fun requireAuthorized() = PremiumAccess.requireTransfer(transfer)
        val folder = DocumentFile.fromTreeUri(context, treeUri)
            ?: error("Valittua Google Drive -kansiota ei voi avata.")
        check(folder.isDirectory && folder.canWrite()) {
            "Valittuun kansioon ei voi tallentaa."
        }

        val tempZip = File.createTempFile("drive-backup-", ".zip", context.cacheDir)
        try {
            writeArchive(context, tempZip, group)
            requireAuthorized()
            val prefix = if (group == null) "TarkastusCloud_backup_" else "TarkastusCloud_backup_group_"
            val displayName = "$prefix${SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())}.zip"
            check(folder.findFile(displayName) == null) { "Backup already exists" }
            val target = folder.createFile("application/zip", "tarkastus-pending-${java.util.UUID.randomUUID()}.zip")
                ?: error("Varmuuskopiotiedostoa ei voitu luoda Google Driveen.")
            try {
                writeVerifiedBackup(context, tempZip, target.uri)
                requireAuthorized()
                check(folder.findFile(displayName) == null) { "Backup appeared during transfer" }
                check(target.renameTo(displayName)) { "Cannot publish verified ZIP backup" }
            } catch (error: Throwable) {
                runCatching { target.delete() }
                throw error
            }
            if (group != null) return displayName // A scoped ZIP must never copy unrelated PDFs.
            val pdfCount = copyPdfExportsToDrive(context, folder, ::requireAuthorized)
            return "$displayName; PDF: $pdfCount"
        } finally {
            tempZip.delete()
        }
    }

    private fun copyPdfExportsToDrive(context: Context, destinationRoot: DocumentFile, requireAuthorized: () -> Unit): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return 0
        val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val basePath = "${Environment.DIRECTORY_DOCUMENTS}/TarkastusCloud/"
        val selection = "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ? AND ${MediaStore.MediaColumns.MIME_TYPE} = ?"
        val args = arrayOf("${basePath}Raportit/PDF/%", "application/pdf")
        var copied = 0
        context.contentResolver.query(
            collection,
            arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME, MediaStore.MediaColumns.RELATIVE_PATH),
            selection,
            args,
            null
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            val pathColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.RELATIVE_PATH)
            while (cursor.moveToNext()) {
                requireAuthorized()
                val displayName = cursor.getString(nameColumn) ?: continue
                val relativePath = cursor.getString(pathColumn) ?: continue
                val subPath = relativePath.removePrefix(basePath).trim('/')
                if (subPath.isBlank() || subPath.split('/').any { it == ".." || it == "." || it.isBlank() }) continue
                var folder = destinationRoot
                subPath.split('/').forEach { segment ->
                    folder = folder.findFile(segment) ?: folder.createDirectory(segment) ?: error("Drive-kansiota ei voitu luoda.")
                }
                val sourceUri = android.content.ContentUris.withAppendedId(collection, cursor.getLong(idColumn))
                if (PdfArchiveSyncManager.publishBackupPdf(context, folder, displayName, sourceUri, requireAuthorized)) copied++
            }
        }
        return copied
    }

    fun restoreCloudFromUri(context: Context, archiveUri: Uri, beforeFullRestore: () -> Unit = {}): String {
        val transfer = PremiumAccess.beginTransfer()
        return restoreFromUri(context, archiveUri, beforeFullRestore) { PremiumAccess.requireTransfer(transfer) }
    }

    @Synchronized
    fun restoreFromUri(context: Context, archiveUri: Uri, beforeFullRestore: () -> Unit = {},
        beforeCommit: () -> Unit = {}): String {
        val original = File(context.applicationInfo.dataDir, "files")
        recoverInterruptedRestore(original)
        // Stage beside filesDir so the final rename stays on the same filesystem.
        val staging = File(context.filesDir.parentFile, "tarkastus_restore_staging").apply {
            deleteRecursively()
            check(mkdirs()) { "Palautuksen väliaikaista kansiota ei voitu luoda." }
        }
        var merged: File? = null
        try {
            val input = context.contentResolver.openInputStream(archiveUri)
                ?: error("Cannot open backup")
            val scope = extractBackup(input, staging, MAX_ENTRIES, MAX_UNPACKED_BYTES, allowScoped = true)
            val current = context.filesDir
            val replacement = if (scope == BackupScope.GROUP) {
                File(current.parentFile, "tarkastus_group_restore_staging").also {
                    check(!it.exists() && it.mkdirs())
                    merged = it
                    stageScopedMerge(staging, current, it)
                }
            } else {
                relocateBackupPaths(staging, original)
                beforeFullRestore()
                staging
            }
            beforeCommit()
            // Keep the current local data until the complete archive has been extracted and validated.
            val previous = File(current.parentFile, "tarkastus_restore_previous")
            // Never discard a previous recovery copy after an interrupted restore.
            if (previous.exists()) {
                if (!current.exists()) {
                    check(previous.renameTo(current)) { "Keskeytyneen palautuksen tietoja ei voitu palauttaa." }
                } else {
                    error("Aiemman palautuksen turvakopio on olemassa. Tarkista tiedot ennen uutta palautusta.")
                }
            }
            check(current.renameTo(previous)) { "Nykyisiä tietoja ei voitu suojata palautuksen ajaksi." }
            if (!replacement.renameTo(current)) {
                check(previous.renameTo(current)) { "Palautus epäonnistui. Alkuperäiset tiedot ovat turvakansiossa." }
                error("Varmuuskopion käyttöönotto epäonnistui. Nykyiset tiedot palautettiin.")
            }
            val retained = File(current.parentFile, "tarkastus_retained_" + java.util.UUID.randomUUID())
            check(previous.renameTo(retained)) { "Restored data installed; previous data retained in recovery folder" }
            return "Varmuuskopio palautettiin onnistuneesti."
        } finally {
            staging.deleteRecursively()
            merged?.deleteRecursively()
        }
    }
}
