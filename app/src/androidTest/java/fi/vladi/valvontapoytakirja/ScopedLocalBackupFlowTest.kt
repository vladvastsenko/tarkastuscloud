package fi.vladi.valvontapoytakirja

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScopedLocalBackupFlowTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test fun fullAndGroupedLocalBackupBothRequirePremium() {
        val paid = mutableStateOf(false)
        val full = localBackupLabels(fi.vladi.tarkastuspoytakirja.AppLanguage.selected(compose.activity))[1]
        compose.setContent { MaterialTheme { LocalBackupScreen(onBack = {}, paidAccess = { paid.value }) } }
        compose.onNodeWithText(full).assertDoesNotExist()
        compose.onNodeWithTag("scoped-local-backup").assertDoesNotExist()
        compose.runOnIdle { paid.value = true }
        compose.onNodeWithText(full).assertIsEnabled()
        compose.onNodeWithTag("scoped-local-backup").performScrollTo().assertIsEnabled().performClick()
        compose.onNodeWithTag("scoped-backup-confirm").assertIsNotEnabled()
        compose.runOnIdle { paid.value = false }
        compose.onNodeWithText(full).assertDoesNotExist()
        compose.onNodeWithTag("scoped-local-backup").assertDoesNotExist()
        compose.onNodeWithTag("scoped-backup-confirm").assertDoesNotExist()
    }
}
