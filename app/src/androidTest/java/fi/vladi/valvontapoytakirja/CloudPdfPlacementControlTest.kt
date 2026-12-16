package fi.vladi.valvontapoytakirja

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import fi.vladi.tarkastuspoytakirja.PdfPlacementButton
import fi.vladi.tarkastuspoytakirja.SuiteCloudTheme
import fi.vladi.tarkastuspoytakirja.model.PdfDetail
import fi.vladi.tarkastuspoytakirja.model.PdfPlacementSettings
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CloudPdfPlacementControlTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun reportCanDisableAFieldWithoutChangingDefaults() {
        val defaults = PdfPlacementSettings()
        var saved: PdfPlacementSettings? = null
        compose.setContent {
            SuiteCloudTheme { PdfPlacementButton(null, defaults, isReport = true, onSave = { saved = it }) }
        }
        compose.onNodeWithTag("pdf-placement-button").performClick()
        compose.onNodeWithTag("pdf-placement-inherit").assertIsOn().performClick()
        compose.onNodeWithTag("pdf-placement-customize").assertIsOff().performClick()
        compose.onNodeWithTag("pdf-placement-show").assertIsOn().performClick()
        compose.onNodeWithTag("pdf-placement-save").performClick()
        compose.runOnIdle {
            assertTrue(defaults[PdfDetail.INSPECTOR].visible)
            assertFalse(requireNotNull(saved)[PdfDetail.INSPECTOR].visible)
            assertEquals(defaults[PdfDetail.CERTIFICATE], requireNotNull(saved)[PdfDetail.CERTIFICATE])
        }
    }
}
