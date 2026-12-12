package fi.vladi.valvontapoytakirja

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.app.ActivityOptionsCompat
import androidx.core.content.FileProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import fi.vladi.tarkastuspoytakirja.R as ReportsR
import fi.vladi.tarkastuspoytakirja.SuiteCloudTheme
import fi.vladi.tarkastuspoytakirja.TarkastusApp
import fi.vladi.tarkastuspoytakirja.data.ReportRepository
import fi.vladi.tarkastuspoytakirja.model.InspectionObservation
import fi.vladi.tarkastuspoytakirja.model.InspectionReport
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalTestApi::class)
class CloudPhotoReturnFlowTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    // Keep Android's ActivityResultRegistry routing and contract parsing real. Fake only the
    // external camera/picker while reproducing saved-instance-state recreation in the editor.
    private class Sources(context: Context) : ActivityResultRegistry() {
        private val appContext = context.applicationContext
        @Volatile var request: Pair<Int, Intent>? = null
        var sendGalleryToFiles = false
        val rejectedRequests = ArrayDeque<RuntimeException>()

        override fun <I, O> onLaunch(
            requestCode: Int,
            contract: ActivityResultContract<I, O>,
            input: I,
            options: ActivityOptionsCompat?
        ) {
            val intent = contract.createIntent(appContext, input)
            if (rejectedRequests.isNotEmpty()) throw rejectedRequests.removeFirst()
            if (sendGalleryToFiles) {
                sendGalleryToFiles = false
                throw ActivityNotFoundException("Force DocumentsUI fallback")
            }
            request = requestCode to intent
        }

        fun deliver(data: Intent?) {
            val (code, _) = checkNotNull(request)
            request = null
            check(dispatchResult(code, Activity.RESULT_OK, data))
        }
    }

    @Suppress("DEPRECATION")
    @Test fun cameraGalleryAndFilesReturnToSameReportAndObservationAfterRecreation() {
        val context = compose.activity.applicationContext
        val repository = ReportRepository(context)
        val first = InspectionObservation()
        val second = InspectionObservation()
        val fixture = InspectionReport(
            id = java.util.UUID.randomUUID().toString(),
            siteName = "Photo flow QA " + second.id,
            observations = listOf(first, second),
        )
        val selected = File.createTempFile("cloud-photo-source-", ".jpg", context.cacheDir)
        selected.outputStream().use { output ->
            val pixels = Bitmap.createBitmap(64, 48, Bitmap.Config.ARGB_8888)
            try {
                pixels.eraseColor(Color.MAGENTA)
                assertTrue(pixels.compress(Bitmap.CompressFormat.JPEG, 85, output))
            } finally { pixels.recycle() }
        }
        val selectionUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", selected)
        val sources = Sources(context)
        val owner = object : ActivityResultRegistryOwner {
            override val activityResultRegistry = sources
        }
        val restoration = StateRestorationTester(compose)
        repository.save(fixture)
        try {
            restoration.setContent {
                CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) {
                    SuiteCloudTheme { TarkastusApp(onManagement = {}) }
                }
            }
            compose.onNodeWithText(fixture.siteName).performScrollTo().performClick()

            fun selectSource(camera: Boolean) {
                val label = context.getString(if (camera) ReportsR.string.ui_camera_photo else ReportsR.string.ui_photos)
                compose.onAllNodesWithText(label)[1].performScrollTo().performClick()
                compose.waitUntil(20_000) { sources.request != null }
            }

            fun assertPhotoCount(count: Int) {
                compose.waitUntil(20_000) {
                    repository.listReports().firstOrNull { it.id == fixture.id }
                        ?.observations?.getOrNull(1)?.photos?.size == count
                }
                val report = repository.listReports().first { it.id == fixture.id }
                assertEquals(first.id, report.observations[0].id)
                assertTrue(report.observations[0].photos.isEmpty())
                assertEquals(second.id, report.observations[1].id)
                assertEquals(count, report.observations[1].photos.map { it.filePath }.distinct().size)
                assertTrue(report.observations[1].photos.all { File(it.filePath).length() > 0L })
            }

            selectSource(camera = true)
            val cameraIntent = checkNotNull(sources.request).second
            assertEquals(MediaStore.ACTION_IMAGE_CAPTURE, cameraIntent.action)
            val output = checkNotNull(cameraIntent.getParcelableExtra<Uri>(MediaStore.EXTRA_OUTPUT))
            checkNotNull(context.contentResolver.openOutputStream(output, "w")).use { stream ->
                selected.inputStream().use { it.copyTo(stream) }
            }
            restoration.emulateSavedInstanceStateRestore()
            val cameraLabel = context.getString(ReportsR.string.ui_camera_photo)
            assertEquals("Report editor closed after external activity restoration", 2,
                compose.onAllNodesWithText(cameraLabel).fetchSemanticsNodes().size)
            compose.runOnIdle { sources.deliver(null) }
            assertPhotoCount(1)
            assertEquals(output, cameraIntent.clipData?.getItemAt(0)?.uri)
            assertTrue(cameraIntent.flags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION != 0)

            selectSource(camera = false)
            restoration.emulateSavedInstanceStateRestore()
            compose.runOnIdle { sources.deliver(Intent().setData(selectionUri)) }
            assertPhotoCount(2)

            compose.runOnIdle { sources.sendGalleryToFiles = true }
            selectSource(camera = false)
            assertEquals(Intent.ACTION_OPEN_DOCUMENT, checkNotNull(sources.request).second.action)
            restoration.emulateSavedInstanceStateRestore()
            compose.runOnIdle { sources.deliver(Intent().setData(selectionUri)) }
            assertPhotoCount(3)

            // Emulate an OEM rejecting the photo picker and a disabled DocumentsUI.
            compose.runOnIdle {
                sources.rejectedRequests.add(IllegalArgumentException("Media picker item limit"))
                sources.rejectedRequests.add(SecurityException("System DocumentsUI disabled"))
            }
            selectSource(camera = false)
            assertEquals(Intent.ACTION_GET_CONTENT, checkNotNull(sources.request).second.action)
            restoration.emulateSavedInstanceStateRestore()
            compose.runOnIdle { sources.deliver(Intent().setData(selectionUri)) }
            assertPhotoCount(4)
            val label = context.getString(ReportsR.string.ui_camera_photo)
            compose.onAllNodesWithText(label)[1].assertExists()
        } finally {
            selected.delete()
            repository.deleteReport(fixture.id)
        }
    }
}
