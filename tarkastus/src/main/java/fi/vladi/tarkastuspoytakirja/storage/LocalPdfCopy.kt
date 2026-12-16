package fi.vladi.tarkastuspoytakirja.storage

import android.Manifest
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import java.io.DataInputStream
import java.io.File
import java.io.OutputStream

/** Exports a copy only to on-device public Downloads. Never delegates saving to another app. */
object LocalPdfCopy {
    const val FOLDER = "TarkastusCloud"
    data class Saved(val uri: Uri, val name: String)

    // Android 8/9 requires both storage AppOps before it mounts the public Downloads directory.
    fun legacyPermissions(): Array<String> =
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) arrayOf(
            Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE
        ) else emptyArray()

    fun needsLegacyPermission(context: Context): Boolean = legacyPermissions().any {
        ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED
    }

    @Synchronized
    fun save(context: Context, source: Uri, name: String): Saved {
        require(name.endsWith(".pdf", ignoreCase = true) && name.length > 4 &&
            !name.startsWith('.') && File(name).name == name && name.none { it in "\\:*?\"<>|" || it.isISOControl() })
        check(!needsLegacyPermission(context)) { "Downloads storage permission denied" }
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) saveMediaStore(context, source, name)
        else saveLegacy(context, source, name)
    }

    private fun copyPdf(context: Context, source: Uri, output: OutputStream) {
        DataInputStream(checkNotNull(context.contentResolver.openInputStream(source)).buffered()).use { input ->
            val signature = ByteArray(5)
            input.readFully(signature)
            check(signature.contentEquals("%PDF-".toByteArray(Charsets.US_ASCII))) { "Invalid PDF header" }
            output.write(signature)
            check(input.copyTo(output) > 0) { "Empty PDF body" }
        }
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.Q)
    private fun saveMediaStore(context: Context, source: Uri, name: String): Saved {
        val resolver = context.contentResolver
        val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val relativePath = "${Environment.DIRECTORY_DOWNLOADS}/$FOLDER/"
        // Some Android providers reserve different physical paths but keep duplicate display names.
        val existingNames = checkNotNull(resolver.query(collection, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME),
            "${MediaStore.MediaColumns.RELATIVE_PATH}=?", arrayOf(relativePath), null)).use { cursor ->
            buildSet { while (cursor.moveToNext()) add(cursor.getString(0).lowercase(java.util.Locale.ROOT)) }
        }
        val displayName = candidateNames(name).firstOrNull { it.lowercase(java.util.Locale.ROOT) !in existingNames }
            ?: error("No unused PDF filename")
        val newEntry = checkNotNull(resolver.insert(collection, ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }))
        try {
            // MediaStore assigns a non-colliding name. Read the actual name for user feedback.
            checkNotNull(resolver.openOutputStream(newEntry, "w")).use { copyPdf(context, source, it) }
            val actualName = resolver.query(newEntry, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME),
                null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null } ?: displayName
            val ready = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            check(resolver.update(newEntry, ready, null, null) == 1)
            return Saved(newEntry, actualName)
        } catch (failure: Throwable) {
            runCatching { resolver.delete(newEntry, null, null) }
            throw failure
        }
    }

    private fun candidateNames(name: String): Sequence<String> =
        (1..9999).asSequence().map { if (it == 1) name else "${name.dropLast(4)} ($it).pdf" }

    @Suppress("DEPRECATION")
    private fun saveLegacy(context: Context, source: Uri, name: String): Saved {
        val folder = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), FOLDER)
        check(folder.mkdirs() || folder.isDirectory)
        val target = candidateNames(name).map { File(folder, it) }.firstOrNull { it.createNewFile() }
            ?: error("No unused PDF filename")
        try {
            target.outputStream().use { output ->
                copyPdf(context, source, output)
                output.fd.sync()
            }
        } catch (failure: Throwable) {
            target.delete()
            throw failure
        }
        runCatching { MediaScannerConnection.scanFile(context, arrayOf(target.absolutePath), arrayOf("application/pdf"), null) }
        // Only used internally by the save operation, never sent through an external intent.
        return Saved(Uri.fromFile(target), target.name)
    }
}
