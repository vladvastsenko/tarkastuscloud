package fi.vladi.valvontapoytakirja

import android.accessibilityservice.AccessibilityService
import android.os.SystemClock
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import fi.vladi.tarkastuspoytakirja.AppLanguage
import fi.vladi.tarkastuspoytakirja.data.ReportRepository
import fi.vladi.tarkastuspoytakirja.model.InspectionObservation
import fi.vladi.tarkastuspoytakirja.model.InspectionReport
import fi.vladi.tarkastuspoytakirja.model.ReportTypes
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CloudPhotoSystemLaunchTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun actualAndroidLaunchesPhotoAppsForNewBlankAndExistingInspectionReports() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val automation = instrumentation.uiAutomation
        val repository = ReportRepository(context)
        val before = repository.listReports().map { it.id }.toSet()
        val saved = InspectionReport(
            id = java.util.UUID.randomUUID().toString(),
            reportType = "inspection",
            siteName = "Photo Launch existing fixture",
            observations = listOf(InspectionObservation()),
        )
        AppLanguage.save(context, "fi")
        GuideReminderPreferences.acknowledge(context)
        repository.save(saved)
        fun externalWindow(label: String) {
            fun activePackage() = automation.rootInActiveWindow?.packageName?.toString()
            val until = SystemClock.elapsedRealtime() + 15_000
            var foreground = activePackage()
            while (SystemClock.elapsedRealtime() < until &&
                (foreground == null || foreground == context.packageName || foreground == "com.android.systemui")) {
                SystemClock.sleep(120)
                foreground = activePackage()
            }
            assertTrue("$label did not start an external Android window; foreground=$foreground",
                foreground != null && foreground != context.packageName && foreground != "com.android.systemui")
            android.util.Log.i("TarkastusPhoto", "Verified $label external window: $foreground")
            repeat(3) {
                if (activePackage() != context.packageName) {
                    assertTrue(automation.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK))
                    val returnUntil = SystemClock.elapsedRealtime() + 3_000
                    while (SystemClock.elapsedRealtime() < returnUntil && activePackage() != context.packageName) {
                        SystemClock.sleep(100)
                    }
                }
            }
            assertEquals("$label did not return to same Cloud activity", context.packageName, activePackage())
        }
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                compose.waitUntil(20_000) {
                    compose.onAllNodesWithTag("suite-management").fetchSemanticsNodes().isNotEmpty()
                }
                var newReportLabel = ""
                var galleryLabel = ""
                var cameraLabel = ""
                scenario.onActivity { activity ->
                    newReportLabel = activity.getString(R.string.ui_new_report) + " ▾"
                    galleryLabel = activity.getString(fi.vladi.tarkastuspoytakirja.R.string.ui_photos)
                    cameraLabel = activity.getString(fi.vladi.tarkastuspoytakirja.R.string.ui_camera_photo)
                }
                compose.onNodeWithText(newReportLabel).performClick()
                compose.onNode(hasText(ReportTypes.title("inspection", "fi")) and hasAnyAncestor(isPopup()))
                    .performClick()
                compose.onNodeWithText(galleryLabel).performScrollTo().performClick()
                externalWindow("Blank inspection photo picker")
                compose.onNodeWithTag("report-work-title").assertExists()
                assertTrue("New blank inspection must be flushed before Android picker",
                    repository.listReports().any { it.id !in before && it.id != saved.id && it.observations.size == 1 })
                scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
                compose.waitUntil(20_000) {
                    compose.onAllNodesWithText(saved.siteName).fetchSemanticsNodes().isNotEmpty()
                }
                compose.onNodeWithText(saved.siteName).performScrollTo().performClick()
                compose.onNodeWithText(galleryLabel).performScrollTo().performClick()
                externalWindow("Existing inspection photo picker")
                compose.onNodeWithTag("report-work-title").assertExists()
                compose.onNodeWithText(cameraLabel).performScrollTo().performClick()
                externalWindow("Existing inspection camera")
                compose.onNodeWithTag("report-work-title").assertExists()
            }
        } finally {
            repository.listReports().filter { it.id !in before }.forEach { repository.deleteReport(it.id) }
        }
    }
}
