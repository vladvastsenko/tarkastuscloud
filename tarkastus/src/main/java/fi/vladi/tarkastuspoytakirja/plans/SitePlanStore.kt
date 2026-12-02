package fi.vladi.tarkastuspoytakirja.plans

import android.content.Context
import android.net.Uri
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.pdf.PdfRenderer
import android.os.Build
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import java.io.File
import java.util.UUID

data class SitePlan(val file: File) {
    val id: String get() = file.name.substringBefore('_')
    val title: String get() = file.nameWithoutExtension.substringAfter('_')
    val pdf: Boolean get() = file.extension == "pdf"
}

object SitePlanStore {
    private const val MAX_BYTES = 50L * 1024 * 1024
    private val idPattern = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
    fun validSite(id: String) = idPattern.matches(id)
    fun validName(name: String): Boolean {
        val id = name.substringBefore('_')
        return idPattern.matches(id) && name.substringAfter('_', "").isNotBlank() &&
            name.length <= 240 && name.none { it == '/' || it == '\\' || it.isISOControl() } &&
            name.substringAfterLast('.', "") in setOf("pdf", "jpg", "png")
    }
    fun sharedPath(path: String): Boolean {
        val parts = path.split('/')
        return parts.size == 3 && parts[0] == "site_plans" && validSite(parts[1]) && validName(parts[2])
    }
    private fun directory(context: Context, siteId: String): File {
        require(validSite(siteId))
        return File(context.filesDir, "site_plans/$siteId")
    }
    fun list(context: Context, siteId: String): List<SitePlan> {
        if (!validSite(siteId)) return emptyList()
        return directory(context, siteId).listFiles()?.filter { it.isFile && validName(it.name) }
            ?.map(::SitePlan)?.sortedBy { it.title.lowercase(java.util.Locale.ROOT) }.orEmpty()
    }
    fun suggestedTitle(context: Context, uri: Uri): String =
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null }?.substringBeforeLast('.')
        }.getOrNull().orEmpty()

    fun importPlan(context: Context, siteId: String, uri: Uri, title: String): SitePlan =
        importInto(context, directory(context, siteId), uri, title)

    /** Import for preview only; source is never published in the site library or cloud. */
    fun importTemporaryPlan(context: Context, uri: Uri, title: String): SitePlan =
        importInto(context, File(context.cacheDir, "report_plan_imports"), uri, title)

    private fun importInto(context: Context, dir: File, uri: Uri, title: String): SitePlan {
        check(dir.isDirectory || dir.mkdirs())
        val safeTitle = title.trim().replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").take(60)
        require(safeTitle.isNotBlank())
        val id = UUID.randomUUID().toString()
        val temporary = File(dir, "$id.pending")
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                temporary.outputStream().buffered().use { out ->
                    val buffer = ByteArray(65536)
                    var total = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        total += n
                        require(total <= MAX_BYTES)
                        out.write(buffer, 0, n)
                    }
                }
            } ?: error("Cannot read plan")
            val header = ByteArray(8)
            val read = temporary.inputStream().use { it.read(header) }
            val extension = when {
                read >= 5 && String(header, 0, 5, Charsets.US_ASCII) == "%PDF-" -> "pdf"
                read >= 8 && header.contentEquals(byteArrayOf(-119, 80, 78, 71, 13, 10, 26, 10)) -> "png"
                read >= 3 && header[0] == (-1).toByte() && header[1] == (-40).toByte() && header[2] == (-1).toByte() -> "jpg"
                else -> {
                    // Android gallery may provide HEIC/WebP instead of JPEG/PNG.
                    val bitmap = render(SitePlan(temporary), 0)
                    try {
                        temporary.outputStream().use { out ->
                            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out))
                        }
                    } finally { bitmap.recycle() }
                    require(temporary.length() in 1L..MAX_BYTES)
                    "png"
                }
            }
            if (extension == "pdf") {
                ParcelFileDescriptor.open(temporary, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                    PdfRenderer(fd).use { renderer -> require(renderer.pageCount > 0) }
                }
            } else {
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(temporary.path, options)
                require(options.outWidth > 0 && options.outHeight > 0)
            }
            val destination = File(dir, "${id}_$safeTitle.$extension")
            check(temporary.renameTo(destination))
            return SitePlan(destination)
        } finally { temporary.delete() }
    }

    fun pages(plan: SitePlan): Int = if (!plan.pdf) 1 else
        ParcelFileDescriptor.open(plan.file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
            PdfRenderer(fd).use { it.pageCount }
        }

    fun render(plan: SitePlan, page: Int, maxSide: Int = 2200): Bitmap {
        require(page >= 0)
        if (plan.pdf) {
            return ParcelFileDescriptor.open(plan.file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
                PdfRenderer(fd).use { renderer ->
                    renderer.openPage(page).use { source ->
                        val scale = maxSide.toFloat() / maxOf(source.width, source.height)
                        Bitmap.createBitmap((source.width * scale).toInt().coerceAtLeast(1),
                            (source.height * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888).apply {
                            eraseColor(Color.WHITE)
                            source.render(this, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        }
                    }
                }
            }
        }
        require(page == 0)
        if (Build.VERSION.SDK_INT >= 28) {
            return ImageDecoder.decodeBitmap(ImageDecoder.createSource(plan.file)) { decoder, info, _ ->
                val scale = minOf(1f, maxSide.toFloat() / maxOf(info.size.width, info.size.height))
                decoder.setTargetSize((info.size.width * scale).toInt().coerceAtLeast(1),
                    (info.size.height * scale).toInt().coerceAtLeast(1))
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(plan.file.path, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0)
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxSide) sample *= 2
        return checkNotNull(BitmapFactory.decodeFile(plan.file.path, BitmapFactory.Options().apply { inSampleSize = sample }))
    }
}
