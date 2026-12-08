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

    private val additionalPdfCaptions=mapOf(
        "nl" to "Algemene bevindingen",
        "pt" to "Observações gerais",
        "cs" to "Obecné poznámky",
        "sk" to "Všeobecné poznámky",
        "hu" to "Általános megjegyzések",
        "ro" to "Observații generale",
        "bg" to "Общи бележки",
        "hr" to "Opće napomene",
        "sl" to "Splošne opombe",
        "el" to "Γενικές παρατηρήσεις",
        "uk" to "Загальні примітки",
    )

    @Test fun all25AreSelectableAndNewChoiceSurvivesActivityRecreation(){
        assumeTrue(BuildConfig.OFFLINE_PREVIEW)
        val activeBaseline="en fi sv nb da et lv lt ru fr es it de pl".split(" ").toSet()
        assertEquals(activeBaseline+additionalPdfCaptions.keys,AppLanguage.options.map{it.first}.toSet())
        assertEquals(25,AppLanguage.options.size)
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
                fun choose(code:String,expectedNewReport:String){
                    home()
                    compose.onNodeWithTag("suite-management").performClick()
                    compose.onNodeWithText(AppLanguage.flaggedLabel(AppLanguage.selected(context))+" ▾")
                        .performScrollTo().assertHasClickAction().performClick()
                    compose.onNodeWithText(AppLanguage.flaggedLabel(code))
                        .performScrollTo().assertHasClickAction().performClick()
                    val label=expectedNewReport+" ▾"
                    compose.waitUntil(20_000){
                        compose.onAllNodesWithText(label).fetchSemanticsNodes().isNotEmpty()
                    }
                    compose.onNodeWithText(label).assertIsDisplayed()
                    scenario.onActivity { assertEquals(code,it.resources.configuration.locales[0].language) }
                    assertEquals(code,AppLanguage.selected(context))
                }
                choose("el","Νέα έκθεση")
                choose("uk","Новий звіт")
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
        fun normalized(s:String)=Normalizer.normalize(s,Normalizer.Form.NFC).replace(Regex("\\s+")," ").trim()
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
                assertTrue("$code PDF lost report content",text.contains(probe))
            }finally{pdf.delete()}
        }
    }
}
