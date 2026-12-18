package fi.vladi.valvontapoytakirja

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import fi.vladi.tarkastuspoytakirja.model.InspectionObservation
import fi.vladi.tarkastuspoytakirja.model.InspectionReport
import fi.vladi.tarkastuspoytakirja.model.ReportPhoto
import fi.vladi.tarkastuspoytakirja.pdf.ReportPdfGenerator
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CloudPdfPhotoGeometryTest {
    @Test fun portraitPairUsesThePageWidthWithoutCropping() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = kotlin.io.path.createTempDirectory(context.cacheDir.toPath(), "pdf-geometry").toFile()
        var output: File? = null
        try {
            val photos = listOf(Color.RED, Color.BLUE).mapIndexed { i, color ->
                val file = File(directory, "photo-$i.png")
                val bitmap = Bitmap.createBitmap(360, 480, Bitmap.Config.ARGB_8888)
                try {
                    bitmap.eraseColor(color)
                    file.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
                } finally { bitmap.recycle() }
                ReportPhoto(filePath = file.path, caption = "Sample $i")
            }
            val file = ReportPdfGenerator.generate(context, InspectionReport(
                siteAddress = "Sample geometry", photosPerPdfPage = 2,
                observations = listOf(InspectionObservation(location = "Sample room", photos = photos)),
                pdfLanguage = "en"))
            output = file
            var matched = false
            PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)).use { renderer ->
                repeat(renderer.pageCount) { index ->
                    renderer.openPage(index).use { page ->
                        val bitmap = Bitmap.createBitmap(page.width, page.height, Bitmap.Config.ARGB_8888)
                        try {
                            bitmap.eraseColor(Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            val sets = listOf(Color.RED, Color.BLUE).map { hue ->
                                val points = mutableListOf<Pair<Int, Int>>()
                                for (y in 0 until bitmap.height step 4) for (x in 0 until bitmap.width step 4)
                                    if (bitmap.getPixel(x, y) == hue) points.add(x to y)
                                points
                            }
                            if (sets.all { it.isNotEmpty() }) {
                                val (left, right) = sets
                                assertTrue(left.maxOf { it.first } < right.minOf { it.first })
                                assertEquals(left.minOf { it.second }.toDouble(), right.minOf { it.second }.toDouble(), 4.0)
                                val width = left.maxOf { it.first } - left.minOf { it.first } + 4
                                val height = left.maxOf { it.second } - left.minOf { it.second } + 4
                                assertTrue(width > 245)
                                assertEquals(0.75, width.toDouble() / height, 0.04)
                                matched = true
                            }
                        } finally { bitmap.recycle() }
                    }
                }
            }
            assertTrue("Both portrait images should appear together", matched)
        } finally {
            output?.delete()
            directory.deleteRecursively()
        }
    }
}
