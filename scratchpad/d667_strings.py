# D-667: replace the d89_f35 title/desc lines in every locale strings.xml (except values/ and
# values-de, edited by hand), byte-preserving (CRLF kept, exactly one line replaced per string).
import io, os, sys
sys.stdout.reconfigure(encoding='utf-8', errors='replace')

TITLES = {
    'az': "Təxminən 4.000 axtarılabilən emoji",
    'bs': "Skoro 4.000 pretraživih emodžija",
    'cs': "Téměř 4 000 prohledávatelných emoji",
    'da': "Næsten 4.000 søgbare emoji",
    'el': "Σχεδόν 4.000 αναζητήσιμα emoji",
    'es': "Casi 4.000 emoji con búsqueda",
    'et': "Ligikaudu 4 000 otsitavat emoji",
    'fi': "Lähes 4 000 haettavaa emojia",
    'fil': "Halos 4,000 emoji na madaling hanapin",
    'fr': "Près de 4 000 emoji avec recherche",
    'hr': "Skoro 4.000 pretraživih emojija",
    'hu': "Körülbelül 4 000 kereshető emodzsi",
    'id': "Hampir 4.000 emoji yang dapat dicari",
    'it': "Quasi 4.000 emoji con ricerca",
    'lt': "Beveik 4 000 ieškomų emoji",
    'lv': "Gandrīz 4 000 meklējamo emocijzīmju",
    'ms': "Hampir 4,000 emoji yang boleh dicari",
    'nb': "Nesten 4 000 søkbare emoji",
    'nl': "Bijna 4.000 doorzoekbare emoji",
    'pl': "Prawie 4 000 przeszukiwalnych emoji",
    'pt': "Quase 4.000 emoji com pesquisa",
    'ro': "Aproape 4.000 de emoji cu căutare",
    'ru': "Почти 4 000 эмодзи с поиском",
    'sk': "Takmer 4 000 prehľadávateľných emoji",
    'sr': "Скоро 4.000 претраживих емођија",
    'sv': "Nästan 4 000 sökbara emoji",
    'sw': "Takriban emoji 4,000 zinazotafutika",
    'tr': "Yaklaşık 4.000 aranabilir emoji",
    'uk': "Майже 4 000 емодзі з пошуком",
    'uz': "Taxminan 4.000 qidiriladigan emoji",
}

DESCS = {
    'az': "Rəsmi emoji dəstinin tamamı (3.963 emoji) doqquz kateqoriyada - panelə sadəcə bir söz yazaraq alman və ingilis dillərində axtarılır. Sevimlilər istifadədən yaranır: tez-tez işlədilən emojilər öndə, nadir işlədilənlər geridə qalır, ilk altınız heç vaxt gözdən düşmür, uzun basma isə təsdiqdən sonra bir yazını silir. 👋 bölməsində bir keçid bütün şəbəkəni seçdiyin dəri tonuna uyğun boyayır - seçim yaddaşda qalır.",
    'bs': "Kompletan zvanični set emodžija (3.963 emodžija) u devet kategorija - pretražuje se na njemačkom i engleskom tako što jednostavno ukucaš riječ u panel. Favoriti se grade od korištenja: često korišteni emodžiji idu naprijed, rijetko korišteni nazad, tvojih prvih šest nikad ne istječe, a dugi pritisak briše unos nakon potvrde. U 👋 tabu prekidač boji cijelu mrežu u tvoj izabrani ton kože - i izbor ostaje zapamćen.",
    'cs': "Kompletní oficiální sada emoji (3 963 emoji) v devíti kategoriích - vyhledává se v němčině a angličtině, stačí do panelu napsat slovo. Oblíbené si buduje používání: často používaná emoji se posouvají dopředu, vzácně používaná dozadu, vaše šestka nejlepších nikdy nevyprší a dlouhý stisk smaže po potvrzení položku. V tabu 👋 přepínač obarví celou mřížku vaším zvoleným odstínem pleti - a volba se zapamatuje.",
    'da': "Det komplette officielle emoji-sæt (3.963 emoji) i ni kategorier - søgbart på tysk og engelsk ved blot at skrive et ord i panelet. Favoritlisten bygger sig selv ud fra brugen: ofte brugte emoji rykker frem, sjældent brugte falder tilbage, din top seks udløber aldrig, og et langt tryk fjerner efter bekræftelse et punkt. I 👋-fanebladet farver en skifter hele gitteret i din valgte hudtone - og den huskes.",
    'el': "Το πλήρες επίσημο σύνολο emoji (3.963 emoji) σε εννέα κατηγορίες - αναζητάται στα γερμανικά και τα αγγλικά γράφοντας απλώς μια λέξη στο πάνελ. Τα αγαπημένα χτίζονται από τη χρήση: τα συχνά χρησιμοποιούμενα emoji ανεβαίνουν μπροστά, τα σπάνια μένουν πίσω, οι έξι κορυφαίες επιλογές σου δεν λήγουν ποτέ, και ένας μακρύς πατημός αφαιρεί μια εγγραφή μετά από επιβεβαίωση. Στην καρτέλα 👋 ένας διακόπτης χρωματίζει ολόκληρο το πλέγμα στον επιλεγμένο τόνο του δέρματός σου - και η επιλογή θυμάται.",
    'es': "El conjunto oficial completo de emoji (3.963 emoji) en nueve categorías - con búsqueda en alemán e inglés con solo escribir una palabra en el panel. Los favoritos se construyen con el uso: los emoji usados a menudo suben al frente, los poco usados retroceden, tus seis principales nunca caducan y una pulsación larga elimina una entrada tras una confirmación. En la pestaña 👋 un conmutador colorea toda la cuadrícula con tu tono de piel elegido - y ese ajuste se recuerda.",
    'et': "Kogu ametlik emoji-kogu (3 963 emoji) üheksas kategoorias - otsitav saksa ja inglise keeles, kui kirjutad paneelile lihtsalt sõna. Lemmikud kasvavad kasutamisest: sagedasti kasutatud emojid tõusevad esiritta, harva kasutatud jäävad maha, sinu kuus parimat ei aegu kunagi ja pikk vajutus eemaldab kinnituse järel kirje. 👋-kaardil värvi ühe lülitiga kogu ruudustik sinu valitud nahatooniga - ja valik jääb meelde.",
    'fi': "Koko virallinen emoji-valikoima (3 963 emojia) yhdeksässä kategoriassa - haettavissa saksaksi ja englanniksi kirjoittamalla sana paneliin. Suosikit rakentuvat käytöstä: usein käytetyt emojit nousevat etualalle, harvoin käytetyt putoavat taakse, kuusi kärkeäsi ei vanhene koskaan ja pitkä painallus poistaa kohdan vahvistuksen jälkeen. 👋-välilehdessä vaihtaja värjää koko ruudukon valitsemallasi ihoansalla - ja valinta muistetaan.",
    'fil': "Ang kumpletong opisyal na emoji set (3,963 emoji) sa siyam na kategorya - mahanap sa Aleman at Ingles sa pamamagitan ng pag-type lang ng isang salita sa panel. Ang mga paborito ay nabubuo mula sa paggamit: ang madalas gamitin ay umaakyat sa unahan, ang madalang ay bumabalik, ang iyong top six ay hindi nag-e-expire, at ang mahabang pagpindut ay nag-aalis ng entry pagkatapos ng kumpirmasyon. Sa 👋 tab, isang switch ang nagkokulay sa buong grid sa iyong napiling kulay ng balat - at naaalala ang pinili.",
    'fr': "Le jeu officiel complet (3 963 emoji) en neuf catégories - recherche en allemand et en anglais, il suffit de taper un mot dans le panneau. Les favoris se construisent par l'utilisation : les emoji souvent utilisés montent devant, les rares reculent, tes six premiers n'expirent jamais, et un appui long supprime une entrée après confirmation. Dans l'onglet 👋 un commutateur colore toute la grille dans ton teint choisi - et ce choix est mémorisé.",
    'hr': "Kompletan službeni skup emojija (3.963 emojija) u devet kategorija - pretražuje se na njemačkom i engleskom tako da jednostavno ukucaš riječ u panel. Favoriti se grade od korištenja: često korišteni emojiji idu naprijed, rijetko korišteni natrag, tvojih prvih šest nikad ne istječe, a dugi pritisak briše unos nakon potvrde. U 👋 kartici prekidač boja cijelu mrežu u tvoj odabrani ton kože - i izbor ostaje zapamćen.",
    'hu': "A teljes hivatalos emodzsi-készlet (3 963 emodzsi) kilenc kategóriában - németül és angolul kereshető, elég egy szót beírni a panelbe. A kedvencek a használatból épülnek: a gyakran használtak előre kerülnek, a ritkán használtak hátrébb sorolódnak, az első hatoduk soha nem jár le, a hosszú nyomás pedig megerősítés után töröl egy bejegyzést. A 👋 fülön egy váltó a választott bőrszínre színezi az egész rácsot - és a választás megmarad.",
    'id': "Set emoji resmi lengkap (3.963 emoji) dalam sembilan kategori - dapat dicari dalam bahasa Jerman dan Inggris hanya dengan mengetik satu kata di panel. Favorit terbentuk dari penggunaan: emoji yang sering dipakai naik ke depan, yang jarang turun ke belakang, enam teratas Anda tidak pernah kedaluwarsa, dan tekanan lama menghapus entri setelah konfirmasi. Di tab 👋 sebuah pengalih mewarnai seluruh kisi dengan warna kulit pilihan Anda - dan pilihan itu diingat.",
    'it': "Il set ufficiale completo di emoji (3.963 emoji) in nove categorie - con ricerca in tedesco e inglese, basta digitare una parola nel pannello. I preferiti si costruiscono con l'uso: le emoji usate spesso avanzano, quelle rare arretrano, i tuoi primi sei non scadono mai e una pressione lunga rimuove una voce dopo la conferma. Nella scheda 👋 un commutatore colora l'intera griglia con il tuo tono di pelle scelto - e la scelta viene ricordata.",
    'lt': "Visas oficialus emoji rinkinys (3 963 emoji) devyniose kategorijose - ieškoma vokiškai ir angliškai, tereikia į panelį įrašyti žodį. Mėgstamiausi formuojasi iš naudojimo: dažnai naudojami emoji keliauja į priekį, retai naudojami atgal, šeši jūsų geriausieji niekada nesibaigia, o ilgas paspaudimas po patvirtinimo pašalina įrašą. 👋 skirtuke perjungėjas nudažo visą tinklelį jūsų pasirinktu odos atspalviu - ir pasirinkimas išlieka.",
    'lv': "Pilns oficiālais emocijzīmju komplekts (3 963 emocijzīmes) deviņās kategorijās - meklējams vāciski un angliski, vienkārši ierakstot panelī vārdu. Favorīti veidojas no lietošanas: bieži lietotās emocijzīmes virzās uz priekšu, retās atpakaļ, sešas jūsu vadošās nekad neizbeidzas, un garš piespiešana pēc apstiprinājuma dzēš ierakstu. 👋 cilnē pārslēgšanas slēdzis nokrāso visu režģi jūsu izvēlētajā ādas tonī - un izvēle paliek atmiņā.",
    'ms': "Set emoji rasmi yang lengkap (3,963 emoji) dalam sembilan kategori - boleh dicari dalam bahasa Jerman dan Inggeris hanya dengan menaip satu kata dalam panel. Kegemaran terbentuk daripada penggunaan: emoji yang kerap digunakan naik ke hadapan, yang jarang jatuh ke belakang, enam teratas anda tidak pernah luput, dan tekanan lama membuang entri selepas pengesahan. Dalam tab 👋 satu suis mewarnai keseluruhan grid dengan warna kulit pilihan anda - dan pilihan itu diingati.",
    'nb': "Det komplette offisielle emoji-settet (3 963 emoji) i ni kategorier - søkbart på tysk og engelsk ved å bare skrive et ord i panelet. Favorittene bygger seg selv fra bruk: ofte brukte emoji rykker frem, sjelden brukte faller tilbake, topp seks går aldri ut, og et langt trykk fjerner et punkt etter bekreftelse. I 👋-fanen farger en veksler hele rutenettet i din valgte hudfarge - og valget huskes.",
    'nl': "De complete officiële emoji-set (3.963 emoji) in negen categorieën - doorzoekbaar in het Duits en Engels door simpelweg een woord in het paneel te typen. Favorieten bouwen zichzelf op vanuit gebruik: vaak gebruikte emoji schuiven naar voren, zelden gebruikte naar achteren, jouw top zes verloopt nooit en een lange druk verwijdert een invoer na bevestiging. In het 👋-tabblad kleurt een schakelaar het hele raster in jouw gekozen huidskleur - en die keuze wordt onthouden.",
    'pl': "Kompletny oficjalny zestaw emoji (3 963 emoji) w dziewięciu kategoriach - wyszukiwanie po niemiecku i angielsku, wystarczy wpisać słowo w panelu. Ulubione budują się z użytkowania: często używane emoji wysuwają się na przód, rzadko używane cofają się, twoja czołowa szóstka nigdy nie wygasa, a długie przytrzymanie usuwa wpis po potwierdzeniu. W karcie 👋 przełącznik barwi całą siatkę na twój wybrany odcień skóry - i wybór zostaje zapamiętany.",
    'pt': "O conjunto oficial completo de emoji (3.963 emoji) em nove categorias - com pesquisa em alemão e inglês, basta digitar uma palavra no painel. Os favoritos se constroem pelo uso: emoji usados com frequência avançam, os raros recuam, seus seis primeiros nunca expiram e um toque longo remove uma entrada após confirmação. Na aba 👋 um seletor colore a grade inteira com seu tom de pele escolhido - e a escolha é lembrada.",
    'ro': "Setul oficial complet de emoji (3.963 de emoji) în nouă categorii - căutare în germană și engleză, este suficient să introduci un cuvânt în panou. Favoritele se construiesc din utilizare: emoji-urile folosite des avansează, cele rare rămân în urmă, primele șase nu expiră niciodată, iar o apăsare lungă șterge o intrare după confirmare. În fila 👋 un comutator colorează întreaga grilă în nuanța de piele aleasă - și alegerea rămâne reținută.",
    'ru': "Полный официальный набор эмодзи (3 963 эмодзи) в девяти категориях - поиск на немецком и английском: достаточно ввести слово в панели. Избранное строится из использования: часто используемые эмодзи поднимаются вперёд, редкие отступают, ваша шестёрка лидеров никогда не устаревает, а долгое нажатие удаляет запись после подтверждения. Во вкладке 👋 переключатель окрашивает всю сетку выбранным оттенком кожи - и выбор запоминается.",
    'sk': "Kompletný oficiálny súbor emoji (3 963 emoji) v deviatich kategóriách - vyhľadávanie po nemecky a anglicky, stačí do panelu napísať slovo. Obľúbené sa budujú z používania: často používané emoji sa posúvajú dopredu, zriedka používané dozadu, vaša šestka najlepších nikdy nevyprší a dlhé stlačenie po potvrdení zmaže položku. Na karte 👋 prepínač ofarbí celú mriežku vaším zvoleným odtieňom pleti - a voľba zostane zapamätaná.",
    'sr': "Комплетан званични сет емођија (3.963 емођија) у девет категорија - претрага на немачком и енглеском, довољно је укуцати реч у панелу. Фаворити се граде од коришћења: често коришћени иду напред, ретко коришћени назад, ваши првих шест никада не истиче, а дуго притисање брише унос након потврде. У карти 👋 прекидач обоји целу мрежу у ваш изабрани тон коже - и избор остаје запамћен.",
    'sv': "Det kompletta officiella emoji-setet (3 963 emoji) i nio kategorier - sökbart på tyska och engelska genom att helt enkelt skriva ett ord i panelen. Favoriter byggs från användning: ofta använda emoji flyttas fram, sällan använda bakåt, din topp sex går aldrig ut och ett långt tryck tar bort en post efter bekräftelse. I 👋-fliken färgar en växlare hela rutnätet i din valda hudton - och valet kommer ihåg.",
    'sw': "Seti kamili rasmi ya emoji (emoji 3,963) katika makundi tisa - inatafutwa kwa Kijerumani na Kiingereza kwa kuandika neno moja tu kwenye paneli. Vipendwa hujengwa kutoka kwa matumizi: emoji zinazotumika mara kwa mara huenda mbele, zinazotumika mara chache huarudi, sita zako bora hazitaisha kamwe, na kubofya kwa muda mrefu kunaondoa kipengee baada ya uthibitisho. Katika kichupo 👋 kibadilishaji kinapa rangi gridu nzima kwa rangi ya ngozi uliyochagua - na chaguo linakumbukwa.",
    'tr': "Resmi emoji setinin tamamı (3.963 emoji) dokuz kategoride - panele bir kelime yazarak Almanca ve İngilizce olarak aranır. Favoriler kullanımdan kendini kurar: sık kullanılan emojiler öne çıkar, az kullanılanlar geride kalır, ilk altınız asla sona ermez ve uzun bir basma onaydan sonra bir girişi siler. 👋 sekmesinde bir anahtar tüm ızgarayı seçtiğiniz ten rengine boyar - ve seçim hatırlanır.",
    'uk': "Повний офіційний набір емодзі (3 963 емодзі) у дев’яти категоріях - пошук німецькою та англійською: достатньо ввести слово в панелі. Обране будується з використання: часто вживані емодзі висуваються вперед, рідкісні відступають, ваша шістка лідерів ніколи не спливає, а довге натискання після підтвердження вилучає запис. У вкладці 👋 перемикач фарбує всю сітку обраним відтінком шкіри - і вибір запам’ятовується.",
    'uz': "Rasmiy emoji to‘plami (3.963 emoji) to‘qqiz kategoriyada - panelga bitta so‘z yozish orqali nemcha va inglizcha qidiriladi. Sevimlilar foydalanishdan shakllanadi: ko‘p ishlatiladiganlar oldinga suriladi, kam ishlatiladiganlar orqaga qaytadi, yetakchi oltaligingiz hech qachon tugamaydi va uzun bosish tasdiqdan keyin yozuvni o‘chiradi. 👋 bo‘limida almashtirgich butun to‘rni tanlangan teri rangiga bo‘yaydi - va tanlov eslab qolinadi.",
}

def esc(s):
    # A literal ASCII apostrophe in an Android string value is written \'.
    return s.replace("'", "\\'")

res_dir = os.path.join('app', 'src', 'main', 'res')
ok = 0
for locale in sorted(TITLES):
    path = os.path.join(res_dir, 'values-' + locale, 'strings.xml')
    raw = io.open(path, 'r', encoding='utf-8', newline='').read()
    crlf = raw.count('\r\n')
    le = '\r\n' if crlf > 0 else '\n'
    replaced = 0
    for name, value in (('d89_f35_title', esc(TITLES[locale])), ('d89_f35_desc', esc(DESCS[locale]))):
        marker = '<string name="' + name + '">'
        start = raw.index(marker)
        end = raw.index('</string>', start) + len('</string>')
        old_line_start = raw.rindex(le, 0, start) + len(le)
        old_line = raw[old_line_start:end]
        new_line = '    ' + marker + value + '</string>'
        if old_line == new_line:
            replaced += 1
            continue
        raw = raw[:old_line_start] + new_line + raw[end:]
        replaced += 1
    assert raw.count('\r\n') == crlf, locale + ': CRLF count drifted'
    assert raw.count('<string name="d89_f35_title">') == 1 and raw.count('<string name="d89_f35_desc">') == 1, locale + ': duplicate names'
    io.open(path, 'w', encoding='utf-8', newline='').write(raw)
    ok += 1
    print(locale + ': replaced, crlf=' + str(raw.count('\r\n')))

print('done: ' + str(ok) + '/30 files')
