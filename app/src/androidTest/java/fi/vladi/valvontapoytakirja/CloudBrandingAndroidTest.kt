package fi.vladi.valvontapoytakirja

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import fi.vladi.tarkastuspoytakirja.AppLanguage
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CloudBrandingAndroidTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test fun installedIconUsesPackagedAdaptiveLayersAndWelcomeUsesUnscaledSource() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        assertEquals("ic_launcher", context.resources.getResourceEntryName(context.applicationInfo.icon))
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            for (resource in listOf(R.mipmap.ic_launcher, R.mipmap.ic_launcher_round)) {
                val icon = context.getDrawable(resource)
                assertTrue(icon is AdaptiveIconDrawable)
                icon as AdaptiveIconDrawable
                assertNotNull(icon.foreground)
                assertNotNull(icon.background)
            }
        }
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(context.resources, R.drawable.tarkastuscloud, bounds)
        assertEquals(941, bounds.outWidth)
        assertEquals(1672, bounds.outHeight)
    }

    @Test fun firstLaunchShowsTheNewArtworkAndLanguageControls() {
        val inst = InstrumentationRegistry.getInstrumentation()
        val context = inst.targetContext
        val prefs = context.getSharedPreferences("tarkastus_cloud_language", Context.MODE_PRIVATE)
        val prior = prefs.getString("ui_language", null)
        check(prefs.edit().remove("ui_language").commit())
        try {
            ActivityScenario.launch(MainActivity::class.java).use {
                val startText = AppLanguage.wrap(context, "en").getString(R.string.cloud_welcome_start)
                val image = compose.onNodeWithTag("cloud-brand-artwork").assertIsDisplayed()
                val start = compose.onNodeWithText(startText).assertIsDisplayed().assertHasClickAction()
                assertTrue(image.fetchSemanticsNode().boundsInRoot.bottom <= start.fetchSemanticsNode().boundsInRoot.top)
                compose.onNodeWithText(AppLanguage.flaggedLabel("en") + " ▾").assertIsDisplayed().performClick()
                compose.onNodeWithText(AppLanguage.flaggedLabel("fi")).assertIsDisplayed().performClick()
                val localized = AppLanguage.wrap(context, "fi").getString(R.string.cloud_welcome_start)
                compose.onNodeWithText(localized).assertIsDisplayed().performClick()
                compose.waitUntil(10_000) { AppLanguage.selected(context) == "fi" }
            }
        } finally {
            check(prefs.edit().apply {
                if (prior == null) remove("ui_language") else putString("ui_language", prior)
            }.commit())
        }
    }
}
