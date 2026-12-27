# -*- coding: utf-8 -*-
# D-669: append the incognito toggle's content-description string to all 32 locale files.
import io, os

RES = r"D:\workspace-ai\adapt-key\app\src\main\res"
NAME = "d669_extra_row_incognito"

TRANSLATIONS = {
    "values":    "Incognito mode",
    "values-az": "Inkognito rejimi",
    "values-bs": "Incognito režim",
    "values-cs": "Režim inkognito",
    "values-da": "Incognito-tilstand",
    "values-de": "Inkognito-Modus",
    "values-el": "Μυστική λειτουργία",
    "values-es": "Modo incógnito",
    "values-et": "Privaatne režiim",
    "values-fi": "Incognito-tila",
    "values-fil": "Mode na incognito",
    "values-fr": "Mode incognito",
    "values-hr": "Incognito način rada",
    "values-hu": "Inkognitó mód",
    "values-id": "Mode Incognito",
    "values-it": "Modalità incognito",
    "values-lt": "Incognito režimas",
    "values-lv": "Incognito režīms",
    "values-ms": "Mod Inkognito",
    "values-nb": "Inkognitomodus",
    "values-nl": "Incognitomodus",
    "values-pl": "Tryb incognito",
    "values-pt": "Modo incógnito",
    "values-ro": "Mod incognito",
    "values-ru": "Режим инкогнито",
    "values-sk": "Režim inkognito",
    "values-sr": "Режим инкогнито",
    "values-sv": "Inkognito-läge",
    "values-sw": "Hali ya Uttambuzi",
    "values-tr": "Gizli mod",
    "values-uk": "Режим інкогніто",
    "values-uz": "Incognito rejimi",
}

for folder, text in sorted(TRANSLATIONS.items()):
    path = os.path.join(RES, folder, "strings.xml")
    if not os.path.exists(path):
        print("MISSING FILE:", path)
        continue
    with io.open(path, "r", encoding="utf-8") as f:
        content = f.read()
    if NAME + '"' in content:
        print("ALREADY PRESENT:", folder)
        continue
    entry = '    <string name="%s">%s</string>\n' % (NAME, text)
    idx = content.rfind("</resources>")
    if idx < 0:
        print("NO CLOSE TAG:", path)
        continue
    # Insert directly before the closing tag, matching the existing trailing-newline shape.
    before = content[:idx].rstrip("\n") + "\n"
    after = content[idx:]
    new_content = before + entry + after
    with io.open(path, "w", encoding="utf-8", newline="") as f:
        f.write(new_content)
    print("OK:", folder, "->", text)

print("done")
