# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-626 string pass: the five gesture tips served by the D-626/D-627 queue (one per keyboard
# session for existing installs), for the English reference (already added by hand to
# values/strings.xml) plus all 31 translation directories (per the standing D-478 rule; drafts).
# Idempotent per name. Run from the repo root: python scratchpad/d626_gesture_strings.py
#
# Byte-level insertion (the D-559 lesson, see scratchpad/d559_strings.py).

from pathlib import Path
import sys

sys.stdout.reconfigure(encoding="utf-8")

RES = Path("app/src/main/res")

# locale -> (page swipe, word delete, cursor control, language swipe, dismiss)
STRINGS = {
    "values-de": (
        "✨ Wisch über die Tastatur - so wechselst du zwischen Buchstaben und Zahlen/Symbolen.",
        "✨ Auf ⌫ wischen löscht das ganze Wort - probier es aus!",
        "✨ Leertaste halten: Cursor und Auswahl lassen sich so präzise steuern.",
        "✨ Auf der Leertaste wischen wechselt die Sprache - ohne Menü.",
        "✨ Nach unten wischen blendet die Tastatur aus - ein Wisch, fertig.",
    ),
    "values-fr": (
        "✨ Balayez le clavier - voilà comment basculer entre lettres et chiffres/symboles.",
        "✨ Balayer sur retour arrière supprime tout le mot - essayez !",
        "✨ Maintenez la barre d'espace : curseur et sélection se contrôlent précisément ainsi.",
        "✨ Balayer sur la barre d'espace change la langue - sans menu.",
        "✨ Balayer vers le bas masque le clavier - un geste, c'est fait.",
    ),
    "values-es": (
        "✨ Desliza sobre el teclado - así cambias entre letras y números/símbolos.",
        "✨ Deslizar sobre retroceso borra la palabra entera - ¡pruébalo!",
        "✨ Mantén la barra espaciadora: cursor y selección se controlan con precisión así.",
        "✨ Deslizar sobre la barra espaciadora cambia el idioma - sin menús.",
        "✨ Deslizar hacia abajo oculta el teclado - un gesto y listo.",
    ),
    "values-it": (
        "✨ Scorri sulla tastiera - così passi tra lettere e numeri/simboli.",
        "✨ Scorrere su backspace cancella la parola intera - provalo!",
        "✨ Tieni premuta la barra spaziatrice: cursore e selezione si controllano con precisione.",
        "✨ Scorrere sulla barra spaziatrice cambia lingua - senza menu.",
        "✨ Scorrere verso il basso nasconde la tastiera - uno swipe e basta.",
    ),
    "values-pt": (
        "✨ Deslize sobre o teclado - assim alterna entre letras e números/símbolos.",
        "✨ Deslizar no backspace apaga a palavra inteira - experimente!",
        "✨ Mantenha a barra de espaço: cursor e seleção controlam-se com precisão assim.",
        "✨ Deslizar na barra de espaço muda o idioma - sem menus.",
        "✨ Deslizar para baixo esconde o teclado - um gesto e pronto.",
    ),
    "values-nl": (
        "✨ Veeg over het toetsenbord - zo wissel je tussen letters en cijfers/symbolen.",
        "✨ Veegen op backspace verwijdert het hele woord - probeer het uit!",
        "✨ Houd de spatiebalk vast: cursor en selectie laten zich zo precies bedienen.",
        "✨ Veegen op de spatiebalk wisselt de taal - zonder menu.",
        "✨ Naar beneden veegen verbergt het toetsenbord - één swipe, klaar.",
    ),
    "values-ru": (
        "✨ Смахните по клавиатуре - так переключаются между буквами и цифрами/символами.",
        "✨ Смахивание по backspace удаляет всё слово - попробуйте!",
        "✨ Удерживайте пробел: курсор и выделение управляются точно так.",
        "✨ Смахивание по пробелу меняет язык - без меню.",
        "✨ Смахивание вниз скрывает клавиатуру - один жест и готово.",
    ),
    "values-uk": (
        "✨ Змахніть по клавіатурі - так перемикаються між буквами та цифрами/символами.",
        "✨ Змах по backspace видаляє ціле слово - спробуйте!",
        "✨ Утримуйте пробіл: курсор і виділення керуються саме так.",
        "✨ Змах по пробілу змінює мову - без меню.",
        "✨ Змах вниз ховає клавіатуру - один жест і готово.",
    ),
    "values-sr": (
        "✨ Превуците по тастатури - тако пребацујете између слова и бројева/симбола.",
        "✨ Превлачење по backspace брише целу реч - испробајте!",
        "✨ Држите размак: курсор и селекција се тако прецизно управљају.",
        "✨ Превлачење по размаку мења језик - без менија.",
        "✨ Превлачење надоле сакрива тастатуру - један потез, готово.",
    ),
    "values-pl": (
        "✨ Przesuń po klawiaturze - tak przełączasz między literami a cyframi/symbolami.",
        "✨ Przesunięcie po backspace usuwa całe słowo - wypróbuj!",
        "✨ Przytrzymaj spację: kursor i zaznaczenie steruje się właśnie tak precyzyjnie.",
        "✨ Przesunięcie po spacji zmienia język - bez menu.",
        "✨ Przesunięcie w dół ukrywa klawiaturę - jedno przesunięcie i gotowe.",
    ),
    "values-cs": (
        "✨ Přejeďte po klávesnici - tak přepínáte mezi písmeny a číslicemi/symboly.",
        "✨ Přejetí po backspace smaže celé slovo - zkuste to!",
        "✨ Podržte mezerník: kurzor a výběr se ovládají právě tak přesně.",
        "✨ Přejetí po mezerníku změní jazyk - bez menu.",
        "✨ Přejetí dolů skryje klávesnici - jedno přejetí a hotovo.",
    ),
    "values-sk": (
        "✨ Prejdite po klávesnici - tak prepínate medzi písmenami a číslami/symbolmi.",
        "✨ Prejdenie po backspace zmaže celé slovo - skúste to!",
        "✨ Podržte medzerník: kurzor a výber sa ovládajú práve tak presne.",
        "✨ Prejdenie po medzerníku zmení jazyk - bez menu.",
        "✨ Prejdenie dole skryje klávesnicu - jedno prejdenie a hotovo.",
    ),
    "values-hu": (
        "✨ Húzz végig a billentyűzeten - így váltasz betűk és számok/szimbólumok között.",
        "✨ A backspace-en húzás az egész szót törli - próbáld ki!",
        "✨ Tartsd lenyomva a szóközt: kurzor és kijelölés így pontosan irányítható.",
        "✨ A szóközön húzás váltja a nyelvet - menü nélkül.",
        "✨ Lefelé húzás elrejti a billentyűzetet - egy húzás, kész.",
    ),
    "values-ro": (
        "✨ Glisează peste tastatură - așa comuți între litere și cifre/simboluri.",
        "✨ Glisarea pe backspace șterge tot cuvântul - încearcă!",
        "✨ Ține apăsată bara de spațiu: cursorul și selecția se controlează precis așa.",
        "✨ Glisarea pe bara de spațiu schimbă limba - fără meniu.",
        "✨ Glisarea în jos ascunde tastatura - o glisare, gata.",
    ),
    "values-hr": (
        "✨ Prevucite po tipkovnici - tako prebacujete između slova i brojeva/simbola.",
        "✨ Prevlačenje po backspace briše cijelu riječ - isprobajte!",
        "✨ Držite razmaknicu: kursor i odabir upravljaju se baš tako precizno.",
        "✨ Prevlačenje po razmaku mijenja jezik - bez izbornika.",
        "✨ Prevlačenje dolje skriva tipkovnicu - jedan potez, gotovo.",
    ),
    "values-bs": (
        "✨ Prevucite po tastaturi - tako prebacujete između slova i brojeva/simbola.",
        "✨ Prevlačenje po backspace briše cijelu riječ - isprobajte!",
        "✨ Držite razmak: kursor i selekcija upravljaju se baš tako precizno.",
        "✨ Prevlačenje po razmaku mijenja jezik - bez menija.",
        "✨ Prevlačenje dolje sakriva tastaturu - jedan potez, gotovo.",
    ),
    "values-da": (
        "✨ Stryg hen over tastaturet - sådan skifter du mellem bogstaver og tal/symboler.",
        "✨ At stryge på slettetasten sletter hele ordet - prøv det!",
        "✨ Hold mellemrumstasten nede: markør og markering styres præcis sådan.",
        "✨ At stryge på mellemrumstasten skifter sprog - uden menu.",
        "✨ At stryge nedad skjuler tastaturet - ét strøg, færdig.",
    ),
    "values-nb": (
        "✨ Sveip over tastaturet - slik bytter du mellom bokstaver og tall/symboler.",
        "✨ Å sveipe på slettetasten sletter hele ordet - prøv det!",
        "✨ Hold mellomromstasten inne: markør og utvalg styres presist slik.",
        "✨ Å sveipe på mellomromstasten bytter språk - uten meny.",
        "✨ Å sveipe nedover skjuler tastaturet - ett sveip, ferdig.",
    ),
    "values-sv": (
        "✨ Svep över tangentbordet - så växlar du mellan bokstäver och siffror/symboler.",
        "✨ Att svepa på backstegstangenten raderar hela ordet - testa!",
        "✨ Håll mellanslagstangenten: markör och markering styrs precis så.",
        "✨ Att svepa på mellanslagstangenten byter språk - utan meny.",
        "✨ Att svepa nedåt döljer tangentbordet - ett svep, klart.",
    ),
    "values-fi": (
        "✨ Pyyhkäise näppäimistön yli - näin vaihdat kirjainten ja lukujen/symbolien välillä.",
        "✨ Pyyhkäisy askelpalauttimella poistaa koko sanan - kokeile!",
        "✨ Pidä välilyöntiä painettuna: kohdistinta ja valintaa ohjataan niin tarkasti.",
        "✨ Pyyhkäisy välilyönnillä vaihtaa kieltä - ilman valikkoa.",
        "✨ Pyyhkäisy alaspäin piilottaa näppäimistön - yksi pyyhkäisy, valmista.",
    ),
    "values-et": (
        "✨ Pühkige klaviatuuril - nii vahetate tähtede ja numbride/sümbolite vahel.",
        "✨ Pühkimine backspace'il kustutab terve sõna - proovige!",
        "✨ Hoidke tühikuklahvi all: kursorit ja valikut saab nii täpselt juhtida.",
        "✨ Pühkimine tühikuklahvil vahetab keelt - ilma menüüta.",
        "✨ Pühkimine allapoole peidab klaviatuuri - üks pühkimus, valmis.",
    ),
    "values-lv": (
        "✨ Velciet pa tastatūru - tā pārslēdzaties starp burtiem un cipariem/simboliem.",
        "✨ Vilkošana pa atkāpšanas taustiņu izdzēš visu vārdu - pamēģiniet!",
        "✨ Turiet atstarpes taustiņu: kursors un iezīmējums šādi precīzi vadās.",
        "✨ Vilkošana pa atstarpes taustiņu maina valodu - bez izvēlnes.",
        "✨ Vilkošana uz leju paslēpj tastatūru - viens vilciens, gatavs.",
    ),
    "values-lt": (
        "✨ Perbraukite klaviatūra - taip perjungiate tarp raidžių ir skaičių/simbolių.",
        "✨ Perbraukimas po backspace ištrina visą žodį - išbandykite!",
        "✨ Laikykite tarpo klavišą: žymeklis ir žymėjimas taip valdomi tiksliai.",
        "✨ Perbraukimas po tarpo klavišu keičia kalbą - be meniu.",
        "✨ Perbraukimas žemyn slepia klaviatūrą - vienas brūkšnys, baigta.",
    ),
    "values-el": (
        "✨ Σαρώστε πάνω από το πληκτρολόγιο - έτσι εναλλάσσετε γράμματα και αριθμούς/σύμβολα.",
        "✨ Σάρωση στο backspace σβήνει ολόκληρη τη λέξη - δοκιμάστε το!",
        "✨ Κρατήστε το πλήκτρο διαστήματος: δρομέας και επιλογή ελέγχονται ακριβώς έτσι.",
        "✨ Σάρωση στο πλήκτρο διαστήματος αλλάζει γλώσσα - χωρίς μενού.",
        "✨ Σάρωση προς τα κάτω κρύβει το πληκτρολόγιο - μία σάρωση, τέλος.",
    ),
    "values-tr": (
        "✨ Klavyenin üzerinden kaydırın - harfler ile rakamlar/simgeler arasında böyle geçersiniz.",
        "✨ Backspace üzerinde kaydırmak bütün kelimeyi siler - deneyin!",
        "✨ Boşluk tuşunu basılı tutun: imleç ve seçim böyle hassas biçimde kontrol edilir.",
        "✨ Boşluk tuşunda kaydırmak dili değiştirir - menü gerekmez.",
        "✨ Aşağı kaydırmak klavyeyi gizler - tek kaydırma, tamam.",
    ),
    "values-az": (
        "✨ Klaviaturada sürüşdürün - hərflər və rəqəmlər/simvollar arasında belə keçirsiniz.",
        "✨ Backspace-də sürüşdürmə bütün sözü silir - sınayın!",
        "✨ Boşluq düyməsini basılı tutun: kursor və seçim belə dəqiq idarə olunur.",
        "✨ Boşluq düyməsində sürüşdürmə dili dəyişir - menyusuz.",
        "✨ Aşağı sürüşdürmə klaviaturanı gizlədir - bir sürüşdürmə, hazır.",
    ),
    "values-id": (
        "✨ Usap di papan ketik - begitulah cara beralih antara huruf dan angka/simbol.",
        "✨ Mengusap di backspace menghapus satu kata penuh - coba saja!",
        "✨ Tahan bilah spasi: kursor dan seleksi bisa diatur presisi seperti itu.",
        "✨ Mengusap di bilah spasi mengganti bahasa - tanpa menu.",
        "✨ Mengusap ke bawah menyembunyikan papan ketik - satu usapan, selesai.",
    ),
    "values-ms": (
        "✨ Leret di papan kekunci - begitulah anda bertukar antara huruf dan nombor/simbol.",
        "✨ Meleret di backspace memadam keseluruhan perkataan - cuba!",
        "✨ Tekan dan tahan bar ruang: kursor dan pilihan dikawal dengan tepi begitu.",
        "✨ Meleret di bar ruang menukar bahasa - tanpa menu.",
        "✨ Meleret ke bawah menyembunyikan papan kekunci - satu leretan, siap.",
    ),
    "values-fil": (
        "✨ Mag-swipe sa keyboard - ganyan ka pala lumipat sa mga letra at numero/simbolo.",
        "✨ Ang pag-swipe sa backspace ay bubura ng buong salita - subukan!",
        "✨ Pindutin nang matagal ang space bar: ang cursor at selection ay kontroladong kontrolado nito.",
        "✨ Ang pag-swipe sa space bar ay nagpapalit ng wika - walang menu.",
        "✨ Ang pag-swipe pababa ay nagtatago ng keyboard - isang swipe, tapos.",
    ),
    "values-sw": (
        "✨ Sogeza kwenye kibodi - ndivyo kubadiliana kati ya herufi na nambari/alama.",
        "✨ Kusogeza kwenye backspace kunafuta neno zima - jaribu!",
        "✨ Shikilia kitufe cha nafasi: kishazi na uteuzi vinadhibitiwa kwa usahihi hivyo.",
        "✨ Kusogeza kwenye kitufe cha nafasi kinabadilisha lugha - bila menyu.",
        "✨ Kusogeza chini kunaficha kibodi - kusogeza mara moja, imekamilika.",
    ),
    "values-uz": (
        "✨ Klaviaturada suring - harflar va raqamlar/belgilar o‘rtasida shunday o‘tasiz.",
        "✨ Backspace da surish butun so‘zni o‘chiradi - sinab ko‘ring!",
        "✨ Probeldni bosib turing: kursor va tanlov shunday aniq boshqariladi.",
        "✨ Probeldsuring tilni almashtiradi - menusiz.",
        "✨ Pastga surish klaviaturani yashiradi - bir surish, tayyor.",
    ),
}

NAMES = [
    "d626_tip_gesture_page_swipe",
    "d626_tip_gesture_word_delete",
    "d626_tip_gesture_cursor_control",
    "d626_tip_gesture_language_swipe",
    "d626_tip_gesture_dismiss",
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
