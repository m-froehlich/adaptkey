# -*- coding: utf-8 -*-
# D-670: the double-space -> period strings - 3 new strings + 1 summary edit in all 32 locale files.
# Line endings: each file keeps its own dominant EOL for inserted lines (the CRLF lesson, History §703).
import io, os, collections

RES = r"D:\workspace-ai\adapt-key\app\src\main\res"

TITLE = "d670_double_space_period_title"
SUMMARY = "d670_double_space_period_summary"
TIP = "d670_tip_double_space_period_chip"
DELAY = "double_tap_delay_summary"

# folder -> (title, summary, tip, delay-summary append sentence)
T = {
    "values": (
        "Double-space makes a period",
        "Two fast Spaces at the end of a word turn the first one into a sentence period - the next word starts capitalised, as always. One Backspace removes the period again. Uses the double-tap delay above as its window.",
        "? Two fast Spaces just made a period - tap to dismiss.",
        " The double-space period gesture shares this window too.",
    ),
    "values-az": (
        "İkiqat boşluq nöqtə qoyur",
        "Sözün sonundaki iki sürətli boşluq birincisini cümlə nöqtəsinə çevirir - növbəti söz həmişəki kimi böyük hərf ilə başlayır. Bir Backspace nöqtəni geri alır. Pəncərə kimi yuxarıdakı ikiqat toxunma gecikməsini istifadə edir.",
        "? İki sürətli boşluq nöqtə qoydu - gizlətmək üçün toxunun.",
        " İkiqat boşluqla nöqtə də bu pəncərədən istifadə edir.",
    ),
    "values-bs": (
        "Dvostruki razmak pravi tačku",
        "Dva brza razmaka na kraju riječi pretvaraju prvi u tačku rečenice - sljedeća riječ počinje velikim slovom, kao i uvijek. Jedan Backspace vraća tačku. Koristi kašnjelje dvostrukog dodira iznad kao svoj prozor.",
        "? Dva brza razmaka napravila su tačku - dodirnite da sakrijete.",
        " Dvostruki razmak (tačka) također koristi ovaj prozor.",
    ),
    "values-cs": (
        "Dvojitá mezerník dělá tečku",
        "Dvě rychlé mezerníky na konci slova učiní z první tečku věty - další slovo začíná, jako vždy, velkým písmenem. Jedna backspace tečku zase odstraní. Jako okno používá zpoždění dvojitého klepnutí výše.",
        "? Dvě rychlé mezerníky vytvořily tečku - klepnutím zavřete.",
        " Dvojitá mezerník (tečka) používá toto okno také.",
    ),
    "values-da": (
        "Dobbelt-mellemrum giver punktum",
        "To hurtige mellemrum i slutningen af et ord gør det første til et sætningspunktum - det næste ord starter med stort bogstav, som altid. Én backspace fjerner punktummet igen. Bruger dobbelttryk-forsinkelsen ovenfor som sit vindue.",
        "? To hurtige mellemrum lavede et punktum - tryk for at skjule.",
        " Dobbelt-mellemrum (punktum) bruger også dette vindue.",
    ),
    "values-de": (
        "Doppel-Leertaste macht Punkt",
        "Zwei schnelle Leertasten am Wortende machen aus der ersten einen Satzpunkt - das nächste Wort beginnt wie immer groß. Ein Backspace nimmt den Punkt zurück. Nutzt die Doppeltipp-Verzögerung oben als Zeitfenster.",
        "? Zwei schnelle Leertasten haben einen Punkt gemacht - zum Ausblenden tippen.",
        " Auch die Doppel-Leertaste (Satzpunkt) nutzt dieses Fenster.",
    ),
    "values-el": (
        "Το διπλό κενό βάζει τελεία",
        "Δύο γρήγορα κενά στο τέλος μιας λέξης κάνουν το πρώτο τελεία πρότασης - η επόμενη λέξη ξεκινά με κεφαλαίο, όπως πάντα. Ένα backspace αφαιρεί ξανά την τελεία. Χρησιμοποιεί την καθυστέρηση διπλού πατήματος παραπάνω ως παράθυρο.",
        "? Δύο γρήγορα κενά έβαλαν τελεία - πατήστε για απόκρυψη.",
        " Το διπλό κενό (τελεία) χρησιμοποιεί επίσης αυτό το παράθυρο.",
    ),
    "values-es": (
        "El doble espacio hace un punto",
        "Dos espacios rápidos al final de una palabra convierten el primero en un punto y aparte - la palabra siguiente empieza en mayúscula, como siempre. Un Backspace elimina el punto. Usa el retardo de doble toque de arriba como ventana.",
        "? Dos espacios rápidos han hecho un punto - toca para ocultar.",
        " El gesto del doble espacio (punto) también comparte esta ventana.",
    ),
    "values-et": (
        "Topelt tühik teeb punkti",
        "Kaks kiiret tühikut sõna lõpus muudavad esimese lausepunkti - järgmine sõna algab suurtähega, nagu alati. Üks tagasivõti eemaldab punkti. Kasutab aknana üleval olevat topeltvajutuse viivitust.",
        "? Kaks kiiret tühikut tegid punkti - peitmiseks puuduta.",
        " Topelttühiku (punkti) kasutus jagab ka seda akent.",
    ),
    "values-fi": (
        "Kaksoisvälinäppäin tekee pisteen",
        "Kaksi nopeaa välilyöntiä sanan lopussa tekee ensimmäisestä lauseen pisteen - seuraava sana alkaa isolla kirjaimella, kuten aina. Yksi palautus poistaa pisteen. Käyttää ylhäällä olevaa kaksoisnapautuksen viivettä ikkunanaan.",
        "? Kaksi nopeaa välilyöntiä teki pisteen - piilota napauttamalla.",
        " Kaksoisvälinäppäimen piste käyttää myös tätä ikkunaa.",
    ),
    "values-fil": (
        "Dobleng espasyo ay gumagawa ng tuldok",
        "Dalawang mabilis na espasyo sa dulo ng salita ay ginagawang tuldok ng pangungusap ang una - ang susunod na salita ay nagsisimula sa malaking titik, gaya ng lagi. Isang Backspace ang nag-aalis muli ng tuldok. Ginagamit ang delay ng dobleng tap sa itaas bilang window nito.",
        "? Dalawang mabilis na espasyo ang gumawa ng tuldok - i-tap para itago.",
        " Gumagamit din ng window na ito ang dobleng espasyo (tuldok).",
    ),
    "values-fr": (
        "Le double espace fait un point",
        "Deux espaces rapides à la fin d\\'un mot transforment le premier en point final - le mot suivant commence par une majuscule, comme toujours. Un retour arrière supprime le point. Utilise le délai de double appui ci-dessus comme fenêtre.",
        "? Deux espaces rapides viennent de faire un point - touchez pour masquer.",
        " Le double espace (point) partage également cette fenêtre.",
    ),
    "values-hr": (
        "Dvostruki razmak pravi točku",
        "Dva brza razmaka na kraju riječi pretvaraju prvi u točku rečenice - sljedeća riječ počinje velikim slovom, kao i uvijek. Jedan Backspace vraća točku. Koristi odgodu dvostrukog dodira iznad kao svoj prozor.",
        "? Dva brza razmaka napravila su točku - dodirnite da sakrijete.",
        " Dvostruki razmak (točka) također koristi ovaj prozor.",
    ),
    "values-hu": (
        "A dupla szóköz pontot tesz",
        "Két gyors szóköz a szó végén az elsőt mondatvégi ponttá alakítja - a következő szó mindig nagybetűvel kezdődik. Egy backspace visszaveszi a pontot. A fenti duplaérintés késleltetését használja ablakként.",
        "? Két gyors szóköz pontot tett - koppintás az elrejtéshez.",
        " A dupla szóköz (pont) is ezt az ablakot használja.",
    ),
    "values-id": (
        "Spasi ganda membuat titik",
        "Dua spasi cepat di akhir kata mengubah yang pertama menjadi titik kalimat - kata berikutnya dimulai dengan huruf besar, seperti biasa. Satu Backspace menghapus titiknya lagi. Memakai jeda ketuk ganda di atas sebagai jendelanya.",
        "? Dua spasi cepat membuat titik - ketuk untuk menyembunyikan.",
        " Spasi ganda (titik) juga menggunakan jendela ini.",
    ),
    "values-it": (
        "Il doppio spazio fa il punto",
        "Due spazi rapidi alla fine di una parola trasformano il primo in un punto fermo - la parola successiva inizia con la maiuscola, come sempre. Un Backspace elimina di nuovo il punto. Usa il ritardo del doppio tocco sopra come finestra.",
        "? Due spazi rapidi hanno fatto un punto - tocca per nascondere.",
        " Il doppio spazio (punto) condivide anch\\'esso questa finestra.",
    ),
    "values-lt": (
        "Dvigubas tarpas padeda tašką",
        "Du greiti tarptai žodžio gale paverčia pirmąjį sakinio tašku - kitas žodis, kaip visada, prasideda didžiąja raide. Vienas Backspace vėl pašalina tašką. Naudoja aukščiau esantį dvigubo bakstelėjimo delsą kaip savo langą.",
        "? Du greiti tarptai padėjo tašką - bakstelėkite, kad paslėptumėte.",
        " Dvigubo tarpo (taško) gestas taip pat naudoja šį langą.",
    ),
    "values-lv": (
        "Dubultā atstarpe liek punktu",
        "Divas ātras atstarpes vārda beigās padara pirmo par teikuma punktu - nākamais vārds sākas ar lielo burtu, kā vienmēr. Viens Backspace atkal noņem punktu. Kā savu logu izmanto augšējo dubultpieklikšķu aizkavi.",
        "? Divas ātras atstarpes lika punktu - pieskarieties, lai paslēptu.",
        " Dubultās atstarpes (punkta) žests arī izmanto šo logu.",
    ),
    "values-ms": (
        "Dwiklik ruang buat titik",
        "Dua ruang pantas di hujung perkataan menjadikan yang pertama titik ayat - perkataan berikutnya bermula dengan huruf besar, seperti biasa. Satu Backspace membuang titik itu. Menggunakan lengah ketuk dua kali di atas sebagai tetingkapnya.",
        "? Dua ruang pantas membuat titik - ketuk untuk sorok.",
        " Gestur dwiklik ruang (titik) juga menggunakan tetingkap ini.",
    ),
    "values-nb": (
        "Dobbelt mellomrom gir punktum",
        "To raske mellomrom på slutten av et ord gjør det første til et setningspunktum - neste ord starter med stor bokstav, som alltid. Én backspace fjerner punktummet igjen. Bruker dobbelttrykk-forsinkelsen over som vindu.",
        "? To raske mellomrom laget et punktum - trykk for å skjule.",
        " Dobbelt mellomrom (punktum) bruker også dette vinduet.",
    ),
    "values-nl": (
        "Dubbele spatie maakt een punt",
        "Twee snelle spaties aan het eind van een woord maken van de eerste een zinsspunt - het volgende woord begint zoals altijd met een hoofdletter. Eén backspace haalt de punt weer weg. Gebruikt de dubbel-tik-vertraging hierboven als venster.",
        "? Twee snelle spaties maakten een punt - tik om te verbergen.",
        " De dubbele spatie (punt) gebruikt dit venster ook.",
    ),
    "values-pl": (
        "Podwójna spacja daje kropkę",
        "Dwie szybkie spacje na końcu słowa zamieniają pierwszą w kropkę zdania - następne słowo, jak zawsze, zaczyna się wielką literą. Jednym Backspace usuniesz kropkę. Jako okno używa opóźnienia podwójnego stuknięcia powyżej.",
        "? Dwie szybkie spacje dały kropkę - dotknij, aby ukryć.",
        " Gest dwukrotnej spacji (kropki) również korzysta z tego okna.",
    ),
    "values-pt": (
        "O espaço duplo faz um ponto",
        "Dois espaços rápidos no fim de uma palavra transformam o primeiro em ponto final - a palavra seguinte começa com maiúscula, como sempre. Um Backspace remove o ponto. Usa o atraso de toque duplo acima como janela.",
        "? Dois espaços rápidos fizeram um ponto - toque para ocultar.",
        " O gesto de espaço duplo (ponto) também usa esta janela.",
    ),
    "values-ro": (
        "Spațiul dublu pune punct",
        "Două spații rapide la sfârșitul unui cuvânt transformă primul în punct - cuvântul următor începe cu majusculă, ca întotdeauna. Un Backspace retrage punctul. Folosește ca fereastră întârzierea de dublă atingere de mai sus.",
        "? Două spații rapide au pus un punct - atinge pentru a ascunde.",
        " Spațiul dublu (punctul) folosește și el această fereastră.",
    ),
    "values-ru": (
        "Двойной пробел ставит точку",
        "Два быстрых пробела в конце слова превращают первый в точку предложения - следующее слово, как всегда, начинается с заглавной буквы. Один Backspace убирает точку обратно. Окном служит задержка двойного нажатия выше.",
        "? Два быстрых пробела поставили точку - коснитесь, чтобы скрыть.",
        " Жест двойного пробела (точки) тоже использует это окно.",
    ),
    "values-sk": (
        "Dvojitá medzerník robí bodku",
        "Dva rýchle medzerníky na konci slova urobia z prvej bodku vety - ďalšie slovo začína, ako vždy, veľkým písmenom. Jedna backspace bodku zas odstráni. Ako okno používa oneskorenie dvojitého klepnutia vyššie.",
        "? Dva rýchle medzerníky urobili bodku - klepnutím skryjete.",
        " Dvojitá medzerník (bodka) používa toto okno tiež.",
    ),
    "values-sr": (
        "Двоструки размак ставља тачку",
        "Два брза размака на крају речи претварају први у тачку реченице - следећа реч почиње великим словом, као и увек. Један Backspace враћа тачку. Користи кашњење двоструког додира изнад као свој прозор.",
        "? Два брза размака направила су тачку - додирните да сакријете.",
        " Двоструки размак (тачка) такође користи овај прозор.",
    ),
    "values-sv": (
        "Dubbelmellanslag ger punkt",
        "Två snabba mellanslag i slutet av ett ord gör det första till en punkt - nästa ord börjar med stor bokstav, som alltid. Ett backspace tar bort punkten igen. Använder dubbeltryckningsfördröjningen ovan som fönster.",
        "? Två snabba mellanslag gjorde en punkt - tryck för att dölja.",
        " Dubbelmellanslag (punkt) använder också detta fönster.",
    ),
    "values-sw": (
        "Nafasi mbili huweka nukta",
        "Nafasi mbili za haraka mwishoni mwa neno hubadilisha ya kwanza kuwa nukta ya sentensi - neno lijilo linaanza kwa herufi kubwa, kama kawaida. Backspace moja huondoa nukta hiyo. Inatumia ucheleweshaji wa kugusa mara mbili hapo juu kama dirisha lake.",
        "? Nafasi mbili za haraka zimeka nukta - gusa kuficha.",
        " Nafasi mara mbili (nukta) pia hutumia dirisha hili.",
    ),
    "values-tr": (
        "Çift boşluk nokta yapar",
        "Bir kelimenin sonundaki iki hızlı boşluk, ilkinini cümle noktasına dönüştürür - bir sonraki kelime her zamanki gibi büyük harfle başlar. Tek Backspace noktayı geri alır. Pencere olarak yukarıdaki çift dokunma gecikmesini kullanır.",
        "? İki hızlı boşluk nokta yaptı - gizlemek için dokunun.",
        " Çift boşluk (nokta) da bu pencereyi kullanır.",
    ),
    "values-uk": (
        "Подвійний пробіл ставить крапку",
        "Два швидкі пробіли в кінці слова перетворюють перший на крапку речення - наступне слово, як завжди, починається з великої літери. Один Backspace прибирає крапку. Вікном слугує затримка подвійного натискання вище.",
        "? Два швидкі пробіли поставили крапку - торкніться, щоб сховати.",
        " Жест подвійного пробілу (крапки) теж використовує це вікно.",
    ),
    "values-uz": (
        "Ikkilangan probel nuqta qo‘yadi",
        "So‘z oxiridagi ikki tez probel birinchisini gap nuqtasiga aylantiradi - keyingi so‘z hameshagidek katta harf bilan boshlanadi. Bitta Backspace nuqtani qaytaradi. Oyna sifatida yuqoridagi ikkilangan bosish kechikishidan foydalanadi.",
        "? Ikki tez probel nuqta qo‘ydi - yashirish uchun bosing.",
        " Ikkilangan probel (nuqta) ham shu oynadan foydalanadi.",
    ),
}


def dominant_eol(content):
    counts = collections.Counter()
    for i, ch in enumerate(content):
        if ch == "\n":
            counts["\r\n" if i > 0 and content[i - 1] == "\r" else "\n"] += 1
    return counts.most_common(1)[0][0]


ok = 0
for folder, (title, summary, tip, append) in sorted(T.items()):
    path = os.path.join(RES, folder, "strings.xml")
    if not os.path.exists(path):
        print("MISSING FILE:", path)
        continue
    with io.open(path, "r", encoding="utf-8", newline="") as f:
        content = f.read()
    if TITLE + '"' in content:
        print("ALREADY PRESENT:", folder)
        continue
    if DELAY + '"' not in content:
        print("NO ANCHOR:", folder)
        continue
    eol = dominant_eol(content)
    # 1) the delay summary gains its new consumer, in the locale's own wording
    marker = '<string name="%s">' % DELAY
    idx = content.index(marker) + len(marker)
    end = content.index("</string>", idx)
    content = content[:end] + append + content[end:]
    # 2) the three new strings land right after the (now edited) delay-summary line
    line_end = content.index("\n", content.index(marker))
    insert_at = line_end + 1
    entry = (
        '    <string name="%s">%s</string>' % (TITLE, title) + eol
        + '    <string name="%s">%s</string>' % (SUMMARY, summary) + eol
        + '    <string name="%s">%s</string>' % (TIP, tip) + eol
    )
    content = content[:insert_at] + entry + content[insert_at:]
    with io.open(path, "w", encoding="utf-8", newline="") as f:
        f.write(content)
    ok += 1
    print("OK:", folder, "(eol=%s)" % repr(eol))

print("done:", ok, "of", len(T))
