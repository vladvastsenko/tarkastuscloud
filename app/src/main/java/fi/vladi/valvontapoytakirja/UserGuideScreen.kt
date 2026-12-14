package fi.vladi.valvontapoytakirja

import fi.vladi.tarkastuspoytakirja.SuiteOutlinedButton as OutlinedButton
import fi.vladi.tarkastuspoytakirja.SuiteButton as Button
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import fi.vladi.tarkastuspoytakirja.AppLanguage

@Composable
internal fun UserGuideScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val language = AppLanguage.selected(context)
    val guide = UserGuideTexts.content[language] ?: UserGuideTexts.content["en"].orEmpty()
    val additionalHeadings = CloudAdditionalGuideTexts.headings[language]
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) { Text("← " + stringResource(R.string.back)) }
        Button(
            onClick = { uriHandler.openUri("https://vladi.fi/tarkastus/manual/") },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(additionalHeadings?.full ?: when (language) {
                "ru" -> "Полное руководство пользователя"
                "fi" -> "Täydellinen käyttöopas"
                "sv" -> "Fullständig användarhandbok"
                "nb" -> "Fullstendig brukerveiledning"
                "da" -> "Komplet brugervejledning"
                "et" -> "Täielik kasutusjuhend"
                "lv" -> "Pilna lietotāja rokasgrāmata"
                "lt" -> "Išsamus naudotojo vadovas"
                "fr" -> "Guide utilisateur complet"
                "es" -> "Manual de usuario completo"
                "it" -> "Manuale utente completo"
                "de" -> "Vollständiges Benutzerhandbuch"
                "pl" -> "Pełna instrukcja obsługi"
                else -> "Full user guide"
            })
        }
        Text(additionalHeadings?.quick ?: when (language) {
            "ru" -> "Краткая инструкция"
            "fi" -> "Pikaohje"
            "sv" -> "Snabbguide"
            "nb" -> "Hurtigveiledning"
            "da" -> "Kort vejledning"
            "et" -> "Lühijuhend"
            "lv" -> "Īsā instrukcija"
            "lt" -> "Trumpa instrukcija"
            "fr" -> "Guide rapide"
            "es" -> "Guía rápida"
            "it" -> "Guida rapida"
            "de" -> "Kurzanleitung"
            "pl" -> "Krótka instrukcja"
            else -> "Quick guide"
        }, style = MaterialTheme.typography.headlineMedium)
        guide.lines().filter { it.isNotBlank() }.forEach { line ->
            val title = line.substringBefore("|")
            val body = line.substringAfter("|", "")
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(body, style = MaterialTheme.typography.bodyMedium)
        }
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.back))
        }
    }
}

// Offline translations are bundled in the APK; review build.
internal object UserGuideTexts {
    val content: Map<String, String> = mapOf(
        "ru" to """Назначение|Tarkastus Cloud помогает составлять рабочие отчёты, хранить их на устройстве и делиться готовыми PDF.
Первый запуск и языки|При первом запуске выберите язык. По умолчанию выбран английский. Доступно ${AppLanguage.options.size} языков. PDF по умолчанию создаётся на языке приложения, но при составлении каждого отчёта язык можно изменить кнопкой вверху формы. Введённый вручную текст не переводится.
Premium|Аккаунт Tarkastus не нужен. Оформите или восстановите подписку Premium через Google Play.
Защита устройства|Чтобы защитить локальные отчёты, включите биометрическую блокировку в настройках на поддерживаемом устройстве.
Главный экран|Нажмите «Новый отчёт» и выберите тип: протокол осмотра, перечень дефектов, приёмочная или гарантийная проверка, отчёт о посещении объекта, протокол строительного контроля, собственный отчёт или свободная форма. Сохранённые отчёты ищите на главном экране. Шестерёнка открывает настройки и руководство.
Первоначальные настройки|Укажите данные компании и инспектора, контакты, логотип, подпись, верхний и нижний колонтитулы, постоянных заказчиков и объекты. Логотип и подпись можно загрузить из файлов. Пустые необязательные поля не выводятся в PDF. Каждый сотрудник использует собственные персональные настройки.
Заказчики и объекты|Сохраните постоянных заказчиков и объекты для повторного использования. При создании отчёта выберите объект и при необходимости измените «Уточнение объекта», например номер квартиры.
Протокол осмотра|Вверху формы выберите язык PDF. Укажите заказчика и объект, если они нужны. В каждом пункте запишите, где и что обнаружено и какие действия нужны. Добавьте фото, собственные поля, контрольный список, измерения или данные для повторной проверки по ситуации.
Фотографии|Используйте «Сделать фото» для камеры или «Выбрать фото» для галереи. Проверяйте соответствие изображений замечаниям и объекту. Ненужные фотографии можно удалить из отчёта. Выбранные из галереи снимки не дублируются в галерее.
Планы и отметки|Добавьте нужные страницы плана из карточки объекта или загрузите план из файлов, галереи либо камеры прямо в отчёт. На прикреплённой странице можно рисовать и ставить номерные метки для замечаний.
PDF и хранение|Перед сохранением откройте предпросмотр и проверьте язык, подписи и фотографии. В редакторе задайте число фотографий на страницу (1, 2, 4, 6, 9 или 12); лишние переходят на следующие страницы. Качество снимков задаётся в настройках. Готовый PDF можно открыть или отправить через Android. С главного экрана можно собрать один PDF из выбранных сохранённых отчётов.
Шаблоны|Шаблоны позволяют повторно использовать подготовленные данные отчёта. Перед созданием нового документа проверьте объект, даты, материалы, язык и результаты. Личные шаблоны не передаются автоматически через общую синхронизацию.
Общая папка Google Drive|Откройте «Настройки и синхронизация → Google Drive». Для выбора и просмотра общей папки нужны активная подписка Premium, интернет и разрешение от владельца папки. Выберите папку в системном окне Android. Права выдаёт и отзывает владелец в Google Drive.
Обмен PDF|Загрузите готовый PDF вручную через приложение Google Drive. В Tarkastus выберите папку и нажмите «Открыть общую папку PDF». Приложение не выгружает в общую папку исходные отчёты, фото, настройки и резервные копии.
Личные резервные копии|Откройте «Настройки и синхронизация → Общие настройки → Локальная резервная копия». Нажмите «Сохранить ZIP» или «Восстановить ZIP»; обе функции доступны и в бесплатной версии при подключении к интернету. Восстановление заменяет текущие данные: сначала сохраните свежую копию. С Premium можно сохранять и восстанавливать ZIP через «Google Drive → Личные резервные копии». Выбирайте личную папку, отдельную от общей папки PDF.
Без интернета|Бесплатная версия работает при подключении к интернету и может показывать рекламу. После проверки подписки Premium онлайн можно продолжать работу без сети. Для Google Drive подключение всё равно нужно.
Удаление отчётов|Используйте «Удалить» только после проверки необходимости документа. Удаление локального файла не обязательно удаляет облачную копию. Управляйте доступом сотрудников в Google Drive, а не удалением файлов.
Частые вопросы|Подпись, добавленная в общий PDF, видна получателям. При смене устройства восстановите личный ZIP и заново выберите общую папку. Если папка не открывается, проверьте подключение и доступ к ней в Google Drive.
Ответственность|Приложение помогает документировать работы, но не заменяет профессиональную оценку инспектора, строительные нормы или инструкции производителей. За достоверность сведений и результаты проверки отвечает пользователь.
Рекомендации|Проверяйте язык и данные PDF; блокируйте телефон; не передавайте пароли; регулярно создавайте личные резервные копии; храните архивы отдельно от общей папки; перед удалением приложения убедитесь, что нужные данные сохранены.""",
        "en" to """Purpose|Use Tarkastus Cloud to create reports, keep editable copies on your device and share finished PDFs.
First launch and languages|Choose a language at first launch; English is the default. ${AppLanguage.options.size} languages are available. PDFs use the app language by default, but you can change the report language using the button at the top of each form. Text you type is not translated automatically.
Premium|No Tarkastus account is needed. Subscribe or restore your subscription through Google Play.
Device security|To protect local reports, enable the biometric lock in Settings on a supported device.
Home screen|Tap “New report” and choose an inspection, defects list, handover, warranty, site visit, supervision, custom or free-form report. Find saved reports on the home screen. The gear opens settings and the user guide.
Initial setup|Enter company and inspector details, contact information, logo, signature, header, footer, regular customers and sites. Upload the logo and signature from files. Empty optional fields are omitted from PDFs. Each employee maintains their own personal settings.
Customers and sites|Save regular customers and sites to reuse them. Select a site when creating a report and edit the site detail, such as an apartment number, when needed.
Inspection report|Choose the PDF language at the top. Enter the customer and site if needed. For each item, record the location, finding and action needed. Add photos, custom fields, checklists, measurements or follow-up details as appropriate.
Photos|Use “Take photo” for the camera or “Choose photo” for the gallery. Check that photos match the site and findings. Remove unwanted photos from the report. Gallery photos are not duplicated in the gallery.
Plans and marks|Attach selected pages from a saved site plan or add a plan from files, gallery or camera directly to the report. Draw on the attached page or add numbered pins for findings.
PDF and storage|Preview the PDF before saving and check the language, signatures and photos. In the editor, choose 1, 2, 4, 6, 9 or 12 photos per page; overflow continues on following pages. Photo quality is set in settings. Open or share the finished PDF through Android. From home, you can combine selected saved reports into one PDF.
Templates|Templates reuse prepared report details. Check site, dates, materials, language and results before creating a new report. Personal templates are not shared automatically.
Shared Google Drive folder|Open Settings and synchronization → Google Drive. Choosing or browsing a shared folder requires active Premium, an internet connection and access from the folder owner. Choose the folder in the Android file picker. The owner manages access in Google Drive.
PDF sharing|Upload the finished PDF manually in the Google Drive app. In Tarkastus, choose the folder and tap “Open shared PDF folder”. The app does not upload original reports, photos, settings or backups to the shared folder.
Private backups|Open Settings and synchronization → Shared settings → Local backup. Use Save ZIP or Restore ZIP; both are available in the free version when online. Restore replaces current app data, so save a fresh copy first. Premium can also save and restore ZIP files under Google Drive → Personal backups. Use a private folder separate from the shared PDF folder.
Offline use|The free version requires internet and may show ads. Once Premium has been verified online, you can keep working offline. Google Drive still requires internet.
Deleting reports|Use Delete only after checking that the document is no longer needed. Deleting a local file does not necessarily delete its cloud copy. Control employee access through Google Drive.
Frequently asked questions|A signature included in a shared PDF is visible to recipients. On a new device, restore your private ZIP and select the shared folder again. If it does not open, check your connection and your access to it in Google Drive.
Responsibility|The app documents work but does not replace professional judgment, building regulations or manufacturers’ instructions. The user is responsible for the accuracy of entered information and findings.
Recommendations|Check PDF language and details; lock your phone; never share passwords; make regular private backups; keep backups outside the shared folder; save necessary data before uninstalling.""",
        "fi" to """Käyttötarkoitus|Tarkastus Cloudilla laadit raportteja, säilytät muokattavat versiot laitteella ja jaat valmiit PDF-tiedostot.
Ensimmäinen käynnistys ja kielet|Valitse käyttöliittymän kieli ensimmäisellä käynnistyskerralla. Oletus on englanti. Valittavissa on ${AppLanguage.options.size} kieltä. PDF käyttää oletuksena sovelluksen kieltä, mutta raportin kielen voi vaihtaa lomakkeen yläosan painikkeesta. Itse kirjoitettua tekstiä ei käännetä.
Premium|Tarkastus-tiliä ei tarvita. Tilaa Premium tai palauta tilaus Google Playssa.
Laitteen suojaus|Suojaa paikalliset raportit ottamalla biometrinen lukitus käyttöön asetuksissa tuetulla laitteella.
Aloitusnäyttö|Valitse ”Uusi pöytäkirja” ja sitten asiakirjatyyppi: tarkastuspöytäkirja, virhe- ja puuteluettelo, vastaanotto- tai takuutarkastus, työmaakäyntiraportti, valvontapöytäkirja, oma raportti tai vapaamuotoinen asiakirja. Tallennetut raportit löytyvät aloitusnäytöltä. Hammasratas avaa asetukset ja käyttöohjeen.
Alkuasetukset|Täytä yrityksen ja tarkastajan tiedot, yhteystiedot, logo, allekirjoitus, ylä- ja alatunnisteet sekä vakioasiakkaat ja kohteet. Logon ja allekirjoituksen voi tuoda tiedostoista. Tyhjiä valinnaisia kenttiä ei tulosteta PDF:ään. Jokaisella työntekijällä on omat henkilökohtaiset asetukset.
Asiakkaat ja kohteet|Tallenna vakioasiakkaat ja kohteet myöhempää käyttöä varten. Valitse kohde raporttia tehdessä ja muuta tarvittaessa kohteen tarkennetta, esimerkiksi huoneiston numeroa.
Tarkastuspöytäkirja|Valitse PDF:n kieli lomakkeen yläosassa. Lisää tarvittaessa asiakas ja kohde. Kirjaa kunkin havainnon sijainti, sisältö ja tarvittavat toimet. Voit liittää kuvia, omia kenttiä, tarkistuslistoja, mittauksia tai seurantatietoja.
Valokuvat|Ota kuva kameralla tai valitse kuva galleriasta. Tarkista kuvien liittyminen kohteeseen ja havaintoihin. Tarpeettomat kuvat voi poistaa raportista. Galleriasta valittuja kuvia ei tallenneta sinne uudelleen.
Pohjapiirrokset ja merkinnät|Liitä valitut sivut kohteen pohjapiirroksesta tai lisää piirros suoraan raporttiin tiedostoista, galleriasta tai kameralla. Liitetylle sivulle voi piirtää tai merkitä havainnot numeroiduilla merkeillä.
PDF ja tallennus|Tarkista kieli, allekirjoitukset ja kuvat PDF-esikatselussa ennen tallennusta. Valitse lomakkeessa 1, 2, 4, 6, 9 tai 12 kuvaa sivulle; loput siirtyvät seuraaville sivuille. Kuvanlaatu valitaan asetuksista. Valmiin PDF:n voi avata tai jakaa Androidin kautta. Aloitusnäytöltä valitut tallennetut raportit voi yhdistää yhdeksi PDF-tiedostoksi.
Mallipohjat|Mallipohjilla voi käyttää valmiita raporttitietoja uudelleen. Tarkista kohde, päivämäärät, materiaalit, kieli ja tulokset ennen uuden raportin luontia. Henkilökohtaisia mallipohjia ei synkronoida automaattisesti.
Jaettu Google Drive -kansio|Avaa Asetukset ja synkronointi → Google Drive. Jaetun kansion valinta ja selaaminen edellyttävät voimassa olevaa Premium-tilausta, verkkoyhteyttä ja kansion omistajan myöntämää käyttöoikeutta. Valitse kansio Androidin tiedostonvalitsimessa. Omistaja hallitsee käyttöoikeuksia Google Drivessa.
PDF-jako|Lataa valmis PDF itse Google Drive -sovelluksella. Valitse Tarkastuksessa kansio ja napauta ”Avaa yhteinen PDF-kansio”. Sovellus ei lataa yhteiseen kansioon alkuperäisiä raportteja, kuvia, asetuksia eikä varmuuskopioita.
Henkilökohtaiset varmuuskopiot|Avaa Asetukset ja synkronointi → Yhteiset asetukset → Paikallinen varmuuskopio. Valitse Tallenna ZIP tai Palauta ZIP. Molemmat toimivat verkkoon yhdistetyssä maksuttomassa versiossa. Palautus korvaa nykyiset tiedot, joten tallenna ensin tuore kopio. Premiumilla voit tallentaa ja palauttaa ZIP-tiedostoja myös kohdassa Google Drive → Henkilökohtaiset varmuuskopiot. Käytä yksityistä kansiota, joka on erillään jaetusta PDF-kansiosta.
Käyttö ilman verkkoa|Maksuton versio vaatii verkkoyhteyden ja voi näyttää mainoksia. Kun Premium-tilaus on tarkistettu verkossa, voit jatkaa työtä ilman yhteyttä. Google Drive vaatii edelleen verkkoyhteyden.
Raporttien poistaminen|Poista raportti vasta, kun sitä ei enää tarvita. Paikallisen tiedoston poistaminen ei välttämättä poista pilvikopiota. Työntekijöiden käyttöoikeuksia hallitaan Google Drivessa.
Usein kysytyt kysymykset|Jaettuun PDF-tiedostoon lisätty allekirjoitus näkyy vastaanottajille. Palauta uudella laitteella oma ZIP-varmuuskopio ja valitse yhteinen kansio uudelleen. Jos kansio ei avaudu, tarkista verkkoyhteys ja käyttöoikeudet Google Drivessa.
Vastuu|Sovellus auttaa dokumentoinnissa, mutta ei korvaa ammattimaista arviointia, rakennusmääräyksiä tai materiaalivalmistajien ohjeita. Käyttäjä vastaa tietojen ja havaintojen oikeellisuudesta.
Suositukset|Tarkista PDF:n kieli ja tiedot, lukitse puhelin, älä jaa salasanoja, varmuuskopioi säännöllisesti, säilytä yksityiset varmuuskopiot erillään ja varmista tietojen tallennus ennen sovelluksen poistamista.""",
        "sv" to """Syfte|Tarkastus Cloud skapar, lagrar och delar besiktningsprotokoll för byggarbeten.
Första start och språk|Välj språk vid första starten; engelska är standard. Det finns ${AppLanguage.options.size} språk att välja mellan. PDF använder normalt appens språk, men rapportens språk kan ändras med knappen överst i formuläret. Egen text översätts inte automatiskt.
Premium|Inget Tarkastus-konto behövs. Teckna eller återställ Premium i Google Play.
Enhetens säkerhet|Skydda lokala rapporter genom att aktivera biometriskt lås i inställningarna på en enhet som stöds.
Startskärm|Tryck på knappen för en ny rapport och välj typ, till exempel besiktningsprotokoll, bristlista eller rapport i fri form. Sparade rapporter finns på startskärmen. Kugghjulet öppnar inställningar och användarhandboken.
Grundinställningar|Ange företagets och inspektörens uppgifter, kontaktuppgifter, logotyp, underskrift, sidhuvud och sidfot samt återkommande kunder och objekt. Logotyp och underskrift kan importeras från filer. Tomma valfria fält utelämnas ur PDF. Varje medarbetare har egna personliga inställningar.
Kunder och objekt|Spara återkommande kunder och objekt. Välj objekt när rapporten skapas och ändra objektdetaljer vid behov, till exempel lägenhetsnummer.
Besiktningsprotokoll|Välj PDF-språk överst i formuläret. Ange kund och objekt vid behov. Anteckna plats, iakttagelse och åtgärd för varje punkt. Lägg till foton, egna fält, checklistor, mätningar eller uppföljning vid behov.
Fotografier|Ta ett foto med kameran eller välj från galleriet. Kontrollera att bilderna hör till rätt objekt och anmärkning. Ta bort onödiga foton ur rapporten. Galleri-bilder dupliceras inte i galleriet.
Ritningar och markeringar|Bifoga valda sidor från objektets ritning eller lägg till en ritning från filer, galleri eller kamera. Rita på den bifogade sidan eller lägg till numrerade markeringar för iakttagelser.
PDF och lagring|Förhandsgranska PDF-filen före sparandet. Välj 1, 2, 4, 6, 9 eller 12 bilder per sida i formuläret; övriga bilder fortsätter på nästa sida. Bildkvaliteten anges i inställningarna. Öppna eller dela PDF-filen via Android. På startskärmen kan valda sparade rapporter slås ihop till en PDF.
Mallar|Mallar återanvänder förberedda rapportuppgifter. Kontrollera objekt, datum, material, språk och resultat. Personliga mallar synkroniseras inte automatiskt.
Delad Google Drive-mapp|Ge åtkomst i Google Drive och välj mappen med Androids filväljare. Tarkastus Cloud kräver en aktiv Premium-prenumeration.
PDF-delning|Ladda upp den färdiga PDF-filen manuellt i Google Drive-appen. Välj mappen i Tarkastus och tryck på ”Öppna gemensam PDF-mapp”. Appen laddar inte upp originalrapporter, foton, inställningar eller säkerhetskopior till den gemensamma mappen.
Privata säkerhetskopior|Öppna Lokal säkerhetskopia i inställningarna för att spara eller återställa en ZIP-fil på enheten. Det går även i gratisversionen. Direkt säkerhetskopiering till Google Drive kräver Premium. Välj en privat mapp skild från företagets delade mapp. Välj arkiv och bekräfta för återställning. Återställning kan ersätta lokala data; skapa en ny kopia först. Lägg aldrig privata kopior i den delade mappen.
Utan internet|Gratisversionen kräver internet och kan visa reklam. När Premium har verifierats online kan du arbeta utan nät. Google Drive kräver fortfarande internet.
Radera rapporter|Radera bara rapporter som inte längre behövs. Radering lokalt tar inte nödvändigtvis bort molnkopian. Hantera personalens åtkomst via Google Drive.
Vanliga frågor|En underskrift i en delad PDF syns för mottagarna. Återställ den privata ZIP-kopian på en ny enhet och välj den delade mappen på nytt. Kontrollera anslutning och åtkomst i Google Drive om mappen inte öppnas.
Ansvar|Appen hjälper till med dokumentation men ersätter inte yrkesbedömning, byggregler eller tillverkarnas anvisningar. Användaren ansvarar för uppgifternas riktighet.
Rekommendationer|Kontrollera PDF-språk och uppgifter, lås telefonen, dela inte lösenord, säkerhetskopiera regelbundet, håll privata kopior separata och spara viktiga data före avinstallation.""",
        "nb" to """Formål|Tarkastus Cloud oppretter, lagrer og deler inspeksjonsrapporter for byggearbeid.
Første oppstart og språk|Velg språk ved første oppstart. Engelsk er standard. Du kan velge mellom ${AppLanguage.options.size} språk. PDF bruker appens språk som standard, men rapportens språk kan endres med knappen øverst i skjemaet. Tekst du skriver selv, oversettes ikke.
Premium|Du trenger ingen Tarkastus-konto. Abonner på Premium eller gjenopprett abonnementet i Google Play.
Enhetssikkerhet|Beskytt lokale rapporter ved å aktivere biometrisk lås i innstillingene på en støttet enhet.
Startskjerm|Trykk på knappen for ny rapport og velg type, for eksempel befaringsrapport, mangelliste eller dokument i fri form. Lagrede rapporter ligger på startskjermen. Tannhjulet åpner innstillinger og brukerveiledning.
Førstegangsoppsett|Oppgi firma- og kontrolløropplysninger, kontaktinformasjon, logo, signatur, topptekst, bunntekst samt faste kunder og objekter. Logo og signatur kan importeres fra filer. Tomme valgfrie felt utelates fra PDF. Hver ansatt bruker egne personlige innstillinger.
Kunder og objekter|Lagre faste kunder og objekter for gjenbruk. Velg objekt når rapporten opprettes, og endre objektdetaljer ved behov, for eksempel leilighetsnummer.
Inspeksjonsrapport|Velg PDF-språk øverst i skjemaet. Oppgi kunde og objekt ved behov. Noter sted, funn og nødvendig tiltak for hvert punkt. Legg til bilder, egne felt, sjekklister, målinger eller oppfølging etter behov.
Bilder|Ta bilde med kameraet eller velg fra galleriet. Kontroller at bildene gjelder riktig objekt og funn. Fjern unødvendige bilder fra rapporten. Bilder fra galleriet dupliseres ikke der.
Tegninger og merker|Legg ved valgte sider fra objektets plantegning, eller legg til en tegning fra filer, galleri eller kamera. Tegn på den vedlagte siden eller sett nummererte merker for funn.
PDF og lagring|Forhåndsvis PDF-en før du lagrer. Velg 1, 2, 4, 6, 9 eller 12 bilder per side; resten fortsetter på neste side. Bildekvaliteten velges i innstillingene. Åpne eller del PDF-en via Android. Fra startskjermen kan du samle valgte lagrede rapporter i én PDF.
Maler|Maler gjør det mulig å gjenbruke rapportopplysninger. Kontroller objekt, datoer, materialer, språk og resultater. Personlige maler synkroniseres ikke automatisk.
Delt Google Drive-mappe|Gi tilgang i Google Drive og velg mappen med Androids filvelger. Tarkastus Cloud krever et aktivt Premium-abonnement.
PDF-deling|Last opp den ferdige PDF-filen manuelt i Google Drive-appen. Velg mappen i Tarkastus og trykk på «Åpne felles PDF-mappe». Appen laster ikke opp originalrapporter, bilder, innstillinger eller sikkerhetskopier til fellesmappen.
Private sikkerhetskopier|Åpne Lokal sikkerhetskopi i innstillingene for å lagre eller gjenopprette en ZIP-fil på enheten. Dette er også tilgjengelig i gratisversjonen. Direkte sikkerhetskopiering til Google Drive krever Premium. Velg en privat mappe som er adskilt fra firmaets fellesmappe. Velg arkiv og bekreft for å gjenopprette. Gjenoppretting kan erstatte lokale data; lag en ny kopi først. Ikke lagre private kopier i fellesmappen.
Uten internett|Gratisversjonen krever internett og kan vise reklame. Når Premium er bekreftet på nett, kan du arbeide frakoblet. Google Drive krever fortsatt internett.
Slette rapporter|Slett bare rapporter du ikke lenger trenger. Lokal sletting fjerner ikke nødvendigvis skykopien. Administrer ansattes tilgang via Google Drive.
Vanlige spørsmål|En signatur i en delt PDF er synlig for mottakerne. På en ny enhet gjenoppretter du den private ZIP-kopien og velger fellesmappen på nytt. Sjekk nett og Google Drive-tilgang hvis mappen ikke åpnes.
Ansvar|Appen dokumenterer arbeid, men erstatter ikke faglig vurdering, byggeforskrifter eller produsentens anvisninger. Brukeren er ansvarlig for riktige opplysninger og funn.
Anbefalinger|Kontroller PDF-språk og data, lås telefonen, ikke del passord, sikkerhetskopier jevnlig, hold private kopier atskilt og lagre viktige data før avinstallering.""",
        "da" to """Formål|Tarkastus Cloud opretter, gemmer og deler inspektionsrapporter for byggearbejde.
Første start og sprog|Vælg sprog ved første start. Engelsk er standard. Du kan vælge mellem ${AppLanguage.options.size} sprog. PDF bruger normalt appens sprog, men rapportens sprog kan ændres med knappen øverst i formularen. Din egen tekst oversættes ikke.
Premium|Du behøver ikke en Tarkastus-konto. Køb eller gendan Premium i Google Play.
Enhedssikkerhed|Beskyt lokale rapporter ved at aktivere biometrisk lås i indstillingerne på en understøttet enhed.
Startskærm|Tryk på knappen til en ny rapport, og vælg type, f.eks. inspektionsrapport, mangelliste eller et dokument i fri form. Gemte rapporter findes på startskærmen. Tandhjulet åbner indstillinger og vejledning.
Første opsætning|Angiv firma- og inspektøroplysninger, kontaktoplysninger, logo, underskrift, sidehoved, sidefod samt faste kunder og byggepladser. Logo og underskrift kan importeres fra filer. Tomme valgfrie felter udelades fra PDF. Hver medarbejder har egne personlige indstillinger.
Kunder og byggepladser|Gem faste kunder og byggepladser til genbrug. Vælg byggeplads ved oprettelse af en rapport, og ret detaljer som lejlighedsnummer efter behov.
Inspektionsrapport|Vælg PDF-sprog øverst i formularen. Angiv kunde og byggeplads efter behov. Notér placering, observation og nødvendige tiltag for hvert punkt. Tilføj fotos, egne felter, tjeklister, målinger eller opfølgning efter behov.
Fotos|Tag et foto med kameraet eller vælg et fra galleriet. Kontroller at billederne passer til byggeplads og observation. Fjern unødvendige billeder fra rapporten. Galleri-billeder duplikeres ikke i galleriet.
Tegninger og markeringer|Vedhæft udvalgte sider fra byggepladsens plan, eller tilføj en tegning fra filer, galleri eller kamera. Tegn på den vedhæftede side, eller sæt nummererede markeringer for observationer.
PDF og lagring|Forhåndsvis PDF'en før lagring. Vælg 1, 2, 4, 6, 9 eller 12 fotos pr. side; øvrige fotos fortsætter på næste side. Fotokvalitet vælges i indstillingerne. Åbn eller del PDF'en via Android. På startskærmen kan valgte gemte rapporter samles i én PDF.
Skabeloner|Skabeloner genbruger forberedte rapportoplysninger. Kontroller byggeplads, datoer, materialer, sprog og resultater. Personlige skabeloner synkroniseres ikke automatisk.
Delt Google Drive-mappe|Giv adgang i Google Drive, og vælg mappen i Androids filvælger. Tarkastus Cloud kræver et aktivt Premium-abonnement.
PDF-deling|Upload den færdige PDF manuelt i Google Drive-appen. Vælg mappen i Tarkastus, og tryk på ”Åbn fælles PDF-mappe”. Appen uploader ikke oprindelige rapporter, billeder, indstillinger eller sikkerhedskopier til fællesmappen.
Private sikkerhedskopier|Åbn Lokal sikkerhedskopi i indstillingerne for at gemme eller gendanne en ZIP-fil på enheden. Det er også muligt i gratisversionen. Direkte sikkerhedskopiering til Google Drive kræver Premium. Vælg en privat mappe adskilt fra firmaets delte mappe. Vælg arkiv og bekræft ved gendannelse. Gendannelse kan erstatte lokale data; lav en ny kopi først. Gem aldrig private kopier i den delte mappe.
Uden internet|Gratisversionen kræver internet og kan vise reklamer. Når Premium er bekræftet online, kan du arbejde offline. Google Drive kræver fortsat internet.
Sletning af rapporter|Slet kun rapporter, der ikke længere skal bruges. Lokal sletning fjerner ikke nødvendigvis kopien i skyen. Administrer medarbejderadgang i Google Drive.
Ofte stillede spørgsmål|Modtagere kan se en underskrift i en delt PDF. Gendan den private ZIP-kopi på en ny enhed, og vælg den delte mappe igen. Kontrollér forbindelsen og adgangen i Google Drive, hvis mappen ikke åbnes.
Ansvar|Appen hjælper med dokumentation, men erstatter ikke faglig vurdering, bygningsregler eller producentens anvisninger. Brugeren har ansvaret for korrekte oplysninger og observationer.
Anbefalinger|Kontroller PDF-sprog og oplysninger, lås telefonen, del ikke adgangskoder, sikkerhedskopiér regelmæssigt, hold private kopier adskilt, og gem vigtige data før afinstallation.""",
        "et" to """Eesmärk|Tarkastus Cloud võimaldab koostada, salvestada ja jagada ehitustööde ülevaatusprotokolle.
Esmakäivitus ja keeled|Vali esmakäivitusel keel. Vaikimisi on inglise keel. Valida saab ${AppLanguage.options.size} keele vahel. PDF kasutab vaikimisi rakenduse keelt, kuid aruande keelt saab muuta vormi ülaosas. Kasutaja sisestatud teksti automaatselt ei tõlgita.
Premium|Tarkastuse kontot pole vaja. Telli Premium või taasta tellimus Google Plays.
Seadme turvalisus|Kohalike aruannete kaitseks lülita toetatud seadme seadetes sisse biomeetriline lukk.
Avaleht|Vajuta uue aruande nuppu ja vali tüüp, näiteks ülevaatusakt, puuduste nimekiri või vabas vormis dokument. Salvestatud aruanded leiad avalehelt. Hammasratas avab seaded ja kasutusjuhendi.
Esialgsed seaded|Sisesta ettevõtte ja kontrollija andmed, kontaktid, logo, allkiri, päis, jalus ning püsikliendid ja objektid. Logo ja allkirja saab failidest importida. Tühjad valikulised väljad jäetakse PDF-ist välja. Igal töötajal on isiklikud seaded.
Kliendid ja objektid|Salvesta püsikliendid ja objektid korduvaks kasutamiseks. Aruande koostamisel vali objekt ja muuda vajaduse korral täpsustust, näiteks korteri numbrit.
Ülevaatusprotokoll|Vali vormi ülaosas PDF-i keel. Vajadusel märgi klient ja objekt. Pane iga punkti juurde kirja asukoht, tähelepanek ja vajalik tegevus. Lisa vajadusel fotod, lisaväljad, kontrollnimekirjad, mõõtmised või järelkontrolli andmed.
Fotod|Tee foto kaameraga või vali galeriist. Kontrolli, et pildid vastaksid objektile ja tähelepanekutele. Eemalda tarbetud fotod aruandest. Galeriist valitud pilte ei dubleerita galeriisse.
Plaanid ja märgised|Lisa valitud lehed objekti plaanist või lisa plaan failidest, galeriist või kaameraga. Lisatud lehele saad joonistada või panna tähelepanekutele nummerdatud märgised.
PDF ja salvestamine|Vaata PDF enne salvestamist üle. Vali 1, 2, 4, 6, 9 või 12 fotot lehele; ülejäänud jätkuvad järgmistel lehtedel. Fotode kvaliteet vali seadetes. PDF-i saab avada või Androidi kaudu jagada. Avalehel saab valitud salvestatud aruanded üheks PDF-iks liita.
Mallid|Mallidega saab ettevalmistatud andmeid uuesti kasutada. Kontrolli objekti, kuupäevi, materjale, keelt ja tulemusi. Isiklikke malle automaatselt ei sünkroonita.
Jagatud Google Drive'i kaust|Jaga juurdepääsu Google Drive’is ja vali kaust Androidi failivalijas. Tarkastus Cloudis on vaja aktiivset Premiumi tellimust.
PDF-failide jagamine|Laadi valmis PDF käsitsi üles Google Drive’i rakenduses. Vali Tarkastuses kaust ja puuduta „Ava ühine PDF-kaust”. Rakendus ei laadi ühiskausta üles algaruandeid, fotosid, seadeid ega varukoopiaid.
Isiklikud varukoopiad|Seadetes ava Kohalik varukoopia, et salvestada või taastada seadmes ZIP-fail. See on saadaval ka tasuta versioonis. Otse Google Drive’i varundamiseks on vaja Premiumi. Vali ettevõtte jagatud kaustast eraldi isiklik kaust. Taastamiseks vali arhiiv ja kinnita toiming. Taastamine võib asendada kohalikud andmed; tee enne uus varukoopia. Ära salvesta isiklikke arhiive jagatud kausta.
Võrguühenduseta töö|Tasuta versioon vajab internetti ja võib näidata reklaame. Kui Premium on veebis kontrollitud, saad töötada internetita. Google Drive vajab endiselt internetti.
Aruannete kustutamine|Kustuta ainult aruanded, mida enam vaja pole. Kohaliku faili kustutamine ei pruugi pilvekoopiat eemaldada. Töötajate õigusi halda Google Drive'is.
Korduma kippuvad küsimused|Jagatud PDF-is olev allkiri on saajatele nähtav. Taasta uues seadmes isiklik ZIP-varukoopia ja vali jagatud kaust uuesti. Kui kaust ei avane, kontrolli ühendust ja Google Drive'i kasutusõigust.
Vastutus|Rakendus aitab töid dokumenteerida, kuid ei asenda professionaalset hinnangut, ehitusnõudeid ega tootja juhiseid. Andmete ja tulemuste õigsuse eest vastutab kasutaja.
Soovitused|Kontrolli PDF-i keelt ja andmeid, lukusta telefon, ära jaga paroole, varunda regulaarselt, hoia isiklikud varukoopiad eraldi ning salvesta vajalikud andmed enne rakenduse eemaldamist.""",
        "lv" to """Mērķis|Tarkastus Cloud ļauj izveidot, glabāt un koplietot būvdarbu apskates protokolus.
Pirmā palaišana un valodas|Pirmajā palaišanas reizē izvēlieties valodu. Noklusējums ir angļu valoda. Pieejamas ${AppLanguage.options.size} valodas. PDF pēc noklusējuma izmanto lietotnes valodu, taču pārskata valodu var mainīt ar pogu veidlapas augšdaļā. Paša ievadītais teksts netiek automātiski tulkots.
Premium|Tarkastus konts nav vajadzīgs. Abonējiet vai atjaunojiet Premium pakalpojumā Google Play.
Ierīces drošība|Aizsargājiet vietējos pārskatus, saderīgas ierīces iestatījumos ieslēdzot biometrisko bloķēšanu.
Sākuma ekrāns|Pieskarieties jaunā pārskata pogai un izvēlieties veidu, piemēram, apskates protokolu, defektu sarakstu vai brīvas formas dokumentu. Saglabātie pārskati ir sākuma ekrānā. Zobrats atver iestatījumus un rokasgrāmatu.
Sākotnējie iestatījumi|Ievadiet uzņēmuma un inspektora datus, kontaktus, logotipu, parakstu, galveni, kājeni, pastāvīgos klientus un objektus. Logotipu un parakstu var importēt no failiem. Tukši neobligātie lauki netiek iekļauti PDF. Katram darbiniekam ir savi personīgie iestatījumi.
Klienti un objekti|Saglabājiet pastāvīgos klientus un objektus atkārtotai izmantošanai. Veidojot pārskatu, izvēlieties objektu un vajadzības gadījumā mainiet precizējumu, piemēram, dzīvokļa numuru.
Apskates protokols|Veidlapas augšdaļā izvēlieties PDF valodu. Ja nepieciešams, norādiet klientu un objektu. Katram punktam pierakstiet vietu, konstatēto un vajadzīgo rīcību. Pievienojiet fotoattēlus, savus laukus, kontrolsarakstus, mērījumus vai pēcpārbaudes datus pēc vajadzības.
Fotogrāfijas|Uzņemiet attēlu ar kameru vai izvēlieties galerijā. Pārbaudiet, vai attēli atbilst objektam un novērojumiem. Nevajadzīgos attēlus var izņemt no pārskata. Galerijas attēli tajā netiek dublēti.
Plāni un atzīmes|Pievienojiet atlasītas objekta plāna lapas vai pievienojiet plānu no failiem, galerijas vai kameras. Pievienotajā lapā var zīmēt un ielikt numurētas piezīmju atzīmes.
PDF un glabāšana|Pirms saglabāšanas apskatiet PDF priekšskatījumu. Izvēlieties 1, 2, 4, 6, 9 vai 12 attēlus lappusē; pārējie turpinās nākamajās lappusēs. Attēlu kvalitāti nosaka iestatījumos. PDF var atvērt vai kopīgot ar Android. Sākuma ekrānā atlasītos saglabātos pārskatus var apvienot vienā PDF.
Veidnes|Veidnes ļauj atkārtoti izmantot sagatavotus pārskata datus. Pārbaudiet objektu, datumus, materiālus, valodu un rezultātus. Personīgās veidnes netiek automātiski sinhronizētas.
Koplietota Google Drive mape|Piešķiriet piekļuvi Google diskā un izvēlieties mapi Android failu atlasītājā. Tarkastus Cloud nepieciešams aktīvs Premium abonements.
PDF kopīgošana|Augšupielādējiet pabeigto PDF manuāli lietotnē Google Drive. Lietotnē Tarkastus izvēlieties mapi un pieskarieties “Atvērt kopīgo PDF mapi”. Lietotne kopīgajā mapē neaugšupielādē sākotnējos pārskatus, fotoattēlus, iestatījumus vai dublējumus.
Personīgās rezerves kopijas|Iestatījumos atveriet Lokālā rezerves kopija, lai ierīcē saglabātu vai atjaunotu ZIP failu. Tas ir pieejams arī bezmaksas versijā. Tiešai dublēšanai pakalpojumā Google Drive ir nepieciešams Premium. Izvēlieties privātu mapi ārpus uzņēmuma koplietotās mapes. Atjaunošanai izvēlieties arhīvu un apstipriniet. Atjaunošana var aizstāt vietējos datus; pirms tam izveidojiet jaunu kopiju. Neglabājiet privātus arhīvus koplietotajā mapē.
Bez interneta|Bezmaksas versijai ir vajadzīgs internets, un tā var rādīt reklāmas. Pēc Premium abonementa pārbaudes tiešsaistē var strādāt bez interneta. Pakalpojumam Google Drive internets joprojām ir vajadzīgs.
Pārskatu dzēšana|Dzēsiet tikai vairs nevajadzīgus pārskatus. Vietējā faila dzēšana ne vienmēr izdzēš mākoņa kopiju. Darbinieku piekļuvi pārvaldiet Google Drive.
Biežākie jautājumi|Kopīgotā PDF ievietots paraksts ir redzams saņēmējiem. Jaunā ierīcē atjaunojiet privāto ZIP kopiju un vēlreiz izvēlieties koplietoto mapi. Ja tā neatveras, pārbaudiet savienojumu un piekļuvi Google Drive.
Atbildība|Lietotne palīdz dokumentēt darbus, bet neaizstāj profesionālu vērtējumu, būvnormatīvus vai ražotāju instrukcijas. Par datu un rezultātu pareizību atbild lietotājs.
Ieteikumi|Pārbaudiet PDF valodu un datus, bloķējiet tālruni, neizpaudiet paroles, regulāri veidojiet rezerves kopijas, glabājiet privātās kopijas atsevišķi un saglabājiet svarīgos datus pirms atinstalēšanas.""",
        "lt" to """Paskirtis|Tarkastus Cloud leidžia kurti, saugoti ir bendrinti statybos darbų apžiūros protokolus.
Pirmasis paleidimas ir kalbos|Pirmą kartą paleidę pasirinkite kalbą. Numatytoji yra anglų. Galite rinktis iš ${AppLanguage.options.size} kalbų. PDF pagal numatytuosius nustatymus naudoja programos kalbą, tačiau ataskaitos kalbą galima pakeisti mygtuku formos viršuje. Jūsų įvestas tekstas automatiškai neverčiamas.
Premium|„Tarkastus“ paskyros nereikia. Užsisakykite ar atkurkite „Premium“ per „Google Play“.
Įrenginio sauga|Apsaugokite vietines ataskaitas įjungdami biometrinį užraktą palaikomo įrenginio nustatymuose.
Pradžios ekranas|Bakstelėkite naujos ataskaitos mygtuką ir pasirinkite tipą, pvz., apžiūros protokolą, defektų sąrašą ar laisvos formos dokumentą. Išsaugotos ataskaitos yra pradžios ekrane. Krumpliaračio mygtukas atveria nuostatas ir vadovą.
Pradiniai nustatymai|Įveskite įmonės ir inspektoriaus duomenis, kontaktus, logotipą, parašą, antraštę, poraštę, nuolatinius klientus ir objektus. Logotipą bei parašą galima importuoti iš failų. Tušti neprivalomi laukai PDF nerodomi. Kiekvienas darbuotojas turi savo asmeninius nustatymus.
Klientai ir objektai|Išsaugokite nuolatinius klientus ir objektus pakartotiniam naudojimui. Kurdami ataskaitą pasirinkite objektą ir prireikus patikslinkite, pavyzdžiui, buto numerį.
Apžiūros protokolas|Formos viršuje pasirinkite PDF kalbą. Jei reikia, nurodykite klientą ir objektą. Prie kiekvieno punkto įrašykite vietą, pastebėjimą ir reikalingus veiksmus. Prireikus pridėkite nuotraukų, savo laukų, kontrolinius sąrašus, matavimus ar pakartotinės patikros duomenis.
Nuotraukos|Fotografuokite kamera arba pasirinkite iš galerijos. Patikrinkite, ar nuotraukos atitinka objektą ir pastabas. Nereikalingas nuotraukas pašalinkite iš ataskaitos. Galerijos nuotraukos joje nedubliuojamos.
Planai ir žymos|Pridėkite pasirinktus objekto plano puslapius arba įkelkite planą iš failų, galerijos ar fotoaparato. Pridėtame puslapyje galite piešti arba numeruotomis žymomis pažymėti pastebėjimus.
PDF ir saugojimas|Prieš išsaugodami peržiūrėkite PDF. Pasirinkite 1, 2, 4, 6, 9 ar 12 nuotraukų puslapyje; likusios perkeliamos į kitus puslapius. Kokybė nustatoma nuostatose. PDF galima atverti ar bendrinti per „Android“. Pradžios ekrane pasirinktas išsaugotas ataskaitas galima sujungti į vieną PDF.
Šablonai|Šablonai leidžia pakartotinai naudoti parengtus duomenis. Patikrinkite objektą, datas, medžiagas, kalbą ir rezultatus. Asmeniniai šablonai automatiškai nesinchronizuojami.
Bendras Google Drive aplankas|Suteikite prieigą „Google“ diske ir pasirinkite aplanką „Android“ failų rinkiklyje. „Tarkastus Cloud“ reikia aktyvios „Premium“ prenumeratos.
PDF bendrinimas|Baigtą PDF įkelkite rankiniu būdu naudodami „Google Drive“ programėlę. „Tarkastus“ pasirinkite aplanką ir bakstelėkite „Atidaryti bendrą PDF aplanką“. Programa neįkelia pradinių ataskaitų, nuotraukų, nuostatų ir kopijų į bendrą aplanką.
Asmeninės atsarginės kopijos|Nustatymuose atverkite Vietinė atsarginė kopija, kad įrenginyje išsaugotumėte arba atkurtumėte ZIP failą. Tai galima padaryti ir nemokamoje versijoje. Norint kopiją įrašyti tiesiai į „Google Drive“, reikia „Premium“. Pasirinkite asmeninį aplanką, atskirą nuo įmonės bendro aplanko. Atkūrimui pasirinkite archyvą ir patvirtinkite. Atkūrimas gali pakeisti vietinius duomenis; prieš tai sukurkite naują kopiją. Nelaikykite asmeninių archyvų bendrame aplanke.
Darbas be interneto|Nemokamai versijai reikalingas internetas; joje gali būti rodoma reklama. Patikrinus „Premium“ prenumeratą internetu, galima dirbti neprisijungus. „Google Drive“ vis tiek reikalingas internetas.
Ataskaitų trynimas|Trinkite tik nebereikalingas ataskaitas. Ištrynus vietinį failą jo debesijos kopija gali likti. Darbuotojų prieigą valdykite Google Drive.
Dažniausi klausimai|Bendrinamame PDF pridėtą parašą mato gavėjai. Naujame įrenginyje atkurkite privačią ZIP kopiją ir iš naujo pasirinkite bendrą aplanką. Jei jis neatsidaro, patikrinkite ryšį ir prieigos teises „Google Drive“.
Atsakomybė|Programa padeda dokumentuoti darbus, tačiau nepakeičia specialisto vertinimo, statybos reikalavimų ar gamintojų instrukcijų. Už duomenų ir rezultatų tikslumą atsako naudotojas.
Rekomendacijos|Patikrinkite PDF kalbą ir duomenis, užrakinkite telefoną, nesidalykite slaptažodžiais, reguliariai kurkite atsargines kopijas, laikykite asmenines kopijas atskirai ir prieš pašalindami programą išsaugokite svarbius duomenis.""",
        "fr" to """Objectif|Tarkastus Cloud permet de créer, conserver et partager des rapports de contrôle de construction.
Premier lancement et langues|Choisissez la langue au premier lancement. L’anglais est la langue par défaut. ${AppLanguage.options.size} langues sont disponibles. Le PDF utilise par défaut la langue de l’application ; sa langue peut être choisie séparément en haut du formulaire. Le texte saisi ne se traduit pas automatiquement.
Premium|Aucun compte Tarkastus n’est nécessaire. Souscrivez ou restaurez Premium dans Google Play.
Sécurité de l’appareil|Protégez les rapports locaux en activant le verrouillage biométrique dans les paramètres d’un appareil compatible.
Écran principal|Appuyez sur le bouton de nouveau rapport et choisissez le type, par exemple un rapport d’inspection, une liste de défauts ou un document libre. Retrouvez les rapports enregistrés à l’accueil. La roue dentée ouvre les paramètres et le guide.
Configuration initiale|Renseignez les coordonnées de l’entreprise et du contrôleur, le logo, la signature, l’en-tête, le pied de page, les clients et les chantiers. Importez le logo et la signature depuis des fichiers. Les champs facultatifs vides sont omis du PDF. Chaque collaborateur conserve ses paramètres personnels.
Clients et chantiers|Enregistrez les clients et chantiers récurrents. Sélectionnez le chantier et adaptez ses détails, par exemple le numéro d’appartement.
Rapport de contrôle|Choisissez la langue du PDF en haut du formulaire. Indiquez le client et le site si nécessaire. Pour chaque point, notez le lieu, le constat et l’action à mener. Ajoutez selon les besoins des photos, des champs personnalisés, des listes de contrôle, des mesures ou des données de suivi.
Photos|Prenez une photo ou choisissez des images dans la galerie. Vérifiez leur correspondance avec les observations. Supprimez les images inutiles. Les images sélectionnées ne sont pas dupliquées dans la galerie. Vous pouvez annoter les photos et les classer avant/après.
Plans et repères|Joignez les pages choisies d’un plan du site ou ajoutez un plan depuis les fichiers, la galerie ou l’appareil photo. Dessinez sur la page jointe ou ajoutez des repères numérotés pour les constats.
PDF et stockage|Prévisualisez le PDF avant de l’enregistrer. Choisissez 1, 2, 4, 6, 9 ou 12 photos par page ; les autres passent aux pages suivantes. La qualité des photos se règle dans les paramètres. Ouvrez ou partagez le PDF via Android. Depuis l’accueil, rassemblez plusieurs rapports enregistrés dans un seul PDF.
Modèles|Réutilisez les données préparées. Vérifiez le chantier, les dates, la langue et les résultats avant de créer un nouveau document. Les modèles personnels ne sont pas automatiquement synchronisés.
Dossier Google Drive partagé|Accordez l’accès dans Google Drive puis sélectionnez le dossier dans le sélecteur Android. Tarkastus Cloud requiert un abonnement Premium actif.
Partage des PDF|Téléversez le PDF finalisé manuellement dans l’application Google Drive. Dans Tarkastus, choisissez le dossier et appuyez sur « Ouvrir le dossier PDF partagé ». L’application ne téléverse pas les rapports d’origine, les photos, les réglages ni les sauvegardes dans le dossier partagé.
Sauvegardes personnelles|Dans les réglages, ouvrez Sauvegarde locale pour enregistrer ou restaurer un ZIP sur l’appareil. Cette fonction est aussi disponible dans la version gratuite. La sauvegarde directe sur Google Drive nécessite Premium. Choisissez un dossier privé distinct du dossier partagé de l’entreprise. Pour restaurer, sélectionnez l’archive et confirmez. La restauration peut remplacer les données locales ; créez auparavant une nouvelle sauvegarde. Ne partagez pas vos archives personnelles.
Hors connexion|La version gratuite nécessite Internet et peut afficher des annonces. Une fois l’abonnement Premium vérifié en ligne, vous pouvez travailler hors connexion. Google Drive nécessite toujours Internet.
Suppression des rapports|Ne supprimez que les rapports inutiles. Une copie cloud peut subsister. Gérez les accès des collaborateurs dans Google Drive.
Questions fréquentes|Les destinataires voient les signatures incluses dans un PDF partagé. Sur un nouvel appareil, restaurez votre archive ZIP privée et sélectionnez à nouveau le dossier partagé. Si le dossier ne s’ouvre pas, vérifiez la connexion et les droits dans Google Drive.
Responsabilité|L’application facilite la documentation mais ne remplace pas le jugement professionnel, les normes de construction ni les instructions des fabricants. L’utilisateur est responsable de l’exactitude des données.
Recommandations|Vérifiez les PDF, verrouillez votre téléphone, ne partagez pas vos mots de passe, sauvegardez régulièrement. Conservez les archives personnelles séparément et sauvegardez les données importantes avant de désinstaller.""",
        "es" to """Finalidad|Tarkastus Cloud permite crear, guardar y compartir informes de inspección de construcción.
Primer inicio e idiomas|Elija el idioma al iniciar por primera vez. El inglés es el predeterminado. Hay ${AppLanguage.options.size} idiomas disponibles. El PDF utiliza por defecto el idioma de la aplicación; su idioma se puede elegir por separado en la parte superior del formulario. El texto introducido no se traduce automáticamente.
Premium|No hace falta una cuenta de Tarkastus. Contrata o restaura Premium en Google Play.
Seguridad del dispositivo|Protege los informes locales activando el bloqueo biométrico en los ajustes de un dispositivo compatible.
Pantalla principal|Pulsa el botón de nuevo informe y elige el tipo, por ejemplo, informe de inspección, lista de defectos o documento libre. Los informes guardados están en la pantalla principal. El engranaje abre los ajustes y el manual.
Configuración inicial|Introduzca los datos de empresa e inspector, contactos, logotipo, firma, encabezado, pie de página, clientes y obras. Importe logotipo y firma desde archivos. Los campos opcionales vacíos se omiten del PDF. Cada empleado conserva sus ajustes personales.
Clientes y obras|Guarde clientes y obras habituales. Seleccione la obra y adapte sus detalles, por ejemplo el número de vivienda.
Informe de inspección|Elige el idioma del PDF en la parte superior del formulario. Indica el cliente y el lugar si procede. Anota en cada punto la ubicación, el hallazgo y la acción necesaria. Añade fotos, campos propios, listas de comprobación, mediciones o datos de seguimiento según convenga.
Fotos|Tome fotos o elija imágenes de la galería. Compruebe que correspondan a las observaciones. Elimine las innecesarias. Las imágenes elegidas no se duplican en la galería. Puede anotarlas y clasificarlas como antes/después.
Planos y marcas|Adjunta las páginas elegidas de un plano del lugar o añade un plano desde archivos, la galería o la cámara. Dibuja en la página adjunta o coloca marcas numeradas para las observaciones.
PDF y almacenamiento|Revisa la vista previa del PDF antes de guardarlo. Selecciona 1, 2, 4, 6, 9 o 12 fotos por página; las restantes pasan a las siguientes. La calidad se cambia en los ajustes. Abre o comparte el PDF con Android. Desde la pantalla principal puedes combinar informes guardados en un solo PDF.
Plantillas|Reutilice datos preparados. Revise obra, fechas, idioma y resultados antes de crear un documento nuevo. Las plantillas personales no se sincronizan automáticamente.
Carpeta compartida de Google Drive|Concede acceso en Google Drive y elige la carpeta en el selector de Android. Tarkastus Cloud requiere una suscripción Premium activa.
Compartir PDF|Sube el PDF terminado manualmente con la aplicación Google Drive. En Tarkastus, elige la carpeta y toca «Abrir carpeta PDF compartida». La aplicación no sube a la carpeta compartida los informes originales, las fotos, los ajustes ni las copias de seguridad.
Copias personales|En Ajustes, abre Copia local para guardar o restaurar un ZIP en el dispositivo. También está disponible en la versión gratuita. La copia directa a Google Drive requiere Premium. Elige una carpeta privada distinta de la carpeta compartida de la empresa. Para restaurar, seleccione el archivo y confirme. La restauración puede sustituir datos locales; cree antes una copia nueva. No comparta archivos personales.
Sin conexión|La versión gratuita necesita Internet y puede mostrar anuncios. Tras verificar Premium en línea, puedes trabajar sin conexión. Google Drive sigue necesitando Internet.
Eliminar informes|Elimine solo informes innecesarios. Puede quedar una copia en la nube. Gestione el acceso de empleados en Google Drive.
Preguntas frecuentes|Las firmas incluidas en un PDF compartido son visibles para los destinatarios. En el nuevo dispositivo, restaura tu copia privada ZIP y vuelve a seleccionar la carpeta compartida. Si no se abre, comprueba la conexión y los permisos de Google Drive.
Responsabilidad|La aplicación facilita la documentación, pero no sustituye el criterio profesional, las normas de construcción ni las instrucciones de fabricantes. El usuario responde de la exactitud de los datos.
Recomendaciones|Revise los PDF, bloquee el teléfono, no comparta contraseñas, haga copias periódicamente. Guarde las copias personales por separado y proteja los datos importantes antes de desinstalar.""",
        "it" to """Scopo|Tarkastus Cloud consente di creare, conservare e condividere verbali di ispezione edilizia.
Primo avvio e lingue|Scegli la lingua al primo avvio. La lingua predefinita è l’inglese. Sono disponibili ${AppLanguage.options.size} lingue. Il PDF usa per impostazione predefinita la lingua dell’app; la lingua si può scegliere separatamente in alto nel modulo. Il testo inserito non viene tradotto automaticamente.
Premium|Non serve un account Tarkastus. Abbonati a Premium o ripristina l’abbonamento su Google Play.
Sicurezza del dispositivo|Proteggi i rapporti locali attivando il blocco biometrico nelle impostazioni di un dispositivo compatibile.
Schermata principale|Tocca il pulsante per un nuovo rapporto e scegli il tipo, ad esempio un verbale di ispezione, un elenco dei difetti o un documento in forma libera. I rapporti salvati sono nella schermata principale. L’ingranaggio apre le impostazioni e il manuale.
Configurazione iniziale|Inserisci dati aziendali e del verificatore, contatti, logo, firma, intestazione, piè di pagina, clienti e cantieri. Importa logo e firma da file. I campi facoltativi vuoti sono omessi dal PDF. Ogni dipendente conserva le proprie impostazioni.
Clienti e cantieri|Salva clienti e cantieri ricorrenti. Seleziona il cantiere e modifica i dettagli, ad esempio il numero di appartamento.
Verbale di ispezione|Scegli la lingua del PDF in alto nel modulo. Indica cliente e luogo se necessario. Per ogni punto annota posizione, riscontro e intervento richiesto. Aggiungi foto, campi personalizzati, liste di controllo, misurazioni o dati di verifica successiva secondo necessità.
Foto|Scatta foto o scegli immagini dalla galleria. Verifica che corrispondano alle osservazioni. Elimina quelle inutili. Le immagini selezionate non vengono duplicate nella galleria. Puoi annotarle e classificarle come prima/dopo.
Planimetrie e contrassegni|Allega pagine selezionate dalla planimetria del sito o aggiungi una planimetria da file, galleria o fotocamera. Disegna sulla pagina allegata o usa contrassegni numerati per i riscontri.
PDF e archiviazione|Controlla l’anteprima del PDF prima di salvarlo. Seleziona 1, 2, 4, 6, 9 o 12 foto per pagina; le altre passano alle pagine successive. La qualità delle foto si imposta nelle impostazioni. Apri o condividi il PDF tramite Android. Dalla schermata principale puoi unire i rapporti salvati scelti in un PDF.
Modelli|Riutilizza dati già preparati. Controlla cantiere, date, lingua e risultati prima di creare un nuovo documento. I modelli personali non vengono sincronizzati automaticamente.
Cartella Google Drive condivisa|Concedi l’accesso in Google Drive e scegli la cartella nel selettore di Android. Tarkastus Cloud richiede un abbonamento Premium attivo.
Condivisione dei PDF|Carica il PDF definitivo manualmente nell’app Google Drive. In Tarkastus seleziona la cartella e tocca «Apri cartella PDF condivisa». L’app non carica rapporti originali, foto, impostazioni o backup nella cartella condivisa.
Backup personali|Nelle impostazioni, apri Backup locale per salvare o ripristinare un file ZIP sul dispositivo. La funzione è disponibile anche nella versione gratuita. Il backup diretto su Google Drive richiede Premium. Scegli una cartella privata distinta da quella condivisa dell’azienda. Per ripristinare, seleziona l’archivio e conferma. Il ripristino può sostituire i dati locali; crea prima un nuovo backup. Non condividere gli archivi personali.
Offline|La versione gratuita richiede Internet e può mostrare pubblicità. Dopo la verifica online di Premium puoi lavorare offline. Google Drive richiede ancora Internet.
Eliminazione rapporti|Elimina solo rapporti non più necessari. Una copia cloud può rimanere. Gestisci gli accessi dei dipendenti in Google Drive.
Domande frequenti|Le firme inserite in un PDF condiviso sono visibili ai destinatari. Su un nuovo dispositivo ripristina la copia ZIP privata e seleziona di nuovo la cartella condivisa. Se non si apre, verifica la connessione e l’accesso in Google Drive.
Responsabilità|L’app facilita la documentazione ma non sostituisce il giudizio professionale, le norme edilizie o le istruzioni dei produttori. L’utente è responsabile della correttezza dei dati.
Raccomandazioni|Controlla i PDF, blocca il telefono, non condividere password, crea backup regolarmente. Conserva separatamente gli archivi personali e salva i dati importanti prima di disinstallare.""",
        "de" to """Zweck|Tarkastus Cloud dient zum Erstellen, Speichern und Teilen von Prüfberichten im Bauwesen.
Erster Start und Sprachen|Wählen Sie beim ersten Start die Sprache. Englisch ist voreingestellt. Es stehen ${AppLanguage.options.size} Sprachen zur Verfügung. Standardmäßig verwendet das PDF die App-Sprache. Die PDF-Sprache lässt sich oben im Formular separat wählen. Eingetippter Text wird nicht automatisch übersetzt.
Premium|Ein Tarkastus-Konto ist nicht nötig. Schließe Premium in Google Play ab oder stelle dein Abo dort wieder her.
Gerätesicherheit|Schütze lokale Berichte mit der biometrischen Sperre in den Einstellungen eines unterstützten Geräts.
Startseite|Tippen Sie auf die Schaltfläche für einen neuen Bericht und wählen Sie einen Typ, etwa Prüfbericht, Mängelliste oder Freiformdokument. Gespeicherte Berichte finden Sie auf der Startseite. Das Zahnrad öffnet Einstellungen und Handbuch.
Ersteinrichtung|Erfassen Sie Firmen- und Prüferdaten, Kontakte, Logo, Unterschrift, Kopf- und Fußzeile, Auftraggeber und Objekte. Importieren Sie Logo und Unterschrift aus Dateien. Leere optionale Felder werden im PDF ausgelassen. Jeder Mitarbeiter behält eigene Einstellungen.
Auftraggeber und Objekte|Speichern Sie wiederkehrende Auftraggeber und Objekte. Wählen Sie das Objekt und passen Sie Details wie die Wohnungsnummer an.
Prüfbericht|Wählen Sie oben im Formular die PDF-Sprache. Geben Sie bei Bedarf Auftraggeber und Objekt an. Erfassen Sie je Punkt Ort, Feststellung und erforderliche Maßnahme. Ergänzen Sie bei Bedarf Fotos, eigene Felder, Checklisten, Messungen oder Angaben zur Nachprüfung.
Fotos|Nehmen Sie Fotos auf oder wählen Sie Bilder aus der Galerie. Prüfen Sie die Zuordnung zu den Feststellungen. Entfernen Sie unnötige Bilder. Ausgewählte Bilder werden in der Galerie nicht dupliziert. Fotos lassen sich markieren und als Vorher/Nachher einordnen.
Pläne und Markierungen|Fügen Sie ausgewählte Seiten eines Objektplans oder einen Plan aus Dateien, Galerie oder Kamera bei. Auf der beigefügten Seite können Sie zeichnen oder Feststellungen mit nummerierten Markierungen versehen.
PDF und Speicherung|Prüfen Sie die PDF-Vorschau vor dem Speichern. Wählen Sie 1, 2, 4, 6, 9 oder 12 Fotos je Seite; die übrigen folgen auf weiteren Seiten. Die Fotoqualität legen Sie in den Einstellungen fest. Öffnen oder teilen Sie das PDF über Android. Auf der Startseite können Sie ausgewählte gespeicherte Berichte zu einem PDF verbinden.
Vorlagen|Verwenden Sie vorbereitete Daten erneut. Prüfen Sie Objekt, Termine, Sprache und Ergebnisse vor dem Erstellen eines neuen Dokuments. Persönliche Vorlagen werden nicht automatisch synchronisiert.
Freigegebener Google-Drive-Ordner|Vergib den Zugriff in Google Drive und wähle den Ordner in der Android-Dateiauswahl. Tarkastus Cloud erfordert ein aktives Premium-Abo.
PDF-Freigabe|Lade fertige PDFs manuell in der Google-Drive-App hoch. Wähle den Ordner in Tarkastus und tippe auf „Gemeinsamen PDF-Ordner öffnen“. Die App lädt keine Originalberichte, Fotos, Einstellungen oder Sicherungen in den gemeinsamen Ordner hoch.
Persönliche Sicherungen|Öffnen Sie in den Einstellungen Lokale Sicherung, um eine ZIP-Datei auf dem Gerät zu speichern oder wiederherzustellen. Dies ist auch in der kostenlosen Version verfügbar. Die direkte Sicherung auf Google Drive erfordert Premium. Wählen Sie einen privaten Ordner außerhalb des freigegebenen Firmenordners. Wählen Sie zur Wiederherstellung das Archiv und bestätigen Sie. Die Wiederherstellung kann lokale Daten ersetzen; erstellen Sie vorher eine neue Sicherung. Teilen Sie persönliche Archive nicht.
Offline-Arbeit|Die kostenlose Version benötigt Internet und kann Werbung anzeigen. Nach der Online-Prüfung von Premium können Sie offline arbeiten. Google Drive benötigt weiterhin Internet.
Berichte löschen|Löschen Sie nur nicht mehr benötigte Berichte. Eine Cloud-Kopie kann bestehen bleiben. Verwalten Sie Mitarbeiterzugriffe in Google Drive.
Häufige Fragen|Unterschriften in einem freigegebenen PDF sind für die Empfänger sichtbar. Stellen Sie auf einem neuen Gerät die private ZIP-Sicherung wieder her und wählen Sie den freigegebenen Ordner erneut. Prüfen Sie Verbindung und Google-Drive-Zugriff, wenn sich der Ordner nicht öffnet.
Verantwortung|Die App unterstützt die Dokumentation, ersetzt aber weder fachliche Beurteilung noch Bauvorschriften oder Herstelleranweisungen. Der Nutzer ist für die Richtigkeit der Daten verantwortlich.
Empfehlungen|Prüfen Sie PDFs, sperren Sie das Telefon, teilen Sie keine Passwörter und sichern Sie regelmäßig. Bewahren Sie persönliche Archive getrennt auf und sichern Sie wichtige Daten vor der Deinstallation.""",
        "pl" to """Przeznaczenie|Tarkastus Cloud umożliwia tworzenie, przechowywanie i udostępnianie protokołów kontroli budowlanych.
Pierwsze uruchomienie i języki|Wybierz język przy pierwszym uruchomieniu. Domyślny jest angielski. Dostępnych jest ${AppLanguage.options.size} języków. Domyślnie PDF używa języka aplikacji. Język PDF można wybrać osobno u góry formularza. Wprowadzony tekst nie jest automatycznie tłumaczony.
Premium|Konto Tarkastus nie jest potrzebne. Kup lub przywróć subskrypcję Premium w Google Play.
Bezpieczeństwo urządzenia|Chroń lokalne raporty, włączając blokadę biometryczną w ustawieniach zgodnego urządzenia.
Ekran główny|Naciśnij przycisk nowego raportu i wybierz typ, np. protokół kontroli, listę usterek lub dokument o dowolnej formie. Zapisane raporty znajdziesz na ekranie głównym. Koło zębate otwiera ustawienia i instrukcję.
Konfiguracja początkowa|Wprowadź dane firmy i kontrolera, kontakty, logo, podpis, nagłówek, stopkę, klientów i obiekty. Wczytaj logo i podpis z plików. Puste pola opcjonalne są pomijane w PDF. Każdy pracownik zachowuje własne ustawienia.
Klienci i obiekty|Zapisz stałych klientów i obiekty. Wybierz obiekt i dostosuj szczegóły, np. numer mieszkania.
Protokół kontroli|Wybierz język PDF u góry formularza. W razie potrzeby wskaż klienta i obiekt. Dla każdej pozycji zapisz miejsce, ustalenie i wymagane działanie. W razie potrzeby dodaj zdjęcia, własne pola, listy kontrolne, pomiary lub dane ponownej kontroli.
Zdjęcia|Zrób zdjęcie lub wybierz obrazy z galerii. Sprawdź ich zgodność z uwagami. Usuń zbędne zdjęcia. Wybrane obrazy nie są powielane w galerii. Można dodawać adnotacje i klasyfikować zdjęcia jako przed/po.
Plany i oznaczenia|Dołącz wybrane strony planu obiektu lub dodaj plan z plików, galerii lub aparatu. Na dołączonej stronie możesz rysować lub umieszczać numerowane oznaczenia ustaleń.
PDF i przechowywanie|Przed zapisaniem sprawdź podgląd PDF. Wybierz 1, 2, 4, 6, 9 lub 12 zdjęć na stronę; pozostałe przechodzą na kolejne strony. Jakość zdjęć zmienisz w ustawieniach. Otwórz lub udostępnij PDF przez Androida. Na ekranie głównym można połączyć wybrane zapisane raporty w jeden PDF.
Szablony|Wykorzystuj ponownie przygotowane dane. Sprawdź obiekt, daty, język i wyniki przed utworzeniem dokumentu. Szablony osobiste nie są automatycznie synchronizowane.
Wspólny folder Dysku Google|Nadaj dostęp na Dysku Google i wybierz folder w selektorze plików Androida. Tarkastus Cloud wymaga aktywnej subskrypcji Premium.
Udostępnianie PDF|Prześlij gotowy PDF ręcznie w aplikacji Dysk Google. W Tarkastus wybierz folder i dotknij „Otwórz wspólny folder PDF”. Aplikacja nie wysyła do wspólnego folderu oryginalnych raportów, zdjęć, ustawień ani kopii zapasowych.
Osobiste kopie zapasowe|W ustawieniach otwórz Kopia lokalna, aby zapisać lub przywrócić plik ZIP na urządzeniu. Ta opcja jest dostępna również w wersji bezpłatnej. Bezpośrednie zapisywanie kopii na Dysku Google wymaga Premium. Wybierz folder prywatny, osobny od folderu firmowego. Aby przywrócić dane, wybierz archiwum i potwierdź. Przywracanie może zastąpić dane lokalne; wcześniej utwórz nową kopię. Nie udostępniaj osobistych archiwów.
Praca offline|Wersja bezpłatna wymaga internetu i może wyświetlać reklamy. Po sprawdzeniu Premium online można pracować offline. Dysk Google nadal wymaga internetu.
Usuwanie raportów|Usuwaj tylko zbędne raporty. Kopia w chmurze może pozostać. Zarządzaj dostępem pracowników na Dysku Google.
Częste pytania|Odbiorcy widzą podpisy umieszczone w udostępnionym PDF. Na nowym urządzeniu przywróć prywatny plik ZIP i wybierz ponownie wspólny folder. Jeśli się nie otwiera, sprawdź połączenie i uprawnienia na Dysku Google.
Odpowiedzialność|Aplikacja wspomaga dokumentację, ale nie zastępuje oceny specjalisty, przepisów budowlanych ani instrukcji producentów. Użytkownik odpowiada za poprawność danych.
Zalecenia|Sprawdzaj PDF, blokuj telefon, nie udostępniaj haseł, regularnie twórz kopie. Przechowuj osobiste archiwa oddzielnie i zabezpiecz ważne dane przed odinstalowaniem."""
    ) + CloudAdditionalGuideTexts.content
}
