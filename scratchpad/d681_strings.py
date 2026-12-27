# D-681: apply the 5 keyboard-height strings to all 31 locale files, preserving each file's
# line endings (the D-628/D-555 scripted-pass pattern). values/strings.xml was edited by hand.
import io
import os

RES = os.path.join("app", "src", "main", "res")
LOCALES = ["az", "bs", "cs", "da", "de", "el", "es", "et", "fi", "fil", "fr", "hr", "hu",
           "id", "it", "lt", "lv", "ms", "nb", "nl", "pl", "pt", "ro", "ru", "sk", "sr",
           "sv", "sw", "tr", "uk", "uz"]

# title, summary, compact, normal, tall
STRINGS = {
    "az": ("Klaviatura hündürlüyü",
           "Klaviaturanın ümumi hündürlüyü. Normal hazırkı ölçüdür; Kompakt ekran yerini azad edir; Hündün sıraları böyüdür.",
           "Kompakt", "Normal", "Hündün"),
    "bs": ("Visina tastature",
           "Ukupna visina tastature. Normalna je današnja veličina; Kompaktna oslobađa prostor na ekranu; Visoka uvećava redove.",
           "Kompaktna", "Normalna", "Visoka"),
    "cs": ("Výška klávesnice",
           "Celková výška klávesnice. Normální je dnešní velikost; Kompaktní uvolní místo na obrazovce; Vysoká zvětší řádky.",
           "Kompaktní", "Normální", "Vysoká"),
    "da": ("Tastaturhøjde",
           "Tastaturens samlede højde. Normal er dagens størrelse; Kompakt frigør skærmplads; Høj gør rækkerne større.",
           "Kompakt", "Normal", "Høj"),
    "de": ("Tastaturhöhe",
           "Gesamthöhe der Tastatur. Normal ist die heutige Größe; Kompakt schafft Bildschirmplatz; Hoch vergrößert die Reihen.",
           "Kompakt", "Normal", "Hoch"),
    "el": ("Ύψος πληκτρολογίου",
           "Συνολικό ύψος του πληκτρολογίου. Το Κανονικό είναι το σημερινό μέγεθος· το Συμπαγές ελευθερώνει χώρο στην οθόνη· το Ψηλό μεγεθύνει τις σειρές.",
           "Συμπαγές", "Κανονικό", "Ψηλό"),
    "es": ("Altura del teclado",
           "Altura total del teclado. Normal es el tamaño actual; Compacta libera espacio en pantalla; Alta agranda las filas.",
           "Compacta", "Normal", "Alta"),
    "et": ("Klaviatuuri kõrgus",
           "Klaviatuuri kogukõrgus. Tavaline on tänane suurus; Kompaktne vabastab ekraaniruumi; Kõrge suurendab ridu.",
           "Kompaktne", "Tavaline", "Kõrge"),
    "fi": ("Näppäimistön korkeus",
           "Näppäimistön kokonaiskorkeus. Normaali on nykyinen koko; Kompakti vapauttaa näyttötilaa; Korkea suurentaa rivejä.",
           "Kompakti", "Normaali", "Korkea"),
    "fil": ("Taas ng keyboard",
            "Kabuuang taas ng keyboard. Ang Normal ang kasalukuyang laki; ang Compact naglilibreng espasyo sa screen; ang Tall nagpapalaki ng mga hanay.",
            "Compact", "Normal", "Tall"),
    "fr": ("Hauteur du clavier",
           "Hauteur totale du clavier. Normale est la taille actuelle ; Compacte libère de l'espace à l'écran ; Haute agrandit les rangées.",
           "Compacte", "Normale", "Haute"),
    "hr": ("Visina tipkovnice",
           "Ukupna visina tipkovnice. Normalna je današnja veličina; Kompaktna oslobađa prostor na zaslonu; Visoka povećava retke.",
           "Kompaktna", "Normalna", "Visoka"),
    "hu": ("Billentyűzet magassága",
           "A billentyűzet teljes magassága. A Normál a mai méret; a Kompakt képernyőterületet szabadít fel; a Magas nagyobbá teszi a sorokat.",
           "Kompakt", "Normál", "Magas"),
    "id": ("Tinggi keyboard",
           "Tinggi keseluruhan keyboard. Normal adalah ukuran saat ini; Kompak menghemat ruang layar; Tinggi memperbesar baris.",
           "Kompak", "Normal", "Tinggi"),
    "it": ("Altezza della tastiera",
           "Altezza complessiva della tastiera. Normale è la dimensione attuale; Compatta libera spazio sullo schermo; Alta ingrandisce le file.",
           "Compatta", "Normale", "Alta"),
    "lt": ("Klaviatūros aukštis",
           "Bendras klaviatūros aukštis. Įprastas yra šios dienos dydis; Kompaktiškas atlaisvina ekrano vietą; Aukštas padidina eilutes.",
           "Kompaktiškas", "Įprastas", "Aukštas"),
    "lv": ("Tastatūras augstums",
           "Tastatūras kopējais augstums. Parastais ir šodienas izmērs; Kompaktais atbrīvo ekrāna vietu; Augstais palielina rindas.",
           "Kompaktais", "Parastais", "Augstais"),
    "ms": ("Tinggi papan kekunci",
           "Tinggi keseluruhan papan kekunci. Normal ialah saiz semasa; Padat menjimatkan ruang skrin; Tinggi membesarkan baris.",
           "Padat", "Normal", "Tinggi"),
    "nb": ("Tastaturhøyde",
           "Tastaturets totale høyde. Normal er dagens størrelse; Kompakt frigjør skjermplass; Høy gjør radene større.",
           "Kompakt", "Normal", "Høy"),
    "nl": ("Toetsenbordhoogte",
           "Totale hoogte van het toetsenbord. Normaal is de huidige grootte; Compact wint schermruimte; Groot maakt de rijen groter.",
           "Compact", "Normaal", "Groot"),
    "pl": ("Wysokość klawiatury",
           "Całkowita wysokość klawiatury. Normalna to obecny rozmiar; Kompaktowa zwalnia miejsce na ekranie; Wysoka powiększa rzędy.",
           "Kompaktowa", "Normalna", "Wysoka"),
    "pt": ("Altura do teclado",
           "Altura total do teclado. Normal é o tamanho atual; Compacta liberta espaço no ecrã; Alta amplia as linhas.",
           "Compacta", "Normal", "Alta"),
    "ro": ("Înălțimea tastaturii",
           "Înălțimea totală a tastaturii. Normală este dimensiunea actuală; Compactă eliberează spațiu pe ecran; Înaltă mărește rândurile.",
           "Compactă", "Normală", "Înaltă"),
    "ru": ("Высота клавиатуры",
           "Общая высота клавиатуры. Обычная — текущий размер; Компактная освобождает место на экране; Высокая увеличивает ряды.",
           "Компактная", "Обычная", "Высокая"),
    "sk": ("Výška klávesnice",
           "Celková výška klávesnice. Normálna je dnešná veľkosť; Kompaktná uvoľní miesto na obrazovke; Vysoká zväčší riadky.",
           "Kompaktná", "Normálna", "Vysoká"),
    "sr": ("Висина тастатуре",
           "Укупна висина тастатуре. Нормална је данашња величина; Компактна ослобађа простор на екрану; Висока увећава редове.",
           "Компактна", "Нормална", "Висока"),
    "sv": ("Tangentbordshöjd",
           "Tangentbordets totala höjd. Normal är dagens storlek; Kompakt frigör skärmutrymme; Hög gör raderna större.",
           "Kompakt", "Normal", "Hög"),
    "sw": ("Urefu wa kibodi",
           "Urefu wa jumla wa kibodi. Wastani ni saizi ya sasa; Fupi inaokoa nafasi ya skrini; Mrefu inaongeza safu.",
           "Fupi", "Wastani", "Mrefu"),
    "tr": ("Klavye yüksekliği",
           "Klavyenin toplam yüksekliği. Normal bugünkü boyuttur; Kompakt ekran alanı kazandırır; Uzun satırları büyütür.",
           "Kompakt", "Normal", "Uzun"),
    "uk": ("Висота клавіатури",
           "Загальна висота клавіатури. Звичайна — поточний розмір; Компактна звільняє місце на екрані; Висока збільшує рядки.",
           "Компактна", "Звичайна", "Висока"),
    "uz": ("Klaviatura balandligi",
           "Klaviaturaning umumiy balandligi. Oddiy — bugungi o'lcham; Ixcham ekran joyini tejaydi; Baland qatorlarni kattalashtiradi.",
           "Ixcham", "Oddiy", "Baland"),
}


def esc(s):
    return s.replace("'", "\\'")


def block(lang):
    t, s, c, n, h = STRINGS[lang]
    return [
        '    <string name="d681_keyboard_height_title">%s</string>' % esc(t),
        '    <string name="d681_keyboard_height_summary">%s</string>' % esc(s),
        '    <string name="d681_keyboard_height_compact">%s</string>' % esc(c),
        '    <string name="d681_keyboard_height_normal">%s</string>' % esc(n),
        '    <string name="d681_keyboard_height_tall">%s</string>' % esc(h),
    ]


for lang in LOCALES:
    path = os.path.join(RES, "values-%s" % lang, "strings.xml")
    with io.open(path, "r", encoding="utf-8", newline="") as f:
        text = f.read()
    if "d681_keyboard_height_title" in text:
        print("SKIP %s (already present)" % lang)
        continue
    nl = "\r\n" if "\r\n" in text else "\n"
    lines = text.split(nl)
    anchor = None
    for i, line in enumerate(lines):
        if 'name="d486_mode_auto"' in line:
            anchor = i
            break
    if anchor is None:
        print("ERROR %s: d486_mode_auto anchor not found" % lang)
        continue
    lines = lines[: anchor + 1] + block(lang) + lines[anchor + 1:]
    with io.open(path, "w", encoding="utf-8", newline="") as f:
        f.write(nl.join(lines))
    print("OK %s (%s)" % (lang, "CRLF" if nl == "\r\n" else "LF"))
