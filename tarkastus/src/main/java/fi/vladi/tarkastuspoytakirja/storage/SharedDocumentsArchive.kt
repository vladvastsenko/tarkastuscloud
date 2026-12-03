package fi.vladi.tarkastuspoytakirja.storage

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import java.nio.file.Files
import java.io.File

/**
 * Shared public archive for both report types.
 * On Android 10+ MediaStore creates Documents/TarkastusCloud and its subfolders
 * without asking for broad storage permission.
 */
object SharedDocumentsArchive {
    private const val ROOT = "TarkastusCloud"

    /** Create a visible marker on first launch so the user can immediately find the shared folder. */
    fun ensureFolder(context: Context) {
        val preferences = context.getSharedPreferences("shared_documents_archive", Context.MODE_PRIVATE)
        if (preferences.getBoolean("root_folder_created_v1", false)) return
        val marker = File(context.cacheDir, "Kansion_sijainti.txt")
        runCatching {
            marker.writeText("Tarkastuksen raportit ja asetukset tallennetaan tähän kansioon.\\n")
            val created = archiveFile(
                context,
                marker,
                "Asetukset",
                "Kansion_sijainti.txt",
                "text/plain",
                overwrite = false
            )
            if (created != null) preferences.edit().putBoolean("root_folder_created_v1", true).apply()
        }
        marker.delete()
    }

    /**
     * Remove legacy photo copies that earlier versions exported into the public
     * Documents archive. Report photos now remain only in app-private storage.
     */
    fun removeArchivedReportPhotos(context: Context) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                val relativePath = "${Environment.DIRECTORY_DOCUMENTS}/$ROOT/Raportit/Kuvat/%"
                val ids = mutableListOf<Uri>()
                resolver.query(
                    collection,
                    arrayOf(MediaStore.MediaColumns._ID),
                    "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ? AND ${MediaStore.MediaColumns.MIME_TYPE} LIKE ?",
                    arrayOf(relativePath, "image/%"),
                    null
                )?.use { cursor ->
                    val idColumn = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                    while (cursor.moveToNext()) {
                        ids += Uri.withAppendedPath(collection, cursor.getLong(idColumn).toString())
                    }
                }
                ids.forEach { resolver.delete(it, null, null) }
            } else {
                val directory = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS),
                    "$ROOT/Raportit/Kuvat"
                )
                directory.walkTopDown()
                    .filter { it.isFile && it.extension.lowercase() in setOf("jpg", "jpeg", "png", "webp", "heic") }
                    .forEach { it.delete() }
            }
        }
    }

    /** Publish a fresh PDF. Existing archive entries are never opened for writing or deleted. */
    @Synchronized
    fun archivePdf(context: Context, source: File, directory: String, name: String = source.name): Uri? {
        require(directory.split('/').none { it.isBlank() || it == "." || it == ".." || '\\' in it })
        require(name.endsWith(".pdf", ignoreCase = true) && File(name).name == name && '\\' !in name)
        if (!source.isFile || source.length() == 0L) return null
        return runCatching {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
                val folder = File(legacyPdfRoot(context), directory)
                check(folder.isDirectory || folder.mkdirs())
                val target = File(folder, name)
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", target)
                publishPdfFile(source, target)
                uri
            } else {
                val resolver = context.contentResolver
                val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                val relativePath = "${Environment.DIRECTORY_DOCUMENTS}/$ROOT/$directory/"
                val existing = resolver.query(
                    collection,
                    arrayOf(MediaStore.MediaColumns._ID),
                    "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${MediaStore.MediaColumns.RELATIVE_PATH}=?",
                    arrayOf(name, relativePath), null
                ) ?: error("Cannot check PDF archive")
                existing.use { check(!it.moveToFirst()) { "PDF already exists" } }
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val uri = checkNotNull(resolver.insert(collection, values))
                try {
                    resolver.openOutputStream(uri, "w")?.use { output ->
                        source.inputStream().use { input -> check(input.copyTo(output) == source.length()) }
                    } ?: error("Cannot open PDF output")
                    val ready = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                    check(resolver.update(uri, ready, null, null) == 1)
                } catch (error: Throwable) {
                    runCatching { resolver.delete(uri, null, null) }
                    throw error
                }
                uri
            }
        }.onFailure { android.util.Log.w("PdfArchive", "Could not publish PDF", it) }.getOrNull()
    }

    /** Publish within an app-owned directory using an atomic, fail-if-present link. */
    @androidx.annotation.VisibleForTesting(otherwise = androidx.annotation.VisibleForTesting.PRIVATE)
    fun publishPdfFile(source: File, target: File) {
        check(source.isFile && source.length() > 0)
        val temporary = File.createTempFile("pdf-", ".pending", target.parentFile)
        try {
            temporary.outputStream().use { output ->
                source.inputStream().use { input -> check(input.copyTo(output) == source.length()) }
                output.fd.sync()
            }
            Files.createLink(target.toPath(), temporary.toPath())
        } finally {
            temporary.delete()
        }
    }

    fun legacyPdfRoot(context: Context): File = File(context.filesDir, "pdf_archive")

    fun archiveFile(
        context: Context,
        source: File,
        relativeDirectory: String,
        displayName: String = source.name,
        mimeType: String = mimeTypeFor(displayName),
        overwrite: Boolean = true
    ): Uri? {
        if (mimeType.equals("application/pdf", ignoreCase = true) || displayName.endsWith(".pdf", ignoreCase = true)) {
            return archivePdf(context, source, relativeDirectory, displayName)
        }
        if (!source.isFile || !source.exists()) return null
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                val relativePath = "${Environment.DIRECTORY_DOCUMENTS}/$ROOT/${relativeDirectory.trim('/')}/"
                resolver.query(
                    collection,
                    arrayOf(MediaStore.MediaColumns._ID),
                    "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${MediaStore.MediaColumns.RELATIVE_PATH}=?",
                    arrayOf(displayName, relativePath),
                    null
                )?.use { cursor ->
                    if (!overwrite && cursor.moveToFirst()) {
                        return@runCatching Uri.withAppendedPath(collection, cursor.getLong(0).toString())
                    }
                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(0)
                        resolver.delete(Uri.withAppendedPath(collection, id.toString()), null, null)
                    }
                }
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
                    put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val uri = resolver.insert(collection, values) ?: error("Cannot create archive entry")
                try {
                    resolver.openOutputStream(uri, "w")?.use { output ->
                        source.inputStream().buffered().use { input -> input.copyTo(output) }
                    } ?: error("Cannot open archive output")
                    val ready = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
                    resolver.update(uri, ready, null, null)
                } catch (error: Throwable) {
                    resolver.delete(uri, null, null)
                    throw error
                }
                uri
            } else {
                val directory = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS),
                    "$ROOT/${relativeDirectory.trim('/')}"
                )
                if (!directory.exists() && !directory.mkdirs()) error("Cannot create archive directory")
                val target = File(directory, displayName)
                if (!overwrite && target.exists()) return@runCatching Uri.fromFile(target)
                source.copyTo(target, overwrite = true)
                Uri.fromFile(target)
            }
        }.getOrNull()
    }

    fun archiveText(
        context: Context,
        text: String,
        relativeDirectory: String,
        displayName: String,
        mimeType: String = "application/json"
    ): Uri? {
        val temporary = File(context.cacheDir, "archive_${displayName.hashCode()}_${System.nanoTime()}.tmp")
        return runCatching {
            temporary.writeText(text, Charsets.UTF_8)
            archiveFile(context, temporary, relativeDirectory, displayName, mimeType)
        }.getOrNull().also { temporary.delete() }
    }

    private fun mimeTypeFor(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
        "pdf" -> "application/pdf"
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        else -> "application/octet-stream"
    }
}
