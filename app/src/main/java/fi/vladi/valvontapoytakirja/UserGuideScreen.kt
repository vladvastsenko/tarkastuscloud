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
        "ru" to """Назначение|Tarkastus Cloud предназначен для создания, хранения и обмена строительными протоколами осмотра.
Первый запуск и языки|При первом запуске выберите язык. По умолчанию выбран английский. Доступно ${AppLanguage.options.size} языков. PDF по умолчанию создаётся на языке приложения, но при составлении каждого отчёта язык можно изменить кнопкой вверху формы. Введённый вручную текст не переводится.
Premium|Аккаунт Tarkastus не нужен. Оформите или восстановите подписку Premium через Google Play.
Защита устройства|Чтобы защитить локальные отчёты, включите биометрическую блокировку в настройках на поддерживаемом устройстве.
Главный экран|Выберите «Протокол осмотра». Значок шестерёнки открывает настройки и синхронизацию. Названия разделов отображаются на выбранном языке.
Первоначальные настройки|Укажите данные компании и инспектора, контакты, логотип, подпись, верхний и нижний колонтитулы, постоянных заказчиков и объекты. Логотип и подпись можно загрузить из файлов. Пустые необязательные поля не выводятся в PDF. Каждый сотрудник использует собственные персональные настройки.
Заказчики и объекты|Сохраните постоянных заказчиков и объекты для повторного использования. При создании отчёта выберите объект и при необходимости измените «Уточнение объекта», например номер квартиры.

Протокол осмотра|Выберите язык PDF, заказчика и объект. Для каждого пункта укажите помещение или расположение, описание ситуации и необходимые действия. Добавьте фотографии и следующие пункты осмотра. Лишние дополнительные пункты можно удалить. Фотографии размещаются вместе с замечаниями, до четырёх на странице; не поместившиеся изображения переносятся. Пустые поля не включаются в PDF. Можно добавить неограниченное количество собственных полей и дать каждому своё название.
Фотографии|Используйте «Сделать фото» для камеры или «Выбрать фото» для галереи. Проверяйте соответствие изображений замечаниям и объекту. Ненужные фотографии можно удалить из отчёта. Выбранные из галереи снимки не дублируются в галерее.
PDF и хранение|Перед созданием PDF проверьте язык, данные и фотографии. Имя файла содержит тип отчёта и уточнение объекта, например tarkastuspoytakirja_B44.pdf. PDF сохраняются на устройстве, открываются стандартными программами и могут передаваться через Android. При синхронизации рабочие PDF доступны участникам общей папки.
Шаблоны|Шаблоны позволяют повторно использовать подготовленные данные отчёта. Перед созданием нового документа проверьте объект, даты, материалы, язык и результаты. Личные шаблоны не передаются автоматически через общую синхронизацию.
Общая папка Google Drive|Выдайте доступ в Google Drive и выберите папку в системном окне Android. Для работы с папкой в Tarkastus Cloud нужна активная подписка Premium.
Обмен PDF|Загрузите готовый PDF вручную через приложение Google Drive. В Tarkastus выберите папку и нажмите «Открыть общую папку PDF». Приложение не выгружает в общую папку исходные отчёты, фото, настройки и резервные копии.
Личные резервные копии|В настройках откройте «Локальная резервная копия», чтобы сохранить или восстановить ZIP на устройстве. Это доступно и в бесплатной версии. Прямое сохранение копии в Google Drive доступно с Premium: выбирайте отдельную личную папку, а не общую папку компании. Для восстановления выберите архив и подтвердите операцию. Восстановление может заменить текущие локальные данные; перед ним желательно создать свежую копию. Не храните личные архивы в общей папке.
Без интернета|Для работы в бесплатной версии необходимо подключение к интернету. Автономная работа доступна с подпиской Premium. С Premium можно работать на устройстве без интернета после проверки подписки онлайн. Для синхронизации с Google Drive интернет по-прежнему нужен.
Удаление отчётов|Используйте «Удалить» только после проверки необходимости документа. Удаление локального файла не обязательно удаляет облачную копию. Управляйте доступом сотрудников в Google Drive, а не удалением файлов.
Частые вопросы|Регистрация не нужна для локальной работы. Создание и редактирование отчётов бесплатны при подключении к интернету. Premium добавляет работу без интернета, обмен готовыми PDF через Google Drive и отключает рекламу. Язык PDF можно выбрать отдельно от интерфейса. Ручной текст не переводится. PDF открываются без приложения. Подпись, включённая в готовый общий PDF, видна его получателям. При смене телефона используйте личную резервную копию и заново выберите общую папку. Если синхронизация не работает, проверьте интернет и права доступа. При увольнении сотрудника владелец папки отзывает доступ.
Ответственность|Приложение помогает документировать работы, но не заменяет профессиональную оценку инспектора, строительные нормы или инструкции производителей. За достоверность сведений и результаты проверки отвечает пользователь.
Рекомендации|Проверяйте язык и данные PDF; блокируйте телефон; не передавайте пароли; регулярно создавайте личные резервные копии; храните архивы отдельно от общей папки; перед удалением приложения убедитесь, что нужные данные сохранены.""",
        "en" to """Purpose|Tarkastus Cloud creates, stores and shares construction inspection reports.
First launch and languages|Choose a language at first launch; English is the default. ${AppLanguage.options.size} languages are available. PDFs use the app language by default, but you can change the report language using the button at the top of each form. Text you type is not translated automatically.
Premium|No Tarkastus account is needed. Subscribe or restore your subscription through Google Play.
Device security|To protect local reports, enable the biometric lock in Settings on a supported device.
Home screen|Choose “Inspection report”. The gear icon opens settings and synchronization. Labels follow the selected language.
Initial setup|Enter company and inspector details, contact information, logo, signature, header, footer, regular customers and sites. Upload the logo and signature from files. Empty optional fields are omitted from PDFs. Each employee maintains their own personal settings.
Customers and sites|Save regular customers and sites to reuse them. Select a site when creating a report and edit the site detail, such as an apartment number, when needed.

Inspection report|Choose PDF language, customer and site. For each inspection item, enter room or location, description and required actions. Add photos and further items; extra items can be removed. Photos stay with their findings, up to four per page, and move to the next page when necessary. Empty fields are omitted from the PDF. You can add an unlimited number of custom fields and give each field its own name.
Photos|Use “Take photo” for the camera or “Choose photo” for the gallery. Check that photos match the site and findings. Remove unwanted photos from the report. Gallery photos are not duplicated in the gallery.
PDF and storage|Check language, details and photos before generating a PDF. The filename includes the report type and site detail, for example tarkastuspoytakirja_B44.pdf. PDFs are stored on the device, open in standard viewers and can be shared through Android. Synchronized work PDFs are accessible to members of the shared folder.
Templates|Templates reuse prepared report details. Check site, dates, materials, language and results before creating a new report. Personal templates are not shared automatically.
Shared Google Drive folder|Grant access in Google Drive, then choose the folder in the Android file picker. An active Premium subscription is required in Tarkastus Cloud.
PDF sharing|Upload the finished PDF manually in the Google Drive app. In Tarkastus, choose the folder and tap “Open shared PDF folder”. The app does not upload original reports, photos, settings or backups to the shared folder.
Private backups|In Settings, open Local backup to save or restore a ZIP on the device. This is available in the free version too. Direct backup to Google Drive requires Premium: choose a private folder separate from the shared company folder. To restore, select an archive and confirm. Restoring may replace current local data; create a fresh backup first. Never store private backups in the shared folder.
Offline use|The free version requires an internet connection to work. Offline work is available with Premium. With Premium you can keep working on this device offline after verifying your subscription online. Google Drive sync still needs internet.
Deleting reports|Use Delete only after checking that the document is no longer needed. Deleting a local file does not necessarily delete its cloud copy. Control employee access through Google Drive.
Frequently asked questions|Registration is optional for local work. You can create and edit reports for free while connected to the internet. PDF language can differ from the interface. Typed text is not translated. PDFs open without the app. A signature included in a shared PDF is visible to its recipients. When changing phones, restore a private backup and select the shared folder again. For sync problems check internet and permissions. Revoke a departing employee’s Drive access.
Responsibility|The app documents work but does not replace professional judgment, building regulations or manufacturers’ instructions. The user is responsible for the accuracy of entered information and findings.
Recommendations|Check PDF language and details; lock your phone; never share passwords; make regular private backups; keep backups outside the shared folder; save necessary data before uninstalling.""",
        "fi" to """Käyttötarkoitus|Tarkastus Cloudlla laaditaan, tallennetaan ja jaetaan rakennustöiden tarkastuspöytäkirjoja.
Ensimmäinen käynnistys ja kielet|Valitse käyttöliittymän kieli ensimmäisellä käynnistyskerralla. Oletus on englanti. Valittavissa on ${AppLanguage.options.size} kieltä. PDF käyttää oletuksena sovelluksen kieltä, mutta raportin kielen voi vaihtaa lomakkeen yläosan painikkeesta. Itse kirjoitettua tekstiä ei käännetä.
Premium|Tarkastus-tiliä ei tarvita. Tilaa Premium tai palauta tilaus Google Playssa.
Laitteen suojaus|Suojaa paikalliset raportit ottamalla biometrinen lukitus käyttöön asetuksissa tuetulla laitteella.
Aloitusnäyttö|Valitse tarkastuspöytäkirja. Hammasrataskuvake avaa asetukset ja synkronoinnin. Otsikot näkyvät valitulla kielellä.
Alkuasetukset|Täytä yrityksen ja tarkastajan tiedot, yhteystiedot, logo, allekirjoitus, ylä- ja alatunnisteet sekä vakioasiakkaat ja kohteet. Logon ja allekirjoituksen voi tuoda tiedostoista. Tyhjiä valinnaisia kenttiä ei tulosteta PDF:ään. Jokaisella työntekijällä on omat henkilökohtaiset asetukset.
Asiakkaat ja kohteet|Tallenna vakioasiakkaat ja kohteet myöhempää käyttöä varten. Valitse kohde raporttia tehdessä ja muuta tarvittaessa kohteen tarkennetta, esimerkiksi huoneiston numeroa.

Tarkastuspöytäkirja|Valitse PDF:n kieli, asiakas ja kohde. Kirjaa jokaiseen tarkastuskohtaan tila tai sijainti, tilanteen kuvaus ja tarvittavat toimenpiteet. Lisää kuvia ja uusia kohtia; ylimääräiset kohdat voi poistaa. Kuvat sijoitetaan havaintojen yhteyteen, enintään neljä sivulle; tarvittaessa ne siirtyvät seuraavalle sivulle. Tyhjiä kenttiä ei lisätä PDF-tiedostoon. Voit lisätä rajattomasti omia kenttiä ja nimetä jokaisen kentän itse.
Valokuvat|Ota kuva kameralla tai valitse kuva galleriasta. Tarkista kuvien liittyminen kohteeseen ja havaintoihin. Tarpeettomat kuvat voi poistaa raportista. Galleriasta valittuja kuvia ei tallenneta sinne uudelleen.
PDF ja tallennus|Tarkista kieli, tiedot ja kuvat ennen PDF:n luontia. Tiedostonimi sisältää raporttityypin ja kohteen tarkenteen, esimerkiksi tarkastuspoytakirja_B44.pdf. PDF tallentuu laitteeseen, avautuu tavallisilla lukijoilla ja on jaettavissa Androidin kautta. Synkronoidut PDF:t näkyvät yhteiskansion käyttäjille.
Mallipohjat|Mallipohjilla voi käyttää valmiita raporttitietoja uudelleen. Tarkista kohde, päivämäärät, materiaalit, kieli ja tulokset ennen uuden raportin luontia. Henkilökohtaisia mallipohjia ei synkronoida automaattisesti.
Jaettu Google Drive -kansio|Jaa käyttöoikeudet Google Drivessa ja valitse kansio Androidin tiedostovalitsimessa. Tarkastus Cloudissa tarvitaan voimassa oleva Premium-tilaus.
PDF-jako|Lataa valmis PDF itse Google Drive -sovelluksella. Valitse Tarkastuksessa kansio ja napauta ”Avaa yhteinen PDF-kansio”. Sovellus ei lataa yhteiseen kansioon alkuperäisiä raportteja, kuvia, asetuksia eikä varmuuskopioita.
Henkilökohtaiset varmuuskopiot|Avaa asetuksista Paikallinen varmuuskopio, kun haluat tallentaa tai palauttaa ZIP-tiedoston laitteella. Tämä onnistuu myös maksuttomassa versiossa. Suora varmuuskopiointi Google Driveen vaatii Premiumin. Valitse yksityinen kansio, joka ei ole yrityksen yhteiskansio. Palautuksessa valitse arkisto ja vahvista toiminto. Palautus voi korvata nykyiset paikalliset tiedot; tee ensin uusi varmuuskopio. Älä tallenna henkilökohtaisia varmuuskopioita yhteiskansioon.
Käyttö ilman verkkoa|Maksuton versio vaatii internetyhteyden. Työskentely ilman verkkoyhteyttä on mahdollista Premiumilla. Premiumilla voit työskennellä laitteella ilman verkkoa, kun tilaus on tarkistettu verkossa. Google Drive -synkronointi vaatii internetyhteyden.
Raporttien poistaminen|Poista raportti vasta, kun sitä ei enää tarvita. Paikallisen tiedoston poistaminen ei välttämättä poista pilvikopiota. Työntekijöiden käyttöoikeuksia hallitaan Google Drivessa.
Usein kysytyt kysymykset|Paikalliseen käyttöön ei tarvita rekisteröintiä. Raportteja voi luoda ja muokata maksutta verkkoyhteydellä. PDF:n kieli voi erota käyttöliittymän kielestä. Itse kirjoitettu teksti ei käänny. PDF:t avautuvat ilman sovellusta. Jaetussa PDF:ssä oleva allekirjoitus näkyy vastaanottajille. Puhelinta vaihtaessa palauta henkilökohtainen varmuuskopio ja valitse yhteiskansio uudelleen. Synkronointiongelmissa tarkista verkko ja oikeudet. Poista lähteneen työntekijän Drive-oikeudet.
Vastuu|Sovellus auttaa dokumentoinnissa, mutta ei korvaa ammattimaista arviointia, rakennusmääräyksiä tai materiaalivalmistajien ohjeita. Käyttäjä vastaa tietojen ja havaintojen oikeellisuudesta.
Suositukset|Tarkista PDF:n kieli ja tiedot, lukitse puhelin, älä jaa salasanoja, varmuuskopioi säännöllisesti, säilytä yksityiset varmuuskopiot erillään ja varmista tietojen tallennus ennen sovelluksen poistamista.""",
        "sv" to """Syfte|Tarkastus Cloud skapar, lagrar och delar besiktningsprotokoll för byggarbeten.
Första start och språk|Välj språk vid första starten; engelska är standard. Det finns ${AppLanguage.options.size} språk att välja mellan. PDF använder normalt appens språk, men rapportens språk kan ändras med knappen överst i formuläret. Egen text översätts inte automatiskt.
Premium|Inget Tarkastus-konto behövs. Teckna eller återställ Premium i Google Play.
Enhetens säkerhet|Skydda lokala rapporter genom att aktivera biometriskt lås i inställningarna på en enhet som stöds.
Startskärm|Välj besiktningsprotokoll. Kugghjulet öppnar inställningar och synkronisering. Alla rubriker visas på valt språk.
Grundinställningar|Ange företagets och inspektörens uppgifter, kontaktuppgifter, logotyp, underskrift, sidhuvud och sidfot samt återkommande kunder och objekt. Logotyp och underskrift kan importeras från filer. Tomma valfria fält utelämnas ur PDF. Varje medarbetare har egna personliga inställningar.
Kunder och objekt|Spara återkommande kunder och objekt. Välj objekt när rapporten skapas och ändra objektdetaljer vid behov, till exempel lägenhetsnummer.

Besiktningsprotokoll|Välj PDF-språk, kund och objekt. Ange rum eller plats, beskrivning och nödvändiga åtgärder för varje punkt. Lägg till foton och fler punkter; extra punkter kan tas bort. Foton visas med anmärkningarna, högst fyra per sida, och flyttas vid behov till nästa sida. Tomma fält tas inte med i PDF-filen. Du kan lägga till obegränsat antal egna fält och ge varje fält ett eget namn.
Fotografier|Ta ett foto med kameran eller välj från galleriet. Kontrollera att bilderna hör till rätt objekt och anmärkning. Ta bort onödiga foton ur rapporten. Galleri-bilder dupliceras inte i galleriet.
PDF och lagring|Kontrollera språk, uppgifter och bilder innan PDF skapas. Filnamnet innehåller rapporttyp och objektdetalj, till exempel tarkastuspoytakirja_B44.pdf. PDF sparas på enheten, öppnas med vanliga läsare och kan delas via Android. Synkroniserade PDF är tillgängliga för personer med åtkomst till den delade mappen.
Mallar|Mallar återanvänder förberedda rapportuppgifter. Kontrollera objekt, datum, material, språk och resultat. Personliga mallar synkroniseras inte automatiskt.
Delad Google Drive-mapp|Ge åtkomst i Google Drive och välj mappen med Androids filväljare. Tarkastus Cloud kräver en aktiv Premium-prenumeration.
PDF-delning|Ladda upp den färdiga PDF-filen manuellt i Google Drive-appen. Välj mappen i Tarkastus och tryck på ”Öppna gemensam PDF-mapp”. Appen laddar inte upp originalrapporter, foton, inställningar eller säkerhetskopior till den gemensamma mappen.
Privata säkerhetskopior|Öppna Lokal säkerhetskopia i inställningarna för att spara eller återställa en ZIP-fil på enheten. Det går även i gratisversionen. Direkt säkerhetskopiering till Google Drive kräver Premium. Välj en privat mapp skild från företagets delade mapp. Välj arkiv och bekräfta för återställning. Återställning kan ersätta lokala data; skapa en ny kopia först. Lägg aldrig privata kopior i den delade mappen.
Utan internet|Gratisversionen behöver internet för att fungera. Arbete offline ingår i Premium. Med Premium kan du arbeta offline på enheten efter att prenumerationen verifierats online. Google Drive-synkronisering kräver fortfarande internet.
Radera rapporter|Radera bara rapporter som inte längre behövs. Radering lokalt tar inte nödvändigtvis bort molnkopian. Hantera personalens åtkomst via Google Drive.
Vanliga frågor|Registrering behövs inte för lokalt arbete. Det är gratis att skapa och redigera rapporter med internetanslutning. PDF-språket kan skilja sig från appens språk. Egen text översätts inte. PDF öppnas utan appen. Underskrift i delad PDF syns för mottagarna. Vid telefonbyte: återställ privat säkerhetskopia och välj delad mapp igen. Kontrollera nätverk och rättigheter vid synkroniseringsproblem. Återkalla Drive-åtkomst när en anställd slutar.
Ansvar|Appen hjälper till med dokumentation men ersätter inte yrkesbedömning, byggregler eller tillverkarnas anvisningar. Användaren ansvarar för uppgifternas riktighet.
Rekommendationer|Kontrollera PDF-språk och uppgifter, lås telefonen, dela inte lösenord, säkerhetskopiera regelbundet, håll privata kopior separata och spara viktiga data före avinstallation.""",
        "nb" to """Formål|Tarkastus Cloud oppretter, lagrer og deler inspeksjonsrapporter for byggearbeid.
Første oppstart og språk|Velg språk ved første oppstart. Engelsk er standard. Du kan velge mellom ${AppLanguage.options.size} språk. PDF bruker appens språk som standard, men rapportens språk kan endres med knappen øverst i skjemaet. Tekst du skriver selv, oversettes ikke.
Premium|Du trenger ingen Tarkastus-konto. Abonner på Premium eller gjenopprett abonnementet i Google Play.
Enhetssikkerhet|Beskytt lokale rapporter ved å aktivere biometrisk lås i innstillingene på en støttet enhet.
Startskjerm|Velg inspeksjonsrapport. Tannhjulet åpner innstillinger og synkronisering. Navnene vises på valgt språk.
Førstegangsoppsett|Oppgi firma- og kontrolløropplysninger, kontaktinformasjon, logo, signatur, topptekst, bunntekst samt faste kunder og objekter. Logo og signatur kan importeres fra filer. Tomme valgfrie felt utelates fra PDF. Hver ansatt bruker egne personlige innstillinger.
Kunder og objekter|Lagre faste kunder og objekter for gjenbruk. Velg objekt når rapporten opprettes, og endre objektdetaljer ved behov, for eksempel leilighetsnummer.

Inspeksjonsrapport|Velg PDF-språk, kunde og objekt. Oppgi rom eller plassering, beskrivelse og nødvendige tiltak for hvert punkt. Legg til bilder og flere punkter; ekstra punkter kan slettes. Bilder vises med merknadene, inntil fire per side, og flyttes til neste side ved behov. Tomme felt tas ikke med i PDF-filen. Du kan legge til et ubegrenset antall egne felt og gi hvert felt et eget navn.
Bilder|Ta bilde med kameraet eller velg fra galleriet. Kontroller at bildene gjelder riktig objekt og funn. Fjern unødvendige bilder fra rapporten. Bilder fra galleriet dupliseres ikke der.
PDF og lagring|Kontroller språk, opplysninger og bilder før du oppretter PDF. Filnavnet inneholder rapporttype og objektdetalj, for eksempel tarkastuspoytakirja_B44.pdf. PDF lagres på enheten, åpnes i vanlige lesere og kan deles via Android. Synkroniserte PDF er tilgjengelige for brukere av fellesmappen.
Maler|Maler gjør det mulig å gjenbruke rapportopplysninger. Kontroller objekt, datoer, materialer, språk og resultater. Personlige maler synkroniseres ikke automatisk.
Delt Google Drive-mappe|Gi tilgang i Google Drive og velg mappen med Androids filvelger. Tarkastus Cloud krever et aktivt Premium-abonnement.
PDF-deling|Last opp den ferdige PDF-filen manuelt i Google Drive-appen. Velg mappen i Tarkastus og trykk på «Åpne felles PDF-mappe». Appen laster ikke opp originalrapporter, bilder, innstillinger eller sikkerhetskopier til fellesmappen.
Private sikkerhetskopier|Åpne Lokal sikkerhetskopi i innstillingene for å lagre eller gjenopprette en ZIP-fil på enheten. Dette er også tilgjengelig i gratisversjonen. Direkte sikkerhetskopiering til Google Drive krever Premium. Velg en privat mappe som er adskilt fra firmaets fellesmappe. Velg arkiv og bekreft for å gjenopprette. Gjenoppretting kan erstatte lokale data; lag en ny kopi først. Ikke lagre private kopier i fellesmappen.
Uten internett|Gratisversjonen krever internett for å fungere. Arbeid frakoblet er tilgjengelig med Premium. Med Premium kan du jobbe frakoblet på enheten etter at abonnementet er bekreftet på nett. Google Drive-synkronisering krever fortsatt internett.
Slette rapporter|Slett bare rapporter du ikke lenger trenger. Lokal sletting fjerner ikke nødvendigvis skykopien. Administrer ansattes tilgang via Google Drive.
Vanlige spørsmål|Registrering er valgfritt for lokalt arbeid. Det er gratis å opprette og redigere rapporter med internett. PDF-språket kan være forskjellig fra appens språk. Egen tekst oversettes ikke. PDF åpnes uten appen. Signatur i en delt PDF er synlig for mottakerne. Ved telefonbytte: gjenopprett privat kopi og velg fellesmappen igjen. Kontroller nett og tillatelser ved synkroniseringsfeil. Fjern Drive-tilgang når en ansatt slutter.
Ansvar|Appen dokumenterer arbeid, men erstatter ikke faglig vurdering, byggeforskrifter eller produsentens anvisninger. Brukeren er ansvarlig for riktige opplysninger og funn.
Anbefalinger|Kontroller PDF-språk og data, lås telefonen, ikke del passord, sikkerhetskopier jevnlig, hold private kopier atskilt og lagre viktige data før avinstallering.""",
        "da" to """Formål|Tarkastus Cloud opretter, gemmer og deler inspektionsrapporter for byggearbejde.
Første start og sprog|Vælg sprog ved første start. Engelsk er standard. Du kan vælge mellem ${AppLanguage.options.size} sprog. PDF bruger normalt appens sprog, men rapportens sprog kan ændres med knappen øverst i formularen. Din egen tekst oversættes ikke.
Premium|Du behøver ikke en Tarkastus-konto. Køb eller gendan Premium i Google Play.
Enhedssikkerhed|Beskyt lokale rapporter ved at aktivere biometrisk lås i indstillingerne på en understøttet enhed.
Startskærm|Vælg inspektionsrapport. Tandhjulet åbner indstillinger og synkronisering. Navnene vises på det valgte sprog.
Første opsætning|Angiv firma- og inspektøroplysninger, kontaktoplysninger, logo, underskrift, sidehoved, sidefod samt faste kunder og byggepladser. Logo og underskrift kan importeres fra filer. Tomme valgfrie felter udelades fra PDF. Hver medarbejder har egne personlige indstillinger.
Kunder og byggepladser|Gem faste kunder og byggepladser til genbrug. Vælg byggeplads ved oprettelse af en rapport, og ret detaljer som lejlighedsnummer efter behov.

Inspektionsrapport|Vælg PDF-sprog, kunde og byggeplads. Angiv rum eller placering, beskrivelse og nødvendige tiltag for hvert punkt. Tilføj fotos og flere punkter; ekstra punkter kan slettes. Fotos vises sammen med observationerne, op til fire pr. side, og flyttes til næste side efter behov. Tomme felter medtages ikke i PDF-filen. Du kan tilføje et ubegrænset antal egne felter og navngive hvert felt.
Fotos|Tag et foto med kameraet eller vælg et fra galleriet. Kontroller at billederne passer til byggeplads og observation. Fjern unødvendige billeder fra rapporten. Galleri-billeder duplikeres ikke i galleriet.
PDF og lagring|Kontroller sprog, oplysninger og billeder før oprettelse af PDF. Filnavnet indeholder rapporttype og byggepladsdetalje, fx tarkastuspoytakirja_B44.pdf. PDF gemmes på enheden, åbnes i almindelige læsere og kan deles via Android. Synkroniserede PDF er tilgængelige for brugere af den delte mappe.
Skabeloner|Skabeloner genbruger forberedte rapportoplysninger. Kontroller byggeplads, datoer, materialer, sprog og resultater. Personlige skabeloner synkroniseres ikke automatisk.
Delt Google Drive-mappe|Giv adgang i Google Drive, og vælg mappen i Androids filvælger. Tarkastus Cloud kræver et aktivt Premium-abonnement.
PDF-deling|Upload den færdige PDF manuelt i Google Drive-appen. Vælg mappen i Tarkastus, og tryk på ”Åbn fælles PDF-mappe”. Appen uploader ikke oprindelige rapporter, billeder, indstillinger eller sikkerhedskopier til fællesmappen.
Private sikkerhedskopier|Åbn Lokal sikkerhedskopi i indstillingerne for at gemme eller gendanne en ZIP-fil på enheden. Det er også muligt i gratisversionen. Direkte sikkerhedskopiering til Google Drive kræver Premium. Vælg en privat mappe adskilt fra firmaets delte mappe. Vælg arkiv og bekræft ved gendannelse. Gendannelse kan erstatte lokale data; lav en ny kopi først. Gem aldrig private kopier i den delte mappe.
Uden internet|Gratisversionen kræver internetforbindelse. Arbejde offline er muligt med Premium. Med Premium kan du arbejde offline på enheden efter kontrol af abonnementet online. Synkronisering med Google Drive kræver stadig internet.
Sletning af rapporter|Slet kun rapporter, der ikke længere skal bruges. Lokal sletning fjerner ikke nødvendigvis kopien i skyen. Administrer medarbejderadgang i Google Drive.
Ofte stillede spørgsmål|Registrering er valgfri ved lokalt arbejde. Rapporter kan oprettes og redigeres gratis med internetforbindelse. PDF-sproget kan afvige fra appens sprog. Din egen tekst oversættes ikke. PDF åbnes uden appen. En underskrift i en delt PDF kan ses af modtagerne. Logud bevarer lokale data. Ved telefonskift: gendan privat backup og vælg delt mappe igen. Kontroller internet og rettigheder ved synkroniseringsproblemer. Fjern Drive-adgang, når en medarbejder stopper.
Ansvar|Appen hjælper med dokumentation, men erstatter ikke faglig vurdering, bygningsregler eller producentens anvisninger. Brugeren har ansvaret for korrekte oplysninger og observationer.
Anbefalinger|Kontroller PDF-sprog og oplysninger, lås telefonen, del ikke adgangskoder, sikkerhedskopiér regelmæssigt, hold private kopier adskilt, og gem vigtige data før afinstallation.""",
        "et" to """Eesmärk|Tarkastus Cloud võimaldab koostada, salvestada ja jagada ehitustööde ülevaatusprotokolle.
Esmakäivitus ja keeled|Vali esmakäivitusel keel. Vaikimisi on inglise keel. Valida saab ${AppLanguage.options.size} keele vahel. PDF kasutab vaikimisi rakenduse keelt, kuid aruande keelt saab muuta vormi ülaosas. Kasutaja sisestatud teksti automaatselt ei tõlgita.
Premium|Tarkastuse kontot pole vaja. Telli Premium või taasta tellimus Google Plays.
Seadme turvalisus|Kohalike aruannete kaitseks lülita toetatud seadme seadetes sisse biomeetriline lukk.
Avaleht|Vali ülevaatusprotokoll. Hammasrattaikoon avab seaded ja sünkroonimise. Nimetused kuvatakse valitud keeles.
Esialgsed seaded|Sisesta ettevõtte ja kontrollija andmed, kontaktid, logo, allkiri, päis, jalus ning püsikliendid ja objektid. Logo ja allkirja saab failidest importida. Tühjad valikulised väljad jäetakse PDF-ist välja. Igal töötajal on isiklikud seaded.
Kliendid ja objektid|Salvesta püsikliendid ja objektid korduvaks kasutamiseks. Aruande koostamisel vali objekt ja muuda vajaduse korral täpsustust, näiteks korteri numbrit.

Ülevaatusprotokoll|Vali PDF-i keel, klient ja objekt. Sisesta iga punkti ruum või asukoht, olukorra kirjeldus ja vajalikud tegevused. Lisa fotosid ja punkte; üleliigsed punktid saab kustutada. Fotod paiknevad märkuste juures, kuni neli lehel, ning liiguvad vajaduse korral järgmisele lehele. Tühje välju PDF-i ei lisata. Saad lisada piiramatult oma välju ja anda igale väljale oma nime.
Fotod|Tee foto kaameraga või vali galeriist. Kontrolli, et pildid vastaksid objektile ja tähelepanekutele. Eemalda tarbetud fotod aruandest. Galeriist valitud pilte ei dubleerita galeriisse.
PDF ja salvestamine|Enne PDF-i loomist kontrolli keelt, andmeid ja pilte. Failinimi sisaldab aruande tüüpi ja objekti täpsustust, näiteks tarkastuspoytakirja_B44.pdf. PDF salvestatakse seadmesse, avaneb tavalise lugejaga ja seda saab Androidis jagada. Sünkroonitud PDF-id on jagatud kausta liikmetele kättesaadavad.
Mallid|Mallidega saab ettevalmistatud andmeid uuesti kasutada. Kontrolli objekti, kuupäevi, materjale, keelt ja tulemusi. Isiklikke malle automaatselt ei sünkroonita.
Jagatud Google Drive'i kaust|Jaga juurdepääsu Google Drive’is ja vali kaust Androidi failivalijas. Tarkastus Cloudis on vaja aktiivset Premiumi tellimust.
PDF-failide jagamine|Laadi valmis PDF käsitsi üles Google Drive’i rakenduses. Vali Tarkastuses kaust ja puuduta „Ava ühine PDF-kaust”. Rakendus ei laadi ühiskausta üles algaruandeid, fotosid, seadeid ega varukoopiaid.
Isiklikud varukoopiad|Seadetes ava Kohalik varukoopia, et salvestada või taastada seadmes ZIP-fail. See on saadaval ka tasuta versioonis. Otse Google Drive’i varundamiseks on vaja Premiumi. Vali ettevõtte jagatud kaustast eraldi isiklik kaust. Taastamiseks vali arhiiv ja kinnita toiming. Taastamine võib asendada kohalikud andmed; tee enne uus varukoopia. Ära salvesta isiklikke arhiive jagatud kausta.
Võrguühenduseta töö|Tasuta versioon vajab töötamiseks internetiühendust. Võrguühenduseta saab töötada Premiumiga. Pärast tellimuse kontrollimist võrgus saad Premiumiga seadmes võrguühenduseta töötada. Google Drive’i sünkroonimine vajab endiselt internetti.
Aruannete kustutamine|Kustuta ainult aruanded, mida enam vaja pole. Kohaliku faili kustutamine ei pruugi pilvekoopiat eemaldada. Töötajate õigusi halda Google Drive'is.
Korduma kippuvad küsimused|Kohalikuks tööks pole registreerumine vajalik. Aruandeid saab internetiühendusega tasuta luua ja muuta. PDF-i keel võib erineda rakenduse keelest. Sisestatud teksti ei tõlgita. PDF avaneb ilma rakenduseta. Jagatud PDF-is olev allkiri on saajatele nähtav. Telefoni vahetamisel taasta isiklik varukoopia ja vali jagatud kaust uuesti. Sünkroonimisprobleemide korral kontrolli internetti ja õigusi. Lahkunud töötajalt võta Drive'i ligipääs ära.
Vastutus|Rakendus aitab töid dokumenteerida, kuid ei asenda professionaalset hinnangut, ehitusnõudeid ega tootja juhiseid. Andmete ja tulemuste õigsuse eest vastutab kasutaja.
Soovitused|Kontrolli PDF-i keelt ja andmeid, lukusta telefon, ära jaga paroole, varunda regulaarselt, hoia isiklikud varukoopiad eraldi ning salvesta vajalikud andmed enne rakenduse eemaldamist.""",
        "lv" to """Mērķis|Tarkastus Cloud ļauj izveidot, glabāt un koplietot būvdarbu apskates protokolus.
Pirmā palaišana un valodas|Pirmajā palaišanas reizē izvēlieties valodu. Noklusējums ir angļu valoda. Pieejamas ${AppLanguage.options.size} valodas. PDF pēc noklusējuma izmanto lietotnes valodu, taču pārskata valodu var mainīt ar pogu veidlapas augšdaļā. Paša ievadītais teksts netiek automātiski tulkots.
Premium|Tarkastus konts nav vajadzīgs. Abonējiet vai atjaunojiet Premium pakalpojumā Google Play.
Ierīces drošība|Aizsargājiet vietējos pārskatus, saderīgas ierīces iestatījumos ieslēdzot biometrisko bloķēšanu.
Sākuma ekrāns|Izvēlieties apskates protokolu. Zobrata ikona atver iestatījumus un sinhronizāciju. Nosaukumi tiek rādīti izvēlētajā valodā.
Sākotnējie iestatījumi|Ievadiet uzņēmuma un inspektora datus, kontaktus, logotipu, parakstu, galveni, kājeni, pastāvīgos klientus un objektus. Logotipu un parakstu var importēt no failiem. Tukši neobligātie lauki netiek iekļauti PDF. Katram darbiniekam ir savi personīgie iestatījumi.
Klienti un objekti|Saglabājiet pastāvīgos klientus un objektus atkārtotai izmantošanai. Veidojot pārskatu, izvēlieties objektu un vajadzības gadījumā mainiet precizējumu, piemēram, dzīvokļa numuru.

Apskates protokols|Izvēlieties PDF valodu, klientu un objektu. Katram punktam ievadiet telpu vai atrašanās vietu, situācijas aprakstu un nepieciešamos pasākumus. Pievienojiet attēlus un punktus; liekos punktus var dzēst. Attēli tiek izvietoti pie piezīmēm, līdz četriem lapā, un vajadzības gadījumā pārcelti uz nākamo lapu. Tukšie lauki netiek iekļauti PDF failā. Varat pievienot neierobežotu skaitu pielāgotu lauku un katram piešķirt savu nosaukumu.
Fotogrāfijas|Uzņemiet attēlu ar kameru vai izvēlieties galerijā. Pārbaudiet, vai attēli atbilst objektam un novērojumiem. Nevajadzīgos attēlus var izņemt no pārskata. Galerijas attēli tajā netiek dublēti.
PDF un glabāšana|Pirms PDF izveides pārbaudiet valodu, datus un attēlus. Faila nosaukumā ir pārskata veids un objekta precizējums, piemēram, tarkastuspoytakirja_B44.pdf. PDF tiek glabāts ierīcē, atverams ar parastām programmām un koplietojams Android vidē. Sinhronizētie PDF ir pieejami koplietotās mapes dalībniekiem.
Veidnes|Veidnes ļauj atkārtoti izmantot sagatavotus pārskata datus. Pārbaudiet objektu, datumus, materiālus, valodu un rezultātus. Personīgās veidnes netiek automātiski sinhronizētas.
Koplietota Google Drive mape|Piešķiriet piekļuvi Google diskā un izvēlieties mapi Android failu atlasītājā. Tarkastus Cloud nepieciešams aktīvs Premium abonements.
PDF kopīgošana|Augšupielādējiet pabeigto PDF manuāli lietotnē Google Drive. Lietotnē Tarkastus izvēlieties mapi un pieskarieties “Atvērt kopīgo PDF mapi”. Lietotne kopīgajā mapē neaugšupielādē sākotnējos pārskatus, fotoattēlus, iestatījumus vai dublējumus.
Personīgās rezerves kopijas|Iestatījumos atveriet Lokālā rezerves kopija, lai ierīcē saglabātu vai atjaunotu ZIP failu. Tas ir pieejams arī bezmaksas versijā. Tiešai dublēšanai pakalpojumā Google Drive ir nepieciešams Premium. Izvēlieties privātu mapi ārpus uzņēmuma koplietotās mapes. Atjaunošanai izvēlieties arhīvu un apstipriniet. Atjaunošana var aizstāt vietējos datus; pirms tam izveidojiet jaunu kopiju. Neglabājiet privātus arhīvus koplietotajā mapē.
Bez interneta|Bezmaksas versijas darbībai nepieciešams internets. Darbs bezsaistē ir pieejams ar Premium. Ar Premium vari strādāt ierīcē bezsaistē pēc abonementa pārbaudes tiešsaistē. Google Drive sinhronizācijai joprojām vajadzīgs internets.
Pārskatu dzēšana|Dzēsiet tikai vairs nevajadzīgus pārskatus. Vietējā faila dzēšana ne vienmēr izdzēš mākoņa kopiju. Darbinieku piekļuvi pārvaldiet Google Drive.
Biežākie jautājumi|Vietējai lietošanai reģistrācija nav obligāta. Ar interneta savienojumu pārskatus var veidot un rediģēt bez maksas. PDF valoda var atšķirties no lietotnes valodas. Ievadītais teksts netiek tulkots. PDF atverams bez lietotnes. Paraksts koplietotā PDF ir redzams saņēmējiem. Mainot tālruni, atjaunojiet privātu kopiju un vēlreiz izvēlieties koplietoto mapi. Sinhronizācijas problēmu gadījumā pārbaudiet internetu un atļaujas. Aizejošam darbiniekam atsauciet Drive piekļuvi.
Atbildība|Lietotne palīdz dokumentēt darbus, bet neaizstāj profesionālu vērtējumu, būvnormatīvus vai ražotāju instrukcijas. Par datu un rezultātu pareizību atbild lietotājs.
Ieteikumi|Pārbaudiet PDF valodu un datus, bloķējiet tālruni, neizpaudiet paroles, regulāri veidojiet rezerves kopijas, glabājiet privātās kopijas atsevišķi un saglabājiet svarīgos datus pirms atinstalēšanas.""",
        "lt" to """Paskirtis|Tarkastus Cloud leidžia kurti, saugoti ir bendrinti statybos darbų apžiūros protokolus.
Pirmasis paleidimas ir kalbos|Pirmą kartą paleidę pasirinkite kalbą. Numatytoji yra anglų. Galite rinktis iš ${AppLanguage.options.size} kalbų. PDF pagal numatytuosius nustatymus naudoja programos kalbą, tačiau ataskaitos kalbą galima pakeisti mygtuku formos viršuje. Jūsų įvestas tekstas automatiškai neverčiamas.
Premium|„Tarkastus“ paskyros nereikia. Užsisakykite ar atkurkite „Premium“ per „Google Play“.
Įrenginio sauga|Apsaugokite vietines ataskaitas įjungdami biometrinį užraktą palaikomo įrenginio nustatymuose.
Pradžios ekranas|Pasirinkite apžiūros protokolą. Krumpliaračio piktograma atveria nustatymus ir sinchronizavimą. Pavadinimai rodomi pasirinkta kalba.
Pradiniai nustatymai|Įveskite įmonės ir inspektoriaus duomenis, kontaktus, logotipą, parašą, antraštę, poraštę, nuolatinius klientus ir objektus. Logotipą bei parašą galima importuoti iš failų. Tušti neprivalomi laukai PDF nerodomi. Kiekvienas darbuotojas turi savo asmeninius nustatymus.
Klientai ir objektai|Išsaugokite nuolatinius klientus ir objektus pakartotiniam naudojimui. Kurdami ataskaitą pasirinkite objektą ir prireikus patikslinkite, pavyzdžiui, buto numerį.

Apžiūros protokolas|Pasirinkite PDF kalbą, klientą ir objektą. Kiekvienam punktui nurodykite patalpą ar vietą, situacijos aprašymą ir reikalingus veiksmus. Pridėkite nuotraukas ir kitus punktus; nereikalingus papildomus punktus galima ištrinti. Nuotraukos pateikiamos su pastabomis, iki keturių puslapyje, ir prireikus perkeliamos į kitą puslapį. Tušti laukai į PDF neįtraukiami. Galite pridėti neribotą skaičių pasirinktinių laukų ir kiekvienam suteikti savo pavadinimą.
Nuotraukos|Fotografuokite kamera arba pasirinkite iš galerijos. Patikrinkite, ar nuotraukos atitinka objektą ir pastabas. Nereikalingas nuotraukas pašalinkite iš ataskaitos. Galerijos nuotraukos joje nedubliuojamos.
PDF ir saugojimas|Prieš kurdami PDF patikrinkite kalbą, duomenis ir nuotraukas. Failo pavadinime nurodomas ataskaitos tipas ir objekto patikslinimas, pvz., tarkastuspoytakirja_B44.pdf. PDF saugomi įrenginyje, atidaromi įprastomis programomis ir bendrinami per Android. Sinchronizuoti PDF prieinami bendro aplanko dalyviams.
Šablonai|Šablonai leidžia pakartotinai naudoti parengtus duomenis. Patikrinkite objektą, datas, medžiagas, kalbą ir rezultatus. Asmeniniai šablonai automatiškai nesinchronizuojami.
Bendras Google Drive aplankas|Suteikite prieigą „Google“ diske ir pasirinkite aplanką „Android“ failų rinkiklyje. „Tarkastus Cloud“ reikia aktyvios „Premium“ prenumeratos.
PDF bendrinimas|Baigtą PDF įkelkite rankiniu būdu naudodami „Google Drive“ programėlę. „Tarkastus“ pasirinkite aplanką ir bakstelėkite „Atidaryti bendrą PDF aplanką“. Programa neįkelia pradinių ataskaitų, nuotraukų, nuostatų ir kopijų į bendrą aplanką.
Asmeninės atsarginės kopijos|Nustatymuose atverkite Vietinė atsarginė kopija, kad įrenginyje išsaugotumėte arba atkurtumėte ZIP failą. Tai galima padaryti ir nemokamoje versijoje. Norint kopiją įrašyti tiesiai į „Google Drive“, reikia „Premium“. Pasirinkite asmeninį aplanką, atskirą nuo įmonės bendro aplanko. Atkūrimui pasirinkite archyvą ir patvirtinkite. Atkūrimas gali pakeisti vietinius duomenis; prieš tai sukurkite naują kopiją. Nelaikykite asmeninių archyvų bendrame aplanke.
Darbas be interneto|Nemokamai versijai reikalingas interneto ryšys. Dirbti neprisijungus galima su Premium. Su Premium galite dirbti įrenginyje neprisijungę, kai prenumerata patikrinta internetu. Google Drive sinchronizavimui vis dar reikia interneto.
Ataskaitų trynimas|Trinkite tik nebereikalingas ataskaitas. Ištrynus vietinį failą jo debesijos kopija gali likti. Darbuotojų prieigą valdykite Google Drive.
Dažniausi klausimai|Vietiniam darbui registracija nebūtina. Prisijungus prie interneto ataskaitas galima kurti ir redaguoti nemokamai. PDF kalba gali skirtis nuo programos kalbos. Įvestas tekstas neverčiamas. PDF atidaromi be programos. Bendrinamame PDF esantis parašas matomas gavėjams. Atsijungus vietiniai duomenys išlieka. Keičiant telefoną atkurkite asmeninę kopiją ir iš naujo pasirinkite bendrą aplanką. Jei sinchronizavimas neveikia, patikrinkite internetą ir teises. Išėjus darbuotojui atšaukite jo Drive prieigą.
Atsakomybė|Programa padeda dokumentuoti darbus, tačiau nepakeičia specialisto vertinimo, statybos reikalavimų ar gamintojų instrukcijų. Už duomenų ir rezultatų tikslumą atsako naudotojas.
Rekomendacijos|Patikrinkite PDF kalbą ir duomenis, užrakinkite telefoną, nesidalykite slaptažodžiais, reguliariai kurkite atsargines kopijas, laikykite asmenines kopijas atskirai ir prieš pašalindami programą išsaugokite svarbius duomenis.""",
        "fr" to """Objectif|Tarkastus Cloud permet de créer, conserver et partager des rapports de contrôle de construction.
Premier lancement et langues|Choisissez la langue au premier lancement. L’anglais est la langue par défaut. ${AppLanguage.options.size} langues sont disponibles. Le PDF utilise par défaut la langue de l’application ; sa langue peut être choisie séparément en haut du formulaire. Le texte saisi ne se traduit pas automatiquement.
Premium|Aucun compte Tarkastus n’est nécessaire. Souscrivez ou restaurez Premium dans Google Play.
Sécurité de l’appareil|Protégez les rapports locaux en activant le verrouillage biométrique dans les paramètres d’un appareil compatible.
Écran principal|Choisissez le rapport de contrôle. La roue dentée ouvre les paramètres et la synchronisation.
Configuration initiale|Renseignez les coordonnées de l’entreprise et du contrôleur, le logo, la signature, l’en-tête, le pied de page, les clients et les chantiers. Importez le logo et la signature depuis des fichiers. Les champs facultatifs vides sont omis du PDF. Chaque collaborateur conserve ses paramètres personnels.
Clients et chantiers|Enregistrez les clients et chantiers récurrents. Sélectionnez le chantier et adaptez ses détails, par exemple le numéro d’appartement.
Rapport de contrôle|Choisissez le type de rapport, la langue PDF, le client et le chantier. Indiquez le local, l’état constaté et les actions nécessaires pour chaque point. Ajoutez des photos et des points, supprimez ceux qui sont inutiles. Les photos restent associées aux observations, jusqu’à quatre par page. Ajoutez des champs personnalisés, des listes de contrôle, des mesures, des priorités, des responsables et des échéances si nécessaire. Les champs vides sont omis.
Photos|Prenez une photo ou choisissez des images dans la galerie. Vérifiez leur correspondance avec les observations. Supprimez les images inutiles. Les images sélectionnées ne sont pas dupliquées dans la galerie. Vous pouvez annoter les photos et les classer avant/après.
PDF et stockage|Vérifiez la langue, les données et les photos avant de créer le PDF. Le nom du fichier contient le type de rapport et les détails du chantier. Les PDF sont enregistrés sur l’appareil, lisibles avec un lecteur standard et partageables via Android. Les PDF synchronisés sont accessibles aux membres du dossier partagé.
Modèles|Réutilisez les données préparées. Vérifiez le chantier, les dates, la langue et les résultats avant de créer un nouveau document. Les modèles personnels ne sont pas automatiquement synchronisés.
Dossier Google Drive partagé|Accordez l’accès dans Google Drive puis sélectionnez le dossier dans le sélecteur Android. Tarkastus Cloud requiert un abonnement Premium actif.
Partage des PDF|Téléversez le PDF finalisé manuellement dans l’application Google Drive. Dans Tarkastus, choisissez le dossier et appuyez sur « Ouvrir le dossier PDF partagé ». L’application ne téléverse pas les rapports d’origine, les photos, les réglages ni les sauvegardes dans le dossier partagé.
Sauvegardes personnelles|Dans les réglages, ouvrez Sauvegarde locale pour enregistrer ou restaurer un ZIP sur l’appareil. Cette fonction est aussi disponible dans la version gratuite. La sauvegarde directe sur Google Drive nécessite Premium. Choisissez un dossier privé distinct du dossier partagé de l’entreprise. Pour restaurer, sélectionnez l’archive et confirmez. La restauration peut remplacer les données locales ; créez auparavant une nouvelle sauvegarde. Ne partagez pas vos archives personnelles.
Hors connexion|La version gratuite nécessite une connexion Internet. Le travail hors ligne est disponible avec Premium. Avec Premium, vous pouvez travailler hors ligne sur cet appareil après vérification de l’abonnement en ligne. La synchronisation Google Drive nécessite toujours Internet.
Suppression des rapports|Ne supprimez que les rapports inutiles. Une copie cloud peut subsister. Gérez les accès des collaborateurs dans Google Drive.
Questions fréquentes|Le travail local ne nécessite pas d’inscription. La langue PDF est indépendante de celle de l’application. Les PDF s’ouvrent sans l’application. La signature incluse est visible des destinataires. En changeant de téléphone, restaurez la sauvegarde personnelle et sélectionnez à nouveau le dossier partagé. En cas de problème de synchronisation, vérifiez Internet et les autorisations. Révoquez les accès des collaborateurs sortants.
Responsabilité|L’application facilite la documentation mais ne remplace pas le jugement professionnel, les normes de construction ni les instructions des fabricants. L’utilisateur est responsable de l’exactitude des données.
Recommandations|Vérifiez les PDF, verrouillez votre téléphone, ne partagez pas vos mots de passe, sauvegardez régulièrement. Conservez les archives personnelles séparément et sauvegardez les données importantes avant de désinstaller.""",
        "es" to """Finalidad|Tarkastus Cloud permite crear, guardar y compartir informes de inspección de construcción.
Primer inicio e idiomas|Elija el idioma al iniciar por primera vez. El inglés es el predeterminado. Hay ${AppLanguage.options.size} idiomas disponibles. El PDF utiliza por defecto el idioma de la aplicación; su idioma se puede elegir por separado en la parte superior del formulario. El texto introducido no se traduce automáticamente.
Premium|No hace falta una cuenta de Tarkastus. Contrata o restaura Premium en Google Play.
Seguridad del dispositivo|Protege los informes locales activando el bloqueo biométrico en los ajustes de un dispositivo compatible.
Pantalla principal|Elija el informe de inspección. El engranaje abre los ajustes y la sincronización.
Configuración inicial|Introduzca los datos de empresa e inspector, contactos, logotipo, firma, encabezado, pie de página, clientes y obras. Importe logotipo y firma desde archivos. Los campos opcionales vacíos se omiten del PDF. Cada empleado conserva sus ajustes personales.
Clientes y obras|Guarde clientes y obras habituales. Seleccione la obra y adapte sus detalles, por ejemplo el número de vivienda.
Informe de inspección|Elija el tipo de informe, idioma PDF, cliente y obra. Indique estancia, descripción y acciones necesarias para cada punto. Añada fotos y puntos; elimine los innecesarios. Las fotos permanecen con sus observaciones, hasta cuatro por página. Añada campos personalizados, listas de comprobación, mediciones, prioridades, responsables y plazos según sea necesario. Los campos vacíos se omiten.
Fotos|Tome fotos o elija imágenes de la galería. Compruebe que correspondan a las observaciones. Elimine las innecesarias. Las imágenes elegidas no se duplican en la galería. Puede anotarlas y clasificarlas como antes/después.
PDF y almacenamiento|Compruebe idioma, datos y fotos antes de crear el PDF. El nombre contiene el tipo de informe y los detalles de la obra. Los PDF se guardan en el dispositivo, se abren con lectores habituales y se comparten mediante Android. Los PDF sincronizados son accesibles a los miembros de la carpeta compartida.
Plantillas|Reutilice datos preparados. Revise obra, fechas, idioma y resultados antes de crear un documento nuevo. Las plantillas personales no se sincronizan automáticamente.
Carpeta compartida de Google Drive|Concede acceso en Google Drive y elige la carpeta en el selector de Android. Tarkastus Cloud requiere una suscripción Premium activa.
Compartir PDF|Sube el PDF terminado manualmente con la aplicación Google Drive. En Tarkastus, elige la carpeta y toca «Abrir carpeta PDF compartida». La aplicación no sube a la carpeta compartida los informes originales, las fotos, los ajustes ni las copias de seguridad.
Copias personales|En Ajustes, abre Copia local para guardar o restaurar un ZIP en el dispositivo. También está disponible en la versión gratuita. La copia directa a Google Drive requiere Premium. Elige una carpeta privada distinta de la carpeta compartida de la empresa. Para restaurar, seleccione el archivo y confirme. La restauración puede sustituir datos locales; cree antes una copia nueva. No comparta archivos personales.
Sin conexión|La versión gratuita requiere conexión a Internet. Con Premium puedes trabajar sin conexión. Con Premium puedes trabajar sin conexión en el dispositivo tras verificar la suscripción en línea. La sincronización con Google Drive sigue necesitando Internet.
Eliminar informes|Elimine solo informes innecesarios. Puede quedar una copia en la nube. Gestione el acceso de empleados en Google Drive.
Preguntas frecuentes|El trabajo local no requiere registro. El idioma PDF es independiente del idioma de la aplicación. Los PDF se abren sin la aplicación. La firma incluida es visible para los destinatarios. Al cambiar de teléfono, restaure la copia personal y vuelva a seleccionar la carpeta compartida. Si falla la sincronización, compruebe Internet y permisos. Revoque el acceso de empleados que se marchen.
Responsabilidad|La aplicación facilita la documentación, pero no sustituye el criterio profesional, las normas de construcción ni las instrucciones de fabricantes. El usuario responde de la exactitud de los datos.
Recomendaciones|Revise los PDF, bloquee el teléfono, no comparta contraseñas, haga copias periódicamente. Guarde las copias personales por separado y proteja los datos importantes antes de desinstalar.""",
        "it" to """Scopo|Tarkastus Cloud consente di creare, conservare e condividere verbali di ispezione edilizia.
Primo avvio e lingue|Scegli la lingua al primo avvio. La lingua predefinita è l’inglese. Sono disponibili ${AppLanguage.options.size} lingue. Il PDF usa per impostazione predefinita la lingua dell’app; la lingua si può scegliere separatamente in alto nel modulo. Il testo inserito non viene tradotto automaticamente.
Premium|Non serve un account Tarkastus. Abbonati a Premium o ripristina l’abbonamento su Google Play.
Sicurezza del dispositivo|Proteggi i rapporti locali attivando il blocco biometrico nelle impostazioni di un dispositivo compatibile.
Schermata principale|Scegli il verbale di ispezione. L’ingranaggio apre impostazioni e sincronizzazione.
Configurazione iniziale|Inserisci dati aziendali e del verificatore, contatti, logo, firma, intestazione, piè di pagina, clienti e cantieri. Importa logo e firma da file. I campi facoltativi vuoti sono omessi dal PDF. Ogni dipendente conserva le proprie impostazioni.
Clienti e cantieri|Salva clienti e cantieri ricorrenti. Seleziona il cantiere e modifica i dettagli, ad esempio il numero di appartamento.
Verbale di ispezione|Scegli tipo di rapporto, lingua PDF, cliente e cantiere. Per ogni punto indica locale, descrizione e azioni necessarie. Aggiungi foto e punti, eliminando quelli inutili. Le foto restano associate alle osservazioni, fino a quattro per pagina. Aggiungi campi personalizzati, liste di controllo, misure, priorità, responsabili e scadenze secondo necessità. I campi vuoti sono omessi.
Foto|Scatta foto o scegli immagini dalla galleria. Verifica che corrispondano alle osservazioni. Elimina quelle inutili. Le immagini selezionate non vengono duplicate nella galleria. Puoi annotarle e classificarle come prima/dopo.
PDF e archiviazione|Controlla lingua, dati e foto prima di creare il PDF. Il nome contiene tipo di rapporto e dettagli del cantiere. I PDF sono salvati sul dispositivo, leggibili con normali visualizzatori e condivisibili tramite Android. I PDF sincronizzati sono accessibili ai membri della cartella condivisa.
Modelli|Riutilizza dati già preparati. Controlla cantiere, date, lingua e risultati prima di creare un nuovo documento. I modelli personali non vengono sincronizzati automaticamente.
Cartella Google Drive condivisa|Concedi l’accesso in Google Drive e scegli la cartella nel selettore di Android. Tarkastus Cloud richiede un abbonamento Premium attivo.
Condivisione dei PDF|Carica il PDF definitivo manualmente nell’app Google Drive. In Tarkastus seleziona la cartella e tocca «Apri cartella PDF condivisa». L’app non carica rapporti originali, foto, impostazioni o backup nella cartella condivisa.
Backup personali|Nelle impostazioni, apri Backup locale per salvare o ripristinare un file ZIP sul dispositivo. La funzione è disponibile anche nella versione gratuita. Il backup diretto su Google Drive richiede Premium. Scegli una cartella privata distinta da quella condivisa dell’azienda. Per ripristinare, seleziona l’archivio e conferma. Il ripristino può sostituire i dati locali; crea prima un nuovo backup. Non condividere gli archivi personali.
Offline|La versione gratuita richiede una connessione Internet. È possibile lavorare offline con Premium. Con Premium puoi lavorare offline sul dispositivo dopo aver verificato online l’abbonamento. La sincronizzazione con Google Drive richiede ancora Internet.
Eliminazione rapporti|Elimina solo rapporti non più necessari. Una copia cloud può rimanere. Gestisci gli accessi dei dipendenti in Google Drive.
Domande frequenti|Il lavoro locale non richiede registrazione. La lingua PDF è indipendente da quella dell’app. I PDF si aprono senza l’app. La firma inclusa è visibile ai destinatari. Cambiando telefono, ripristina il backup personale e seleziona nuovamente la cartella condivisa. Se la sincronizzazione non funziona, controlla Internet e autorizzazioni. Revoca l’accesso ai dipendenti che lasciano l’azienda.
Responsabilità|L’app facilita la documentazione ma non sostituisce il giudizio professionale, le norme edilizie o le istruzioni dei produttori. L’utente è responsabile della correttezza dei dati.
Raccomandazioni|Controlla i PDF, blocca il telefono, non condividere password, crea backup regolarmente. Conserva separatamente gli archivi personali e salva i dati importanti prima di disinstallare.""",
        "de" to """Zweck|Tarkastus Cloud dient zum Erstellen, Speichern und Teilen von Prüfberichten im Bauwesen.
Erster Start und Sprachen|Wählen Sie beim ersten Start die Sprache. Englisch ist voreingestellt. Es stehen ${AppLanguage.options.size} Sprachen zur Verfügung. Standardmäßig verwendet das PDF die App-Sprache. Die PDF-Sprache lässt sich oben im Formular separat wählen. Eingetippter Text wird nicht automatisch übersetzt.
Premium|Ein Tarkastus-Konto ist nicht nötig. Schließe Premium in Google Play ab oder stelle dein Abo dort wieder her.
Gerätesicherheit|Schütze lokale Berichte mit der biometrischen Sperre in den Einstellungen eines unterstützten Geräts.
Startseite|Wählen Sie den Prüfbericht. Das Zahnrad öffnet Einstellungen und Synchronisierung.
Ersteinrichtung|Erfassen Sie Firmen- und Prüferdaten, Kontakte, Logo, Unterschrift, Kopf- und Fußzeile, Auftraggeber und Objekte. Importieren Sie Logo und Unterschrift aus Dateien. Leere optionale Felder werden im PDF ausgelassen. Jeder Mitarbeiter behält eigene Einstellungen.
Auftraggeber und Objekte|Speichern Sie wiederkehrende Auftraggeber und Objekte. Wählen Sie das Objekt und passen Sie Details wie die Wohnungsnummer an.
Prüfbericht|Wählen Sie Berichtsart, PDF-Sprache, Auftraggeber und Objekt. Erfassen Sie je Prüfpunkt Raum, Beschreibung und erforderliche Maßnahmen. Fügen Sie Fotos und Prüfpunkte hinzu und löschen Sie überflüssige. Fotos bleiben den Feststellungen zugeordnet, bis zu vier pro Seite. Ergänzen Sie eigene Felder, Checklisten, Messungen, Prioritäten, Verantwortliche und Fristen nach Bedarf. Leere Felder werden ausgelassen.
Fotos|Nehmen Sie Fotos auf oder wählen Sie Bilder aus der Galerie. Prüfen Sie die Zuordnung zu den Feststellungen. Entfernen Sie unnötige Bilder. Ausgewählte Bilder werden in der Galerie nicht dupliziert. Fotos lassen sich markieren und als Vorher/Nachher einordnen.
PDF und Speicherung|Prüfen Sie Sprache, Daten und Fotos vor der PDF-Erstellung. Der Dateiname enthält Berichtsart und Objektdetails. PDFs werden auf dem Gerät gespeichert, lassen sich mit üblichen PDF-Programmen öffnen und über Android teilen. Synchronisierte PDFs sind für Mitglieder des freigegebenen Ordners zugänglich.
Vorlagen|Verwenden Sie vorbereitete Daten erneut. Prüfen Sie Objekt, Termine, Sprache und Ergebnisse vor dem Erstellen eines neuen Dokuments. Persönliche Vorlagen werden nicht automatisch synchronisiert.
Freigegebener Google-Drive-Ordner|Vergib den Zugriff in Google Drive und wähle den Ordner in der Android-Dateiauswahl. Tarkastus Cloud erfordert ein aktives Premium-Abo.
PDF-Freigabe|Lade fertige PDFs manuell in der Google-Drive-App hoch. Wähle den Ordner in Tarkastus und tippe auf „Gemeinsamen PDF-Ordner öffnen“. Die App lädt keine Originalberichte, Fotos, Einstellungen oder Sicherungen in den gemeinsamen Ordner hoch.
Persönliche Sicherungen|Öffnen Sie in den Einstellungen Lokale Sicherung, um eine ZIP-Datei auf dem Gerät zu speichern oder wiederherzustellen. Dies ist auch in der kostenlosen Version verfügbar. Die direkte Sicherung auf Google Drive erfordert Premium. Wählen Sie einen privaten Ordner außerhalb des freigegebenen Firmenordners. Wählen Sie zur Wiederherstellung das Archiv und bestätigen Sie. Die Wiederherstellung kann lokale Daten ersetzen; erstellen Sie vorher eine neue Sicherung. Teilen Sie persönliche Archive nicht.
Offline-Arbeit|Die kostenlose Version benötigt eine Internetverbindung. Offline-Arbeiten ist mit Premium möglich. Mit Premium kannst du nach der Online-Prüfung deines Abos auf dem Gerät offline arbeiten. Die Synchronisierung mit Google Drive benötigt weiterhin Internet.
Berichte löschen|Löschen Sie nur nicht mehr benötigte Berichte. Eine Cloud-Kopie kann bestehen bleiben. Verwalten Sie Mitarbeiterzugriffe in Google Drive.
Häufige Fragen|Lokale Arbeit erfordert keine Registrierung. PDF- und App-Sprache sind unabhängig. PDFs lassen sich ohne App öffnen. Enthaltene Unterschriften sind für Empfänger sichtbar. Stellen Sie beim Telefonwechsel die persönliche Sicherung wieder her und wählen Sie den freigegebenen Ordner erneut. Prüfen Sie bei Synchronisierungsproblemen Internet und Berechtigungen. Entziehen Sie ausgeschiedenen Mitarbeitern den Zugriff.
Verantwortung|Die App unterstützt die Dokumentation, ersetzt aber weder fachliche Beurteilung noch Bauvorschriften oder Herstelleranweisungen. Der Nutzer ist für die Richtigkeit der Daten verantwortlich.
Empfehlungen|Prüfen Sie PDFs, sperren Sie das Telefon, teilen Sie keine Passwörter und sichern Sie regelmäßig. Bewahren Sie persönliche Archive getrennt auf und sichern Sie wichtige Daten vor der Deinstallation.""",
        "pl" to """Przeznaczenie|Tarkastus Cloud umożliwia tworzenie, przechowywanie i udostępnianie protokołów kontroli budowlanych.
Pierwsze uruchomienie i języki|Wybierz język przy pierwszym uruchomieniu. Domyślny jest angielski. Dostępnych jest ${AppLanguage.options.size} języków. Domyślnie PDF używa języka aplikacji. Język PDF można wybrać osobno u góry formularza. Wprowadzony tekst nie jest automatycznie tłumaczony.
Premium|Konto Tarkastus nie jest potrzebne. Kup lub przywróć subskrypcję Premium w Google Play.
Bezpieczeństwo urządzenia|Chroń lokalne raporty, włączając blokadę biometryczną w ustawieniach zgodnego urządzenia.
Ekran główny|Wybierz protokół kontroli. Ikona koła zębatego otwiera ustawienia i synchronizację.
Konfiguracja początkowa|Wprowadź dane firmy i kontrolera, kontakty, logo, podpis, nagłówek, stopkę, klientów i obiekty. Wczytaj logo i podpis z plików. Puste pola opcjonalne są pomijane w PDF. Każdy pracownik zachowuje własne ustawienia.
Klienci i obiekty|Zapisz stałych klientów i obiekty. Wybierz obiekt i dostosuj szczegóły, np. numer mieszkania.
Protokół kontroli|Wybierz typ raportu, język PDF, klienta i obiekt. Dla każdego punktu podaj pomieszczenie, opis i wymagane działania. Dodawaj zdjęcia i punkty, usuwaj zbędne. Zdjęcia pozostają przy uwagach, do czterech na stronę. Dodawaj własne pola, listy kontrolne, pomiary, priorytety, osoby odpowiedzialne i terminy według potrzeb. Puste pola są pomijane.
Zdjęcia|Zrób zdjęcie lub wybierz obrazy z galerii. Sprawdź ich zgodność z uwagami. Usuń zbędne zdjęcia. Wybrane obrazy nie są powielane w galerii. Można dodawać adnotacje i klasyfikować zdjęcia jako przed/po.
PDF i przechowywanie|Sprawdź język, dane i zdjęcia przed utworzeniem PDF. Nazwa pliku zawiera typ raportu i szczegóły obiektu. PDF są zapisywane na urządzeniu, otwierane w zwykłych czytnikach i udostępniane przez Androida. Zsynchronizowane PDF są dostępne dla użytkowników wspólnego folderu.
Szablony|Wykorzystuj ponownie przygotowane dane. Sprawdź obiekt, daty, język i wyniki przed utworzeniem dokumentu. Szablony osobiste nie są automatycznie synchronizowane.
Wspólny folder Dysku Google|Nadaj dostęp na Dysku Google i wybierz folder w selektorze plików Androida. Tarkastus Cloud wymaga aktywnej subskrypcji Premium.
Udostępnianie PDF|Prześlij gotowy PDF ręcznie w aplikacji Dysk Google. W Tarkastus wybierz folder i dotknij „Otwórz wspólny folder PDF”. Aplikacja nie wysyła do wspólnego folderu oryginalnych raportów, zdjęć, ustawień ani kopii zapasowych.
Osobiste kopie zapasowe|W ustawieniach otwórz Kopia lokalna, aby zapisać lub przywrócić plik ZIP na urządzeniu. Ta opcja jest dostępna również w wersji bezpłatnej. Bezpośrednie zapisywanie kopii na Dysku Google wymaga Premium. Wybierz folder prywatny, osobny od folderu firmowego. Aby przywrócić dane, wybierz archiwum i potwierdź. Przywracanie może zastąpić dane lokalne; wcześniej utwórz nową kopię. Nie udostępniaj osobistych archiwów.
Praca offline|Bezpłatna wersja wymaga połączenia z internetem. Praca offline jest dostępna w Premium. W Premium możesz pracować offline na urządzeniu po sprawdzeniu subskrypcji online. Synchronizacja z Dyskiem Google nadal wymaga internetu.
Usuwanie raportów|Usuwaj tylko zbędne raporty. Kopia w chmurze może pozostać. Zarządzaj dostępem pracowników na Dysku Google.
Częste pytania|Praca lokalna nie wymaga rejestracji. Język PDF jest niezależny od języka aplikacji. PDF otwierają się bez aplikacji. Podpis w PDF jest widoczny dla odbiorców. Przy zmianie telefonu przywróć osobistą kopię i ponownie wybierz wspólny folder. Przy problemach z synchronizacją sprawdź Internet i uprawnienia. Odbierz dostęp odchodzącym pracownikom.
Odpowiedzialność|Aplikacja wspomaga dokumentację, ale nie zastępuje oceny specjalisty, przepisów budowlanych ani instrukcji producentów. Użytkownik odpowiada za poprawność danych.
Zalecenia|Sprawdzaj PDF, blokuj telefon, nie udostępniaj haseł, regularnie twórz kopie. Przechowuj osobiste archiwa oddzielnie i zabezpiecz ważne dane przed odinstalowaniem."""
    ) + CloudAdditionalGuideTexts.content
}
