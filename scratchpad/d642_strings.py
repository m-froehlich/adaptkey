# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-642 string pass: the space-update-shortcut tip's chip string, for all 31 translation
# directories (the English reference `d642_tip_space_update_chip` was added by hand to
# values/strings.xml; drafts per the standing D-478 rule).
# Idempotent per name. Run from the repo root: python scratchpad/d642_strings.py
#
# Byte-level insertion (the D-559 lesson, see scratchpad/d559_strings.py).

from pathlib import Path
import sys

sys.stdout.reconfigure(encoding="utf-8")

RES = Path("app/src/main/res")

# locale -> chip text
STRINGS = {
    "values-de": "✨ Ein Wörterbuch-Update wartet: Lange auf die Leertaste drücken öffnet direkt die Sprachverwaltung.",
    "values-fr": "✨ Une mise à jour de dictionnaire attend : un appui long sur la barre d'espace ouvre directement la gestion des langues.",
    "values-es": "✨ Hay una actualización de diccionario esperando: mantén pulsada la barra espaciadora para ir directo a la gestión de idiomas.",
    "values-it": "✨ Un aggiornamento del dizionario è in attesa: tieni premuta la barra spaziatrice per aprire direttamente la gestione delle lingue.",
    "values-pt": "✨ Há uma atualização do dicionário à espera: mantenha premida a barra de espaço para ir direto à gestão de idiomas.",
    "values-nl": "✨ Er staat een woordenboekupdate klaar: houd de spatiebalk ingedrukt om direct naar het taalbeheer te gaan.",
    "values-ru": "✨ Доступно обновление словаря: долгое нажатие на пробел сразу открывает управление языками.",
    "values-uk": "✨ Доступне оновлення словника: довге натискання на пробіл одразу відкриває керування мовами.",
    "values-sr": "✨ Доступно је ажурирање речника: дуго притисање на размак одмах отвара управљање језицима.",
    "values-pl": "✨ Czeka aktualizacja słownika: przytrzymaj spację, aby od razu otworzyć zarządzanie językami.",
    "values-cs": "✨ Čeká aktualizace slovníku: podržte mezerník a rovnou se otevře správa jazyků.",
    "values-sk": "✨ Čaká aktualizácia slovníka: podržte medzerník a rovno sa otvorí správa jazykov.",
    "values-hu": "✨ Szótár-frissítés vár: tartsd lenyomva a szóközt, és rögtön megnyílik a nyelvkezelés.",
    "values-ro": "✨ Te așteaptă o actualizare a dicționarului: ține apăsată bara de spațiu pentru a deschide direct administrarea limbilor.",
    "values-hr": "✨ Čeka ažuriranje rječnika: držite razmaknicu da se odmah otvori upravljanje jezicima.",
    "values-bs": "✨ Čeka ažuriranje rječnika: držite razmak da se odmah otvori upravljanje jezicima.",
    "values-da": "✨ Der venter en ordbogsopdatering: hold mellemrumstasten nede for at åbne sprogstyringen direkte.",
    "values-nb": "✨ Det venter en ordboksoppdatering: hold mellomromstasten nede for å åpne språkstyringen direkte.",
    "values-sv": "✨ En ordboksuppdatering väntar: håll mellanslagstasten intryckt för att öppna språkhanteringen direkt.",
    "values-fi": "✨ Sanakirjapäivitys odottaa: paina välilyöntiä pohjassa, niin kielenhallinta avautuu suoraan.",
    "values-et": "✨ Sõnaraamatu värskendus ootab: hoidke tühikuklahvi all, siis avaneb keelhaldus kohe.",
    "values-lv": "✨ Gaida vārdnīcas atjauninājumu: turiet atstarpi, lai tieši atvērtu valodu pārvaldību.",
    "values-lt": "✨ Laukia žodyno atnaujinimas: palaikykite tarpo klavišą, kad iškart atsivertų kalbų valdymas.",
    "values-el": "✨ Μια ενημέρωση λεξικού περιμένει: κρατήστε πατημένο το πλήκτρο διαστήματος για να ανοίξει απευθείας η διαχείριση γλωσσών.",
    "values-tr": "✨ Bir sözlük güncellemesi bekliyor: dil yönetimine doğrudan gitmek için boşluk çubuğuna uzun basın.",
    "values-az": "✨ Lüğət yeniləməsi gözləyir: birbaşa dil idarəetməsinə keçmək üçün boşluq düyməsini basıb saxlayın.",
    "values-id": "✨ Ada pembaruan kamus menunggu: tahan bilah spasi untuk langsung membuka pengelolaan bahasa.",
    "values-ms": "✨ Ada kemasan kamus menunggu: tekan dan tahan bar ruang untuk terus ke pengurusan bahasa.",
    "values-fil": "✨ May naghihintay na update ng diksyunaryo: pindutin nang matagal ang space bar para direktang buksan ang pamamahala ng mga wika.",
    "values-sw": "✨ Kuna sasisho la kamusi linasubiri: bonyeza na ushikilite upau wa nafasi ili ufike moja kwa moja kwenye usimamizi wa lugha.",
    "values-uz": "✨ Lug‘at yangilanishi kutilmoqda: til boshqaruviga to‘g‘ridan-to‘g‘ri o‘tish uchun probel tugmasini bosib turing.",
}

NAME = "d642_tip_space_update_chip"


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
