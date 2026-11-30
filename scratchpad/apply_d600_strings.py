#!/usr/bin/env python3
# D-600/D-601/D-602 (plan pack-quality-tier.md): apply the three new/reworked strings to all 32
# locale files:
#   - d602_pack_base_label        NEW  (the packs-screen row's dezent base label)
#   - d601_imported_base_notice   NEW  (the fresh-install base-quality toast)
#   - d506_pack_base_notice       REWORKED (drops the outdated "only German is hand-curated" claim)
# Insertion point: directly after the d506 line. Straight apostrophes are escaped for aapt.
import re
from pathlib import Path

RES = Path(__file__).resolve().parent.parent / "app" / "src" / "main" / "res"

S = {
"en": dict(
  label="Basic",
  toast="Installed at base quality: this pack does not yet include all the latest correction improvements (the German pack does). Glitches usually come from the pack's data, not from the app - see the contribution guide in the project repository if you can help.",
  notice="Note: language packs grow in rounds - the German pack has been through the most of them. A pack that is still missing core correction improvements shows its base-quality label here, and the notice appears right after installing it. Missing words, wrong or unwanted corrections usually come from the pack's data, not from the app itself. If you know a language well, you can help improve its pack (see the contribution guide in the project repository)."),
"de": dict(
  label="Basis",
  toast="Mit Basis-Qualität installiert: Dieses Paket enthält die neuesten Korrektur-Verbesserungen (wie das deutsche) noch nicht vollständig. Unsicherheiten stammen meist aus den Paketdaten, nicht aus der App – siehe den Contribution Guide im Projekt-Repository, falls du helfen möchtest.",
  notice="Hinweis: Sprachpakete wachsen in Runden – das deutsche Paket hat die meisten davon hinter sich. Ein Paket, dem Kern-Verbesserungen der Korrektur noch fehlen, trägt hier sein Basis-Qualitäts-Label, und die Meldung erscheint direkt nach der Installation. Fehlende Wörter, falsche oder ungewollte Korrekturen stammen meist aus den Paketdaten, nicht aus der App selbst. Wenn du eine Sprache sicher beherrschst, kannst du helfen, ihr Paket zu verbessern (siehe den Contribution Guide im Projekt-Repository)."),
"az": dict(
  label="Əsas",
  toast="Əsas keyfiyyətlə quraşdırıldı: Bu paketdə ən son düzəliş təkmilləşdirmələri (alman paketindəki kimi) hələ tam deyil. Qüsurlar adətən paketin məlumatlarından gəlir, tətbiqdən yox - kömək edə bilirsinizsə, layihə deposundakı töhfə bələdçisinə baxın.",
  notice="Qeyd: dil paketləri mərhələlərlə böyüyür - alman paketi onların əksəriyyətini keçib. Düzəlişin əsas təkmilləşdirmələri hələ çatışmayan paket burada əsas keyfiyyət etiketini daşıyır və mesaj quraşdırmadan dərhal sonra görünür. Çatışmayan sözlər, yanlış və ya lazımsız düzəlişlər adətən paketin məlumatlarından gəlir, tətbiqin özündən yox. Bir dili yaxşı bilirsinizsə, onun paketini təkmilləşdirməyə kömək edə bilərsiniz (layihə deposundakı töhfə bələdçisinə baxın)."),
"bs": dict(
  label="Osnovno",
  toast="Instalirano s osnovnim kvalitetom: ovaj paket još ne sadrži sva najnovija poboljšanja ispravki (kao njemački). Nesavršenosti obično dolaze iz podataka paketa, a ne iz aplikacije - ako možete pomoći, pogledajte vodič za doprinos u repozitoriju projekta.",
  notice="Napomena: jezički paketi rastu u rundama - njemački paket prošao je kroz najviše njih. Paket kojem još nedostaju osnovna poboljšanja ispravki ovdje nosi oznaku osnovne kvalitete, a poruka se pojavljuje odmah nakon instalacije. Nedostajuće riječi, pogrešne ili nepotrebne ispravke obično dolaze iz podataka paketa, a ne iz same aplikacije. Ako dobro znate jezik, možete pomoći poboljšati njegov paket (vidi vodič za doprinos u repozitoriju projekta)."),
"cs": dict(
  label="Základ",
  toast="Nainstalováno v základní kvalitě: tento balíček ještě neobsahuje všechna nejnovější vylepšení oprav (jako ten německý). Nedokonalosti obvykle pocházejí z dat balíčku, nikoli z aplikace - pokud chcete pomoci, podívejte se do příručky pro přispěvatele v repozitáři projektu.",
  notice="Poznámka: jazykové balíčky rostou v kolech - německý balíček jich má za sebou nejvíce. Balíček, kterému ještě chybí základní vylepšení oprav, zde nese štítek základní kvality a upozornění se zobrazí hned po instalaci. Chybějící slova, nesprávné nebo nechtěné opravy obvykle pocházejí z dat balíčku, nikoli z aplikace samotné. Pokud jazyk dobře ovládáte, můžete pomoci jeho balíček vylepšit (viz příručka pro přispěvatele v repozitoriu projektu)."),
"da": dict(
  label="Basis",
  toast="Installeret i basiskvalitet: denne pakke indeholder endnu ikke alle de nyeste korrektionsforbedringer (som den tyske gør). Fejl kommer normalt fra pakkens data, ikke fra appen - se bidragsguiden i projektets repo, hvis du kan hjælpe.",
  notice="Bemærk: sprogpakker vokser i runder - den tyske pakke har været igennem de fleste af dem. En pakke, der stadig mangler kerneforbedringer af korrektionen, bærer sit basiskvalitetsmærke her, og beskeden vises lige efter installationen. Manglende ord, forkerte eller uønskede rettelser kommer normalt fra pakkens data, ikke fra selve appen. Hvis du kan et sprog godt, kan du hjælpe med at forbedre dets pakke (se bidragsguiden i projektets repo)."),
"el": dict(
  label="Βασικό",
  toast="Εγκαταστάθηκε με βασική ποιότητα: αυτό το πακέτο δεν περιλαμβάνει ακόμη όλες τις τελευταίες βελτιώσεις διόρθωσης (όπως το γερμανικό). Οι ατέλειες προέρχονται συνήθως από τα δεδομένα του πακέτου, όχι από την εφαρμογή - αν μπορείτε να βοηθήσετε, δείτε τον οδηγό συνεισφοράς στο αποθετήριο του έργου.",
  notice="Σημείωση: τα γλωσσικά πακέτα μεγαλώνουν σε γύρους - το γερμανικό πακέτο έχει περάσει από τους περισσότερους από αυτούς. Ένα πακέτο που εξακολουθεί να λείπουν βασικές βελτιώσεις διόρθωσης φέρει εδώ την ετικέτα βασικής ποιότητας, και η ειδοποίηση εμφανίζεται αμέσως μετά την εγκατάσταση. Λέξεις που λείπουν, λανθασμένες ή ανεπιθύμητες διορθώσεις προέρχονται συνήθως από τα δεδομένα του πακέτου, όχι από την ίδια την εφαρμογή. Αν γνωρίζετε καλά μια γλώσσα, μπορείτε να βοηθήσετε στη βελτίωση του πακέτου της (βλ. οδηγό συνεισφοράς στο αποθετήριο του έργου)."),
"es": dict(
  label="Básico",
  toast="Instalado con calidad básica: este paquete aún no incluye todas las últimas mejoras de corrección (como el alemán). Los fallos suelen venir de los datos del paquete, no de la app - consulta la guía de contribución en el repositorio del proyecto si puedes ayudar.",
  notice="Nota: los paquetes de idioma crecen por rondas - el paquete alemán es el que más rondas ha tenido. Un paquete al que aún le faltan mejoras básicas de corrección lleva aquí su etiqueta de calidad básica, y el aviso aparece justo después de instalarlo. Las palabras que faltan, las correcciones erróneas o no deseadas suelen venir de los datos del paquete, no de la propia aplicación. Si conoces bien un idioma, puedes ayudar a mejorar su paquete (ver la guía de contribución en el repositorio del proyecto)."),
"et": dict(
  label="Põhi",
  toast="Paigaldatud põhikvaliteedis: selles pakis poleut veel kõik viimased parandus täiustused (nagu saksa keeles). Puudused tulevad tavaliselt pakki andmetest, mitte rakendusest - kui saad aidata, vaata projekti hoidla kaastöö juhendit.",
  notice="Märkus: keelepaketid kasvavad voorudes - saksa paket on neist läbi teinud kõige rohkem. Pakil, kellel puuduvad veel paranduste põhitäiustused, on siin põhikvaliteedi silt ja teade ilmub kohe pärast paigaldamist. Puuduvad sõnad, valed või soovimatud parandused tulevad tavaliselt pakki andmetest, mitte rakendusest endast. Kui valdate keelt hästi, saate aidata selle paketti parandada (vaadake projekti hoidla kaastöö juhendit)."),
"fi": dict(
  label="Perus",
  toast="Asennettu perustasolla: tämä paketti ei sisä vielä kaikkia uusimpia korjausparannuksia (kuten saksalainen). Viat johtuvat yleensä paketin tiedoista, ei sovelluksesta - katso projektin varaston avustusopas, jos voit auttaa.",
  notice="Huomautus: kielipaketit kasvavat kierroksittain - saksalainen paketti on käynyt läpi eniten niistä. Paketti, jolta vielä puuttuvat korjauksen ydinparannukset, kantaa tässä perustason merkintää, ja ilmoitus näkyy heti asennuksen jälkeen. Puuttuvat sanat, väärät tai ei-toivotut korjaukset johtuvat yleensä paketin tiedoista, ei sovelluksesta itsestään. Jos osaat jonkin kielen hyvin, voit auttaa parantamaan sen pakettia (katso projektin varaston avustusopas)."),
"fr": dict(
  label="Basique",
  toast="Installé avec une qualité de base : ce paquet ne comprend pas encore toutes les dernières améliorations de correction (contrairement à l’allemand). Les anomalies viennent généralement des données du paquet, pas de l’application - voir le guide de contribution dans le dépôt du projet si vous pouvez aider.",
  notice="Remarque : les paquets de langue grandissent par rondes - le paquet allemand est celui qui en a connu le plus. Un paquet auquel manquent encore des améliorations essentielles de correction porte ici son étiquette de qualité de base, et l’avertissement apparaît juste après son installation. Les mots manquants, les corrections erronées ou indésirables proviennent généralement des données du paquet, et non de l’application elle-même. Si vous maîtrisez bien une langue, vous pouvez aider à améliorer son paquet (voir le guide de contribution dans le dépôt du projet)."),
"hr": dict(
  label="Osnovno",
  toast="Instalirano s osnovnom kvalitetom: ovaj paket još ne sadrži sva najnovija poboljšanja ispravki (kao njemački). Nesavršenosti obično dolaze iz podataka paketa, a ne iz aplikacije - ako možete pomoći, pogledajte vodič za doprinos u repozitoriju projekta.",
  notice="Napomena: jezični paketi rastu u krugovima - njemački paket prošao je kroz najviše njih. Paket kojem još nedostaju osnovna poboljšanja ispravki ovdje nosi oznaku osnovne kvalitete, a poruka se pojavljuje odmah nakon instalacije. Nedostajuće riječi, pogrešne ili nepotrebne ispravke obično dolaze iz podataka paketa, a ne iz same aplikacije. Ako dobro znate jezik, možete pomoći poboljšati njegov paket (vidi vodič za doprinos u repozitoriju projekta)."),
"hu": dict(
  label="Alap",
  toast="Alap minőségben telepítve: ez a csomag még nem tartalmazza a legújabb javítási fejlesztéseket (mint a német). A hibák általában a csomag adataiból származnak, nem az alkalmazásból - ha tudsz segíteni, lásd a projekttároló hozzájárulási útmutatóját.",
  notice="Megjegyzés: a nyelvi csomagok körökben nőnek - a német csomag járt közülük a legtöbbben. Az a csomag, amelynek még hiányoznak a javítás alapvető fejlesztései, itt az alap minőség címkéjét viseli, és az értesítés közvetlenül a telepítés után jelenik meg. A hiányzó szavak, a hibás vagy nem kívánt javítások általában a csomag adataiból származnak, nem magából az alkalmazásból. Ha jól ismersz egy nyelvet, segíthetsz a csomagja fejlesztésében (lásd a projekttároló hozzájárulási útmutatóját)."),
"id": dict(
  label="Dasar",
  toast="Terpasang dengan kualitas dasar: paket ini belum memuat semua penyempurnaan koreksi terbaru (seperti paket Jerman). Kekurangan biasanya berasal dari data paket, bukan dari aplikasi - lihat panduan kontribusi di repositori proyek jika Anda ingin membantu.",
  notice="Catatan: paket bahasa tumbuh dalam putaran - paket Jerman telah melewati paling banyak putaran. Paket yang masih kekurangan penyempurnaan koreksi inti memuat label kualitas dasar di sini, dan pemberitahuan muncul tepat setelah instalasi. Kata yang hilang, koreksi yang salah atau tidak diinginkan biasanya berasal dari data paket, bukan dari aplikasi itu sendiri. Jika Anda menguasai suatu bahasa dengan baik, Anda dapat membantu memperbaiki paketnya (lihat panduan kontribusi di repositori proyek)."),
"it": dict(
  label="Base",
  toast="Installato con qualità di base: questo pacchetto non include ancora tutti gli ultimi miglioramenti di correzione (come quello tedesco). Le imperfezioni di solito derivano dai dati del pacchetto, non dall’app - consulta la guida per i contributi nel repository del progetto se puoi aiutare.",
  notice="Nota: i pacchetti linguistici crescono per round - quello tedesco ne ha affrontati più di tutti. Un pacchetto a cui mancano ancora i miglioramenti essenziali delle correzioni porta qui la sua etichetta di qualità di base, e l’avviso appare subito dopo l’installazione. Le parole mancanti, le correzioni errate o indesiderate di solito derivano dai dati del pacchetto, non dall’app stessa. Se conosci bene una lingua, puoi contribuire a migliorarne il pacchetto (vedi la guida per i contributi nel repository del progetto)."),
"lt": dict(
  label="Pagrindas",
  toast="Įdiegta pagrindiniu lygiu: šiame pakete dar nėra visų naujausių taisymo patobulinimų (kaip vokiečių). Trūkumai paprastai kyla iš paketo duomenų, o ne iš programos - jei galite padėti, žiūrėkite projekto saugyklos talkininko vadovą.",
  notice="Pastaba: kalbų paketai auga ratų būdu - vokiečių paketas per juos praėjo daugiausiai. Paketas, kuriam dar trūksta pagrindinių taisymo patobulinimų, čia neša pagrindinio lygio žymę, o pranešimas pasirodo iškart po įdiegimo. Trūkstami žodžiai, netinkami ar nepageaujami pataisymai paprastai kyla iš paketo duomenų, o ne iš pačios programos. Jei gerai mokate kalbą, galite padėti tobulinti jos paketą (žr. projekto saugyklos talkininko vadovą)."),
"lv": dict(
  label="Pamats",
  toast="Instalēts pamata līmenī: šajā paketnē vēl nav visu jaunāko labojumu uzlabojumu (kā vācu). Nepilnības parasti nāk no pakotnes datiem, nevis no lietotnes - ja varat palīdzēt, skatiet projekta krātuves ieguldījumu ceļvedi.",
  notice="Piezīme: valodu pakotnes aug apļos - vācu pakotne ir izgājusi cauri visvairāk no tiem. Pakotne, kurai vēl trūkst labojumu pamatuzlabojumu, šeit nes savu pamata līmeņa etiķeti, un paziņojums parādās uzreiz pēc instalēšanas. Trūkstošie vārdi, kļūdainie vai nevēlamie labojumi parasti nāk no pakotnes datiem, nevis no pašas lietotnes. Ja labi pārvaldāt kādu valodu, varat palīdzēt uzlabot tās pakotni (skat. projekta krātuves ieguldījumu ceļvedi)."),
"ms": dict(
  label="Asas",
  toast="Dipasang dengan kualiti asas: pakej ini belum memuatkan semua penambahbaikan pembetulan terkini (seperti pakej Jerman). Masalah biasanya datang daripada data pakej, bukan daripada aplikasi - lihat panduan sumbangan dalam repositori projek jika anda boleh membantu.",
  notice="Nota: pakej bahasa berkembang secara pusingan - pakej Jerman telah melalui pusingan yang paling banyak. Pakej yang masih kekurangan penambahbaikan pembetulan teras memuatkan label kualiti asas di sini, dan notis muncul sejurus selepas pemasangan. Perkataan yang hilang, pembetulan yang salah atau tidak diingini biasanya datang daripada data pakej, bukan daripada aplikasi itu sendiri. Jika anda menguasai sesuatu bahasa dengan baik, anda boleh membantu memperbaiki pakejnya (lihat panduan sumbangan dalam repositori projek)."),
"nb": dict(
  label="Basis",
  toast="Installert i basiskvalitet: denne pakken inneholder ikke alle de nyeste korrigeringforbedringene ennå (som den tyske gjør). Feil kommer vanligvis fra pakkens data, ikke fra appen - se bidragsguiden i prosjektets kodebibliotek hvis du kan hjelpe.",
  notice="Merk: språkpakker vokser i runder - den tyske pakken har vært gjennom flest av dem. En pakke som fortsatt mangler kjerneforbedringer av korrigeringen bærer sitt basiskvalitetsmerke her, og meldingen vises rett etter installasjonen. Manglende ord, feil eller uønskede rettelser kommer vanligvis fra pakkens data, ikke fra selve appen. Hvis du kan et språk godt, kan du hjelpe til med å forbedre pakken (se bidragsguiden i prosjektets kodebibliotek)."),
"nl": dict(
  label="Basis",
  toast="Geïnstalleerd in basiskwaliteit: dit pakket bevat nog niet alle nieuwste verbeteringen van de correcties (zoals het Duitse). Gebreken komen meestal uit de pakketgegevens, niet uit de app - zie de bijdragegids in de projectrepository als je kunt helpen.",
  notice="Let op: taalpakketten groeien in rondes - het Duitse pakket heeft de meeste ervan achter de rug. Een pakket dat nog kernverbeteringen van de correcties mist, draagt hier zijn basiskwaliteitslabel, en de melding verschijnt direct na de installatie. Ontbrekende woorden, verkeerde of ongewenste correcties komen meestal uit de pakketgegevens, niet uit de app zelf. Als u een taal goed beheerst, kunt u helpen het bijbehorende pakket te verbeteren (zie de bijdragegids in de projectrepository)."),
"pl": dict(
  label="Podstawa",
  toast="Zainstalowano w jakości podstawowej: ten pakiet nie zawiera jeszcze wszystkich najnowszych ulepszeń korekty (jak niemiecki). Niedoskonałości zwykle pochodzą z danych pakietu, nie z aplikacji - jeśli możesz pomóc, zobacz przewodnik dla współtwórców w repozytorium projektu.",
  notice="Uwaga: pakiety językowe rosną w rundach - niemiecki pakiet przeszedł przez najwięcej z nich. Pakiet, któremu nadal brakuje podstawowych ulepszeń korekty, nosi tutaj etykietę jakości podstawowej, a komunikat pojawia się zaraz po instalacji. Brakujące słowa, błędne lub niechciane poprawki zwykle pochodzą z danych pakietu, nie z samej aplikacji. Jeśli dobrze znasz jakiś język, możesz pomóc ulepszyć jego pakiet (zobacz przewodnik dla współtwórców w repozytorium projektu)."),
"pt": dict(
  label="Básico",
  toast="Instalado com qualidade básica: este pacote ainda não inclui todas as melhorias de correção mais recentes (como o alemão). As falhas geralmente vêm dos dados do pacote, não da aplicação - veja o guia de contribuição no repositório do projeto se puder ajudar.",
  notice="Nota: os pacotes de idioma crescem por rondas - o pacote alemão é o que mais rondas teve. Um pacote ao qual ainda faltam melhorias essenciais de correção traz aqui a sua etiqueta de qualidade básica, e o aviso aparece logo após a instalação. As palavras em falta, as correções erradas ou indesejadas geralmente vêm dos dados do pacote, não da própria aplicação. Se conhece bem um idioma, pode ajudar a melhorar o seu pacote (veja o guia de contribuição no repositório do projeto)."),
"ro": dict(
  label="De bază",
  toast="Instalat cu calitate de bază: acest pachet nu include încă toate cele mai recente îmbunătățiri de corectare (ca cel german). Defectele provin de obicei din datele pachetului, nu din aplicație - vezi ghidul de contribuție în depozitul proiectului dacă poți ajuta.",
  notice="Notă: pachetele de limbă cresc în runde - pachetul german a trecut prin cele mai multe dintre ele. Un pachet căruia îi lipsesc încă îmbunătățirile esențiale ale corectării poartă aici eticheta sa de calitate de bază, iar notificarea apare imediat după instalare. Cuvintele lipsă, corecturile greșite sau nedorite provin de obicei din datele pachetului, nu din aplicația în sine. Dacă cunoști bine o limbă, poți ajuta la îmbunătățirea pachetului ei (vezi ghidul de contribuție în depozitul proiectului)."),
"ru": dict(
  label="База",
  toast="Установлено с базовым качеством: в этом пакете ещё нет всех последних улучшений исправлений (как в немецком). Недочёты обычно исходят из данных пакета, а не из самой программы - если можете помочь, см. руководство для участников в репозитории проекта.",
  notice="Примечание: языковые пакеты растут раундами - немецкий пакет прошёл через большинство из них. Пакет, которому ещё не хватает ключевых улучшений исправлений, носит здесь метку базового качества, и уведомление появляется сразу после установки. Отсутствующие слова, ошибочные или нежелательные исправления обычно исходят из данных пакета, а не из самой программы. Если вы хорошо знаете язык, вы можете помочь улучшить его пакет (см. руководство для участников в репозитории проекта)."),
"sk": dict(
  label="Základ",
  toast="Nainštalované v základnej kvalite: tento balík ešte neobsahuje všetky najnovšie vylepšenia opráv (ako nemecký). Nedokonalosti zvyčajne pochádzajú z dát balíka, nie z aplikácie - ak môžete pomôcť, pozrite príručku pre prispievateľov v repozitári projektu.",
  notice="Poznámka: jazykové balíky rastú v kolách - nemecký balík prešiel najviac z nich. Balík, ktorému ešte chýbajú základné vylepšenia opráv, tu nesie štítok základnej kvality a upozornenie sa zobrazí hneď po inštalácii. Chýbajúce slová, nesprávne alebo nechcené opravy zvyčajne pochádzajú z dát balíka, nie z samotnej aplikácie. Ak jazyk dobre ovládate, môžete pomôcť jeho balík vylepšiť (viac v príručke pre prispievateľov v repozitári projektu)."),
"sr": dict(
  label="Основа",
  toast="Инсталирано са основним квалитетом: овај пакет још не садржи сва најновија побољшања исправки (као немачки). Недостаци обично долазе из података пакета, а не из апликације - ако можете помоћи, видети водич за сараднике у репозиторијуму пројекта.",
  notice="Напомена: језички пакети расту у круговима - немачки пакет прошао је кроз највише њих. Пакет којем још недостају основна побољшања исправки овде носи ознаку основног квалитета, а порука се појављује одмах након инсталације. Недостајуће речи, погрешне или непотребне исправке обично долазе из података пакета, а не из саме апликације. Ако добро знате језик, можете помоћи да се његов пакет побољша (видети водич за сараднике у репозиторијуму пројекта)."),
"sv": dict(
  label="Bas",
  toast="Installerad i bas kvalitet: det här paketet innehåller ännu inte alla de senaste korrigeringförbättringarna (som det tyska gör). Brister kommer vanligtvis från paketets data, inte från appen - se bidragsguiden i projektets arkiv om du kan hjälpa till.",
  notice="Obs: språkpaket växer i omgångar - det tyska paketet har gått igenom flest av dem. Ett paket som fortfarande saknar kärnförbättringar av korrigeringen bär sin baskvalitetsmärkning här, och meddelandet visas direkt efter installationen. Saknade ord, felaktiga eller oönskade rättelser kommer vanligtvis från paketets data, inte från appen själv. Om du kan ett språk väl kan du hjälpa till att förbättra dess paket (se bidragsguiden i projektets arkiv)."),
"sw": dict(
  label="Msingi",
  toast="Imesakinishwa kwa ubora wa msingi: kifurushi hiki bado hakijani maboresho yote mapya ya marekebisho (kama kile cha Kijerumani). Makosa hutoka kwa kawaida kutoka kwenye data ya kifurushi, si kutoka kwenye programu - angalia mwongozo wa michango kwenye hazina ya mradi ukiwa unaweza kusaidia.",
  notice="Taarifa: vifurushi vya lugha vinaota kwa vite - kifurushi cha Kijerumani kimevipita vingi zaidi. Kifurushi ambacho bado kinakosa maboresho ya msingi ya marekebisho kibeba lebo yake ya ubora wa msingi hapa, na taarifa huonekana mara moja baada ya usakinishaji. Maneno yaliyokosekana, marekebisho yasiyo sahihi au yasiyotakiwa hutokana kwa kawaida na data ya kifurushi, si kutoka kwenye programu yenyewe. Ukiwa unaujua lugha vyema, unaweza kusaidia kuboresha kifurushi chake (angalia mwongozo wa michango kwenye hazina ya mradi)."),
"tl": dict(
  label="Pangunahin",
  toast="Na-install sa pangunahing kalidad: hindi pa lubos na kasama sa paketeng ito ang mga pinakabagong pagpapabuti ng pagwawasto (tulad ng Aleman). Ang mga depekto ay karaniwang nagmumula sa data ng pakete, hindi sa app - tingnan ang gabay sa pag-aambag sa repositoryo ng proyekto kung maaari kang tumulong.",
  notice="Paalala: ang mga pakete ng wika ay lumalago sa mga round - ang paketeng Aleman ang pinakamaraming nadaanan. Ang paketeng kulang pa sa mga pangunahing pagpapabuti ng pagwawasto ay may dala ditong label ng pangunahing kalidad, at ang abiso ay lumilitaw kaagad pagkatapos ng pag-install. Ang mga kulang na salita, maling o ayaw na pagwawasto ay karaniwang nagmumula sa data ng pakete, hindi mula sa app mismo. Kung bihasa kayo sa isang wika, maaari kayong tumulong pagbutihin ang pakete nito (tingnan ang gabay sa pag-aambag sa repositoryo ng proyekto)."),
"tr": dict(
  label="Temel",
  toast="Temel kalitede kuruldu: bu paket en son düzeltme iyileştirmelerinin (Almanca paketteki gibi) tamamını henüz içermiyor. Kusurlar genellikle paket verilerinden gelir, uygulamadan değil - yardımcı olabilirseniz proje deposundaki katkı kılavuzuna bakın.",
  notice="Not: dil paketleri turlarla büyür - Almanca paket en çok turu yaşamıştır. Düzeltmenin temel iyileştirmeleri hâlâ eksik olan bir paket burada temel kalite etiketini taşır ve mesaj kurulumdan hemen sonra görünür. Eksik kelimeler, yanlış veya istenmeyen düzeltmeler genellikle paket verilerinden gelir, uygulamanın kendisinden değil. Bir dili iyi biliyorsanız, paketini geliştirmeye yardımcı olabilirsiniz (proje deposundaki katkı kılavuzuna bakın)."),
"uk": dict(
  label="База",
  toast="Встановлено з базовою якістю: у цьому пакеті ще немає всіх останніх покращень виправлень (як у німецькому). Недоліки зазвичай походять із даних пакета, а не з самої програми - якщо можете допомогти, дивіться посібник учасника у репозиторії проєкту.",
  notice="Примітка: мовні пакети зростають раундами - німецький пакет пройшов через більшість із них. Пакет, якому ще бракує ключових покращень виправлень, носить тут позначку базової якості, і повідомлення з'являється одразу після встановлення. Відсутні слова, помилкові чи небажані виправлення зазвичай походять із даних пакета, а не з самої програми. Якщо ви добре володієте мовою, ви можете допомогти покращити її пакет (дивіться посібник учасника у репозиторії проєкту)."),
"uz": dict(
  label="Asos",
  toast="Asos sifatda o‘rnatildi: bu paketda eng so‘nggi tuzatish yaxshilanishlari (nemis paketidagi kabi) hali to‘liq emas. Kamchiliklar odatda paket ma’lumotlaridan keladi, ilovadan emas - yordam bera olsangiz, loyiha omboridagi hissa qo‘shuvchilar qo‘llanmasiga qarang.",
  notice="Eslatma: til paketlari bosqichlarda o‘sadi - nemis paketi ularning ko‘pini bosib o‘tdi. Tuzatishning asosiy yaxshilanishlari hali yetishmayotgan paket bu yerda asos sifat belgisini olib yuradi va xabar o‘rnatilgandan keyin darhol ko‘rinadi. Yetishmayotgan so‘zlar, noto‘g‘ri yoki keraksiz tuzatishlar odatda paket ma’lumotlaridan keladi, ilovaning o‘zidan emas. Bir tilni yaxshi biladigan bo‘lsangiz, uning paketini yaxshilashga yordam bera olasiz (loyiha omboridagi hissa qo‘shuvchilar qo‘llanmasiga qarang)."),
}

def xml_escape(text: str) -> str:
    return text.replace("&", "&amp;").replace("'", "\\'")

def main():
    # The maintained Tagalog UI locale lives at `values-fil` (Android's modern Filipino code);
    # there is no values-tl folder.
    S["fil"] = S.pop("tl")
    changed, skipped, missing = 0, [], []
    for d in sorted(RES.glob("values*")):
        path = d / "strings.xml"
        if not path.exists():
            skipped.append(d.name)
            continue
        code = "en" if d.name == "values" else d.name.removeprefix("values-")
        entry = S.get(code)
        if entry is None:
            missing.append(code)
            continue
        path = d / "strings.xml"
        text = path.read_text(encoding="utf-8")
        if 'name="d601_imported_base_notice"' in text and 'name="d602_pack_base_label"' in text:
            continue  # already applied (idempotent re-run)
        m = re.search(r'^\s*<string name="d506_pack_base_notice">.*?</string>\s*$', text, re.M)
        if not m:
            missing.append(code + " (no d506 line)")
            continue
        new_line = (
            f'    <string name="d506_pack_base_notice">{xml_escape(entry["notice"])}</string>\n'
            f'    <string name="d602_pack_base_label">{xml_escape(entry["label"])}</string>\n'
            f'    <string name="d601_imported_base_notice">{xml_escape(entry["toast"])}</string>'
        )
        text = text[:m.start()] + new_line + text[m.end():]
        path.write_text(text, encoding="utf-8")
        changed += 1
    print(f"changed: {changed}, skipped(no strings.xml): {skipped}, problems: {missing}")

if __name__ == "__main__":
    main()
