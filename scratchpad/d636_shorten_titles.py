# D-636 follow-up (device feedback 2026-12-08, "Das hat perfekt funktioniert. Nur die Beschriftung
# (zumindest die Deutsche) ist noch zu lang und wird abgeschnitten."): shorten all 32 locale TITLES to
# the bare feature name - the D-618 title-shortening precedent (summaries stay detailed). Byte-level,
# CRLF-preserving; only the d636_alt_hints_title text changes, string names untouched.
import glob, sys

sys.stdout.reconfigure(encoding="utf-8", errors="replace")

# (old title text exactly as in the file, new bare-name title)
REPLACEMENTS = {
    "values": ("Show long-press symbols on keys", "Long-press symbols"),
    "values-az": ("Düymələrdə uzun basma simvollarını göstər", "Uzun basma simvolları"),
    "values-bs": ("Prikaži simbole dugog pritiska na tipkama", "Simboli dugog pritiska"),
    "values-cs": ("Zobrazit symboly dlouhého stisku na klávesách", "Symboly dlouhého stisku"),
    "values-da": ("Vis langt tryk-symboler på tasterne", "Langt tryk-symboler"),
    "values-de": ("Langdruck-Zeichen auf Tasten anzeigen", "Langdruck-Zeichen"),
    "values-el": ("Εμφάνιση συμβόλων παρατεταμένου πατήματος στα πλήκτρα", "Σύμβολα παρατεταμένου πατήματος"),
    "values-es": ("Mostrar símbolos de pulsación larga en las teclas", "Símbolos de pulsación larga"),
    "values-et": ("Näita pika vajutuse sümboleid klahvidel", "Pika vajutuse sümbolid"),
    "values-fi": ("Näytä pitkän painalluksen merkit näppäimissä", "Pitkän painalluksen merkit"),
    "values-fil": ("Ipakita ang mga simbolo ng long-press sa mga key", "Mga simbolo ng long-press"),
    "values-fr": ("Afficher les symboles d\\'appui long sur les touches", "Symboles d\\'appui long"),
    "values-hr": ("Prikaži simbole dugog pritiska na tipkama", "Simboli dugog pritiska"),
    "values-hu": ("Hosszú lenyomás szimbólumainak megjelenítése a billentyűkön", "Hosszú lenyomás szimbólumai"),
    "values-id": ("Tampilkan simbol tekan lama pada tombol", "Simbol tekan lama"),
    "values-it": ("Mostra i simboli della pressione prolungata sui tasti", "Simboli della pressione prolungata"),
    "values-lt": ("Rodyti ilgo paspaudimo simbolius ant klavišų", "Ilgo paspaudimo simboliai"),
    "values-lv": ("Rādīt ilgās nospiešanas simbolus uz taustiņiem", "Ilgās nospiešanas simboli"),
    "values-ms": ("Tunjukkan simbol tekan lama pada kekunci", "Simbol tekan lama"),
    "values-nb": ("Vis langt trykk-symboler på tastene", "Langt trykk-symboler"),
    "values-nl": ("Lang-indruksymbolen op toetsen tonen", "Lang-indruksymbolen"),
    "values-pl": ("Pokazuj symbole długiego naciśnięcia na klawiszach", "Symbole długiego naciśnięcia"),
    "values-pt": ("Mostrar símbolos de toque longo nas teclas", "Símbolos de toque longo"),
    "values-ro": ("Afișează simbolurile de apăsare lungă pe taste", "Simbolurile de apăsare lungă"),
    "values-ru": ("Показывать символы долгого нажатия на клавишах", "Символы долгого нажатия"),
    "values-sk": ("Zobraziť symboly dlhého stlačenia na klávesoch", "Symboly dlhého stlačenia"),
    "values-sr": ("Прикажи симболе дугог притиска на тастерима", "Симболи дугог притиска"),
    "values-sv": ("Visa långtryckssymboler på tangenterna", "Långtryckssymboler"),
    "values-sw": ("Onyesha alama za kubonyeza kwa muda mrefu kwenye vitufe", "Alama za kubonyeza kwa muda mrefu"),
    "values-tr": ("Tuşlarda uzun basma simgelerini göster", "Uzun basma simgeleri"),
    "values-uk": ("Показувати символи довгого натискання на клавішах", "Символи довгого натискання"),
    "values-uz": ("Tugmalarda uzoq bosish belgilarini ko\\'rsatish", "Uzoq bosish belgilari"),
}

changed = 0
for f in sorted(glob.glob("app/src/main/res/values*/strings.xml")):
    loc = f.replace("app/src/main/res", "").replace("strings.xml", "").strip("\\").strip("/")
    old, new = REPLACEMENTS[loc]
    b = open(f, "rb").read()
    old_b = ('<string name="d636_alt_hints_title">%s</string>' % old).encode("utf-8")
    new_b = ('<string name="d636_alt_hints_title">%s</string>' % new).encode("utf-8")
    if b.count(old_b) != 1:
        print("SKIP (count %d):" % b.count(old_b), loc)
        continue
    open(f, "wb").write(b.replace(old_b, new_b))
    changed += 1
    print("shortened:", loc, "->", new)
print("files changed:", changed, "of", len(REPLACEMENTS), "expected 32")
