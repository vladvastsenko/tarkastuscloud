package fi.vladi.valvontapoytakirja

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import fi.vladi.tarkastuspoytakirja.AcceptedLocalEdit
import fi.vladi.tarkastuspoytakirja.LocalRequestWork
import fi.vladi.tarkastuspoytakirja.LocalWorkAvailable
import fi.vladi.tarkastuspoytakirja.TarkastusApp
import fi.vladi.tarkastuspoytakirja.model.InspectionReport
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class OfflineWorkFlowTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun sharedPdfFolderShowsChooseAndOpenWithoutUpload() {
        var selected by mutableStateOf(false)
        var opens = 0
        compose.setContent {
            MaterialTheme {
                fi.vladi.valvontapoytakirja.cloud.SharedPdfFolderActions(
                    chooseLabel = "Choose Google Drive folder", openLabel = "Open shared PDF folder",
                    canOpen = selected, enabled = true, onChoose = { selected = true }, onOpen = { opens++ }
                )
            }
        }
        compose.onNodeWithText("Open shared PDF folder").assertDoesNotExist()
        compose.onNodeWithText("Choose Google Drive folder").assertIsEnabled().performClick()
        compose.onNodeWithText("Open shared PDF folder").assertIsEnabled().performClick()
        compose.onNodeWithText("Publish PDF").assertDoesNotExist()
        compose.onNodeWithText("Invite via Google Drive").assertDoesNotExist()
        compose.runOnIdle { assertEquals(1, opens) }
    }

    @Test fun offlineNoticeOffersPremiumDiscovery() {
        var opened = false
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val words = offlineWorkWords(fi.vladi.tarkastuspoytakirja.AppLanguage.selected(context))
        compose.setContent {
            MaterialTheme { OfflineWorkNotice(retry = {}, onLearn = { opened = true }) }
        }
        compose.onNodeWithText(words.learn).assertIsEnabled().performClick()
        compose.runOnIdle { assertTrue(opened) }
    }

    @Test fun existingReportIsReadableOfflineAndSameEditorUnlocksOnReconnect() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val report = InspectionReport(siteName = "Offline work QA site", documentTitle = "Stored QA title", reportType = "inspection")
        val file = File(context.filesDir, "tarkastus_reports/${report.id}.json")
        file.parentFile?.mkdirs()
        file.writeText(kotlinx.serialization.json.Json.encodeToString(InspectionReport.serializer(), report))
        val allowed = mutableStateOf(false)
        try {
            compose.setContent {
                MaterialTheme {
                    CompositionLocalProvider(
                        LocalWorkAvailable provides allowed.value,
                        LocalRequestWork provides { allowed.value || AcceptedLocalEdit.completing() }
                    ) { TarkastusApp() }
                }
            }
            compose.onNodeWithText("Offline work QA site").performScrollTo().performClick()
            val title = compose.onNodeWithTag("report-work-title")
            title.performScrollTo().assertTextContains("Stored QA title")
            compose.runOnIdle { allowed.value = true }
            title.performTextReplacement("Accepted edit")
            compose.runOnIdle { allowed.value = false }
            title.assertTextContains("Accepted edit")
            compose.waitUntil(5_000) { file.readText().contains("Accepted edit") }
            compose.runOnIdle { allowed.value = true }
            title.assertTextContains("Accepted edit")
        } finally {
            file.delete()
        }
    }

    @Test fun offlineCacheIsSignedOwnerScopedAndDoesNotGrantDriveLease() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val timestamp = System.currentTimeMillis()
        val before = android.os.SystemClock.elapsedRealtime()
        val store = OfflineWorkStore(context)
        try {
            store.clear()
            assertFalse(store.permits("owner"))
            store.update(VerifiedSubscription("owner", SubscriptionState.ACTIVE, timestamp + 60_000), before)
            assertFalse(OfflineWorkStore(context).permits("owner"))
            store.update(VerifiedSubscription("owner", SubscriptionState.ACTIVE,
                timestamp + 60_000, timestamp + 600_000, timestamp), before)
            assertTrue(store.permits("owner"))
            val reopened = OfflineWorkStore(context)
            assertTrue(reopened.permits("owner"))
            assertFalse(reopened.permits(null))
            assertFalse(reopened.permits("other"))
            assertFalse(permitsCloudLease(false, null, "owner", timestamp, before, Long.MAX_VALUE))
        } finally {
            store.clear()
        }
    }
}
