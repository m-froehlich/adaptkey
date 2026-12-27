# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-632 string pass: the instant period/comma alt-popup tip's chip string, for all 31 translation
# directories (the English reference `d632_tip_alt_swipe_chip` was added by hand to
# values/strings.xml; drafts per the standing D-478 rule).
# Idempotent per name. Run from the repo root: python scratchpad/d632_strings.py
#
# Byte-level insertion (the D-559 lesson, see scratchpad/d559_strings.py).

from pathlib import Path
import sys

sys.stdout.reconfigure(encoding="utf-8")

RES = Path("app/src/main/res")

# locale -> chip text
STRINGS = {
    "values-de": "✨ Kurzes Wischen auf . oder , öffnet die Symbole sofort - auf ein Zeichen ziehen und loslassen.",
    "values-fr": "✨ Une courte glisse sur . ou , ouvre ses symboles aussitôt - glissez dessus et relâchez pour l'écrire.",
    "values-es": "✨ Una pasada rápida por . o , abre sus símbolos al instante - desliza hacia uno y suelta para escribirlo.",
    "values-it": "✨ Una scorrata veloce su . o , apre i suoi simboli all'istante - scorri sopra e rilascia per scriverlo.",
    "values-pt": "✨ Um deslize rápido em . ou , abre os símbolos na hora - deslize até um e solte para escrevê-lo.",
    "values-nl": "✨ Een korte veeg op . of , opent de symbolen meteen - veeg naar een teken en laat los om het te typen.",
    "values-ru": "✨ Быстрый свайп по . или , сразу открывает символы - доведите до нужного и отпустите.",
    "values-uk": "✨ Швидкий свайп по . або , одразу відкриває символи - доведіть до потрібного й відпустіть.",
    "values-sr": "✨ Кратко превлачење по . или , одмах отвара симболе - доведите до знака и пустите да се укуца.",
    "values-pl": "✨ Szybkie przesunięcie po . lub , od razu otwiera symbole - przesuń na znak i puść, by go wpisać.",
    "values-cs": "✨ Rychlé přejetí po . nebo , hned otevře symboly - přejeďte na znak a pusťte, napíše se.",
    "values-sk": "✨ Rýchle prejdenie po . alebo , hneď otvorí symboly - prejdite na znak a pustite, napíše sa.",
    "values-hu": "✨ Egy gyors húzás a . vagy , billentyűn azonnal nyitja a szimbólumokat - húzz rá egy jelre és engedd el.",
    "values-ro": "✨ O glisare rapidă pe . sau , deschide simbolurile pe loc - glisează până la unul și eliberează pentru a-l scrie.",
    "values-hr": "✨ Brzo prevlačenje po . ili , odmah otvara simbole - prevucite do znaka i pustite, upisat će se.",
    "values-bs": "✨ Brzo prevlačenje po . ili , odmah otvara simbole - prevucite do znaka i pustite, upisaće se.",
    "values-da": "✨ Et hurtigt strøg på . eller , åbner symbolerne med det samme - stryg til et tegn og slip for at skrive det.",
    "values-nb": "✨ Et raskt sveip på . eller , åpner symbolene med en gang - sveip til et tegn og slipp for å skrive det.",
    "values-sv": "✨ Ett snabbt svep på . eller , öppnar symbolerna direkt - svep till ett tecken och släpp för att skriva det.",
    "values-fi": "✨ Nopea pyyhkäisy pisteessä tai pilkussa avaa symbolit heti - pyyhkäise merkille ja päästä irti, niin se kirjoittuu.",
    "values-et": "✨ Kiire pühkimine punktil või kommal avab sümbolid kohe - pühkige sümbolini ja vabastage, see kirjutatakse.",
    "values-lv": "✨ Ātra vilkšana pa punktu vai komatu uzreiz atver simbolus - velciet līdz zīmei un atlaidiet, un tā tiks ierakstīta.",
    "values-lt": "✨ Greitas perbraukimas po taško arba kablelio iškart atverčia simbolius - braukite iki ženklo ir atleiskite, jis įrašys.",
    "values-el": "✨ Ένα γρήγορο σάρωμα στο . ή στο , ανοίγει αμέσως τα σύμβολα - σαρώστε μέχρι ένα σύμβολο και αφήστε, θα γραφτεί.",
    "values-tr": "✨ . veya , tuşunda hızlı bir kaydırma simgeleri anında açar - bir simgeye kaydırın ve yazması için bırakın.",
    "values-az": "✨ . və ya , düyməsində sürətli sürüşdürmə simvolları dərhal açır - bir simvola sürüşdürün və yazması üçün buraxın.",
    "values-id": "✨ Usapan cepat di . atau , langsung membuka simbolnya - usap ke satu simbol dan lepas untuk mengetiknya.",
    "values-ms": "✨ Leret pantas di . atau , terus membuka simbolnya - leret ke satu simbol dan lepaskan untuk menaipnya.",
    "values-fil": "✨ Mabilis na swipe sa tuldok o kuwit - bubuksan agad ang mga simbolo nito; dumako sa isang simbolo at bitawan para ma-type.",
    "values-sw": "✨ Kusogeza haraka kwenye . au , hufungua alama zake mara moja - sogeza hadi alama moja na uachie iandikwe.",
    "values-uz": "✨ . yoki , tugmasida tez surish belgilarni zudlik bilan ochadi - bir belgiga surib qo‘yib yuboring, yoziladi.",
}

NAME = "d632_tip_alt_swipe_chip"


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

for locale, value in STRINGS.items():
    path = RES / locale / "strings.xml"
    # Byte-level, deliberately - see scratchpad/d559_strings.py (universal newlines would rewrite
    # the whole file; the repo files are CRLF-dominant with tolerated LF leftovers).
    data = path.read_bytes()
    marker = f'name="{NAME}"'.encode("utf-8")
    if marker in data:
        print(f"{locale}: {NAME} already present, skipping")
        continue
    addition = f'    <string name="{NAME}">'.encode("utf-8") + escape(value) + b"</string>\r\n"
    closing = b"</resources>"
    assert closing in data, f"{locale}: no closing resources tag"
    idx = data.rindex(closing)
    data = data[:idx] + addition + data[idx:]
    path.write_bytes(data)
    print(f"{locale}: {NAME} added")

print("done")
