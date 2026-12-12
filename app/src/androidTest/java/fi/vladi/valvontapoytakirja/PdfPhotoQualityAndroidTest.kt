package fi.vladi.valvontapoytakirja

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import fi.vladi.tarkastuspoytakirja.model.AppSettings
import fi.vladi.tarkastuspoytakirja.model.InspectionObservation
import fi.vladi.tarkastuspoytakirja.model.InspectionReport
import fi.vladi.tarkastuspoytakirja.model.ReportPhoto
import fi.vladi.tarkastuspoytakirja.pdf.PdfPhotoQuality
import fi.vladi.tarkastuspoytakirja.pdf.ReportPdfGenerator
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.random.Random

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 35)
class PdfPhotoQualityAndroidTest {
    @Test fun fortyEightPhotosKeepCaptionsLayoutAndAnnotationWithSmallerPdf() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = kotlin.io.path.createTempDirectory(context.cacheDir.toPath(), "cloud-pdf-photos-").toFile()
        val outputs = mutableListOf<File>()
        val previousQuality = PdfPhotoQuality.selected(context)
        fun <T> withQuality(mode: PdfPhotoQuality, generate: () -> T): T {
            PdfPhotoQuality.save(context, mode)
            return generate()
        }
        try {
            val photos = (1..48).map { index ->
                val source = File(directory, "image-$index.jpg")
                fixture(source, index, marked = false)
                val annotation = if (index == 1) File(directory, "marked-1.jpg").also { fixture(it, index, marked = true) } else null
                ReportPhoto(filePath = source.path, annotatedPath = annotation?.path.orEmpty(),
                    caption = "CloudPhoto" + index.toString().padStart(2, '0'))
            }
            val markedSource = File(photos.first().annotatedPath)
            val originalSource = File(photos.first().filePath)
            val originalBytes = originalSource.readBytes()
            val markedBytes = markedSource.readBytes()
            val report = InspectionReport(
                siteName = "Sample inspection", siteAddress = "Sample site",
                observations = listOf(InspectionObservation(location = "North wall", photos = photos)),
                photosPerPdfPage = 9, pdfLanguage = "en")
            val high = withQuality(PdfPhotoQuality.HIGH) { ReportPdfGenerator.generate(context, report) }.also(outputs::add)
            val standard = withQuality(PdfPhotoQuality.ORDINARY) { ReportPdfGenerator.generate(context, report) }.also(outputs::add)
            Log.i("CloudPdfQuality", "48 photos at 9/page: Standard=${standard.length()} bytes High=${high.length()} bytes")
            assertTrue("Standard=${standard.length()}, High=${high.length()}", standard.length() < high.length())
            val standardPages = examine(standard)
            val highPages = examine(high)
            assertEquals(highPages.map { it.text }, standardPages.map { it.text })
            assertTrue(standardPages.any { it.text.contains("North wall") })
            val captionsByPage = standardPages.map { page -> Regex("CloudPhoto[0-9]{2}").findAll(page.text).map { it.value }.toList() }
            assertEquals(photos.map { it.caption }, captionsByPage.flatten())
            assertTrue(captionsByPage.all { it.size <= 9 })
            assertTrue(captionsByPage.maxOf { it.size } >= 7)
            assertTrue("Annotated selection visible in final render", standardPages.sumOf { it.markPixels } > 24)
            assertEquals(highPages.map { it.markPixels }, standardPages.map { it.markPixels })
            assertTrue("Ordinary photos visible in native render", standardPages.sumOf { it.photoPixels } > 100_000)
            for ((before, after) in highPages.zip(standardPages)) {
                assertTrue("Photo area changed: ${before.photoPixels} versus ${after.photoPixels}",
                    kotlin.math.abs(before.photoPixels - after.photoPixels) <= maxOf(24, before.photoPixels / 33))
            }
            assertArrayEquals(originalBytes, originalSource.readBytes())
            assertArrayEquals(markedBytes, markedSource.readBytes())

            // Use independently identifiable images here: PdfRenderer can join/split text
            // extraction differently around page footers in the one-photo layout.
            val colors = listOf(Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW, Color.CYAN)
            val layoutPhotos = colors.mapIndexed { index, color ->
                val source = File(directory, "layout-$index.jpg")
                val bitmap = Bitmap.createBitmap(1272, 848, Bitmap.Config.ARGB_8888)
                try {
                    bitmap.eraseColor(color)
                    source.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it)) }
                } finally { bitmap.recycle() }
                ReportPhoto(filePath = source.path, caption = "Layout photo ${index + 1}")
            }
            for (capacity in listOf(1, 4)) {
                val fewer = report.copy(photosPerPdfPage = capacity,
                    observations = listOf(report.observations.first().copy(photos = layoutPhotos)))
                val a = withQuality(PdfPhotoQuality.ORDINARY) { ReportPdfGenerator.generate(context, fewer) }.also(outputs::add)
                val b = withQuality(PdfPhotoQuality.HIGH) { ReportPdfGenerator.generate(context, fewer) }.also(outputs::add)
                val aPages = examine(a, colors)
                val bPages = examine(b, colors)
                assertEquals(bPages.map { it.text }, aPages.map { it.text })
                assertEquals(bPages.map { it.colors }, aPages.map { it.colors })
                assertTrue(aPages.all { it.colors.size <= capacity })
                assertEquals(colors, aPages.flatMap { it.colors })
            }
            val first = report.copy(siteId = "quality-site", customerId = "quality-client",
                observations = listOf(report.observations.first().copy(photos = photos.take(9))))
            val second = first.copy(id = java.util.UUID.randomUUID().toString(),
                observations = listOf(report.observations.first().copy(photos = photos.drop(9).take(9))))
            val bundleHigh = withQuality(PdfPhotoQuality.HIGH) {
                ReportPdfGenerator.generateCollection(context, listOf(first, second), AppSettings(), "en")
            }.also(outputs::add)
            val bundleStandard = withQuality(PdfPhotoQuality.ORDINARY) {
                ReportPdfGenerator.generateCollection(context, listOf(first, second), AppSettings(), "en")
            }.also(outputs::add)
            assertTrue(bundleStandard.length() < bundleHigh.length())
            assertEquals(examine(bundleHigh).map { it.text }, examine(bundleStandard).map { it.text })
        } finally {
            PdfPhotoQuality.save(context, previousQuality)
            outputs.forEach { it.delete() }
            directory.deleteRecursively()
        }
    }

    private data class PageProbe(val text: String, val markPixels: Int, val photoPixels: Int, val colors: List<Int>)

    private fun examine(file: File, expectedColors: List<Int> = emptyList()): List<PageProbe> =
        PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)).use { renderer ->
            (0 until renderer.pageCount).map { n ->
                renderer.openPage(n).use { page ->
                    assertEquals(595, page.width)
                    assertEquals(842, page.height)
                    val bitmap = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
                    try {
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        val pixels = IntArray(bitmap.width * bitmap.height)
                        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
                        var markPixels = 0
                        var photoPixels = 0
                        val colorCounts = IntArray(expectedColors.size)
                        for (pixel in pixels) {
                            val red = Color.red(pixel)
                            val green = Color.green(pixel)
                            val blue = Color.blue(pixel)
                            if (red > 200 && blue > 160 && green < 70) markPixels++
                            if (blue > 110 && blue - red > 25) photoPixels++
                            expectedColors.forEachIndexed { index, color ->
                                if (kotlin.math.abs(red - Color.red(color)) < 24 &&
                                    kotlin.math.abs(green - Color.green(color)) < 24 &&
                                    kotlin.math.abs(blue - Color.blue(color)) < 24) colorCounts[index]++
                            }
                        }
                        PageProbe(page.textContents.joinToString(" ") { it.text }, markPixels, photoPixels,
                            expectedColors.filterIndexed { index, _ -> colorCounts[index] > 200 })
                    } finally { bitmap.recycle() }
                }
            }
        }

    private fun fixture(path: File, index: Int, marked: Boolean) {
        val width = 1272
        val height = 848
        val random = Random(index)
        val pixels = IntArray(width * height) { position ->
            val x = position % width
            val y = position / width
            val noise = random.nextInt(-35, 36)
            val mortar = if (y % 97 < 7 || (x + (y / 97 % 2) * 55) % 161 < 5) 18 else 0
            Color.rgb(72 + x * 25 / width + noise + mortar, 115 + index % 20 + noise + mortar,
                150 + y * 18 / height + noise + mortar)
        }
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
            if (marked) {
                val mark = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.MAGENTA
                    strokeWidth = 9f
                    style = Paint.Style.STROKE
                }
                Canvas(bitmap).drawRect(220f, 179f, 475f, 380f, mark)
            }
            path.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it)) }
        } finally { bitmap.recycle() }
    }
}
