package fi.vladi.valvontapoytakirja

import fi.vladi.tarkastuspoytakirja.SuiteOutlinedButton as OutlinedButton
import fi.vladi.tarkastuspoytakirja.SuiteButton as Button
import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import fi.vladi.tarkastuspoytakirja.AppLanguage

internal const val USER_GUIDE_URL = "https://vladi.fi/tarkastus/manual/"

internal object GuideReminderPreferences {
    private const val PREFS = "tarkastus_guide_reminder"
    private const val LEGACY_OPT_OUT = "dont_show_again"
    private const val ACKNOWLEDGED = "acknowledged"

    fun isAcknowledged(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).let {
            it.getBoolean(ACKNOWLEDGED, false) || it.getBoolean(LEGACY_OPT_OUT, false)
        }

    fun continueAfterReminder(context: Context, dontShowAgain: Boolean) {
        if (dontShowAgain) acknowledge(context)
    }

    fun acknowledge(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(ACKNOWLEDGED, true).apply()
    }
}

internal data class GuideReminderLabels(
    val title: String, val message: String, val open: String,
    val dontShowAgain: String, val proceed: String, val linkError: String
)

internal val guideReminderTranslations = mapOf(
    "en" to GuideReminderLabels("Please read the user guide", "Please take the time to read the instructions carefully. The application requires some time to become familiar with its features and configure it for your needs.", "Open user guide", "Don’t show again", "Continue", "Could not open the link. Please open it in your browser."),
    "fi" to GuideReminderLabels("Tutustu käyttöohjeeseen", "Lue käyttöohje huolellisesti. Sovelluksen toimintoihin tutustuminen ja asetusten määrittäminen omiin tarpeisiin vievät jonkin verran aikaa.", "Avaa käyttöohje", "Älä näytä uudelleen", "Jatka", "Linkkiä ei voitu avata. Avaa se selaimessa."),
    "sv" to GuideReminderLabels("Läs användarhandboken", "Läs instruktionerna noggrant. Det tar lite tid att lära känna appens funktioner och anpassa inställningarna efter dina behov.", "Öppna användarhandboken", "Visa inte igen", "Fortsätt", "Länken kunde inte öppnas. Öppna den i webbläsaren."),
    "nb" to GuideReminderLabels("Les brukerveiledningen", "Les veiledningen nøye. Det tar litt tid å bli kjent med appens funksjoner og tilpasse innstillingene til dine behov.", "Åpne brukerveiledningen", "Ikke vis igjen", "Fortsett", "Kunne ikke åpne lenken. Åpne den i nettleseren."),
    "da" to GuideReminderLabels("Læs brugervejledningen", "Læs vejledningen grundigt. Det tager lidt tid at lære appens funktioner at kende og tilpasse indstillingerne til dine behov.", "Åbn brugervejledningen", "Vis ikke igen", "Fortsæt", "Linket kunne ikke åbnes. Åbn det i browseren."),
    "et" to GuideReminderLabels("Tutvu kasutusjuhendiga", "Palun loe kasutusjuhend hoolikalt läbi. Rakenduse võimalustega tutvumine ja seadistuste kohandamine oma vajadustele võtab veidi aega.", "Ava kasutusjuhend", "Ära näita uuesti", "Jätka", "Linki ei õnnestunud avada. Ava see brauseris."),
    "lv" to GuideReminderLabels("Iepazīstieties ar lietošanas instrukciju", "Lūdzu, rūpīgi izlasiet lietošanas instrukciju. Lai iepazītos ar lietotnes iespējām un pielāgotu iestatījumus savām vajadzībām, nepieciešams nedaudz laika.", "Atvērt lietošanas instrukciju", "Vairs nerādīt", "Turpināt", "Saiti neizdevās atvērt. Atveriet to pārlūkprogrammā."),
    "lt" to GuideReminderLabels("Susipažinkite su naudojimo instrukcija", "Atidžiai perskaitykite naudojimo instrukciją. Norint susipažinti su programėlės funkcijomis ir pritaikyti nustatymus savo poreikiams, reikia šiek tiek laiko.", "Atverti naudojimo instrukciją", "Daugiau nerodyti", "Tęsti", "Nepavyko atverti nuorodos. Atverkite ją naršyklėje."),
    "ru" to GuideReminderLabels("Пожалуйста, ознакомьтесь с инструкцией", "Пожалуйста, внимательно ознакомьтесь с руководством пользователя. Программа требует некоторого времени для изучения её возможностей и настройки под ваши потребности.", "Открыть руководство", "Больше не показывать", "Продолжить", "Не удалось открыть ссылку. Откройте её в браузере."),
    "fr" to GuideReminderLabels("Veuillez consulter le guide utilisateur", "Veuillez lire attentivement les instructions. Il faut un peu de temps pour découvrir les fonctionnalités de l’application et adapter les réglages à vos besoins.", "Ouvrir le guide utilisateur", "Ne plus afficher", "Continuer", "Impossible d’ouvrir le lien. Ouvrez-le dans votre navigateur."),
    "es" to GuideReminderLabels("Consulte el manual de usuario", "Lea atentamente las instrucciones. Se necesita algo de tiempo para conocer las funciones de la aplicación y adaptar la configuración a sus necesidades.", "Abrir el manual de usuario", "No volver a mostrar", "Continuar", "No se pudo abrir el enlace. Ábralo en el navegador."),
    "it" to GuideReminderLabels("Consulta il manuale utente", "Leggi attentamente le istruzioni. È necessario un po’ di tempo per conoscere le funzioni dell’applicazione e adattare le impostazioni alle tue esigenze.", "Apri il manuale utente", "Non mostrare più", "Continua", "Impossibile aprire il link. Aprilo nel browser."),
    "de" to GuideReminderLabels("Bitte lesen Sie die Bedienungsanleitung", "Bitte lesen Sie die Anleitung sorgfältig. Es braucht etwas Zeit, um die Funktionen der App kennenzulernen und die Einstellungen an Ihre Bedürfnisse anzupassen.", "Bedienungsanleitung öffnen", "Nicht mehr anzeigen", "Weiter", "Der Link konnte nicht geöffnet werden. Öffnen Sie ihn im Browser."),
    "pl" to GuideReminderLabels("Zapoznaj się z instrukcją obsługi", "Przeczytaj uważnie instrukcję. Poznanie funkcji aplikacji i dostosowanie ustawień do swoich potrzeb wymaga nieco czasu.", "Otwórz instrukcję obsługi", "Nie pokazuj ponownie", "Kontynuuj", "Nie udało się otworzyć linku. Otwórz go w przeglądarce."),
    "nl" to GuideReminderLabels("Lees de handleiding", "Lees de handleiding om de functies te leren kennen en de app naar wens in te stellen.", "Handleiding openen", "Niet meer tonen", "Doorgaan", "De link kon niet worden geopend. Open deze in je browser."),
    "pt" to GuideReminderLabels("Consulte o manual do utilizador", "Leia o manual para conhecer as funcionalidades e configurar a aplicação conforme as suas necessidades.", "Abrir manual do utilizador", "Não voltar a mostrar", "Continuar", "Não foi possível abrir a ligação. Abra-a no navegador."),
    "cs" to GuideReminderLabels("Přečtěte si uživatelskou příručku", "V příručce najdete funkce aplikace a postup nastavení podle svých potřeb.", "Otevřít uživatelskou příručku", "Znovu nezobrazovat", "Pokračovat", "Odkaz se nepodařilo otevřít. Otevřete jej v prohlížeči."),
    "sk" to GuideReminderLabels("Prečítajte si používateľskú príručku", "V príručke nájdete funkcie aplikácie a postup nastavenia podľa svojich potrieb.", "Otvoriť používateľskú príručku", "Znova nezobrazovať", "Pokračovať", "Odkaz sa nepodarilo otvoriť. Otvorte ho v prehliadači."),
    "hu" to GuideReminderLabels("Olvasd el a használati útmutatót", "Az útmutatóból megismerheted az alkalmazás funkcióit, és beállíthatod a saját igényeid szerint.", "Használati útmutató megnyitása", "Ne jelenjen meg újra", "Folytatás", "Nem sikerült megnyitni a linket. Nyisd meg a böngészőben."),
    "ro" to GuideReminderLabels("Consultați ghidul de utilizare", "Citiți ghidul pentru a afla cum funcționează aplicația și cum o puteți configura după nevoi.", "Deschideți ghidul de utilizare", "Nu mai afișa", "Continuați", "Linkul nu a putut fi deschis. Deschideți-l în browser."),
    "bg" to GuideReminderLabels("Прочетете ръководството за потребителя", "В ръководството ще намерите какво предлага приложението и как да го настроите според нуждите си.", "Отваряне на ръководството", "Не показвай отново", "Продължаване", "Връзката не може да се отвори. Отворете я в браузъра."),
    "hr" to GuideReminderLabels("Pročitajte korisnički priručnik", "U priručniku saznajte što aplikacija nudi i kako je prilagoditi svojim potrebama.", "Otvori korisnički priručnik", "Ne prikazuj više", "Nastavi", "Poveznicu nije moguće otvoriti. Otvorite je u pregledniku."),
    "sl" to GuideReminderLabels("Preberite uporabniški priročnik", "V priročniku izveste, kaj aplikacija omogoča in kako jo prilagodite svojim potrebam.", "Odpri uporabniški priročnik", "Ne prikaži več", "Nadaljuj", "Povezave ni bilo mogoče odpreti. Odprite jo v brskalniku."),
    "el" to GuideReminderLabels("Διαβάστε τον οδηγό χρήσης", "Στον οδηγό θα βρείτε τις λειτουργίες της εφαρμογής και πώς να την προσαρμόσετε στις ανάγκες σας.", "Άνοιγμα οδηγού χρήσης", "Να μην εμφανιστεί ξανά", "Συνέχεια", "Δεν ήταν δυνατό το άνοιγμα του συνδέσμου. Ανοίξτε τον στο πρόγραμμα περιήγησης."),
    "uk" to GuideReminderLabels("Ознайомтеся з посібником користувача", "Посібник допоможе ознайомитися з можливостями застосунку й налаштувати його відповідно до ваших потреб.", "Відкрити посібник", "Більше не показувати", "Продовжити", "Не вдалося відкрити посилання. Відкрийте його в браузері.")
)

internal fun guideReminderLabel(language: String) =
    guideReminderTranslations[language] ?: guideReminderTranslations.getValue("en")

@Composable
internal fun FirstLaunchGuideDialog(onContinue: () -> Unit) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val labels = guideReminderLabel(AppLanguage.selected(context))
    var linkFailed by rememberSaveable { mutableStateOf(false) }
    var dontShowAgain by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        title = { Text(labels.title) },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(labels.message)
                OutlinedButton(
                    onClick = {
                        linkFailed = runCatching { uriHandler.openUri(USER_GUIDE_URL) }.isFailure
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(labels.open) }
                if (linkFailed) {
                    Text(labels.linkError, color = MaterialTheme.colorScheme.error)
                    Text(USER_GUIDE_URL, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            // Keep the opt-out and Continue visible even when the explanation needs scrolling.
            Column(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(
                        value = dontShowAgain,
                        role = Role.Checkbox,
                        onValueChange = { dontShowAgain = it }
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Checkbox(checked = dontShowAgain, onCheckedChange = null)
                    Text(labels.dontShowAgain, modifier = Modifier.weight(1f))
                }
                Button(
                    onClick = {
                        GuideReminderPreferences.continueAfterReminder(context, dontShowAgain)
                        onContinue()
                    },
                    modifier = Modifier.align(Alignment.End)
                ) { Text(labels.proceed) }
            }
        }
    )
}
