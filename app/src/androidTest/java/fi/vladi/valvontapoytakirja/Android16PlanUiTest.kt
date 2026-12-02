package fi.vladi.valvontapoytakirja

import android.graphics.Bitmap
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import fi.vladi.tarkastuspoytakirja.AppLanguage
import fi.vladi.tarkastuspoytakirja.plans.PlanPin
import fi.vladi.tarkastuspoytakirja.plans.PlanPinButton
import fi.vladi.tarkastuspoytakirja.plans.PlanPinStore
import fi.vladi.tarkastuspoytakirja.plans.ReportPlanPage
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class Android16PlanUiTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun markAndSaveFromTopOfFullScreenPlan() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals(36, context.applicationInfo.targetSdkVersion)
        assertTrue("Android 16 emulator required", Build.VERSION.SDK_INT >= 36)
        val prefs = context.getSharedPreferences("tarkastus_cloud_language", android.content.Context.MODE_PRIVATE)
        val previous = prefs.getString("ui_language", null)
        AppLanguage.save(context, "en")
        val id = UUID.randomUUID().toString()
        val page = ReportPlanPage("${UUID.randomUUID()}_0.png", "Test plan", 0)
        val file = requireNotNull(PlanPinStore.file(context, id, page.snapshotName))
        requireNotNull(file.parentFile).mkdirs()
        val bitmap = Bitmap.createBitmap(480, 640, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(android.graphics.Color.WHITE)
        try {
            file.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
            val saved = mutableStateOf<PlanPin?>(null)
            compose.setContent {
                MaterialTheme {
                    Surface {
                        PlanPinButton(id, 1, saved.value, listOf(page), emptyList()) { saved.value = it }
                    }
                }
            }
            compose.onNodeWithText("Mark on plan").performClick()
            compose.waitUntil(15000) {
                compose.onAllNodesWithTag("plan-pin-canvas").fetchSemanticsNodes().isNotEmpty()
            }
            val save = compose.onNodeWithTag("plan-pin-save")
            val canvas = compose.onNodeWithTag("plan-pin-canvas")
            save.assertIsDisplayed().assertIsNotEnabled()
            assertTrue("Save must be above the drawing area",
                save.fetchSemanticsNode().boundsInRoot.bottom <= canvas.fetchSemanticsNode().boundsInRoot.top)
            canvas.performTouchInput { click(center) }
            save.assertIsEnabled().performTouchInput { click(center) }
            compose.runOnIdle {
                val pin = requireNotNull(saved.value)
                assertTrue(pin.valid())
                assertEquals(page.snapshotName, pin.snapshotName)
                assertEquals(0.5f, pin.x, 0.06f)
                assertEquals(0.5f, pin.y, 0.06f)
            }
        } finally {
            bitmap.recycle()
            file.parentFile?.parentFile?.deleteRecursively()
            if (previous != null) prefs.edit().putString("ui_language", previous).commit()
            else prefs.edit().remove("ui_language").commit()
        }
    }
}
