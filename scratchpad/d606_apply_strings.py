# -*- coding: utf-8 -*-
"""D-606: insert the four new UI strings into every locale's strings.xml.

Anchors: the suggestion_keep_label line (chip + drag label) and the
blacklist_origin_unknown line (origin label + list suffix). Idempotent: a
locale that already carries suggestion_learned_caps_confirm_label is skipped.
"""
import io
import os
import re

RES = os.path.join("app", "src", "main", "res")

CHIP = "suggestion_learned_caps_confirm_label"
ORIGIN = "blacklist_origin_caps_reject"

chip_label = {
    "az": "Böyük öyrənildi: %1$s — saxlansın?",
    "bs": "Naučeno veliko: %1$s – zadržati?",
    "cs": "Naučeno velkým: %1$s – ponechat?",
    "da": "Lært med stort: %1$s – behold?",
    "de": "Groß gelernt: %1$s – behalten?",
    "el": "Έμαθα με κεφαλαίο: %1$s — διατήρηση;",
    "es": "Aprendido en mayúscula: %1$s, ¿mantener?",
    "et": "Õpitud suurtähega: %1$s – jätta?",
    "fi": "Opittu isolla: %1$s – säilytetäänkö?",
    "fil": "Natutunan nang malaki: %1$s — panatilihin?",
    "fr": "Appris en majuscule : %1$s — conserver ?",
    "hr": "Naučeno veliko: %1$s – zadržati?",
    "hu": "Nagybetűvel megtanulva: %1$s – megtartani?",
    "id": "Dipelajari kapital: %1$s — pertahankan?",
    "it": "Appreso in maiuscolo: %1$s — mantenere?",
    "lt": "Išmokta didžiąja: %1$s – palikti?",
    "lv": "Apgūts ar lielo burtu: %1$s – paturēt?",
    "ms": "Dipelajari huruf besar: %1$s — kekalkan?",
    "nb": "Lært med stor bokstav: %1$s – beholde?",
    "nl": "Met hoofdletter geleerd: %1$s — behouden?",
    "pl": "Nauczono wielką literą: %1$s – zachować?",
    "pt": "Aprendido em maiúscula: %1$s – manter?",
    "ro": "Învățat cu majusculă: %1$s – păstrat?",
    "ru": "Запомнено с заглавной: %1$s — оставить?",
    "sk": "Naučené veľkým: %1$s – ponechať?",
    "sr": "Научено великим: %1$s – задржати?",
    "sv": "Inlärt med versal: %1$s – behålla?",
    "sw": "Imejifunzwa kwa herufi kubwa: %1$s — hifadhi?",
    "tr": "Büyük harfle öğrenildi: %1$s – kalsın mı?",
    "uk": "Запам’ятовано з великої: %1$s — залишити?",
    "uz": "Katta harf bilan o‘rganildi: %1$s — saqlansinmi?",
}

reject_label = {
    "az": "Öyrənmə",
    "bs": "Ne uči",
    "cs": "Neučit",
    "da": "Lær ikke",
    "de": "Nicht lernen",
    "el": "Χωρίς εκμάθηση",
    "es": "No aprender",
    "et": "Ära õpi",
    "fi": "Älä opi",
    "fil": "Huwag matutunan",
    "fr": "Ne pas apprendre",
    "hr": "Ne uči",
    "hu": "Ne tanulja meg",
    "id": "Jangan pelajari",
    "it": "Non imparare",
    "lt": "Nemokinti",
    "lv": "Neiemācīties",
    "ms": "Jangan belajar",
    "nb": "Ikke lær",
    "nl": "Niet leren",
    "pl": "Nie ucz",
    "pt": "Não aprender",
    "ro": "Nu învăța",
    "ru": "Не запоминать",
    "sk": "Neučiť sa",
    "sr": "Не учи",
    "sv": "Lär inte",
    "sw": "Usijifunze",
    "tr": "Öğrenme",
    "uk": "Не запам’ятовувати",
    "uz": "O‘rganilmasin",
}

origin_label = {
    "az": "Böyük öyrənilib, rədd edilib",
    "bs": "Naučeno veliko i odbačeno",
    "cs": "Naučeno velkým a odmítnuto",
    "da": "Lært med stort og afvist",
    "de": "Groß gelernt und abgelehnt",
    "el": "Εκμαθημένο με κεφαλαίο και απορριφθέν",
    "es": "Aprendido en mayúscula y rechazado",
    "et": "Õpitud suurtähega ja tagasi lükatud",
    "fi": "Opittu isolla ja hylätty",
    "fil": "Natutunan nang malaki at tinanggihan",
    "fr": "Appris en majuscule et rejeté",
    "hr": "Naučeno veliko i odbijeno",
    "hu": "Nagybetűvel megtanulva és elutasítva",
    "id": "Dipelajari kapital dan ditolak",
    "it": "Appreso in maiuscolo e rifiutato",
    "lt": "Išmokta didžiąja ir atmesta",
    "lv": "Apgūts ar lielo burtu un noraidīts",
    "ms": "Dipelajari huruf besar dan ditolak",
    "nb": "Lært med stor bokstav og avvist",
    "nl": "Met hoofdletter geleerd en afgewezen",
    "pl": "Nauczono wielką literą i odrzucono",
    "pt": "Aprendido em maiúscula e rejeitado",
    "ro": "Învățat cu majusculă și respins",
    "ru": "Запомнено с заглавной и отклонено",
    "sk": "Naučené veľkým a odmietnuté",
    "sr": "Научено великим и одбијено",
    "sv": "Inlärt med versal och avvisat",
    "sw": "Imejifunzwa kwa herufi kubwa na kukataliwa",
    "tr": "Büyük harfle öğrenildi ve reddedildi",
    "uk": "Запам’ятовано з великої та відхилено",
    "uz": "Katta harf bilan o‘rganildi va rad etildi",
}

suffix_label = {
    "az": "yalnız dəqiq yazılış",
    "bs": "samo točan pravopis",
    "cs": "pouze přesný zápis",
    "da": "kun præcis stavning",
    "de": "nur exakte Schreibweise",
    "el": "μόνο η ακριβής ορθογραφία",
    "es": "solo la grafía exacta",
    "et": "ainult täpne kirjakuju",
    "fi": "vain tarkka kirjoitusasu",
    "fil": "eksaktong baybay lamang",
    "fr": "orthographe exacte uniquement",
    "hr": "samo točan pravopis",
    "hu": "csak a pontos írásmód",
    "id": "hanya ejaan persis",
    "it": "solo la grafia esatta",
    "lt": "tik tiksli rašyba",
    "lv": "tikai precīzs rakstījums",
    "ms": "ejaan tepat sahaja",
    "nb": "kun nøyaktig stavemåte",
    "nl": "alleen exacte spelling",
    "pl": "tylko dokładna pisownia",
    "pt": "apenas a grafia exata",
    "ro": "doar ortografia exactă",
    "ru": "только точное написание",
    "sk": "iba presný zápis",
    "sr": "само тачан правопис",
    "sv": "endast exakt stavning",
    "sw": "tahajia sahihi tu",
    "tr": "yalnızca tam yazım",
    "uk": "лише точне написання",
    "uz": "faqat aniq yozuv",
}


def insert_after(content, anchor, addition):
    pattern = re.compile(r"^(\s*<string name=\"%s\">.*</string>\s*)$" % anchor, re.MULTILINE)
    match = pattern.search(content)
    if not match:
        raise SystemExit("anchor %s not found" % anchor)
    end = match.end()
    return content[:end] + "\n" + addition.rstrip("\n") + content[end:]


changed = []
for name in sorted(os.listdir(RES)):
    if not (name.startswith("values-") and os.path.isfile(os.path.join(RES, name, "strings.xml"))):
        continue
    code = name[len("values-"):]
    if code not in chip_label:
        raise SystemExit("no translation provided for %s" % code)
    path = os.path.join(RES, name, "strings.xml")
    with io.open(path, "r", encoding="utf-8") as handle:
        content = handle.read()
    if CHIP in content or ORIGIN in content:
        print("skip %s (already present)" % name)
        continue
    chip_block = (
        "\n    <!-- D-606: the \"Groß gelernt: X\" confirmation chip and its reject drag's drop-zone label. -->"
        "\n    <string name=\"%s\">%s</string>"
        "\n    <string name=\"suggestion_caps_reject_label\">%s</string>"
        % (CHIP, chip_label[code], reject_label[code])
    )
    origin_block = (
        "\n    <!-- D-606: the casing-scoped entries - Blacklist editor list suffix (they block one exact"
        "\n         spelling only, never the lowercase stock word) and the \"i\" popup's own origin label. -->"
        "\n    <string name=\"%s\">%s</string>"
        "\n    <string name=\"blacklist_casing_suffix\">%s</string>"
        % (ORIGIN, origin_label[code], suffix_label[code])
    )
    content = insert_after(content, "suggestion_keep_label", chip_block)
    content = insert_after(content, "blacklist_origin_unknown", origin_block)
    with io.open(path, "w", encoding="utf-8", newline="\n") as handle:
        handle.write(content)
    changed.append(name)

print("updated %d locale files: %s" % (len(changed), ", ".join(changed)))
