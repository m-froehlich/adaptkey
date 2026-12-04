# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-625 string pass: the onboarding GESTURES step - title + one multi-line body (the five
# everyday gestures as bullets plus the dezent pointer to the overview page), for the English
# reference (already added by hand to values/strings.xml) plus all 31 translation directories
# (per the standing D-478 rule; drafts). Idempotent per name. Run from the repo root:
# python scratchpad/d625_onboarding_strings.py
#
# The body strings keep the \\n line structure and the bullet characters - translators carry
# them over per locale, the overview page is referenced by its localized name where one exists.
# Byte-level insertion (see scratchpad/d559_strings.py for the CRLF rationale).

from pathlib import Path
import sys

sys.stdout.reconfigure(encoding="utf-8")

RES = Path("app/src/main/res")

# locale -> (title, body)
STRINGS = {
    "values-de": (
        "Gesten: eine Wisch genügt",
        "AdaptKey ist voller Gesten - die fünf für jeden Tag:\\n• Über die Tastatur wischen: zwischen Buchstaben und Zahlen/Symbolen wechseln\\n• Auf der Entfernen-Taste wischen: das ganze Wort löschen\\n• Die Leertaste halten: Cursor und Auswahl steuern\\n• Auf der Leertaste wischen: die Sprache wechseln\\n• Nach unten wischen: die Tastatur ausblenden\\n\\nMehr Gesten und Tricks stehen auf der „Was AdaptKey alles kann“-Seite (in den Einstellungen).",
    ),
    "values-fr": (
        "Gestes : un seul geste suffit",
        "AdaptKey est plein de gestes - les cinq de chaque jour :\\n• Balayer le clavier : basculer entre lettres et chiffres/symboles\\n• Balayer sur retour arrière : supprimer tout le mot\\n• Maintenir la barre d'espace : contrôler le curseur et la sélection\\n• Balayer sur la barre d'espace : changer de langue\\n• Balayer vers le bas : masquer le clavier\\n\\nD'autres gestes et astuces se trouvent sur la page « Ce qu'AdaptKey sait faire » (dans les réglages).",
    ),
    "values-es": (
        "Gestos: un deslizamiento basta",
        "AdaptKey está lleno de gestos - los cinco de cada día:\\n• Desliza sobre el teclado: cambia entre letras y números/símbolos\\n• Desliza sobre retroceso: borra la palabra entera\\n• Mantén la barra espaciadora: controla cursor y selección\\n• Desliza sobre la barra espaciadora: cambia el idioma\\n• Desliza hacia abajo: oculta el teclado\\n\\nMás gestos y trucos viven en la página \"Lo que AdaptKey puede hacer\" (en los ajustes).",
    ),
    "values-it": (
        "Gesti: uno swipe basta",
        "AdaptKey è pieno di gesti - i cinque di ogni giorno:\\n• Scorri sulla tastiera: passa tra lettere e numeri/simboli\\n• Scorri su backspace: cancella la parola intera\\n• Tieni premuta la barra spaziatrice: controlla cursore e selezione\\n• Scorri sulla barra spaziatrice: cambia lingua\\n• Scorri verso il basso: nascondi la tastiera\\n\\nAltri gesti e trucchi sono nella pagina \"Cosa sa fare AdaptKey\" (nelle impostazioni).",
    ),
    "values-pt": (
        "Gestos: um gesto basta",
        "O AdaptKey está cheio de gestos - os cinco de todos os dias:\\n• Deslize sobre o teclado: alterne entre letras e números/símbolos\\n• Deslize sobre o backspace: apaga a palavra inteira\\n• Mantenha a barra de espaço: controla cursor e seleção\\n• Deslize na barra de espaço: muda o idioma\\n• Deslize para baixo: esconde o teclado\\n\\nMais gestos e truques estão na página \"O que o AdaptKey sabe fazer\" (nas definições).",
    ),
    "values-nl": (
        "Gebaren: één swipe is genoeg",
        "AdaptKey staat vol met gebaren - de vijf van elke dag:\\n• Veeg over het toetsenbord: wissel tussen letters en cijfers/symbolen\\n• Veeg op backspace: verwijder het hele woord\\n• Houd de spatiebalk ingedrukt: bedien cursor en selectie\\n• Veeg op de spatiebalk: wissel van taal\\n• Veeg naar beneden: verberg het toetsenbord\\n\\nMeer gebaren en trucjes staan op de pagina \"Wat AdaptKey kan\" (in de instellingen).",
    ),
    "values-ru": (
        "Жесты: один росчерк достаточен",
        "AdaptKey полон жестов - пять на каждый день:\\n• Смахните по клавиатуре: переключение между буквами и цифрами/символами\\n• Смахните по backspace: удалить всё слово\\n• Удерживайте пробел: управление курсором и выделением\\n• Смахните по пробелу: сменить язык\\n• Смахните вниз: скрыть клавиатуру\\n\\nБольше жестов и хитростей - на странице «Что умеет AdaptKey» (в настройках).",
    ),
    "values-uk": (
        "Жести: один змах достатньо",
        "AdaptKey повний жестів - п'ять на щодня:\\n• Змахніть по клавіатурі: перемикання між буквами та цифрами/символами\\n• Змахніть по backspace: видалити ціле слово\\n• Утримуйте пробіл: керування курсором і виділенням\\n• Змахніть по пробілу: змінити мову\\n• Змахніть вниз: сховати клавіатуру\\n\\nБільше жестів і хитрощів - на сторінці «Що вміє AdaptKey» (у налаштуваннях).",
    ),
    "values-sr": (
        "Гестови: један потез је довољан",
        "AdaptKey је пун гестова - пет за сваки дан:\\n• Превуците по тастатури: пребацивање између слова и бројева/симбола\\n• Превуците по backspace: брише целу реч\\n• Држите размак: управљање курсором и селекцијом\\n• Превуците по размаку: промена језика\\n• Превуците надоле: сакријте тастатуру\\n\\nВише гестова и трикова - на страници „Шта AdaptKey уме“ (у подешавањима).",
    ),
    "values-pl": (
        "Gesty: jedno przesunięcie wystarczy",
        "AdaptKey pełen jest gestów - pięć na każdy dzień:\\n• Przesuń po klawiaturze: przełączanie między literami a cyframi/symbolami\\n• Przesuń po backspace: usuwa całe słowo\\n• Przytrzymaj spację: sterowanie kursorem i zaznaczeniem\\n• Przesuń po spacji: zmiana języka\\n• Przesuń w dół: ukryj klawiaturę\\n\\nWięcej gestów i trików na stronie „Co potrafi AdaptKey” (w ustawieniach).",
    ),
    "values-cs": (
        "Gesta: jedno přejetí stačí",
        "AdaptKey je plný gest - pět pro každý den:\\n• Přejeďte po klávesnici: přepínání mezi písmeny a číslicemi/symboly\\n• Přejeďte po backspace: smaže celé slovo\\n• Podržte mezerník: ovládání kurzoru a výběru\\n• Přejeďte po mezerníku: změna jazyka\\n• Přejeďte dolů: skryje klávesnici\\n\\nVíce gest a triků na stránce „Co umí AdaptKey“ (v nastavení).",
    ),
    "values-sk": (
        "Gestá: jedno prejdenie stačí",
        "AdaptKey je plný gest - päť na každý deň:\\n• Prejdite po klávesnici: prepínanie medzi písmenami a číslami/symbolmi\\n• Prejdite po backspace: zmaže celé slovo\\n• Podržte medzerník: ovládanie kurzoru a výberu\\n• Prejdite po medzerníku: zmena jazyka\\n• Prejdite dole: skryje klávesnicu\\n\\nViac gest a trikov na stránke „Čo vie AdaptKey“ (v nastaveniach).",
    ),
    "values-hu": (
        "Gesztusok: egy húzás elég",
        "Az AdaptKey tele van gesztusokkal - az öt minden napra:\\n• Húzz végig a billentyűzeten: váltás betűk és számok/szimbólumok között\\n• Húzz a backspace-en: az egész szót törli\\n• Tartsd lenyomva a szóközt: kurzor és kijelölés irányítása\\n• Húzz a szóközön: nyelv váltása\\n• Húzz lefelé: elrejti a billentyűzetet\\n\\nTöbb gesztus és trükk a „Mit tud az AdaptKey” oldalon (a beállításokban).",
    ),
    "values-ro": (
        "Geste: o singură glisare este suficientă",
        "AdaptKey este plin de geste - cele cinci de fiecare zi:\\n• Glisează peste tastatură: comută între litere și cifre/simboluri\\n• Glisează pe backspace: șterge tot cuvântul\\n• Ține apăsată bara de spațiu: controlează cursorul și selecția\\n• Glisează pe bara de spațiu: schimbă limba\\n• Glisează în jos: ascunde tastatura\\n\\nMai multe geste și trucuri pe pagina „Ce poate face AdaptKey” (în setări).",
    ),
    "values-hr": (
        "Geste: jedan potez je dovoljan",
        "AdaptKey pun je gesta - pet za svaki dan:\\n• Prevucite po tipkovnici: prebacivanje između slova i brojeva/simbola\\n• Prevucite po backspace: briše cijelu riječ\\n• Držite razmaknicu: upravljanje kursorom i odabirom\\n• Prevucite po razmaku: promjena jezika\\n• Prevucite dolje: sakrijte tipkovnicu\\n\\nViše gesta i trikova na stranici „Što AdaptKey umije” (u postavkama).",
    ),
    "values-bs": (
        "Geste: jedan potez je dovoljan",
        "AdaptKey pun je gestova - pet za svaki dan:\\n• Prevucite po tastaturi: prebacivanje između slova i brojeva/simbola\\n• Prevucite po backspace: briše cijelu riječ\\n• Držite razmak: upravljanje kursorom i selekcijom\\n• Prevucite po razmaku: promjena jezika\\n• Prevucite dolje: sakrijte tastaturu\\n\\nViše gestova i trikova na stranici „Šta AdaptKey umije” (u postavkama).",
    ),
    "values-da": (
        "Gesturer: ét strøg er nok",
        "AdaptKey er fuldt af gesturer - de fem til hver dag:\\n• Stryg hen over tastaturet: skift mellem bogstaver og tal/symboler\\n• Stryg på slettetasten: sletter hele ordet\\n• Hold mellemrumstasten: styr markør og markering\\n• Stryg på mellemrumstasten: skift sprog\\n• Stryg nedad: skjul tastaturet\\n\\nFlere gesturer og tricks på siden \"Hvad AdaptKey kan\" (i indstillingerne).",
    ),
    "values-nb": (
        "Gesturer: ett sveip er nok",
        "AdaptKey er fullt av gesturer - de fem til hver dag:\\n• Sveip over tastaturet: bytt mellom bokstaver og tall/symboler\\n• Sveip på slettetasten: sletter hele ordet\\n• Hold mellomromstasten: styr markør og utvalg\\n• Sveip på mellomromstasten: bytt språk\\n• Sveip nedover: skjul tastaturet\\n\\nFlere gesturer og triks på siden \"Hva AdaptKey kan\" (i innstillingene).",
    ),
    "values-sv": (
        "Gester: ett svep räcker",
        "AdaptKey är fullt av gester - de fem varje dag:\\n• Svep över tangentbordet: växla mellan bokstäver och siffror/symboler\\n• Svep på backstegstangenten: raderar hela ordet\\n• Håll mellanslagstangenten: styr markör och markering\\n• Svep på mellanslagstangenten: byt språk\\n• Svep nedåt: dölj tangentbordet\\n\\nFler gester och trick finns på sidan \"Vad AdaptKey kan\" (i inställningarna).",
    ),
    "values-fi": (
        "Eleet: yksi pyyhkäisy riittää",
        "AdaptKey on täynnä eleitä - viisi jokaiselle päivälle:\\n• Pyyhkäise näppäimistön yli: vaihto kirjainten ja lukujen/symbolien välillä\\n• Pyyhkäise askelpalauttimella: poistaa koko sanan\\n• Pidä välilyöntiä painettuna: ohjaa kohdistinta ja valintaa\\n• Pyyhkäise välilyönnillä: vaihda kieltä\\n• Pyyhkäise alaspäin: piilota näppäimistö\\n\\nLisää eleitä ja niksejä sivulla \"Mitä AdaptKey osaa\" (asetuksissa).",
    ),
    "values-et": (
        "Gestid: üks pühkimine piisab",
        "AdaptKey on gestidest täis - viis iga päeva jaoks:\\n• Pühkige klaviatuuril: lülitumine tähtede ja numbride/sümbolite vahel\\n• Pühkige backspace'il: kustutab terve sõna\\n• Hoidke tühikuklahvi all: juhib kursorit ja valikut\\n• Pühkige tühikuklahvil: vahetab keelt\\n• Pühkige allapoole: peidab klaviatuuri\\n\\nRohkem geste ja trikke lehel \"Mida AdaptKey oskab\" (seadetes).",
    ),
    "values-lv": (
        "Gesti: viens vilciens pietiek",
        "AdaptKey ir pilns ar gestiem - pieci katrai dienai:\\n• Velciet pa tastatūru: pārslēgšanās starp burtiem un cipariem/simboliem\\n• Velciet pa atkāpšanas taustiņu: izdzēš visu vārdu\\n• Turiet atstarpes taustiņu: vada kursoru un iezīmēšanu\\n• Velciet pa atstarpes taustiņu: maina valodu\\n• Velciet uz leju: paslēpj tastatūru\\n\\nVairāk gestu un triku lapā „Ko prot AdaptKey” (iestatījumos).",
    ),
    "values-lt": (
        "Gestai: vienas brūkšnas pakanka",
        "AdaptKey pilnas gestų - penki kiekvienai dienai:\\n• Perbraukite klaviatūra: perjungimas tarp raidžių ir skaičių/simbolių\\n• Perbraukite backspace: ištrina visą žodį\\n• Laikykite tarpo klavišą: valdo žymeklį ir žymėjimą\\n• Perbraukite tarpo klavišu: keičia kalbą\\n• Perbraukite žemyn: paslepia klaviatūrą\\n\\nDaugiau gestų ir gudrybių puslapyje „Ką moka AdaptKey“ (nustatymuose).",
    ),
    "values-el": (
        "Χειρονομίες: μία σάρωση αρκεί",
        "Το AdaptKey είναι γεμάτο χειρονομίες - τις πέντε για κάθε μέρα:\\n• Σαρώστε πάνω από το πληκτρολόγιο: εναλλαγή μεταξύ γραμμάτων και αριθμών/συμβόλων\\n• Σαρώστε στο backspace: σβήνει ολόκληρη τη λέξη\\n• Κρατήστε το πλήκτρο διαστήματος: έλεγχος δρομέα και επιλογής\\n• Σαρώστε στο πλήκτρο διαστήματος: αλλαγή γλώσσας\\n• Σαρώστε προς τα κάτω: απόκρυψη του πληκτρολογίου\\n\\nΠερισσότερες χειρονομίες και κόλπα στη σελίδα «Τι μπορεί το AdaptKey» ( στις ρυθμίσεις).",
    ),
    "values-tr": (
        "Hareketler: tek kaydırma yeter",
        "AdaptKey hareketlerle dolu - her günün beş tanesi:\\n• Klavyenin üzerinden kaydırın: harfler ve rakamlar/simgeler arasında geçiş\\n• Backspace üzerinde kaydırın: bütün kelimeyi siler\\n• Boşluk tuşunu basılı tutun: imleç ve seçim kontrolü\\n• Boşluk tuşunda kaydırın: dili değiştirir\\n• Aşağı kaydırın: klavyeyi gizler\\n\\nDaha fazla hareket ve püf noktası \"AdaptKey neler yapabilir\" sayfasında (ayarlarda).",
    ),
    "values-az": (
        "Gestlər: bir sürüşdürmə kifayətdir",
        "AdaptKey gestlərlə dolu - hər günün beşi:\\n• Klaviaturada sürüşdürün: hərflər və rəqəmlər/simvollar arasında keçid\\n• Backspace-də sürüşdürün: bütün sözü silir\\n• Boşluq düyməsini basılı tutun: kursoru və seçimi idarə edir\\n• Boşluq düyməsində sürüşdürün: dili dəyişir\\n• Aşağı sürüşdürün: klaviaturanı gizlədir\\n\\nDaha çox gest və fəndlər \"AdaptKey nələr edə bilir\" səhifəsində (tənzimləmələrdə).",
    ),
    "values-id": (
        "Gestur: satu usapan cukup",
        "AdaptKey penuh dengan gestur - lima untuk setiap hari:\\n• Usap di papan ketik: beralih antara huruf dan angka/simbol\\n• Usap di backspace: menghapus satu kata penuh\\n• Tahan bilah spasi: mengatur kursor dan seleksi\\n• Usap di bilah spasi: mengganti bahasa\\n• Usap ke bawah: sembunyikan papan ketik\\n\\nGestur dan trik lainnya ada di halaman \"Apa yang bisa AdaptKey\" (di pengaturan).",
    ),
    "values-ms": (
        "Gesti: satu leretan sahaja cukup",
        "AdaptKey penuh dengan gesti - lima untuk setiap hari:\\n• Leret di papan kekunci: bertukar antara huruf dan nombor/simbol\\n• Leret di backspace: memadam keseluruhan perkataan\\n• Tekan dan tahan bar ruang: kawal kursor dan pilihan\\n• Leret di bar ruang: tukar bahasa\\n• Leret ke bawah: sembunyikan papan kekunci\\n\\nLebih banyak gesti dan tip di halaman \"Apa yang AdaptKey boleh lakukan\" (dalam tetapan).",
    ),
    "values-fil": (
        "Mga galaw: isang swipe ay sapat na",
        "Puno ng galaw ang AdaptKey - ang lima para sa araw-araw:\\n• Mag-swipe sa keyboard: paglipat sa pagitan ng mga letra at numero/simbolo\\n• Mag-swipe sa backspace: buburahin ang buong salita\\n• Pindutin nang matagal ang space bar: pagkontrol ng cursor at selection\\n• Mag-swipe sa space bar: pagpalit ng wika\\n• Mag-swipe pababa: itago ang keyboard\\n\\nIba pang galaw at trick nasa page na \"Anong kayang gawin ng AdaptKey\" (sa mga setting).",
    ),
    "values-sw": (
        "Ishara: kusogeza mara moja kunatosha",
        "AdaptKey imejaa ishara - tano za kila siku:\\n• Sogeza kwenye kibodi: kubadiliana kati ya herufi na nambari/alama\\n• Sogeza kwenye backspace: kufuta neno zima\\n• Shikilia kitufe cha nafasi: kudhibiti kishazi na uteuzi\\n• Sogeza kwenye kitufe cha nafasi: kubadilisha lugha\\n• Sogeza chini: kuficha kibodi\\n\\nIshara na vifaa vingi zaidi viko kwenye ukurasa \"Vinachoweza AdaptKey\" (katika mipangilio).",
    ),
    "values-uz": (
        "Imo-ishoralar: bir surish kifaya",
        "AdaptKey imo-ishoralarga boy - har kunning beshitasi:\\n• Klaviaturada suriing: harflar va raqamlar/belgilar o‘rtasida o‘tish\\n• Backspace da suring: butun so‘zni o‘chiradi\\n• Probeldni bosib turing: kursor va tanlovni boshqaradi\\n• Probeldsuring: tilni almashtiradi\\n• Pastga suring: klaviaturani yashiradi\\n\\nBoshqa imo-ishoralar va fokuslar \"AdaptKey nimalar qila oladi\" sahifasida (sozlamalarda).",
    ),
}

NAMES = ["onboarding_gestures_title", "onboarding_gestures_body"]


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
