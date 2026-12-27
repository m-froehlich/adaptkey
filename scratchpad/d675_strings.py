# -*- coding: utf-8 -*-
# D-675: append the diagnostics-incognito switch strings (title + summary) to all 32 locale files.
# Apostrophes are Android-XML-escaped (\'). CRLF endings (the files' convention).
import os

RES = r"D:\workspace-ai\adapt-key\app\src\main\res"

TITLES = {
    "values":    "Record incognito fields",
    "values-az": "İnkognito sahələrini yaz",
    "values-bs": "Snimaj incognito polja",
    "values-cs": "Zaznamenávat pole inkognito",
    "values-da": "Optag incognito-felter",
    "values-de": "Inkognito-Felder aufzeichnen",
    "values-el": "Καταγραφή πεδίων ανωνυμίας",
    "values-es": "Registrar campos incógnito",
    "values-et": "Salvesta privaatseid välju",
    "values-fi": "Tallenna incognito-kentät",
    "values-fil": "I-record ang mga incognito field",
    "values-fr": "Enregistrer les champs incognito",
    "values-hr": "Snimaj incognito polja",
    "values-hu": "Inkognitó mezők rögzítése",
    "values-id": "Rekam kolom incognito",
    "values-it": "Registra i campi incognito",
    "values-lt": "Įrašyti incognito laukus",
    "values-lv": "Ierakstīt incognito laukus",
    "values-ms": "Rakam medan incognito",
    "values-nb": "Ta opp inkognito-felt",
    "values-nl": "Incognitovelden opnemen",
    "values-pl": "Zapisuj pola incognito",
    "values-pt": "Gravar campos incógnito",
    "values-ro": "Înregistrează câmpurile incognito",
    "values-ru": "Записывать поля инкогнито",
    "values-sk": "Nahrávať polia inkognito",
    "values-sr": "Снимај поља инкогнито",
    "values-sv": "Spela in inkognito-fält",
    "values-sw": "Rekodi uga wa Uttambuzi",
    "values-tr": "Gizli alanları kaydet",
    "values-uk": "Записувати поля інкогніто",
    "values-uz": "Incognito maydonlarini yozib olish",
}

DESCS = {
    "values":    "While a field an app marks private - or your manual incognito mode - is focused, the log records nothing unless this is on. Only for debugging that mode; the log itself stays in memory, on-device, and covers only the last minute. Password fields are always excluded regardless.",
    "values-az": "Bir tətbiqin şəxsi olaraq işarələdiyi sahə fokusda olduqda - və ya əl ilə açdığınız inkognito rejimində - bu açıq olmadıqca jurnal heç nə yazmir. Yalnız həmin rejimi sazlamaq üçün; jurnal yaddaşda, cihazda qalır və yalnız son bir dəqiqəni əhatə edir. Parol sahələri nə olursa olsun həmişə istisna olunur.",
    "values-bs": "Dok je fokus na polju koje je aplikacija označila kao privatno - ili na vašem ručnom incognito režimu - dnevnik ništa ne snima dok ovo nije uključeno. Samo za otklanjanje grešaka tog režima; dnevnik ostaje u memoriji, na uređaju, i pokriva samo posljednju minutu. Polja lozinke ostaju uvijek isključena bez obzira na ovo.",
    "values-cs": "Dokud je aktivní pole, které aplikace označí jako soukromé - nebo váš ruční režim inkognito - záznam nezapisuje nic, dokud toto není zapnuto. Jen pro ladění toho režimu; záznam zůstává v paměti, na zařízení, a pokrývá jen poslední minutu. Pole hesel zůstávají nezávisle na tom vždy vyloučena.",
    "values-da": "Så længe et felt, som en app markerer som privat - eller din manuelle inkognito-tilstand - er i fokus, optager loggen ingenting, medmindre dette er slået til. Kun til fejlfinding i den tilstand; loggen forbliver i hukommelsen, på enheden, og dækker kun det seneste minut. Adgangskodefelter forbliver uanset dette altid udelukket.",
    "values-de": "Solange ein Feld fokussiert ist, das eine App als privat markiert hat - oder dein manueller Inkognito-Modus - zeichnet das Log nichts auf, außer dies ist eingeschaltet. Nur zum Debuggen dieses Modus; das Log bleibt im Arbeitsspeicher, auf dem Gerät, und umfasst nur die letzte Minute. Passwortfelder sind unabhängig davon immer ausgeschlossen.",
    "values-el": "Όσο ένα πεδίο που μια εφαρμογή σημειώνει ως ιδιωτικό - ή η χειροκίνητη λειτουργία ανωνυμίας σας - είναι σε εστία, το αρχείο καταγραφής δεν καταγράφει τίποτα εκτός αν είναι ενεργό. Μόνο για αποσφαλμάτωση εκείνης της λειτουργίας· το αρχείο παραμένει στη μνήμη, στη συσκευή, και καλύπτει μόνο το τελευταίο λεπτό. Τα πεδία κωδικού παραμένουν πάντα εκτός, ανεξάρτητα από αυτό.",
    "values-es": "Mientras un campo que una app marca como privado - o tu modo incógnito manual - tenga el foco, el registro no guarda nada salvo que esto esté activado. Solo para depurar ese modo; el registro permanece en memoria, en el dispositivo, y cubre solo el último minuto. Los campos de contraseña quedan excluidos siempre, con independencia de esto.",
    "values-et": "Kuni fookuses on väli, mille rakendus on märkinud privaatsena - või teie käsitsi lubatud inkognito režiim - kirjutab logi midagi ainult siis, kui see on sisse lülitatud. Ainult selle režiimi silumiseks; logi jääb mällu, seadmesse ja hõlmab ainult viimast minutit. Parooliväljad jäävad sellest olenemata alati välja.",
    "values-fi": "Niin kauan kuin kohdassa on kenttä, jonka sovellus merkitsee yksityiseksi - tai manuaalinen incognito-tilasi - loki ei tallenna mitään, ellei tämä ole päällä. Vain kyseisen tilan vianetsintään; loki pysyy muistissa, laitteella, ja kattaa vain viimeisimmän minuutin. Salasanakentät jätetään aina pois riippumatta tästä.",
    "values-fil": "Habang nakafokus ang isang field na minamarkahan ng app bilang pribado - o ang manual incognito mode mo - walang itinatala ang log maliban kung naka-on ito. Para lang sa pag-debug ng mode na iyon; ang log ay nananatili sa memorya, sa device, at sumasaklaw lang sa huling isang minuto. Ang mga password field ay palaging hindi kasama anuman ang mangyari.",
    "values-fr": "Tant qu\\'un champ qu\\'une app marque comme privé - ou votre mode incognito manuel - a le focus, le journal n\\'enregistre rien tant que ceci est désactivé. Uniquement pour déboguer ce mode ; le journal reste en mémoire, sur l\\'appareil, et ne couvre que la dernière minute. Les champs mot de passe restent toujours exclus, indépendamment de ceci.",
    "values-hr": "Dok je fokus na polju koje je aplikacija označila kao privatno - ili na vašem ručnom incognito načinu - dnevnik ništa ne snima dok ovo nije uključeno. Samo za otklanjanje pogrešaka tog načina; dnevnik ostaje u memoriji, na uređaju, i pokriva samo posljednju minutu. Polja lozinke ostaju uvijek isključena bez obzira na ovo.",
    "values-hu": "Amíg egy olyan mező van fókuszban, amelyet az alkalmazás privátnak jelölt - vagy a kézi inkognitó módja - ez nem aktív, a napló nem rögzít semmit. Csak az adott mód hibakereséséhez; a napló a memóriában, a készüléken marad, és csak az utolsó egy percet fedi le. A jelszómezők ettől függetlenül mindig ki vannak hagyva.",
    "values-id": "Selama kolom yang ditandai privat oleh aplikasi - atau mode incognito manual Anda - dalam fokus, log tidak mencatat apa pun kecuali ini aktif. Hanya untuk meng-debug mode tersebut; log tetap di memori, di perangkat, dan hanya mencakup satu menit terakhir. Kolom kata sandi selalu dikecualikan terlepas dari ini.",
    "values-it": "Finché è attivo un campo che un\\'app contrassegna come privato - o la tua modalità incognito manuale - il log non registra nulla a meno che questo non sia attivato. Solo per il debug di quella modalità; il log resta in memoria, sul dispositivo, e copre solo l\\'ultimo minuto. I campi password restano sempre esclusi a prescindere.",
    "values-lt": "Kol fokusas yra lauke, kurį programėlė pažymi kaip privatų - arba jūsų rankiniame incognito režime - žurnalas nieko neįrašo, nebent tai įjungta. Tik tam režimui derinti; žurnalas lieka atmintyje, įrenginyje ir apima tik paskutinę minutę. Slaptažodžio laukai nepriklausomai nuo to visada išimami.",
    "values-lv": "Kamēr fokusā ir lauks, ko lietotne atzīmē kā privātu - vai jūsu manuālais inkognito režīms - žurnāls neko neieraksta, ja vien šis nav ieslēgts. Tikai šī režīma atkļūdošanai; žurnāls paliek atmiņā, ierīcē, un aptver tikai pēdējo minūti. Paroles lauki neatkarīgi no tā vienmēr ir izņemti.",
    "values-ms": "Selagi medan yang ditandakan peribadi oleh aplikasi - atau mod incognito manual anda - berfokus, log tidak merakam apa-apa melainkan ini dihidupkan. Hanya untuk menyahpepijat mod tersebut; log kekal dalam memori, pada peranti, dan hanya meliputi satu minit terakhir. Medan kata laluan sentiasa dikecualikan tanpa mengira ini.",
    "values-nb": "Så lenge et felt en app merker som privat - eller din manuelle inkognito-modus - er i fokus, logger ingenting med mindre dette er på. Kun for feilsøking av den modusen; loggen forblir i minnet, på enheten, og dekker bare det siste minuttet. Passordfelt holdes uansett alltid utenfor.",
    "values-nl": "Zolang een veld dat een app als privé markeert - of je handmatige incognitomodus - focus heeft, legt het log niets vast tenzij dit aan staat. Alleen om die modus te debuggen; het log blijft in het geheugen, op het apparaat, en omvat alleen de laatste minuut. Wachtwoordvelden blijven onafhankelijk daarvan altijd uitgesloten.",
    "values-pl": "Dopóki fokusem jest pole oznaczone przez aplikację jako prywatne - lub twój ręczny tryb incognito - dziennik niczego nie zapisuje, chyba że to jest włączone. Tylko do debugowania tego trybu; dziennik pozostaje w pamięci, na urządzeniu i obejmuje tylko ostatnią minutę. Pola haseł niezależnie od tego są zawsze wykluczone.",
    "values-pt": "Enquanto um campo que uma app marca como privado - ou o seu modo incógnito manual - estiver em foco, o registo não guarda nada a menos que isto esteja ativado. Apenas para depurar esse modo; o registo permanece em memória, no dispositivo, e cobre apenas o último minuto. Os campos de palavra-passe ficam sempre excluídos, independentemente disto.",
    "values-ro": "Cât timp un câmp pe care o aplicație îl marchează ca privat - sau modul tău incognito manual - are focalizarea, jurnalul nu înregistrează nimic dacă acesta nu este activat. Doar pentru depanarea acelui mod; jurnalul rămâne în memorie, pe dispozitiv, și acoperă doar ultimul minut. Câmpurile de parolă rămân oricum întotdeauna excluse.",
    "values-ru": "Пока в фокусе поле, которое приложение помечает как приватное - или ваш ручной режим инкогнито - журнал ничего не записывает, если это не включено. Только для отладки того режима; журнал остаётся в памяти, на устройстве и охватывает только последнюю минуту. Поля паролей независимо от этого всегда исключены.",
    "values-sk": "Dokým je aktívne pole, ktoré aplikácia označí ako súkromné - alebo váš ručný režim inkognito - záznam nezapíše nič, dokým toto nie je zapnuté. Iba na ladenie toho režimu; záznam zostáva v pamäti, na zariadení, a pokrýva iba poslednú minútu. Polia hesiel nezávisle od toho zostávajú vždy vylúčené.",
    "values-sr": "Док је фокус на пољу које је апликација означила као приватно - или на вашем ручном инкогнито режиму - дневник не снима ништа док ово није укључено. Само за отклањање грешака тог режима; дневник остаје у меморији, на уређају, и покрива само последњи минут. Поља лозинке остају без обзора на ово увек искључена.",
    "values-sv": "Så länge ett fält som en app markerar som privat - eller din manuella inkognito-läge - har fokus, spelar loggen in ingenting om inte detta är på. Endast för felsökning av det läget; loggen förblir i minnet, på enheten, och täcker bara den senaste minuten. Lösenordsfält hålls oavsett detta alltid utanför.",
    "values-sw": "Wakati uga unaowekwa alama ya faragha na programu - au hali yako ya Uttambuzi ya mwongozo - uko kwenye mwelekeo, kumbakumbu haiweki chochote isipokuwa hii imewashwa. Kwa ajili ya kutatua hitilafu za hali hiyo tu; kumbakumbu inabaki kwenye kumbu, kwenye kifaa, na inashughulikia dakika ya mwisho tu. Uga wa maneno ya siri yanabaki nje kila wakati bila kujali hii.",
    "values-tr": "Bir uygulamanın özel olarak işaretlediği bir alan - veya manuel gizli modunuz - odaktayken, bu açık olmadıkça günlük hiçbir şey kaydetmez. Yalnızca o modda hata ayıklamak için; günlük bellekte, cihazda kalır ve yalnızca son bir dakikayı kapsar. Parola alanları buna bakılmaksızın her zaman hariç tutulur.",
    "values-uk": "Поки у фокусі поле, яке застосунок позначає як приватне - або ваш ручний режим інкогніто - журнал нічого не записує, якщо це не увімкнено. Тільки для налагодження того режиму; журнал залишається в пам'яті, на пристрої та охоплює лише останню хвилину. Поля паролів незалежно від цього завжди виключені.",
    "values-uz": "Ilova xususiy deb belgilagan maydon fokusda bo\\'lganda - yoki qo\\'lda yoqilgan incognito rejimingizda - bu yoqilmagan bo\\'lsa, jurnal hech narsa yozmaydi. Faqat shu rejimni sozlash uchun; jurnal xotirada, qurilmada qoladi va faqat oxirgi bir daqiqani qamrab oladi. Parol maydonlari bog\\'liq bo\\'lmagan holda har doim istisno qilinadi.",
}

for d in sorted(TITLES):
    path = os.path.join(RES, d, "strings.xml")
    with open(path, "rb") as f:
        data = f.read()
    if b"d_diag_incognito_logging_title" in data:
        print("ALREADY:", d)
        continue
    entry = (
        '    <string name="d_diag_incognito_logging_title">%s</string>\r\n'
        '    <string name="d_diag_incognito_logging_summary">%s</string>\r\n'
    ) % (TITLES[d], DESCS[d])
    idx = data.rfind(b"</resources>")
    head = data[:idx]
    stripped = head.rstrip(b"\r\n")
    data = stripped + b"\r\n" + entry.encode("utf-8") + data[idx:]
    with open(path, "wb") as f:
        f.write(data)
    print("OK:", d)

print("done")
