# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-619..D-624 string pass: the six rollout feature tips - clipboard chips, emoji search,
# next-word acceptance, the D-130 language promotion (carries the language label placeholder),
# glide (carries the resolved word placeholder) and the tier-3 refine - for the English reference
# (already added by hand to values/strings.xml) plus all 31 translation directories (per the
# standing D-478 rule; drafts). Idempotent per name. Run from the repo root:
# python scratchpad/d619_tips_strings.py
#
# Byte-level insertion (the D-559 lesson: write_text's universal newlines would rewrite every
# locale file CRLF->LF and turn a 6-line addition into an 800-line diff per file).

from pathlib import Path
import sys

sys.stdout.reconfigure(encoding="utf-8")

RES = Path("app/src/main/res")

# locale -> (clipboard, emoji, nextword, language, glide, tier3)
STRINGS = {
    "values-de": (
        "✨ Etwas kopiert? Dein Text sitzt als Chip in der Leiste - tippen fügt ihn ein.",
        "✨ Emoji-Suche: im Panel einen Namen tippen, passende Emojis erscheinen.",
        "✨ Die Leiste schlägt dein nächstes Wort vor - tippen genügt.",
        "✨ Ab jetzt %1$s - AdaptKey ist dem Sprachwechsel gefolgt. Auf der Leertaste wischen wechselt manuell.",
        "✨ Das war Glide: aus deinem Wisch wurde „%1$s“.",
        "✨ Das Mini-Sprachmodell rät jetzt mit - mehr Treffer in der Leiste.",
    ),
    "values-fr": (
        "✨ Quelque chose de copié ? Votre texte attend dans la barre sous forme de pastille - appuyez pour le coller.",
        "✨ Recherche d'emojis : tapez un nom dans le panneau et les emojis correspondants apparaissent.",
        "✨ La barre propose votre prochain mot - un appui suffit.",
        "✨ Désormais %1$s - AdaptKey a suivi votre changement de langue. Balayez la barre d'espace pour changer manuellement.",
        "✨ C'était le glide : votre balayage est devenu « %1$s ».",
        "✨ Le mini-modèle de langue devine désormais avec vous - plus de suggestions dans la barre.",
    ),
    "values-es": (
        "✨ ¿Algo copiado? Tu texto espera en la barra como chip - tócalo para pegarlo.",
        "✨ Búsqueda de emojis: escribe un nombre en el panel y aparecen los emojis coincidentes.",
        "✨ La barra sugiere tu siguiente palabra - basta con tocarla.",
        "✨ De ahora en adelante %1$s - AdaptKey siguió tu cambio de idioma. Desliza la barra espaciadora para cambiar manualmente.",
        "✨ Eso fue glide: tu deslizamiento se convirtió en «%1$s».",
        "✨ El minimodelo de lenguaje ya adivina contigo - más sugerencias en la barra.",
    ),
    "values-it": (
        "✨ Qualcosa di copiato? Il tuo testo è nella barra come chip - toccalo per incollarlo.",
        "✨ Ricerca emoji: digita un nome nel pannello e appaiono le emoji corrispondenti.",
        "✨ La barra suggerisce la tua parola successiva - basta toccarla.",
        "✨ Da adesso %1$s - AdaptKey ha seguito il tuo cambio di lingua. Scorri sulla barra spaziatrice per cambiare manualmente.",
        "✨ Era glide: il tuo tratto è diventato «%1$s».",
        "✨ Il minimodello linguistico ora indovina con te - più suggerimenti nella barra.",
    ),
    "values-pt": (
        "✨ Copiou algo? O seu texto está na barra como chip - toque para colar.",
        "✨ Pesquisa de emojis: escreva um nome no painel e aparecem os emojis correspondentes.",
        "✨ A barra sugere a sua próxima palavra - basta tocar.",
        "✨ De agora em diante %1$s - o AdaptKey seguiu a sua mudança de idioma. Deslize na barra de espaço para mudar manualmente.",
        "✨ Isso foi glide: o seu gesto tornou-se «%1$s».",
        "✨ O miniprocesso de linguagem agora adivinha consigo - mais sugestões na barra.",
    ),
    "values-nl": (
        "✨ Iets gekopieerd? Je tekst staat als chip in de balk - tik om te plakken.",
        "✨ Emoji-zoeken: typ een naam in het paneel en de bijpassende emoji's verschijnen.",
        "✨ De balk suggereert je volgende woord - tikken is genoeg.",
        "✨ Vanaf nu %1$s - AdaptKey volgde je taalwissel. Veeg over de spatiebalk om handmatig te wisselen.",
        "✨ Dat was glide: je veeg werd “%1$s”.",
        "✨ Het minitaalmodel gokt nu mee - meer suggesties in de balk.",
    ),
    "values-ru": (
        "✨ Что-то скопировано? Ваш текст ждёт в панели как чип - коснитесь, чтобы вставить.",
        "✨ Поиск эмодзи: введите имя в панели, и появятся подходящие эмодзи.",
        "✨ Панель подсказывает ваше следующее слово - достаточно коснуться.",
        "✨ Отныне %1$s - AdaptKey последовал за вашей сменой языка. Смахните по пробелу, чтобы сменить вручную.",
        "✨ Это был глайд: ваш росчерк стал «%1$s».",
        "✨ Мини-языковая модель теперь угадывает вместе с вами - больше подсказок в панели.",
    ),
    "values-uk": (
        "✨ Щось скопійовано? Ваш текст чекає в панелі як чип - торкніться, щоб вставити.",
        "✨ Пошук емодзі: введіть назву в панелі, і з'являться відповідні емодзі.",
        "✨ Панель підказує ваше наступне слово - достатньо торкнутися.",
        "✨ Відтепер %1$s - AdaptKey пішов за вашою зміною мови. Змахніть по пробілу, щоб змінити вручну.",
        "✨ Це був глайд: ваш росчерк став «%1$s».",
        "✨ Мінімовна модель тепер вгадує разом з вами - більше підказок у панелі.",
    ),
    "values-sr": (
        "✨ Нешто копирано? Ваш текст чека у траци предлога као чип - додирните да га уметнете.",
        "✨ Претрага емођија: укуцајте назив у панелу и појавиће се одговарајуће емођије.",
        "✨ Трака предлога предлаже вашу следећу реч - довољно је додирнути.",
        "✨ Од сада %1$s - AdaptKey је пратио вашу промену језика. Превуците по размаку да бисте ручно променили.",
        "✨ То је био глайд: ваш потез је постао «%1$s».",
        "✨ Мини-језички модел сада погађа с вама - више предлога у траци.",
    ),
    "values-pl": (
        "✨ Coś skopiowano? Twój tekst czeka na pasku jako chip - dotknij, aby wkleić.",
        "✨ Wyszukiwanie emoji: wpisz nazwę w panelu, a pojawią się pasujące emoji.",
        "✨ Pasek podpowiada Twoje następne słowo - wystarczy dotknąć.",
        "✨ Od teraz %1$s - AdaptKey poszedł za Twoją zmianą języka. Przesuń po spacji, aby zmienić ręcznie.",
        "✨ To był glide: Twoje przesunięcie stało się „%1$s”.",
        "✨ Mini model językowy teraz zgaduje razem z Tobą - więcej podpowiedzi na pasku.",
    ),
    "values-cs": (
        "✨ Něco zkopírováno? Váš text čeká na liště jako chip - klepnutím vložíte.",
        "✨ Hledání emoji: napište název v panelu a objeví se odpovídající emoji.",
        "✨ Lišta navrhuje vaše další slovo - stačí klepnout.",
        "✨ Od teď %1$s - AdaptKey následoval vaši změnu jazyka. Přejeďte po mezerníku pro ruční změnu.",
        "✨ To byl glide: váš tah se stal „%1$s”.",
        "✨ Mini jazykový model teď hádá s vámi - více návrhů na liště.",
    ),
    "values-sk": (
        "✨ Niečo skopírované? Váš text čaká na lište ako chip - klepnutím vložíte.",
        "✨ Hľadanie emoji: napíšte názov v paneli a objavia sa zodpovedajúce emoji.",
        "✨ Lišta navrhuje vaše ďalšie slovo - stačí klepnúť.",
        "✨ Od teraz %1$s - AdaptKey nasledoval vašu zmenu jazyka. Prejdite po medzerníku na ručnú zmenu.",
        "✨ To bol glide: váš ťah sa stal „%1$s“.",
        "✨ Mini jazykový model teraz háda s vami - viac návrhov na lište.",
    ),
    "values-hu": (
        "✨ Valamit másolt? A szöveged chipként vár a javasoltsávban - koppintással illeszthető be.",
        "✨ Emoji-keresés: írd be a nevét a panelen, és megjelennek a megfelelő emojik.",
        "✨ A sáv javasolja a következő szavadat - egy koppintás elég.",
        "✨ Mostantól %1$s - az AdaptKey követte a nyelvváltást. Húzd végig a szóközt a kézi váltáshoz.",
        "✨ Ez volt a glide: a húzásodból „%1$s” lett.",
        "✨ A mini nyelvi modell mostantól veled talál - több javaslat a sávban.",
    ),
    "values-ro": (
        "✨ Ceva copiat? Textul tău așteaptă în bară ca chip - atinge-l pentru a-l lipi.",
        "✨ Căutare de emoji: scrie un nume în panou și apar emoji-urile potrivite.",
        "✨ Bara îți sugerează următorul cuvânt - o simplă atingere este suficientă.",
        "✨ De acum %1$s - AdaptKey a urmat schimbarea ta de limbă. Glisează pe bara de spațiu pentru a schimba manual.",
        "✨ Asta a fost glide: glisarea ta a devenit „%1$s”.",
        "✨ Mini-modelul de limbă ghicește acum cu tine - mai multe sugestii în bară.",
    ),
    "values-hr": (
        "✨ Nešto kopirano? Vaš tekst čeka na traci prijedloga kao chip - dodirnite za lijepljenje.",
        "✨ Pretraga emojija: upišite naziv u panel i pojavit će se odgovarajući emojiji.",
        "✨ Traka prijedloga predlaže vašu sljedeću riječ - dovoljan je dodir.",
        "✨ Od sada %1$s - AdaptKey slijedio je vašu promjenu jezika. Prevucite po razmaku za ručnu promjenu.",
        "✨ To je bio glide: vaš potez postao je „%1$s”.",
        "✨ Mini jezični model sada pogađa s vama - više prijedloga na traci.",
    ),
    "values-bs": (
        "✨ Nešto kopirano? Vaš tekst čeka u traci prijedloga kao čip - dodirnite za lijepljenje.",
        "✨ Pretraga emojija: ukucajte naziv u panel i pojavit će se odgovarajući emoji.",
        "✨ Traka prijedloga predlaže vašu sljedeću riječ - dovoljan je dodir.",
        "✨ Od sada %1$s - AdaptKey pratio je vašu promjenu jezika. Prevucite po razmaku za ručnu promjenu.",
        "✨ To je bio glide: vaš pokret postao je „%1$s“.",
        "✨ Mini jezični model sada pogađa s vama - više prijedloga u traci.",
    ),
    "values-da": (
        "✨ Noget kopieret? Din tekst venter i forslagslinjen som chip - tryk for at indsætte.",
        "✨ Emoji-søgning: skriv et navn i panelet, og de matchende emojis vises.",
        "✨ Linjen foreslår dit næste ord - ét tryk er nok.",
        "✨ Fra nu af %1$s - AdaptKey fulgte dit sprogskifte. Stryg på mellemrumstasten for at skifte manuelt.",
        "✨ Det var glide: dit strøg blev »%1$s«.",
        "✨ Den lille sprogmodel gætter nu med - flere forslag i forslagslinjen.",
    ),
    "values-nb": (
        "✨ Noe kopiert? Teksten din venter i forslagsraden som en chip - trykk for å lime inn.",
        "✨ Emoji-søk: skriv et navn i panelet, så vises samsvarende emojier.",
        "✨ Raden foreslår ditt neste ord - ett trykk er nok.",
        "✨ Fra nå av %1$s - AdaptKey fulgte språkbyttet ditt. Sveip på mellomromstasten for å bytte manuelt.",
        "✨ Det var glide: sveipet ditt ble «%1$s».",
        "✨ Den lille språkmodellen gjetter nå med deg - flere forslag i forslagsraden.",
    ),
    "values-sv": (
        "✨ Något kopierat? Din text väntar i förslagsfältet som ett chip - tryck för att klistra in.",
        "✨ Emoji-sökning: skriv ett namn i panelen så visas matchande emojis.",
        "✨ Fältet föreslår ditt nästa ord - ett tryck räcker.",
        "✨ Från och med nu %1$s - AdaptKey följde ditt språkbyte. Svep på mellanslagstangenten för att byta manuellt.",
        "✨ Det var glide: ditt svep blev ”%1$s”.",
        "✨ Den lilla språkmodellen gissar nu med dig - fler förslag i förslagsfältet.",
    ),
    "values-fi": (
        "✨ Jotain kopioitu? Tekstisi odottaa ehdotuspalkissa chipinä - liitä napauttamalla.",
        "✨ Emoji-haku: kirjoita nimi paneeliin, ja sopivat emojit ilmestyvät.",
        "✨ Palkki ehdottaa seuraavan sanasi - napautus riittää.",
        "✨ Tästä eteenpäin %1$s - AdaptKey seurasi kielenvaihtoasi. Vaihda käsin pyyhkäisemällä välilyöntinäppäimellä.",
        "✨ Se oli glide: pyyhkäisystäsi tuli ”%1$s”.",
        "✨ Minikielimalli arvaa nyt kanssasi - lisää ehdotuksia palkissa.",
    ),
    "values-et": (
        "✨ Midagi kopeeritud? Sinu tekst ootab soovitusribal killuna - kleebimiseks puuduta.",
        "✨ Emoji-otsing: kirjuta paneelile nimi ja ilmuvad sobivad emojid.",
        "✨ Riba soovitab sinu järgmist sõna - piisab puudutusest.",
        "✨ Alates nüüdsest %1$s - AdaptKey järgis sinu keele vahetust. Käsitsi vahetamiseks pühkige tühikuklahvil.",
        "✨ See oli glide: sinu pühkimisest sai „%1$s“.",
        "✨ Minikeelemudel arvab nüüd sinuga kaasa - rohkem soovitusi ribal.",
    ),
    "values-lv": (
        "✨ Kaut kas nokopēts? Jūsu teksts gaida ieteikumu joslā kā chip - pieskarieties, lai ielīmētu.",
        "✨ Emocijzīmju meklēšana: ierakstiet nosaukumu panelī, un parādīsies atbilstošās emocijzīmes.",
        "✨ Josla ieteic jūsu nākamo vārdu - pietiek ar pieskārienu.",
        "✨ No šī brīža %1$s - AdaptKey sekoja jūsu valodas maiņai. Manuālai maiņai velciet pa atstarpes taustiņu.",
        "✨ Tas bija glide: jūsu vilkums kļuva par “%1$s”.",
        "✨ Mini valodas modelis tagad min kopā ar jums - vairāk ieteikumu joslā.",
    ),
    "values-lt": (
        "✨ Ką nors nukopijuota? Jūsų tekstas laukia siūlymų juostoje kaip chip - įklijuoti palieskite.",
        "✨ Emojių paieška: įrašykite pavadinimą į skydą ir pasirodys atitinkamos emoji.",
        "✨ Juosta siūlo jūsų kitą žodį - užtenka paliesti.",
        "✨ Nuo šiol %1$s - AdaptKey sekė jūsų kalbos pakeitimą. Rankiniu būdu pakeisti - perbraukite tarpo klavišą.",
        "✨ Tai buvo glide: jūsų brūkšnys tapo „%1$s“.",
        "✨ Mini kalbos modelis dabar spėja kartu su jumis - daugiau pasiūlymų juostoje.",
    ),
    "values-el": (
        "✨ Κάτι αντιγράφηκε; Το κείμενό σας περιμένει στη μπάρα ως chip - αγγίξτε για επικόλληση.",
        "✨ Αναζήτηση emoji: πληκτρολογήστε ένα όνομα στο πάνελ και εμφανίζονται τα αντίστοιχα emoji.",
        "✨ Η μπάρα προτείνει την επόμενη λέξη σας - ένα άγγιγμα αρκεί.",
        "✨ Από εδώ και στο εξής %1$s - το AdaptKey ακολούθησε την αλλαγή γλώσσας. Σαρώστε το πλήκτρο διαστήματος για χειροκίνητη αλλαγή.",
        "✨ Αυτό ήταν glide: η σάρωσή σας έγινε «%1$s».",
        "✨ Το μίνι γλωσσικό μοντέλο μαντεύει πλέον μαζί σας - περισσότερες προτάσεις στη μπάρα.",
    ),
    "values-tr": (
        "✨ Bir şey mi kopyaladınız? Metniniz çubukta çip olarak bekliyor - yapıştırmak için dokunun.",
        "✨ Emoji arama: panelde bir ad yazın, eşleşen emojiler görünür.",
        "✨ Çubuk bir sonraki kelimenizi öneriyor - dokunmanız yeterli.",
        "✨ Artık %1$s - AdaptKey dil değişiminizi izledi. Elle değiştirmek için boşluk tuşuna kaydırın.",
        "✨ Bu glide'ydi: kaydırmanız “%1$s” oldu.",
        "✨ Mini dil modeli artık sizinle tahmin ediyor - çubukta daha fazla öneri.",
    ),
    "values-az": (
        "✨ Bir şey kopyalanıb? Mətniniz təklif panelində çip kimi gözləyir - yapışdırmaq üçün toxunun.",
        "✨ Emoji axtarışı: paneldə bir ad yazın, uyğun emojilər görünür.",
        "✨ Panel növbəti sözünüzü təklif edir - toxunmaq kifayətdir.",
        "✨ Bundan sonra %1$s - AdaptKey dil dəyişmənizi izlədi. Əl ilə dəyişmək üçün boşluq düyməsində sürüşdürün.",
        "✨ Bu glide idi: sürüşdürməniz «%1$s» oldu.",
        "✨ Mini dil modeli artıq sizinlə birlikdə tapanır - paneldə daha çox təklif.",
    ),
    "values-id": (
        "✨ Ada yang disalin? Teks Anda menunggu di bilah sebagai chip - ketuk untuk menempel.",
        "✨ Pencarian emoji: ketik sebuah nama di panel dan emoji yang cocok muncul.",
        "✨ Bilah menyarankan kata berikutnya Anda - cukup ketuk.",
        "✨ Mulai sekarang %1$s - AdaptKey mengikuti pergantian bahasa Anda. Geser pada bilah spasi untuk beralih manual.",
        "✨ Itu adalah glide: usapan Anda menjadi “%1$s”.",
        "✨ Model bahasa mini sekarang menebak bersama Anda - lebih banyak saran di bilah.",
    ),
    "values-ms": (
        "✨ Ada yang disalin? Teks anda menunggu di bar cadangan sebagai chip - sentuh untuk menampal.",
        "✨ Carian emoji: taip satu nama dalam panel dan emoji yang sepadan akan muncul.",
        "✨ Bar mencadangkan perkataan seterusnya anda - sentuh sahaja.",
        "✨ Mulai sekarang %1$s - AdaptKey mengikut pertukaran bahasa anda. Leret pada bar ruang untuk menukar secara manual.",
        "✨ Itu ialah glide: leretan anda menjadi “%1$s”.",
        "✨ Model bahasa mini kini meneka bersama anda - lebih banyak cadangan dalam bar.",
    ),
    "values-fil": (
        "✨ May nakopya? Ang teksto mo ay naghihintay sa bar bilang chip - pindutin para i-paste.",
        "✨ Paghahanap ng emoji: mag-type ng pangalan sa panel at lalabas ang katugmang emoji.",
        "✨ Inirerekomenda ng bar ang susunod mong salita - isang pindot lang.",
        "✨ Mula ngayon %1$s - sinunod ng AdaptKey ang paglipat mo ng wika. I-swipe sa space bar para manuwal na magpalit.",
        "✨ Iyon ay glide: naging “%1$s” ang iyong swipe.",
        "✨ Gumagaya na ang mini language model - mas maraming suhestiyon sa bar.",
    ),
    "values-sw": (
        "✨ Umecopy kitu? Maandishi yako yanaksubiri kwenye ukanda kama chip - gusa kubandika.",
        "✨ Utafutaji wa emoji: andika jina kwenye paneli na emoji zinazofanaka zitaonekana.",
        "✨ Ukanda unapendekeza neno lako lijalo - kugusa kunatosha.",
        "✨ Kuanzia sasa %1$s - AdaptKey imefuata mabadiliko yako ya lugha. Sogeza kwenye kitufe cha nafasi kubadilisha kwa mkono.",
        "✨ Hiku kilikuwa glide: kusogeza kwako kimewa “%1$s”.",
        "✨ Mfumo mdogo wa lugha sasa unagessa pamoja nawe - mapendekezo zaidi kwenye ukanda.",
    ),
    "values-uz": (
        "✨ Biror narsa nusxalandimi? Matningiz taklif panelida chip sifatida kutmoqda - qo‘yish uchun bosing.",
        "✨ Emoji qidiruv: panelda bir nom yozing va mos emojilar paydo bo‘ladi.",
        "✨ Panel keyingi so‘zingizni taklif qiladi - bosish kifaya.",
        "✨ Endilikda %1$s - AdaptKey til almashganuvingizni kuzatdi. Qo‘lda almashtirish uchun probeldan suring.",
        "✨ Bu glide edi: suringiz “%1$s” bo‘ldi.",
        "✨ Mini til modeli endi siz bilan birga topadi - panelda ko‘proq takliflar.",
    ),
}

NAMES = [
    "d619_tip_clipboard_chip",
    "d620_tip_emoji_search_chip",
    "d621_tip_nextword_chip",
    "d622_tip_language_chip",
    "d623_tip_glide_chip",
    "d624_tip_tier3_chip",
]


def escape(value: str) -> bytes:
    return value.encode("utf-8").replace(b"\\", b"\\\\").replace(b"'", b"\\'")


translated_dirs = sorted(STRINGS.keys())
locale_dirs = sorted(
    p.name for p in RES.iterdir()
    if p.is_dir() and p.name.startswith("values-") and p.name != "values-night"
)

missing = set(locale_dirs) - set(translated_dirs)
extra = set(translated_dirs) - set(locale_dirs)
if missing or extra:
    print(f"locale mismatch: missing={sorted(missing)} extra={sorted(extra)}")
    sys.exit(1)

for locale, values in STRINGS.items():
    assert len(values) == len(NAMES), f"{locale}: {len(values)} values for {len(NAMES)} names"
    path = RES / locale / "strings.xml"
    # Byte-level, deliberately - see scratchpad/d559_strings.py (universal newlines would rewrite
    # the whole file; the repo files are CRLF-dominant with tolerated LF leftovers).
    data = path.read_bytes()
    additions = b""
    for name, value in zip(NAMES, values):
        marker = f'name="{name}"'.encode("utf-8")
        if marker in data:
            print(f"{locale}: {name} already present, skipping")
            continue
        additions += f'    <string name="{name}">'.encode("utf-8") + escape(value) + b"</string>\r\n"
    if additions:
        closing = b"</resources>"
        assert closing in data, f"{locale}: no closing resources tag"
        idx = data.rindex(closing)
        data = data[:idx] + additions + data[idx:]
        path.write_bytes(data)
        print(f"{locale}: {NAMES[0]} (+{len(NAMES)}) added")

print("done")
