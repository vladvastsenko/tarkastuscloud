package fi.vladi.valvontapoytakirja

import android.annotation.TargetApi
import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import fi.vladi.tarkastuspoytakirja.AppLanguage
import fi.vladi.tarkastuspoytakirja.model.InspectionReport
import fi.vladi.tarkastuspoytakirja.pdf.ReportPdfGenerator
import java.text.Normalizer
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CloudLocaleActivationAndroidTest {
    @get:Rule val compose=createEmptyComposeRule()

    private data class UiLabels(val settingsTitle: String, val sharedSettings: String, val newReport: String)

    // Independent screen expectations: never read the locale under test for expected labels.
    private val uiLabels = linkedMapOf(
        "fi" to UiLabels("Asetukset ja synkronointi", "Yhteiset asetukset", "Uusi pöytäkirja"),
        "da" to UiLabels("Indstillinger og synkronisering", "Fælles indstillinger", "Ny rapport"),
        "el" to UiLabels("Ρυθμίσεις και συγχρονισμός", "Κοινές ρυθμίσεις", "Νέα έκθεση"),
        "ru" to UiLabels("Настройки и синхронизация", "Общие настройки", "Новый отчёт"),
        "et" to UiLabels("Seaded ja sünkroonimine", "Ühised seaded", "Uus aruanne"),
        "sv" to UiLabels("Inställningar och synkronisering", "Gemensamma inställningar", "Nytt protokoll"),
        "nb" to UiLabels("Innstillinger og synkronisering", "Felles innstillinger", "Ny rapport"),
        "it" to UiLabels("Impostazioni e sincronizzazione", "Impostazioni comuni", "Nuovo rapporto"),
        "fr" to UiLabels("Paramètres et synchronisation", "Paramètres communs", "Nouveau rapport"),
        "es" to UiLabels("Ajustes y sincronización", "Ajustes comunes", "Nuevo informe"),
        "de" to UiLabels("Einstellungen und Synchronisierung", "Gemeinsame Einstellungen", "Neuer Bericht"),
        "pl" to UiLabels("Ustawienia i synchronizacja", "Ustawienia wspólne", "Nowy raport"),
        "lt" to UiLabels("Nustatymai ir sinchronizavimas", "Bendrieji nustatymai", "Nauja ataskaita"),
        "lv" to UiLabels("Iestatījumi un sinhronizācija", "Kopīgie iestatījumi", "Jauns pārskats"),
        "nl" to UiLabels("Instellingen en synchronisatie", "Gedeelde instellingen", "Nieuw rapport"),
        "pt" to UiLabels("Definições e sincronização", "Definições partilhadas", "Novo relatório"),
        "cs" to UiLabels("Nastavení a synchronizace", "Sdílená nastavení", "Nový protokol"),
        "sk" to UiLabels("Nastavenia a synchronizácia", "Zdieľané nastavenia", "Nový protokol"),
        "hu" to UiLabels("Beállítások és szinkronizálás", "Megosztott beállítások", "Új jegyzőkönyv"),
        "ro" to UiLabels("Setări și sincronizare", "Setări partajate", "Raport nou"),
        "bg" to UiLabels("Настройки и синхронизиране", "Споделени настройки", "Нов протокол"),
        "hr" to UiLabels("Postavke i sinkronizacija", "Zajedničke postavke", "Novi izvještaj"),
        "sl" to UiLabels("Nastavitve in sinhronizacija", "Skupne nastavitve", "Novo poročilo"),
        "en" to UiLabels("Settings and synchronization", "Shared settings", "New report"),
        "uk" to UiLabels("Налаштування й синхронізація", "Спільні налаштування", "Новий звіт"),
    )

    private val additionalPdfCaptions=mapOf(
        "nl" to "ALGEMENE BEVINDINGEN",
        "pt" to "OBSERVAÇÕES GERAIS",
        "cs" to "OBECNÉ POZNÁMKY",
        "sk" to "VŠEOBECNÉ POZNÁMKY",
        "hu" to "ÁLTALÁNOS MEGJEGYZÉSEK",
        "ro" to "OBSERVAȚII GENERALE",
        "bg" to "ОБЩИ БЕЛЕЖКИ",
        "hr" to "OPĆE NAPOMENE",
        "sl" to "SPLOŠNE OPOMBE",
        "el" to "ΓΕΝΙΚΕΣ ΠΑΡΑΤΗΡΗΣΕΙΣ",
        "uk" to "ЗАГАЛЬНІ ПРИМІТКИ",
    )

    @Test fun all25AreSelectableAndNewChoiceSurvivesActivityRecreation(){
        assumeTrue(BuildConfig.OFFLINE_PREVIEW)
        val activeBaseline="en fi sv nb da et lv lt ru fr es it de pl".split(" ").toSet()
        assertEquals(activeBaseline+additionalPdfCaptions.keys,AppLanguage.options.map{it.first}.toSet())
        assertEquals(25,AppLanguage.options.size)
        assertEquals(AppLanguage.supported, uiLabels.keys)
        additionalPdfCaptions.keys.forEach{code->
            assertFalse("$code needs a localized option",AppLanguage.label(code)=="English")
            assertFalse("$code needs its own flag",AppLanguage.flaggedLabel(code).startsWith("🌐"))
        }

        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val language=context.getSharedPreferences("tarkastus_cloud_language",Context.MODE_PRIVATE)
        val guide=context.getSharedPreferences("tarkastus_guide_reminder",Context.MODE_PRIVATE)
        val previousLanguage=language.getString("ui_language",null)
        val previousOptOut=guide.all["dont_show_again"] as? Boolean
        AppLanguage.save(context,"en")
        check(guide.edit().putBoolean("dont_show_again",true).commit())
        try {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                fun home()=compose.waitUntil(20_000){
                    compose.onAllNodesWithTag("suite-management").fetchSemanticsNodes().isNotEmpty()
                }
                fun choose(code:String, labels:UiLabels){
                    home()
                    compose.onNodeWithTag("suite-management").performClick()
                    compose.onNodeWithText(AppLanguage.flaggedLabel(AppLanguage.selected(context)))
                        .performScrollTo().assertHasClickAction().performClick()
                    compose.onNodeWithText(AppLanguage.flaggedLabel(code))
                        .performScrollTo().assertHasClickAction().performClick()
                    // Settings is restored across recreation; check the new language before going back.
                    compose.waitUntil(20_000){
                        compose.onAllNodesWithText(labels.settingsTitle).fetchSemanticsNodes().isNotEmpty()
                    }
                    compose.onNodeWithText(labels.sharedSettings).performScrollTo().assertIsDisplayed()
                    scenario.onActivity { assertEquals(code,it.resources.configuration.locales[0].language) }
                    assertEquals(code,AppLanguage.selected(context))
                    scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
                    home()
                    compose.onNodeWithText(labels.newReport+" ▾").assertIsDisplayed()
                    android.util.Log.i("CloudLocaleAudit", "Verified $code: Settings title, shared settings, and new report")
                }
                uiLabels.forEach { (code, labels) -> choose(code, labels) }
                scenario.recreate()
                home()
                compose.onNodeWithText("Новий звіт ▾").assertIsDisplayed()
                assertEquals("uk",AppLanguage.selected(context))
            }
        }finally{
            language.edit().apply{
                if(previousLanguage==null)remove("ui_language") else putString("ui_language",previousLanguage)
            }.commit()
            guide.edit().apply{
                if(previousOptOut==null)remove("dont_show_again") else putBoolean("dont_show_again",previousOptOut)
            }.commit()
        }
    }

    @Test
    @TargetApi(35)
    fun eachNewLanguageRendersItsOwnStandardPdfCaption(){
        assumeTrue(Build.VERSION.SDK_INT>=35)
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val probe="Tarkastus locale fixture"
        fun normalized(s:String)=Normalizer.normalize(s,Normalizer.Form.NFC).replace(Regex("\\s+"),"")
        for((code,caption) in additionalPdfCaptions){
            val report=InspectionReport(
                siteAddress="Fixture "+code, generalObservations=probe,
                pdfLanguage=code,useSharedSettings=false,
            )
            val pdf=ReportPdfGenerator.generate(context,report)
            try{
                val text=PdfRenderer(ParcelFileDescriptor.open(pdf,ParcelFileDescriptor.MODE_READ_ONLY)).use{renderer->
                    normalized(List(renderer.pageCount){i->
                        renderer.openPage(i).use{page->page.textContents.joinToString(" "){it.text}}
                    }.joinToString(" "))
                }
                assertTrue("$code PDF needed '$caption'; got '$text'",text.contains(normalized(caption)))
                assertTrue("$code PDF lost report content",text.contains(normalized(probe)))
            }finally{pdf.delete()}
        }
    }
}
