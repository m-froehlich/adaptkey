# -*- coding: utf-8 -*-
# D-669: append the feature-catalog entry f50 (incognito, Security & control, below f46)
# title + description to all 32 locale files. Apostrophes are Android-XML-escaped (\' ).
import io, os

RES = r"D:\workspace-ai\adapt-key\app\src\main\res"

TITLES = {
    "values":    "Incognito fields learn nothing",
    "values-az": "İnkognito sahələri heç nə öyrənmir",
    "values-bs": "Incognito polja ništa ne uče",
    "values-cs": "Pola inkognito se nic neučí",
    "values-da": "Incognito-felter lærer ingenting",
    "values-de": "Inkognito-Felder lernen nichts",
    "values-el": "Τα πεδία ανωνυμίας δεν μαθαίνουν τίποτα",
    "values-es": "Los campos incógnito no aprenden nada",
    "values-et": "Privaatsed väljad ei õpi midagi",
    "values-fi": "Incognito-kentät eivät opi mitään",
    "values-fil": "Ang mga incognito field ay walang natututunan",
    "values-fr": "Les champs incognito n\\'apprennent rien",
    "values-hr": "Incognito polja ništa ne uče",
    "values-hu": "Az inkognitó mezők nem tanulnak semmit",
    "values-id": "Kolom incognito tidak mempelajari apa pun",
    "values-it": "I campi incognito non imparano nulla",
    "values-lt": "Incognito laukai nieko nesimoko",
    "values-lv": "Incognito lauki neko neiemācās",
    "values-ms": "Medan incognito tidak mempelajari apa-apa",
    "values-nb": "Inkognito-felt lærer ingenting",
    "values-nl": "Incognitovelden leren niets",
    "values-pl": "Pola incognito niczego się nie uczą",
    "values-pt": "Campos incógnito não aprendem nada",
    "values-ro": "Câmpurile incognito nu învață nimic",
    "values-ru": "Поля инкогнито ничему не учатся",
    "values-sk": "Polia inkognito sa nič nenaučia",
    "values-sr": "Поља инкогнито ништа не уче",
    "values-sv": "Inkognito-fält lär ingenting",
    "values-sw": "Uga wa Uttambuzi haujifunzi kitu",
    "values-tr": "Gizli alanlar hiçbir şey öğrenmez",
    "values-uk": "Поля інкогніто нічому не навчаються",
    "values-uz": "Incognito maydonlari hech narsa o\\'rganmaydi",
}

DESCS = {
    "values":    "In a field an app marks private - or one you mark yourself with the extra row\\'s incognito toggle - nothing is learned and nothing personal is shown: suggestions come from the built-in dictionaries alone, your learned words and calibration stay out, while dictionary corrections and the offline mini-AI keep working. Nothing personal goes in, nothing personal comes out.",
    "values-az": "Bir tətbiqin şəxsi olaraq işarələdiyi sahədə - və ya əlavə sətirdəki inkognito açarı ilə özünüz işarələdiyinizdə - heç nə öyrənilmir və şəxsi heç nə göstərilmir: təkliflər yalnız daxil olan lüğətlərdən gəlir, öyrənilmiş sözləriniz və kalibrləmə kənarda qalır, lüğət düzəlişləri və oflayn mini-AI isə işləməyə davam edir. Şəxsi heç nə daxil olmur, şəxsi heç nə çıxmır.",
    "values-bs": "U polju koje aplikacija označi kao privatno - ili u onom koje sami označite incognito prekidačem u dodatnom redu - ništa se ne uči i ništa lično se ne prikazuje: prijedlozi dolaze samo iz ugrađenih rječnika, naučene riječi i kalibracija ostaju isključeni, dok ispravke iz rječnika i offline mini-AI nastavljaju raditi. Ništa lično ne ulazi, ništa lično ne izlazi.",
    "values-cs": "V poli, které aplikace označí jako soukromé - nebo v tom, které si sami označíte přepínačem inkognito v přídavném řádku - se nic neučí a nic osobního se nezobrazuje: návrhy přicházejí pouze z vestavěných slovníků, naučená slova a kalibrace zůstávají stranou, zatímco opravy ze slovníku i offline mini-AI dál fungují. Nic osobního nevstoupí, nic osobního nevyjde.",
    "values-da": "I et felt, som en app markerer som privat - eller et du selv markerer med inkognito-kontakten i ekstra-rækken - læres der ingenting, og intet personligt vises: forslag kommer udelukkende fra de indbyggede ordbøger, dine lærte ord og kalibreringen holdes ude, mens ordbogskorrekturer og den offline mini-AI fortsætter med at virke. Intet personligt går ind, intet personligt kommer ud.",
    "values-de": "In einem Feld, das eine App als privat markiert - oder das du selbst über den Inkognito-Umschalter in der Extra-Reihe markierst - wird nichts gelernt und nichts Persönliches gezeigt: Vorschläge kommen nur aus den mitgelieferten Wörterbüchern, deine gelernten Wörter und die Kalibrierung bleiben außen vor, während Wörterbuch-Korrekturen und die Offline-Mini-KI weiterarbeiten. Nichts Persönliches geht rein, nichts Persönliches kommt raus.",
    "values-el": "Σε ένα πεδίο που μια εφαρμογή σημειώνει ως ιδιωτικό - ή σε ένα που σημειώνετε μόνοι σας με τον διακόπτη ανωνυμίας στην επιπλέον σειρά - δεν μαθαίνεται τίποτα και δεν εμφανίζεται τίποτα προσωπικό: οι προτάσεις προέρχονται μόνο από τα ενσωματωμένα λεξικά, οι μαθημένες λέξεις και η βαθμονόμηση μένουν εκτός, ενώ οι διορθώσεις λεξικού και το offline mini-AI συνεχίζουν να λειτουργούν. Τίποτα προσωπικό δεν μπαίνει, τίποτα προσωπικό δεν βγαίνει.",
    "values-es": "En un campo que una app marca como privado - o uno que tú marcas con el interruptor de incógnito de la fila extra - no se aprende nada y no se muestra nada personal: las sugerencias vienen solo de los diccionarios incluidos, tus palabras aprendidas y la calibración quedan fuera, mientras las correcciones del diccionario y la mini-IA sin conexión siguen funcionando. Nada personal entra, nada personal sale.",
    "values-et": "Väljal, mille rakendus märgib privaatsena - või mis märgid ise lisarea inkognito lülitiga - ei õpetata midagi ega näidata midagi isiklikku: soovitused tulevad ainult kaasasolevatest sõnaraamatutest, sinu õpitud sõnad ja kalibreerimine jäävad kõrvale, samas kui sõnaraamatu parandused ja võrguühenduseta mini-AI töötavad edasi. Isiklikku ei satu sisse, isiklikku ei tule välja.",
    "values-fi": "Kentässä, jonka sovellus merkitsee yksityiseksi - tai jonka merkitset itse lisärivin incognito-kytkimellä - mitään ei opita eikä mitään henkilökohtaista näytetä: ehdotukset tulevat vain mukana tulevista sanakirjoista, opitut sanat ja kalibrointi jäävät ulos, kun taas sanakirjakorjaukset ja offline-miniäly jatkavat toimintaan. Mitään henkilökohtaista ei mene sisään, mitään henkilökohtaista ei tule ulos.",
    "values-fil": "Sa field na minamarkahan ng app bilang pribado - o sa markahan mo mismo gamit ang incognito switch sa extra row - walang natutunan at walang personal na ipinapakita: ang mga suhestiyon ay galing lang sa mga kasamang diksyunaryo, ang mga natutunang salita at calibration ay hindi kasama, habang ang mga pagwawasto mula sa diksyunaryo at ang offline mini-AI ay nagpapatuloy. Walang personal na pumapasok, walang personal na lumalabas.",
    "values-fr": "Dans un champ qu\\'une app marque comme privé - ou dans celui que vous marquez vous-même avec le bouton incognito de la rangée supplémentaire - rien n\\'est appris et rien de personnel n\\'est affiché : les suggestions viennent uniquement des dictionnaires intégrés, vos mots appris et la calibration restent en dehors, tandis que les corrections du dictionnaire et la mini-IA hors ligne continuent de fonctionner. Rien de personnel n\\'entre, rien de personnel ne sort.",
    "values-hr": "U polju koje aplikacija označi kao privatno - ili u onom koje sami označite incognito prekidačem u dodatnom retku - ništa se ne uči i ništa osobno se ne prikazuje: prijedlozi dolaze samo iz ugrađenih rječnika, naučene riječi i kalibracija ostaju isključeni, dok ispravke iz rječnika i offline mini-AI nastavljaju raditi. Ništa osobno ne ulazi, ništa osobno ne izlazi.",
    "values-hu": "Egy olyan mezőben, amelyet az alkalmazás privátnak jelöl - vagy amelyet a plusz sor inkognito kapcsolójával magad jelölsz meg - semmi nem tanulódik, és semmi személyes nem jelenik meg: a javaslatok kizárólag a beépített szótárakból érkeznek, a megtanult szavak és a kalibráció kimarad, miközben a szótári javítások és az offline mini-AI tovább működik. Semmi személyes nem megy be, semmi személyes nem jön ki.",
    "values-id": "Di kolom yang ditandai privat oleh aplikasi - atau yang Anda tandai sendiri dengan sakelar incognito di baris ekstra - tidak ada yang dipelajari dan tidak ada yang pribadi ditampilkan: saran hanya berasal dari kamus bawaan, kata-kata yang dipelajari dan kalibrasi tetap di luar, sementara koreksi kamus dan mini-AI offline tetap berjalan. Tidak ada yang pribadi masuk, tidak ada yang pribadi keluar.",
    "values-it": "In un campo che un\\'app contrassegna come privato - o in uno che contrassegni tu stesso con l\\'interruttore incognito della riga extra - non viene imparato nulla e non viene mostrato nulla di personale: i suggerimenti arrivano solo dai dizionari integrati, le parole apprese e la calibrazione restano fuori, mentre le correzioni del dizionario e la mini-AI offline continuano a funzionare. Nulla di personale entra, nulla di personale esce.",
    "values-lt": "Lauke, kurį programėlė pažymi kaip privatų - arba tame, kurį pats pažymite inkognito perjungikliu papildomoje eilutėje - niekas nesimokoma ir nieko asmeniško nerodoma: pasiūlymai ateina tik iš integruotų žodynų, išmokti žodžiai ir kalibravimas lieka nuošalyje, o žodyno pataisymai ir neprisijungęs mini-AI toliau veikia. Nieko asmeniško neįeina, nieko asmeniško neišeina.",
    "values-lv": "Laukā, ko lietotne atzīmē kā privātu - vai arī tajā, ko pats atzīmējat ar inkognito slēdzi papildu rindā - nekas nav mācīts un nekas personīgs netiek rādīts: ieteikumi nāk tikai no iebūvētajām vārdnīcām, iemācītie vārdi un kalibrēšana paliek malā, kamēr vārdnīcas labojumi un bezsaistes mini-AI turpina strādāt. Nekas personīgs neiekļūst, nekas personīgs neiziet.",
    "values-ms": "Dalam medan yang ditanda peribadi oleh aplikasi - atau yang anda tandakan sendiri dengan suis incognito di baris tambahan - tiada apa yang dipelajari dan tiada apa yang peribadi ditunjukkan: cadangan datang hanya dari kamus terbina dalam, perkataan yang dipelajari dan penentukaliban tinggal di luar, manakala pembetulan kamus dan mini-AI luar talian terus berfungsi. Tiada yang peribadi masuk, tiada yang peribadi keluar.",
    "values-nb": "I et felt en app merker som privat - eller et du selv merker med inkognito-bryteren i ekstra-raden - læres ingenting, og ingenting personlig vises: forslag kommer utelukkende fra de innebygde ordbøkene, lærte ord og kalibrering holdes utenfor, mens ordbokskorreksjoner og offline mini-AI fortsatt virker. Ingenting personlig går inn, ingenting personlig kommer ut.",
    "values-nl": "In een veld dat een app als privé markeert - of een veld dat je zelf markeert met de incognito-schakelaar in de extra rij - wordt niets geleerd en wordt niets persoonlijks getoond: suggesties komen uitsluitend uit de ingebouwde woordenboeken, je geleerde woorden en kalibratie blijven buiten, terwijl woordenboekcorrecties en de offline mini-AI gewoon blijven werken. Niets persoonlijks gaat erin, niets persoonlijks komt eruit.",
    "values-pl": "W polu oznaczonym przez aplikację jako prywatne - lub w takim, które sam oznaczysz przełącznikiem incognito w dodatkowym rzędzie - niczego się nie uczono i nic osobistego nie jest pokazywane: sugestie pochodzą wyłącznie z wbudowanych słowników, nauczane słowa i kalibracja zostają na zewnątrz, a poprawki słownikowe i offline\\'owa mini-AI dalej działają. Nic osobistego nie wchodzi, nic osobistego nie wychodzi.",
    "values-pt": "Num campo que uma app marca como privado - ou num que você marca com o interruptor de incógnito da linha extra - nada é aprendido e nada pessoal é mostrado: as sugestões vêm apenas dos dicionários incluídos, as suas palavras aprendidas e a calibração ficam de fora, enquanto as correções do dicionário e a mini-IA offline continuam a funcionar. Nada pessoal entra, nada pessoal sai.",
    "values-ro": "Într-un câmp pe care o aplicație îl marchează ca privat - sau unul pe care îl marchezi tu cu comutatorul incognito din rândul suplimentar - nu se învață nimic și nu se afișează nimic personal: sugestii vin doar din dicționarele incluse, cuvintele învățate și calibrarea rămân în afară, în timp ce corecțiile din dicționar și mini-AI offline continuă să funcționeze. Nimic personal nu intră, nimic personal nu iese.",
    "values-ru": "В поле, которое приложение помечает как приватное - или которое вы сами помечаете переключателем инкогнито в дополнительном ряду - ничему не учатся и никакие личные данные не показываются: подсказки приходят только из встроенных словарей, выученные слова и калибровка остаются в стороне, а словарные исправления и офлайн-мини-ИИ продолжают работать. Личное не входит, личное не выходит.",
    "values-sk": "V poli, ktoré aplikácia označí ako súkromné - alebo v tom, ktoré si sami označíte prepínačom inkognito v doplnkovom riadku - nič sa neučí a nič osobné sa nezobrazuje: návrhy prichádzajú iba z vstavaných slovníkov, naučené slová a kalibrácia ostávajú bokom, zatiaľ čo opravy zo slovníka a offline mini-AI naďalej fungujú. Nič osobné nevstúpi, nič osobné nevyjde.",
    "values-sr": "У пољу које апликација означи као приватно - или у оном које сами означите инкогнито прекидачем у додатном реду - ништа се не учи и ништа лично се не приказује: предлози долазе само из уграђених речника, научене речи и калибрација остају искључени, док исправке из речника и офлајн мини-АИ настављају да раде. Ништа лично не улази, ништа лично не излази.",
    "values-sv": "I ett fält som en app markerar som privat - eller ett du själv markerar med inkognito-brytaren i extra-raden - lärs ingenting och ingenting personligt visas: förslag kommer enbart från de inbyggda ordbockerna, dina lärda ord och kalibreringen hålls utanför, medan ordbokskorrigeringar och offline-mini-AI fortsätter att fungera. Ingenting personligt går in, ingenting personligt kommer ut.",
    "values-sw": "Katika uga unaowekwa alama ya faragha na programu - au ujiweke alama mwenyewe kwa swichi ya Uttambuzi katika mstari wa ziada - hakuna kinachojifunza na hakuna kitu cha kibinafsi kinachoonyeshwa: mapendekezo yanatokana na kamusi zilizojumlishwa tu, maneno yaliyojifunzwa na urekebishaji yanabaki nje, wakati marekebisho ya kamusi na mini-AI isiyo ya mtandao endelea kufanya kazi. Hakuna kitu cha kibinafsi kinachoingia, hakuna kitu cha kibinafsi kinachotoka.",
    "values-tr": "Bir uygulamanın özel olarak işaretlediği bir alanda - veya ekstra satırdaki gizli anahtarıyla kendinizin işaretlediği bir alanda - hiçbir şey öğrenilmez ve kişisel hiçbir şey gösterilmez: öneriler yalnızca yerleşik sözlüklerden gelir, öğretilen kelimeleriniz ve kalibrasyon dışarıda kalır, sözlük düzeltmeleri ve çevrimdışı mini-YZ çalışmaya devam eder. Kişisel hiçbir şey girmez, kişisel hiçbir şey çıkmaz.",
    "values-uk": "У полі, яке застосунок позначає як приватне - або яке ви самі позначаєте перемикачем інкогніто в додатковому рядку - нічому не навчаються і нічого особистого не показується: підказки надходять лише зі вбудованих словників, вивчені слова та калібрування лишаються осторонь, а словникові виправлення й офлайн-міні-ШІ продовжують працювати. Нічого особистого не входить, нічого особистого не виходить.",
    "values-uz": "Ilova xususiy deb belgilagan maydonda - yoki qo\\'shimcha qatordagi incognito tugmasi bilan o\\'zingiz belgilagan maydonda - hech narsa o\\'rganilmaydi va shaxsiy hech narsa ko\\'rsatilmaydi: takliflar faqat o\\'rnatilgan lug\\'atlardan keladi, o\\'rganilgan so\\'zlar va sozlash tashqarida qoladi, lug\\'at tuzatishlari va oflayn mini-AI esa ishlashda davom etadi. Shaxsiy hech narsa kirmaydi, shaxsiy hech narsa chiqmaydi.",
}

for folder in sorted(TITLES):
    path = os.path.join(RES, folder, "strings.xml")
    if not os.path.exists(path):
        print("MISSING FILE:", path)
        continue
    with io.open(path, "r", encoding="utf-8") as f:
        content = f.read()
    if 'd89_f50_title' in content:
        print("ALREADY PRESENT:", folder)
        continue
    entry = (
        '    <string name="d89_f50_title">%s</string>\n'
        '    <string name="d89_f50_desc">%s</string>\n'
    ) % (TITLES[folder], DESCS[folder])
    idx = content.rfind("</resources>")
    if idx < 0:
        print("NO CLOSE TAG:", path)
        continue
    before = content[:idx].rstrip("\n") + "\n"
    new_content = before + entry + content[idx:]
    with io.open(path, "w", encoding="utf-8", newline="") as f:
        f.write(new_content)
    print("OK:", folder)

print("done")
