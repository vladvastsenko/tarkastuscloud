package fi.vladi.tarkastuspoytakirja.plans

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import kotlinx.serialization.Serializable
import java.io.File
import java.util.UUID

/** Coordinates are relative to the visible, oriented page, independent of screen size. */
@Serializable
data class PlanPin(
    val snapshotName: String,
    val title: String,
    val page: Int,
    val x: Float,
    val y: Float
) {
    fun valid(): Boolean = PlanPinStore.validName(snapshotName) && page >= 0 &&
        x.isFinite() && y.isFinite() && x in 0f..1f && y in 0f..1f
}

data class NumberedPlanPin(
    val number: Int, val pin: PlanPin, val status: String = "", val description: String = "",
    val photoNumber: Int? = null, val photoId: String? = null
) {
    val label: String get() = photoNumber?.let { "$number.$it" } ?: number.toString()
    fun sameTarget(number: Int, photoNumber: Int?) = this.number == number && this.photoNumber == photoNumber
}

object PlanPinStore {
    fun validName(name: String): Boolean {
        val id = name.substringBefore('_')
        val index = name.substringAfter('_', "").removeSuffix(".png")
        return SitePlanStore.validSite(id) && name.endsWith(".png") &&
            index.length in 1..6 && index.all { it in '0'..'9' }
    }

    fun sharedPath(path: String): Boolean {
        val p = path.split('/')
        return p.size == 4 && p[0] in setOf("tarkastus_reports", "reports", "custom_reports") && SitePlanStore.validSite(p[1]) &&
            p[2] == "plans" && validName(p[3])
    }

    fun snapshotName(plan: SitePlan, page: Int): String {
        require(SitePlanStore.validSite(plan.id) && page in 0..999999)
        return "${plan.id}_$page.png"
    }

    fun file(context: Context, reportId: String, snapshotName: String, root: String = "tarkastus_reports"): File? {
        if (root !in setOf("tarkastus_reports", "reports", "custom_reports") || !SitePlanStore.validSite(reportId) || !validName(snapshotName)) return null
        return File(context.filesDir, "$root/$reportId/plans/$snapshotName")
    }

    /** Source plans are immutable; the report keeps its own immutable image of the marked page. */
    @Synchronized
    fun save(context: Context, reportId: String, plan: SitePlan, page: Int, bitmap: Bitmap, x: Float, y: Float): PlanPin {
        val pin = PlanPin(snapshotName(plan, page), plan.title, page, x, y)
        require(pin.valid())
        savePage(context, reportId, plan, page, bitmap)
        return pin
    }

    @Synchronized
    fun savePage(context: Context, reportId: String, plan: SitePlan, page: Int, bitmap: Bitmap, root: String = "tarkastus_reports"): ReportPlanPage {
        val attachment = ReportPlanPage(snapshotName(plan, page), plan.title, page)
        require(attachment.valid())
        val target = checkNotNull(file(context, reportId, attachment.snapshotName, root))
        val parent = checkNotNull(target.parentFile)
        check(parent.isDirectory || parent.mkdirs())
        if (!target.isFile) {
            val temp = File(parent, "${UUID.randomUUID()}.pending")
            try {
                temp.outputStream().use { out -> check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) }
                check(temp.length() > 0 && temp.renameTo(target))
            } finally { temp.delete() }
        }
        check(target.length() > 0)
        return attachment
    }

    fun load(context: Context, reportId: String, name: String, root: String = "tarkastus_reports", maxSide: Int = 2400): Bitmap? {
        val file = file(context, reportId, name, root)?.takeIf { it.isFile } ?: return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        val limit = maxSide.coerceIn(64, 2400)
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > limit) sample *= 2
        return BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    /** Keep the original snapshot immutable; annotations are separate portable files. */
    fun annotationTarget(context: Context, reportId: String, attachment: ReportPlanPage,
        root: String = "tarkastus_reports"): File {
        require(attachment.valid())
        return checkNotNull(file(context, reportId, "${UUID.randomUUID()}_${attachment.page}.png", root))
    }

    private fun readableImage(file: File): Boolean {
        if (!file.isFile) return false
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        return bounds.outWidth > 0 && bounds.outHeight > 0
    }

    fun displayFile(context: Context, reportId: String, attachment: ReportPlanPage,
        root: String = "tarkastus_reports"): File? =
        attachment.annotationName()?.let { file(context, reportId, it, root) }?.takeIf(::readableImage)
            ?: file(context, reportId, attachment.snapshotName, root)?.takeIf(::readableImage)

    fun loadDisplay(context: Context, reportId: String, attachment: ReportPlanPage,
        root: String = "tarkastus_reports", maxSide: Int = 2400): Bitmap? =
        attachment.annotationName()?.let { load(context, reportId, it, root, maxSide) }
            ?: load(context, reportId, attachment.snapshotName, root, maxSide)

    fun color(status: String): Int = when(status) {
        "progress" -> android.graphics.Color.rgb(180, 110, 0)
        "resolved", "verified" -> android.graphics.Color.rgb(20, 125, 68)
        else -> android.graphics.Color.rgb(195, 36, 44)
    }
}
