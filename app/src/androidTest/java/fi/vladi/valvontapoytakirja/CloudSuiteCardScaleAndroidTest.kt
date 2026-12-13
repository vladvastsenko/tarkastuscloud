package fi.vladi.valvontapoytakirja

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import fi.vladi.tarkastuspoytakirja.SuiteCloudMenuCard
import fi.vladi.tarkastuspoytakirja.SuiteCloudPage
import fi.vladi.tarkastuspoytakirja.SuiteSettingsButton
import fi.vladi.tarkastuspoytakirja.SuiteCloudSymbol
import fi.vladi.tarkastuspoytakirja.SuiteCloudTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CloudSuiteCardScaleAndroidTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun narrowLargeTextCardCanGrowAndKeepsItsClickTarget() {
        var selected = false
        var settings = false
        val label = "Benutzerdefinierte technische Unterlagen und erweiterte Zusammenstellung der vollständigen Baustellenprüfberichte"
        compose.setContent {
            val current = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(current.density, fontScale = 1.5f)) {
                SuiteCloudTheme {
                    Box(Modifier.width(320.dp)) {
                        SuiteCloudPage(brandActions = { SuiteSettingsButton("Einstellungen") { settings = true } }) {
                            SuiteCloudMenuCard(label, SuiteCloudSymbol.Collection, onClick = { selected = true })
                        }
                    }
                }
            }
        }
        val row = compose.onNodeWithText(label).assertHasClickAction().assertIsDisplayed()
        row.assertHeightIsAtLeast(88.dp)
        row.performClick()
        compose.onNodeWithTag("suite-cloud-brand").assertContentDescriptionEquals("Tarkastus Cloud").assertIsDisplayed().assertWidthIsEqualTo(32.dp).assertHeightIsEqualTo(32.dp)
        compose.onNodeWithTag("suite-management").assertHasClickAction().assertHeightIsAtLeast(48.dp).performClick()
        compose.runOnIdle {
            assertTrue(selected)
            assertTrue(settings)
        }
    }
}
