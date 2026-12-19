package fi.vladi.valvontapoytakirja

import android.content.Context
import fi.vladi.tarkastuspoytakirja.AppLanguage
import fi.vladi.tarkastuspoytakirja.model.InspectionReport
import fi.vladi.tarkastuspoytakirja.model.ReportTypes
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class CloudLocaleRegressionTest {
    @Test
    fun changingUiLanguageDoesNotChangeStoredReportLanguageOrText() {
        val context = RuntimeEnvironment.getApplication()
        val prefs = context.getSharedPreferences("tarkastus_cloud_language", Context.MODE_PRIVATE)
        val old = prefs.getString("ui_language", null)
        val report = InspectionReport(
            id = "old-report",
            createdAt = "2024-01-03",
            inspectionDate = "2024-01-02",
            pdfLanguage = "fi",
            summary = "Yhteenveto: Δοκιμή · Україна · Straße",
        )
        val stored = Json.encodeToString(report)
        try {
            AppLanguage.options.forEach { (language, name) ->
                AppLanguage.save(context, language)
                assertEquals(language, AppLanguage.selected(context))
                assertEquals(language, AppLanguage.wrap(context).resources.configuration.locales[0].language)
                assertEquals(name, AppLanguage.label(language))
                val restored = Json.decodeFromString<InspectionReport>(stored)
                assertEquals(report, restored)
                assertEquals(stored, Json.encodeToString(restored))
            }
        } finally {
            val edit = prefs.edit()
            if (old == null) edit.remove("ui_language") else edit.putString("ui_language", old)
            edit.commit()
        }
    }

    @Test
    fun dutchCustomReportAndFreeFormDocumentHaveCorrectTitles() {
        assertEquals("Rapport op maat", ReportTypes.title("custom", "nl"))
        assertEquals("Document in vrije vorm", ReportTypes.title("freeform", "nl"))
    }

    @Test
    fun everySelectableLanguageHasDistinctCustomEditorLabels() {
        val captions = AppLanguage.options.map { (code, _) -> customLabels(code) }
        assertEquals(captions.size, captions.distinct().size)
        captions.forEach { labels ->
            assertEquals(36, labels.size)
            assertTrue(labels.all(String::isNotBlank))
        }
    }
}
