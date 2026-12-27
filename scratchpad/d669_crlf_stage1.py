# -*- coding: utf-8 -*-
# D-669 followup: restore the CRLF line endings the first strings scripts silently converted to LF.
# Rebuilds the two string-file states byte-accurately:
#   state 1 (code commit): baseline + the d669 content-description line        -> fixup of 9ecb4bc9
#   state 2 (docs commit): state 1 + the f50 title/desc pair (corrected text)  -> fixup of 08b3950a
import os, subprocess, sys

REPO = r"D:\workspace-ai\adapt-key"
RES = os.path.join(REPO, "app", "src", "main", "res")
BASE = "edb0b781"
DIRS = ["values","values-az","values-bs","values-cs","values-da","values-de","values-el","values-es",
        "values-et","values-fi","values-fil","values-fr","values-hr","values-hu","values-id","values-it",
        "values-lt","values-lv","values-ms","values-nb","values-nl","values-pl","values-pt","values-ro",
        "values-ru","values-sk","values-sr","values-sv","values-sw","values-tr","values-uk","values-uz"]

D669_LINE = '    <string name="d669_extra_row_incognito">%s</string>\r\n'

TITLES = {
    "values":"Incognito mode","values-az":"Inkognito rejimi","values-bs":"Incognito režim","values-cs":"Režim inkognito",
    "values-da":"Incognito-tilstand","values-de":"Inkognito-Modus","values-el":"Μυστική λειτουργία",
    "values-es":"Modo incógnito","values-et":"Privaatne režiim","values-fi":"Incognito-tila",
    "values-fil":"Mode na incognito","values-fr":"Mode incognito","values-hr":"Incognito način rada",
    "values-hu":"Inkognitó mód","values-id":"Mode Incognito","values-it":"Modalità incognito",
    "values-lt":"Incognito režimas","values-lv":"Incognito režīms","values-ms":"Mod Inkognito",
    "values-nb":"Inkognitomodus","values-nl":"Incognitomodus","values-pl":"Tryb incognito",
    "values-pt":"Modo incógnito","values-ro":"Mod incognito","values-ru":"Режим инкогнито",
    "values-sk":"Režim inkognito","values-sr":"Режим инкогнито","values-sv":"Inkognito-läge",
    "values-sw":"Hali ya Uttambuzi","values-tr":"Gizli mod","values-uk":"Режим інкогніто",
    "values-uz":"Incognito rejimi",
}

DESCS = {
    "values":    "In a field an app marks private - or one you mark yourself with the extra row\\'s incognito toggle - nothing new is learned and nothing personal is shown: suggestions come from the built-in dictionaries alone, your typing profile and learned key zones keep working as usual (only their learning pauses), and the offline mini-AI keeps working. Nothing personal goes in, nothing personal comes out.",
    "values-az": "Bir tətbiqin şəxsi olaraq işarələdiyi sahədə - və ya əlavə sətirdəki inkognito açarı ilə özünüz işarələdiyinizdə - heç nə yeni öyrənilmir və şəxsi heç nə göstərilmir: təkliflər yalnız daxil olan lüğətlərdən gəlir, yazma profiliniz və öyrənilmiş toxunma zonalarınız adi kimi işləyir (yalnız öyrənmə pasivləşir), oflayn mini-AI isə işləməyə davam edir. Şəxsi heç nə daxil olmur, şəxsi heç nə çıxmır.",
    "values-bs": "U polju koje aplikacija označi kao privatno - ili u onom koje sami označite incognito prekidačem u dodatnom redu - ništa novo se ne uči i ništa lično se ne prikazuje: prijedlozi dolaze samo iz ugrađenih rječnika, vaš profil kucanja i naučene zone rade kao i obično (pauzira samo njihovo učenje), dok ispravke iz rječnika i offline mini-AI nastavljaju raditi. Ništa lično ne ulazi, ništa lično ne izlazi.",
    "values-cs": "V poli, které aplikace označí jako soukromé - nebo v tom, které si sami označíte přepínačem inkognito v přídavném řádku - se nic nového neučí a nic osobního se nezobrazuje: návrhy přicházejí pouze z vestavěných slovníků, váš profil psaní a naučené zóny fungují jako obvykle (pauzuje jen jejich učení), zatímco opravy ze slovníku i offline mini-AI dál fungují. Nic osobního nevstoupí, nic osobního nevyjde.",
    "values-da": "I et felt, som en app markerer som privat - eller et du selv markerer med inkognito-kontakten i ekstra-rækken - læres der ikke nyt, og intet personligt vises: forslag kommer udelukkende fra de indbyggede ordbøger, din skriveprofil og de lærte taster fungerer som sædvanlig (kun deres indlæring sættes på pause), mens ordbogskorrekturer og den offline mini-AI fortsætter med at virke. Intet personligt går ind, intet personligt kommer ud.",
    "values-de": "In einem Feld, das eine App als privat markiert - oder das du selbst über den Inkognito-Umschalter in der Extra-Reihe markierst - wird nichts Neues gelernt und nichts Persönliches gezeigt: Vorschläge kommen nur aus den mitgelieferten Wörterbüchern, dein Tipp-Profil und die gelernten Tastenzonen wirken wie gewohnt (nur ihr Lernen pausiert), und die Offline-Mini-KI arbeitet weiter. Nichts Persönliches geht rein, nichts Persönliches kommt raus.",
    "values-el": "Σε ένα πεδίο που μια εφαρμογή σημειώνει ως ιδιωτικό - ή σε ένα που σημειώνετε μόνοι σας με τον διακόπτη ανωνυμίας στην επιπλέον σειρά - δεν μαθαίνεται τίποτα νέο και δεν εμφανίζεται τίποτα προσωπικό: οι προτάσεις προέρχονται μόνο από τα ενσωματωμένα λεξικά, το προφίλ πληκτρολόγησης και οι μαθημένες ζώνες λειτουργούν όπως συνήθως (παύει μόνο η εκμάθησή τους), ενώ οι διορθώσεις λεξικού και το offline mini-AI συνεχίζουν να λειτουργούν. Τίποτα προσωπικό δεν μπαίνει, τίποτα προσωπικό δεν βγαίνει.",
    "values-es": "En un campo que una app marca como privado - o uno que tú marcas con el interruptor de incógnito de la fila extra - no se aprende nada nuevo y no se muestra nada personal: las sugerencias vienen solo de los diccionarios incluidos, tu perfil de escritura y las zonas aprendidas funcionan como siempre (solo se pausa su aprendizaje), mientras las correcciones del diccionario y la mini-IA sin conexión siguen funcionando. Nada personal entra, nada personal sale.",
    "values-et": "Väljal, mille rakendus märgib privaatsena - või mis märgid ise lisarea inkognito lülitiga - ei õpetata midagi uut ega näidata midagi isiklikku: soovitused tulevainult kaasasolevatest sõnaraamatutest, sinu kirjutamisprofiil ja õpitud tsoonid töötavad nagu tavaliselt (peatub ainult nende õppimine), samas kui sõnaraamatu parandused ja võrguühenduseta mini-AI töötavad edasi. Isiklikku ei satu sisse, isiklikku ei tule välja.",
    "values-fi": "Kentässä, jonka sovellus merkitsee yksityiseksi - tai jonka merkitset itse lisärivin incognito-kytkimellä - mitään uutta ei opita eikä mitään henkilökohtaista näytetä: ehdotukset tulevat vain mukana tulevista sanakirjoista, kirjoitusprofiilisi ja opitut alueet toimivat tavalliseen tapaan (vain niiden oppiminen pysähtyy), kun taas sanakirjakorjaukset ja offline-miniäly jatkavat toimintaan. Mitään henkilökohtaista ei mene sisään, mitään henkilökohtaista ei tule ulos.",
    "values-fil": "Sa field na minamarkahan ng app bilang pribado - o sa markahan mo mismo gamit ang incognito switch sa extra row - walang bagong natutunan at walang personal na ipinapakita: ang mga suhestiyon ay galing lang sa mga kasamang diksyunaryo, ang iyong typing profile at mga natutunang zone ay gumagana gaya ng dati (ang pagkatuto lamang ang humihinto), habang ang mga pagwawasto mula sa diksyunaryo at ang offline mini-AI ay nagpapatuloy. Walang personal na pumapasok, walang personal na lumalabas.",
    "values-fr": "Dans un champ qu\\'une app marque comme privé - ou dans celui que vous marquez vous-même avec le bouton incognito de la rangée supplémentaire - rien de nouveau n\\'est appris et rien de personnel n\\'est affiché : les suggestions viennent uniquement des dictionnaires intégrés, votre profil de frappe et les zones apprises fonctionnent comme d\\'habitude (seul leur apprentissage est suspendu), tandis que les corrections du dictionnaire et la mini-IA hors ligne continuent de fonctionner. Rien de personnel n\\'entre, rien de personnel ne sort.",
    "values-hr": "U polju koje aplikacija označi kao privatno - ili u onom koje sami označite incognito prekidačem u dodatnom retku - ništa novo se ne uči i ništa osobno se ne prikazuje: prijedlozi dolaze samo iz ugrađenih rječnika, vaš profil tipkanja i naučene zone rade kao i obično (pauzira samo njihovo učenje), dok ispravke iz rječnika i offline mini-AI nastavljaju raditi. Ništa osobno ne ulazi, ništa osobno ne izlazi.",
    "values-hu": "Egy olyan mezőben, amelyet az alkalmazás privátnak jelöl - vagy amelyet a plusz sor inkognito kapcsolójával magad jelölsz meg - semmi új nem tanulódik, és semmi személyes nem jelenik meg: a javaslatok kizárólag a beépített szótárakból érkeznek, a gépelési profilod és a megtanult zónák a szokásos módon működnek (csak a tanulásuk szünetel), miközben a szótári javítások és az offline mini-AI tovább működik. Semmi személyes nem megy be, semmi személyes nem jön ki.",
    "values-id": "Di kolom yang ditandai privat oleh aplikasi - atau yang Anda tandai sendiri dengan sakelar incognito di baris ekstra - tidak ada yang baru dipelajari dan tidak ada yang pribadi ditampilkan: saran hanya berasal dari kamus bawaan, profil mengetik Anda dan zona yang dipelajari tetap berfungsi seperti biasa (hanya proses belajarnya dijeda), sementara koreksi kamus dan mini-AI offline tetap berjalan. Tidak ada yang pribadi masuk, tidak ada yang pribadi keluar.",
    "values-it": "In un campo che un\\'app contrassegna come privato - o in uno che contrassegni tu stesso con l\\'interruttore incognito della riga extra - non viene imparato nulla di nuovo e non viene mostrato nulla di personale: i suggerimenti arrivano solo dai dizionari integrati, il tuo profilo di digitazione e le zone apprese funzionano come al solito (si mette in pausa solo il loro apprendimento), mentre le correzioni del dizionario e la mini-AI offline continuano a funzionare. Nulla di personale entra, nulla di personale esce.",
    "values-lt": "Lauke, kurį programėlė pažymi kaip privatų - arba tame, kurį pats pažymite inkognito perjungikliu papildomoje eilutėje - nieko naujo nesimokoma ir nieko asmeniško nerodoma: pasiūlymai ateina tik iš integruotų žodynų, jūsų rašymo profilis ir išmoktos zonos veikia kaip įprasta (pristabdomas tik jų mokymasis), o žodyno pataisymai ir neprisijungęs mini-AI toliau veikia. Nieko asmeniško neįeina, nieko asmeniško neišeina.",
    "values-lv": "Laukā, ko lietotne atzīmē kā privātu - vai arī tajā, ko pats atzīmējat ar inkognito slēdzi papildu rindā - nekas jauns nav mācīts un nekas personīgs netiek rādīts: ieteikumi nāk tikai no iebūvētajām vārdnīcām, jūsu rakstīšanas profils un iemācītās zonas darbojas kā ierasts (apstājas tikai to mācīšanās), kamēr vārdnīcas labojumi un bezsaistes mini-AI turpina strādāt. Nekas personīgs neiekļūst, nekas personīgs neiziet.",
    "values-ms": "Dalam medan yang ditanda peribadi oleh aplikasi - atau yang anda tandakan sendiri dengan suis incognito di baris tambahan - tiada yang baru dipelajari dan tiada yang peribadi ditunjukkan: cadangan datang hanya dari kamus terbina dalam, profil taipan anda dan zon yang dipelajari berfungsi seperti biasa (hanya pembelajarannya dijeda), manakala pembetulan kamus dan mini-AI luar talian terus berfungsi. Tiada yang peribadi masuk, tiada yang peribadi keluar.",
    "values-nb": "I et felt en app merker som privat - eller et du selv merker med inkognito-bryteren i ekstra-raden - læres ingenting nytt, og ingenting personlig vises: forslag kommer utelukkende fra de innebygde ordbøkene, skriveprofilen din og lærte soner fungerer som vanlig (bare læringen settes på pause), mens ordbokskorreksjoner og offline mini-AI fortsatt virker. Ingenting personlig går inn, ingenting personlig kommer ut.",
    "values-nl": "In een veld dat een app als privé markeert - of een veld dat je zelf markeert met de incognito-schakelaar in de extra rij - wordt niets nieuws geleerd en wordt niets persoonlijks getoond: suggesties komen uitsluitend uit de ingebouwde woordenboeken, je typprofiel en geleerde zones werken gewoon door (alleen hun leren wordt gepauzeerd), terwijl woordenboekcorrecties en de offline mini-AI gewoon blijven werken. Niets persoonlijks gaat erin, niets persoonlijks komt eruit.",
    "values-pl": "W polu oznaczonym przez aplikację jako prywatne - lub w takim, które sam oznaczysz przełącznikiem incognito w dodatkowym rzędzie - niczego nowego się nie uczono i nic osobistego nie jest pokazywane: sugestie pochodzą wyłącznie z wbudowanych słowników, twój profil pisania i nauczane strefy działają jak zwykle (pauzuje tylko ich nauka), a poprawki słownikowe i offline\\'owa mini-AI dalej działają. Nic osobistego nie wchodzi, nic osobistego nie wychodzi.",
    "values-pt": "Num campo que uma app marca como privado - ou num que você marca com o interruptor de incógnito da linha extra - nada de novo é aprendido e nada pessoal é mostrado: as sugestões vêm apenas dos dicionários incluídos, o seu perfil de escrita e as zonas aprendidas continuam a funcionar como sempre (só a aprendizagem fica em pausa), enquanto as correções do dicionário e a mini-IA offline continuam a funcionar. Nada pessoal entra, nada pessoal sai.",
    "values-ro": "Într-un câmp pe care o aplicație îl marchează ca privat - sau unul pe care îl marchezi tu cu comutatorul incognito din rândul suplimentar - nu se învață nimic nou și nu se afișează nimic personal: sugestii vin doar din dicționarele incluse, profilul tău de tastare și zonele învățate funcționează ca de obicei (doar învățarea lor se pune pe pauză), în timp ce corecțiile din dicționar și mini-AI offline continuă să funcționeze. Nimic personal nu intră, nimic personal nu iese.",
    "values-ru": "В поле, которое приложение помечает как приватное - или которое вы сами помечаете переключателем инкогнито в дополнительном ряду - ничему новому не учатся и никакие личные данные не показываются: подсказки приходят только из встроенных словарей, ваш профиль набора и выученные зоны работают как обычно (приостанавливается только их обучение), а словарные исправления и офлайн-мини-ИИ продолжают работать. Личное не входит, личное не выходит.",
    "values-sk": "V poli, ktoré aplikácia označí ako súkromné - alebo v tom, ktoré si sami označíte prepínačom inkognito v doplnkovom riadku - nič nové sa neučí a nič osobné sa nezobrazuje: návrhy prichádzajú iba z vstavaných slovníkov, váš profil písania a naučené zóny fungujú ako zvyčajne (pauzuje sa len ich učenie), zatiaľ čo opravy zo slovníka a offline mini-AI naďalej fungujú. Nič osobné nevstúpi, nič osobné nevyjde.",
    "values-sr": "У пољу које апликација означи као приватно - или у оном које сами означите инкогнито прекидачем у додатном реду - ништа ново се не учи и ништа лично се не приказује: предлози долазе само из уграђених речника, ваш профил куцања и научене зоне раде као и обично (паузира се само њихово учење), док исправке из речника и офлајн мини-АИ настављају да раде. Ништа лично не улази, ништа лично не излази.",
    "values-sv": "I ett fält som en app markerar som privat - eller ett du själv markerar med inkognito-brytaren i extra-raden - lärs ingenting nytt och ingenting personligt visas: förslag kommer enbart från de inbyggda ordbockerna, din skrivprofil och lärda zoner fungerar som vanligt (endast deras inlärning pausas), medan ordbokskorrigeringar och offline-mini-AI fortsätter att fungera. Ingenting personligt går in, ingenting personligt kommer ut.",
    "values-sw": "Katika uga unaowekwa alama ya faragha na programu - au ujiweke alama mwenyewe kwa swichi ya Uttambuzi katika mstari wa ziada - hakuna kitu kipya kinachojifunza na hakuna kitu cha kibinafsi kinachoonyeshwa: mapendekezo yanatokana na kamusi zilizojumlishwa tu, wasifu wako wa kuandika na maeneo yaliyojifunzwa yanaendelea kufanya kazi kwa kawaida (ujifunzaji tu unapumzishwa), wakati marekebisho ya kamusi na mini-AI isiyo ya mtandao endelea kufanya kazi. Hakuna kitu cha kibinafsi kinachoingia, hakuna kitu cha kibinafsi kinachotoka.",
    "values-tr": "Bir uygulamanın özel olarak işaretlediği bir alanda - veya ekstra satırdaki gizli anahtarıyla kendinizin işaretlediği bir alanda - yeni bir şey öğrenilmez ve kişisel hiçbir şey gösterilmez: öneriler yalnızca yerleşik sözlüklerden gelir, yazma profiliniz ve öğrenilmiş bölgeleriniz her zamanki gibi çalışır (yalnızca öğrenmeleri duraklatılır), sözlük düzeltmeleri ve çevrimdışı mini-YZ çalışmaya devam eder. Kişisel hiçbir şey girmez, kişisel hiçbir şey çıkmaz.",
    "values-uk": "У полі, яке застосунок позначає як приватне - або яке ви самі позначаєте перемикачем інкогніто в додатковому рядку - нічого нового не навчаються і нічого особистого не показується: підказки надходять лише зі вбудованих словників, ваш профіль набору та вивчені зони працюють як завжди (призупиняється лише їхнє навчання), а словникові виправлення й офлайн-міні-ШІ продовжують працювати. Нічого особистого не входить, нічого особистого не виходить.",
    "values-uz": "Ilova xususiy deb belgilagan maydonda - yoki qo\\'shimcha qatordagi incognito tugmasi bilan o\\'zingiz belgilagan maydonda - yangi hech narsa o\\'rganilmaydi va shaxsiy hech narsa ko\\'rsatilmaydi: takliflar faqat o\\'rnatilgan lug\\'atlardan keladi, yozish profilingiz va o\\'rganilgan zonalar odatdagidek ishlaydi (faqat ularning o\\'rganishi to\\'xtatiladi), lug\\'at tuzatishlari va oflayn mini-AI esa ishlashda davom etadi. Shaxsiy hech narsa kirmaydi, shaxsiy hech narsa chiqmaydi.",
}


def baseline_bytes(rel):
    return subprocess.run(["git", "show", BASE + ":" + rel], cwd=REPO, capture_output=True, check=True).stdout


def insert_before_close(data: bytes, entry: bytes) -> bytes:
    idx = data.rfind(b"</resources>")
    if idx < 0:
        raise SystemExit("no close tag")
    head = data[:idx]
    stripped = head.rstrip(b"\r\n")
    return stripped + b"\r\n" + entry + data[idx:]


def write(rel, data):
    with open(os.path.join(REPO, rel), "wb") as f:
        f.write(data)


def write_by_repo_rel(repo_rel, data):
    with open(os.path.join(REPO, repo_rel), "wb") as f:
        f.write(data)


# state 1: baseline + d669 line
for d in DIRS:
    repo_rel = "app/src/main/res/" + d + "/strings.xml"
    base = baseline_bytes(repo_rel)
    line = (D669_LINE % TITLES[d]).encode("utf-8")
    write_by_repo_rel(repo_rel, insert_before_close(base, line))
print("state 1 written")
