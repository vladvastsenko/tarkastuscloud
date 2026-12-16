package fi.vladi.valvontapoytakirja

import android.app.Instrumentation
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.content.FileProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import fi.vladi.tarkastuspoytakirja.AppLanguage
import fi.vladi.tarkastuspoytakirja.LocalRequestWork
import fi.vladi.tarkastuspoytakirja.LocalWorkAvailable
import fi.vladi.tarkastuspoytakirja.TarkastusApp
import fi.vladi.tarkastuspoytakirja.model.InspectionReport
import fi.vladi.tarkastuspoytakirja.pdf.ReportPdfGenerator
import fi.vladi.tarkastuspoytakirja.reportCollectionLabels
import fi.vladi.tarkastuspoytakirja.storage.LocalPdfCopy
import fi.vladi.tarkastuspoytakirja.storage.SharedDocumentsArchive
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class CloudLocalPdfSaveFlowTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context get() = instrumentation.targetContext

    @Test fun freeSingleReportSavesActualArchiveBytesWithoutPicker() = verifyEditorSave(combined = false)
    @Test fun freeCombinedReportSavesActualArchiveBytesWithoutPicker() = verifyEditorSave(combined = true)

    @Test fun duplicateLocalWritesDoNotOverwriteAndInvalidSourceLeavesNoEntry() {
        grantLegacyStorage()
        val stem = "PDF local collision ${System.nanoTime()}"
        val source = ReportPdfGenerator.generate(context, InspectionReport(documentTitle = stem, pdfLanguage = "en"))
        val badSource = File(context.cacheDir, "local-pdf-bad-${System.nanoTime()}.pdf").apply { writeText("not a PDF") }
        val created = mutableListOf<Uri>()
        try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", source)
            val bad = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", badSource)
            val first = LocalPdfCopy.save(context, uri, "$stem.pdf"); created += first.uri
            val second = LocalPdfCopy.save(context, uri, "$stem.pdf"); created += second.uri
            assertNotEquals(first.uri, second.uri)
            assertNotEquals(first.name, second.name)
            assertArrayEquals(source.readBytes(), read(first.uri))
            assertArrayEquals(source.readBytes(), read(second.uri))
            assertTrue(runCatching { LocalPdfCopy.save(context, bad, "$stem rejected.pdf") }.isFailure)
            assertEquals(created.toSet(), downloads(stem).toSet())
        } finally {
            created.forEach(::delete)
            source.delete()
            badSource.delete()
        }
    }

    @Suppress("DEPRECATION")
    @Test fun grantingLegacyPdfStorageDoesNotPublishPrivateRecords() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) return
        grantLegacyStorage()
        val name = "private-record-${System.nanoTime()}.json"
        val source = File(context.cacheDir, name).apply { writeText("{\"synthetic\":true}") }
        val destination = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS),
            "TarkastusCloud/Asetukset/$name")
        try {
            assertNull(SharedDocumentsArchive.archiveFile(context, source, "Asetukset", name, "application/json"))
            assertFalse(destination.exists())
        } finally {
            source.delete()
            destination.delete()
        }
    }

    private fun verifyEditorSave(combined: Boolean) {
        grantLegacyStorage()
        val language = context.getSharedPreferences("tarkastus_cloud_language", Context.MODE_PRIVATE)
        val previous = language.getString("ui_language", null)
        val name = "Local PDF QA ${System.nanoTime()}"
        val report = InspectionReport(reportType = "inspection", documentTitle = name,
            customerId = "local-pdf-customer", customerName = "Local PDF Customer", siteId = "local-pdf-site",
            siteName = name, siteAddress = "Address 1", pdfLanguage = "en")
        val file = File(File(context.filesDir, "tarkastus_reports").apply { mkdirs() }, "${report.id}.json")
        val archiveDirectory = if (combined) "Raportit/PDF/Kokonaisraportit" else "Raportit/PDF/Tarkastuspoytakirja"
        val initialArchive = archives(archiveDirectory).toSet()
        val monitors = listOf(Intent.ACTION_CREATE_DOCUMENT, Intent.ACTION_CHOOSER).map { action ->
            instrumentation.addMonitor(IntentFilter(action), null, true)
        }
        try {
            PremiumAccess.setDeveloperFree(true)
            assertFalse("Must use Free", PremiumAccess.canUseDrive())
            AppLanguage.save(context, "en")
            file.writeText(Json.encodeToString(InspectionReport.serializer(), report))
            compose.setContent {
                androidx.compose.runtime.CompositionLocalProvider(LocalRequestWork provides { true },
                    LocalWorkAvailable provides true) { MaterialTheme { TarkastusApp() } }
            }
            if (combined) {
                val labels = reportCollectionLabels("en")
                compose.onNodeWithText(labels.bundle).performScrollTo().performClick()
                compose.onNodeWithTag("report-group-customer").performScrollTo().performClick()
                compose.onNodeWithTag("report-group-customer-option-id:${report.customerId}").performClick()
                compose.onNodeWithTag("report-group-site").performScrollTo().performClick()
                compose.onNodeWithTag("report-group-site-option-id:${report.siteId}").performClick()
                compose.onNodeWithTag("report-collection-choice-${report.id}").performScrollTo().performTouchInput { click(center) }
                compose.onNodeWithText(labels.create + " (1)").performScrollTo().performClick()
            } else {
                compose.onNodeWithText(name).performScrollTo().performClick()
                compose.onNodeWithTag("report-create-pdf").performScrollTo().performClick()
            }
            compose.waitUntil(20_000) {
                compose.onAllNodesWithTag("pdf-save-local").fetchSemanticsNodes().isNotEmpty()
            }
            compose.onNodeWithTag("pdf-share").assertExists()
            compose.onNodeWithTag("pdf-save-local").performClick()
            compose.waitUntil(20_000) { downloads(name).size == 1 }
            compose.waitUntil(10_000) { compose.onAllNodesWithTag("pdf-save-local").fetchSemanticsNodes().isEmpty() }
            val saved = downloads(name).single()
            val archive = (archives(archiveDirectory).toSet() - initialArchive).single()
            assertTrue("Save opened a system picker", monitors.none { it.hits > 0 })
            assertArrayEquals(read(archive), read(saved))
            val descriptor = if (saved.scheme == "file") ParcelFileDescriptor.open(File(requireNotNull(saved.path)), ParcelFileDescriptor.MODE_READ_ONLY)
                else requireNotNull(context.contentResolver.openFileDescriptor(saved, "r"))
            PdfRenderer(descriptor).use { assertTrue(it.pageCount > 0) }
        } finally {
            monitors.forEach(instrumentation::removeMonitor)
            downloads(name).forEach(::delete)
            (archives(archiveDirectory).toSet() - initialArchive).forEach(::delete)
            file.delete()
            PremiumAccess.setDeveloperFree(false)
            if (previous == null) language.edit().remove("ui_language").commit()
            else language.edit().putString("ui_language", previous).commit()
        }
    }

    private fun grantLegacyStorage() {
        if (LocalPdfCopy.needsLegacyPermission(context)) {
            LocalPdfCopy.legacyPermissions().forEach { permission ->
                val command = "pm grant ${context.packageName} $permission"
                ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation.executeShellCommand(command)).use { it.readBytes() }
            }
            assertFalse(LocalPdfCopy.needsLegacyPermission(context))
        }
    }

    private fun query(collection: Uri, path: String, prefix: String = ""): List<Uri> =
        requireNotNull(context.contentResolver.query(collection, arrayOf(MediaStore.MediaColumns._ID),
            "${MediaStore.MediaColumns.RELATIVE_PATH}=? AND ${MediaStore.MediaColumns.DISPLAY_NAME} LIKE ? AND ${MediaStore.MediaColumns.IS_PENDING}=0",
            arrayOf(path, "$prefix%"), null)).use { cursor ->
            buildList { while (cursor.moveToNext()) add(ContentUris.withAppendedId(collection, cursor.getLong(0))) }
        }

    @Suppress("DEPRECATION")
    private fun downloads(prefix: String): List<Uri> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) query(MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
            "${Environment.DIRECTORY_DOWNLOADS}/${LocalPdfCopy.FOLDER}/", prefix)
        else File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), LocalPdfCopy.FOLDER)
            .listFiles { it.name.startsWith(prefix) }.orEmpty().map(Uri::fromFile)

    private fun archives(directory: String): List<Uri> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) query(MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
            "${Environment.DIRECTORY_DOCUMENTS}/TarkastusCloud/$directory/")
        else File(SharedDocumentsArchive.legacyPdfRoot(context), directory).listFiles().orEmpty().map(Uri::fromFile)

    private fun read(uri: Uri): ByteArray = requireNotNull(context.contentResolver.openInputStream(uri)).use { it.readBytes() }
    private fun delete(uri: Uri) {
        if (uri.scheme == "file") File(requireNotNull(uri.path)).delete() else context.contentResolver.delete(uri, null, null)
    }
}
