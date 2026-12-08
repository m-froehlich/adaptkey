# -*- coding: utf-8 -*-
"""D-644 device round: rename the classic skin to "Original AdaptKey" (user decision 2026-12-08).
Per locale: the label becomes the brand name everywhere; the summary's second sentence swaps the
old classic token for the brand and the "original AdaptKey look/design" tail for a localized
"classic look/design" clause. Byte-level CRLF-preserving replace, like d632_strings.py."""

RENAME = "Original AdaptKey"

# locale dir -> (classic label token, summary old fragment, summary new fragment)
LOCALES = {
    "az":  ("Klassik", "Klassik – AdaptKey-in orijinal görünüşüdür", "Original AdaptKey – AdaptKey-in klassik görünüşüdür"),
    "bs":  ("Klasični", "Klasični je originalni izgled AdaptKeya", "Original AdaptKey je klasični izgled"),
    "cs":  ("Klasický", "Klasický je původní vzhled AdaptKey", "Original AdaptKey je klasický vzhled"),
    "da":  ("Klassisk", "Klassisk er AdaptKeys oprindelige udseende", "Original AdaptKey er det klassiske udseende"),
    "de":  ("Klassisch", "Klassisch ist das ursprüngliche AdaptKey-Design", "Original AdaptKey ist das klassische Design"),
    "el":  ("Κλασικό", "Το Κλασικό είναι η αρχική εμφάνιση του AdaptKey", "Το Original AdaptKey είναι η κλασική εμφάνιση"),
    "es":  ("Clásico", "Clásico es el aspecto original de AdaptKey", "Original AdaptKey es el aspecto clásico"),
    "et":  ("Klassikaline", "Klassikaline on AdaptKey algne välimus", "Original AdaptKey on klassikaline välimus"),
    "fi":  ("Klassinen", "Klassinen on AdaptKeyn alkuperäinen ulkoasu", "Original AdaptKey on klassinen ulkoasu"),
    "fil": ("Classic", "Ang Classic ang orihinal na itsura ng AdaptKey", "Ang Original AdaptKey ang klasikong itsura"),
    "fr":  ("Classique", "Classique est l\\'apparence d\\'origine d\\'AdaptKey", "Original AdaptKey est l\\'apparence classique"),
    "hr":  ("Klasični", "Klasični je izvorni izgled AdaptKeya", "Original AdaptKey je klasični izgled"),
    "hu":  ("Klasszikus", "A Klasszikus az AdaptKey eredeti megjelenése", "Az Original AdaptKey a klasszikus megjelenés"),
    "id":  ("Klasik", "Klasik adalah tampilan asli AdaptKey", "Original AdaptKey adalah tampilan klasik"),
    "it":  ("Classico", "Classico è l\\'aspetto originale di AdaptKey", "Original AdaptKey è l\\'aspetto classico"),
    "lt":  ("Klasikinė", "Klasikinė – originali AdaptKey išvaizda", "Original AdaptKey – klasikinė išvaizda"),
    "lv":  ("Klasiskais", "Klasiskais ir AdaptKey sākotnējais izskats", "Original AdaptKey ir klasiskais izskats"),
    "ms":  ("Klasik", "Klasik ialah rupa asal AdaptKey", "Original AdaptKey ialah rupa klasik"),
    "nb":  ("Klassisk", "Klassisk er AdaptKeys opprinnelige utseende", "Original AdaptKey er det klassiske utseendet"),
    "nl":  ("Klassiek", "Klassiek is het oorspronkelijke AdaptKey-uiterlijk", "Original AdaptKey is het klassieke uiterlijk"),
    "pl":  ("Klasyczny", "Klasyczny to oryginalny wygląd AdaptKey", "Original AdaptKey to klasyczny wygląd"),
    "pt":  ("Clássico", "Clássico é a aparência original do AdaptKey", "Original AdaptKey é a aparência clássica"),
    "ro":  ("Clasic", "Clasic este aspectul original AdaptKey", "Original AdaptKey este aspectul clasic"),
    "ru":  ("Классическое", "Классическое — исходное оформление AdaptKey", "Original AdaptKey — классическое оформление"),
    "sk":  ("Klasický", "Klasický je pôvodný vzhľad AdaptKey", "Original AdaptKey je klasický vzhľad"),
    "sr":  ("Класични", "Класични је оригинални изглед AdaptKey-а", "Original AdaptKey је класични изглед"),
    "sv":  ("Klassisk", "Klassisk är AdaptKeys ursprungliga utseende", "Original AdaptKey är det klassiska utseendet"),
    "sw":  ("Kawaida", "Kawaida ni mwonekano asili wa AdaptKey", "Original AdaptKey ni mwonekano wa kawaida"),
    "tr":  ("Klasik", "Klasik, AdaptKey\\'in özgün görünümüdür", "Original AdaptKey, klasik görünümdür"),
    "uk":  ("Класичне", "Класичне — початкове оформлення AdaptKey", "Original AdaptKey — класичне оформлення"),
    "uz":  ("Klassik", "Klassik – AdaptKey’ning asl ko‘rinishi", "Original AdaptKey – klassik ko‘rinish"),
}

# values/ (English, the source of truth) uses different quoting for fr/it-style apostrophes: none here.
EN_SUMMARY_OLD = "Classic is the original AdaptKey look"
EN_SUMMARY_NEW = "Original AdaptKey is the classic look"

def path_for(locale):
    if locale == "values":
        return "app/src/main/res/values/strings.xml"
    return "app/src/main/res/values-%s/strings.xml" % locale

def replace_in_bytes(data, old, new):
    old_b = old.encode("utf-8")
    new_b = new.encode("utf-8")
    if old_b not in data:
        raise SystemExit("NOT FOUND: %r" % old)
    return data.replace(old_b, new_b, 1)

applied = 0
entries = dict(LOCALES)
entries["values"] = ("Classic", EN_SUMMARY_OLD, EN_SUMMARY_NEW)
for locale, (label, sum_old, sum_new) in sorted(entries.items()):
    p = path_for(locale)
    with open(p, "rb") as f:
        data = f.read()
    label_old = '<string name="d644_keyboard_skin_classic">%s</string>' % label
    label_new = '<string name="d644_keyboard_skin_classic">%s</string>' % RENAME
    data = replace_in_bytes(data, label_old, label_new)
    data = replace_in_bytes(data, sum_old, sum_new)
    with open(p, "wb") as f:
        f.write(data)
    applied += 1

print("applied to %d locale files" % applied)
