# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-559/D-565/D-566 string pass: the feature tips - the once-per-feature chip announcement
# (d559_tip_autocorrect_chip, with the real before/after pair), the dezent reset link on the
# feature-overview page and its confirm dialog/toast, for the English reference (already added by
# hand to values/strings.xml) plus all 31 translation directories (per the standing D-478 rule;
# drafts). Idempotent per name. Run from the repo root: python scratchpad/d559_strings.py
#
# Quote style per locale is deliberately typographic (D-618 precedent) - no XML-escaping hazards,
# and the chip text keeps the sparkle and arrow glyphs plus the %1$s/%2$s placeholders verbatim.

from pathlib import Path
import sys

sys.stdout.reconfigure(encoding="utf-8")

RES = Path("app/src/main/res")

# locale -> (chip, link, dialog title, dialog message, confirm, cancel, done toast)
STRINGS = {
    "values-de": (
        "✨ Auto-Korrektur: „%1$s“ → „%2$s“",
        "Feature-Hinweise zurücksetzen",
        "Feature-Hinweise zurücksetzen?",
        "Die Hinweise, die je Feature einmal in der Vorschlagsleiste erscheinen (zum Beispiel nach der ersten Auto-Korrektur), erscheinen wieder, sobald das jeweilige Feature das nächste Mal zuschlägt.",
        "Zurücksetzen",
        "Abbrechen",
        "Die Hinweise erscheinen wieder, sobald das jeweilige Feature das nächste Mal zuschlägt.",
    ),
    "values-fr": (
        "✨ Correction automatique : « %1$s » → « %2$s »",
        "Réinitialiser les astuces",
        "Réinitialiser les astuces ?",
        "Les astuces affichées une seule fois par fonction dans la barre de suggestions (par exemple après la première correction automatique) réapparaîtront au prochain déclenchement de chaque fonction.",
        "Réinitialiser",
        "Annuler",
        "Les astuces réapparaîtront au prochain déclenchement de chaque fonction.",
    ),
    "values-es": (
        "✨ Autocorrección: «%1$s» → «%2$s»",
        "Restablecer consejos",
        "¿Restablecer los consejos?",
        "Los consejos que aparecen una vez por función en la barra de sugerencias (por ejemplo, tras la primera autocorrección) volverán a mostrarse la próxima vez que se active cada función.",
        "Restablecer",
        "Cancelar",
        "Los consejos volverán a aparecer la próxima vez que se active cada función.",
    ),
    "values-it": (
        "✨ Correzione automatica: «%1$s» → «%2$s»",
        "Reimposta i suggerimenti",
        "Reimpostare i suggerimenti?",
        "I suggerimenti mostrati una sola volta per funzione nella barra dei suggerimenti (ad esempio dopo la prima correzione automatica) riappariranno al prossimo utilizzo di ciascuna funzione.",
        "Reimposta",
        "Annulla",
        "I suggerimenti riappariranno al prossimo utilizzo di ciascuna funzione.",
    ),
    "values-pt": (
        "✨ Correção automática: «%1$s» → «%2$s»",
        "Repor as dicas",
        "Repor as dicas?",
        "As dicas apresentadas uma vez por função na barra de sugestões (por exemplo, após a primeira correção automática) voltarão a aparecer na próxima vez que cada função for acionada.",
        "Repor",
        "Cancelar",
        "As dicas voltarão a aparecer na próxima vez que cada função for acionada.",
    ),
    "values-nl": (
        "✨ Autocorrectie: “%1$s” → “%2$s”",
        "Tips herstellen",
        "Tips herstellen?",
        "De tips die per functie één keer in de suggestiebalk verschijnen (bijvoorbeeld na de eerste autocorrectie) verschijnen opnieuw zodra elke functie de volgende keer actief wordt.",
        "Herstellen",
        "Annuleren",
        "De tips verschijnen opnieuw zodra elke functie de volgende keer actief wordt.",
    ),
    "values-ru": (
        "✨ Автокоррекция: «%1$s» → «%2$s»",
        "Сбросить подсказки",
        "Сбросить подсказки?",
        "Подсказки, которые показываются один раз для каждой функции в строке предложений (например, после первой автозамены), снова появятся при следующем срабатывании каждой функции.",
        "Сбросить",
        "Отмена",
        "Подсказки снова появятся при следующем срабатывании каждой функции.",
    ),
    "values-uk": (
        "✨ Автокорекція: «%1$s» → «%2$s»",
        "Скинути підказки",
        "Скинути підказки?",
        "Підказки, що з’являються один раз для кожної функції в рядку підказок (наприклад, після першої автозаміни), з’являться знову під час наступного спрацювання кожної функції.",
        "Скинути",
        "Скасувати",
        "Підказки з’являться знову під час наступного спрацювання кожної функції.",
    ),
    "values-sr": (
        "✨ Аутокорекција: «%1$s» → «%2$s»",
        "Ресетуј савете",
        "Ресетовати савете?",
        "Савети који се приказују једном по функцији у траци предлога (нпр. након прве аутокорекције) поново ће се приказати при следећем покретању сваке функције.",
        "Ресетуј",
        "Откажи",
        "Савети ће се поново појавити при следећем покретању сваке функције.",
    ),
    "values-pl": (
        "✨ Autokorekta: „%1$s” → „%2$s”",
        "Zresetuj wskazówki",
        "Zresetować wskazówki?",
        "Wskazówki pokazywane raz na funkcję na pasku podpowiedzi (np. po pierwszej autokorekcie) pojawią się ponownie przy następnym uruchomieniu danej funkcji.",
        "Resetuj",
        "Anuluj",
        "Wskazówki pojawią się ponownie przy następnym uruchomieniu danej funkcji.",
    ),
    "values-cs": (
        "✨ Automatická oprava: „%1$s” → „%2$s”",
        "Resetovat tipy",
        "Resetovat tipy?",
        "Tipy zobrazované jednou na funkci v liště návrhů (např. po první automatické opravě) se znovu zobrazí při dalším spuštění dané funkce.",
        "Resetovat",
        "Zrušit",
        "Tipy se znovu zobrazí při dalším spuštění dané funkce.",
    ),
    "values-sk": (
        "✨ Automatická oprava: „%1$s“ → „%2$s“",
        "Resetovať tipy",
        "Resetovať tipy?",
        "Tipy zobrazované raz na funkciu v lište návrhov (napr. po prvej automatickej oprave) sa znovu zobrazia pri ďalšom spustení danej funkcie.",
        "Resetovať",
        "Zrušiť",
        "Tipy sa znovu zobrazia pri ďalšom spustení danej funkcie.",
    ),
    "values-hu": (
        "✨ Automatikus javítás: „%1$s” → „%2$s”",
        "Tippek visszaállítása",
        "Visszaállítja a tippeket?",
        "A javasoltsávban funkciónként egyszer megjelenő tippek (például az első automatikus javítás után) a funkció következő aktiválásakor újra megjelennek.",
        "Visszaállítás",
        "Mégse",
        "A tippek a funkció következő aktiválásakor újra megjelennek.",
    ),
    "values-ro": (
        "✨ Corectare automată: „%1$s” → „%2$s”",
        "Resetează sfaturile",
        "Resetați sfaturile?",
        "Sfaturile afișate o singură dată pentru fiecare funcție în bara de sugestii (de exemplu după prima corectare automată) vor apărea din nou la următoarea activare a fiecărei funcții.",
        "Resetare",
        "Anulare",
        "Sfaturile vor apărea din nou la următoarea activare a fiecărei funcții.",
    ),
    "values-hr": (
        "✨ Automatska korekcija: „%1$s” → „%2$s”",
        "Resetiraj savjete",
        "Resetirati savjete?",
        "Savjeti koji se u traci prijedloga prikazuju jednom po funkciji (npr. nakon prve automatske korekcije) prikazat će se ponovno pri sljedećem aktiviranju svake funkcije.",
        "Resetiraj",
        "Odustani",
        "Savjeti će se ponovno prikazati pri sljedećem aktiviranju svake funkcije.",
    ),
    "values-bs": (
        "✨ Automatska korekcija: „%1$s“ → „%2$s“",
        "Resetuj savjete",
        "Resetovati savjete?",
        "Savjeti koji se u traci prijedloga prikazuju jednom po funkciji (npr. nakon prve automatske korekcije) prikazat će se ponovo pri sljedećem aktiviranju svake funkcije.",
        "Resetuj",
        "Otkaži",
        "Savjeti će se ponovo prikazati pri sljedećem aktiviranju svake funkcije.",
    ),
    "values-da": (
        "✨ Autokorrektur: »%1$s« → »%2$s«",
        "Nulstil tips",
        "Nulstil tips?",
        "Tipsene, der vises én gang pr. funktion i forslagslinjen (f.eks. efter den første autokorrektur), vises igen, næste gang hver funktion aktiveres.",
        "Nulstil",
        "Annuller",
        "Tipsene vises igen, næste gang hver funktion aktiveres.",
    ),
    "values-nb": (
        "✨ Autokorrektur: «%1$s» → «%2$s»",
        "Tilbakestill tips",
        "Tilbakestille tips?",
        "Tipsene som vises én gang per funksjon i forslagsraden (for eksempel etter den første autokorreksjonen), vises igjen neste gang hver funksjon utløses.",
        "Tilbakestill",
        "Avbryt",
        "Tipsene vises igjen neste gang hver funksjon utløses.",
    ),
    "values-sv": (
        "✨ Autokorrigering: ”%1$s” → ”%2$s”",
        "Återställ tips",
        "Återställa tips?",
        "Tipsen som visas en gång per funktion i förslagsfältet (till exempel efter den första autokorrigeringen) visas igen nästa gång respektive funktion aktiveras.",
        "Återställ",
        "Avbryt",
        "Tipsen visas igen nästa gång respektive funktion aktiveras.",
    ),
    "values-fi": (
        "✨ Automaattinen korjaus: ”%1$s” → ”%2$s”",
        "Nollaa vihjeet",
        "Nollataanko vihjeet?",
        "Vihjeet, jotka näkyvät kerran toimintoa kohden ehdotuspalkissa (esimerkiksi ensimmäisen automaattisen korjauksen jälkeen), näkyvät uudelleen, kun kukin toiminto käynnistyy seuraavan kerran.",
        "Nollaa",
        "Peruuta",
        "Vihjeet näkyvät uudelleen, kun kukin toiminto käynnistyy seuraavan kerran.",
    ),
    "values-et": (
        "✨ Automaatkorrektsus: „%1$s“ → „%2$s“",
        "Lähtesta vihjed",
        "Lähtestada vihjed?",
        "Soovitusribal iga funktsiooni kohta korra kuvatavad vihjed (näiteks pärast esimest automaatskorrektsiooni) kuvatakse uuesti, kui iga funktsioon järgmisel korral käivitub.",
        "Lähtesta",
        "Tühista",
        "Vihjed kuvatakse uuesti, kui iga funktsioon järgmisel korral käivitub.",
    ),
    "values-lv": (
        "✨ Automātiskā labošana: “%1$s” → “%2$s”",
        "Atiestatīt padomus",
        "Atiestatīt padomus?",
        "Padomi, kas ieteikumu joslā tiek rādīti vienu reizi vienā funkcijā (piemēram, pēc pirmās automātiskās labošanas), tiks rādīti atkārtoti, kad katra funkcija tiks aktivēta nākamreiz.",
        "Atiestatīt",
        "Atcelt",
        "Padomi tiks rādīti atkārtoti, kad katra funkcija tiks aktivēta nākamreiz.",
    ),
    "values-lt": (
        "✨ Automatinis taisymas: „%1$s“ → „%2$s“",
        "Atstatyti patarimus",
        "Atstatyti patarimus?",
        "Patarimai, vieną kartą kiekvienai funkcijai rodomi siūlymų juostoje (pvz., po pirmojo automatinio taisymo), vėl pasirodys, kitą kartą įjungus atitinkamą funkciją.",
        "Atstatyti",
        "Atšaukti",
        "Patarimai vėl pasirodys, kitą kartą įjungus atitinkamą funkciją.",
    ),
    "values-el": (
        "✨ Αυτόματη διόρθωση: «%1$s» → «%2$s»",
        "Επαναφορά συμβουλών",
        "Επαναφορά συμβουλών;",
        "Οι συμβουλές που εμφανίζονται μία φορά ανά λειτουργία στη μπάρα προτάσεων (π.χ. μετά την πρώτη αυτόματη διόρθωση) θα εμφανιστούν ξανά την επόμενη φορά που κάθε λειτουργία θα ενεργοποιηθεί.",
        "Επαναφορά",
        "Ακύρωση",
        "Οι συμβουλές θα εμφανιστούν ξανά την επόμενη φορά που κάθε λειτουργία θα ενεργοποιηθεί.",
    ),
    "values-tr": (
        "✨ Otomatik düzeltme: “%1$s” → “%2$s”",
        "İpuçlarını sıfırla",
        "İpuçları sıfırlansın mı?",
        "Öneri çubuğunda her özellik için bir kez gösterilen ipuçları (örneğin ilk otomatik düzeltmeden sonra), her özellik bir sonraki kez devreye girdiğinde yeniden gösterilecek.",
        "Sıfırla",
        "İptal",
        "İpuçları, her özellik bir sonraki kez devreye girdiğinde yeniden gösterilecek.",
    ),
    "values-az": (
        "✨ Avtomatik düzəliş: «%1$s» → «%2$s»",
        "Məsləhətləri sıfırla",
        "Məsləhətlər sıfırlansın?",
        "Təklif panelində hər funksiya üçün bir dəfə göstərilən məsləhətlər (məsələn, ilk avtomatik düzəlişdən sonra) hər funksiya növbəti dəfə işə düşəndə yenidən göstəriləcək.",
        "Sıfırla",
        "Ləğv et",
        "Məsləhətlər hər funksiya növbəti dəfə işə düşəndə yenidən göstəriləcək.",
    ),
    "values-id": (
        "✨ Koreksi otomatis: “%1$s” → “%2$s”",
        "Setel ulang tips",
        "Setel ulang tips?",
        "Tips yang ditampilkan sekali per fitur di bilah saran (misalnya setelah koreksi otomatis pertama) akan ditampilkan lagi saat masing-masing fitur aktif berikutnya.",
        "Setel ulang",
        "Batal",
        "Tips akan muncul lagi saat masing-masing fitur aktif berikutnya.",
    ),
    "values-ms": (
        "✨ Pembetulan automatik: “%1$s” → “%2$s”",
        "Set semula tip",
        "Set semula tip?",
        "Tip yang dipaparkan sekali bagi setiap ciri dalam bar cadangan (contohnya selepas pembetulan automatik pertama) akan dipaparkan lagi apabila setiap ciri dicetuskan pada kali berikutnya.",
        "Set semula",
        "Batal",
        "Tip akan dipaparkan lagi apabila setiap ciri dicetuskan pada kali berikutnya.",
    ),
    "values-fil": (
        "✨ Awtomatikong pagwawasto: “%1$s” → “%2$s”",
        "I-reset ang mga tip",
        "I-reset ang mga tip?",
        "Ang mga tip na ipinapakita nang isang beses bawat feature sa bar ng mga suhestiyon (halimbawa pagkatapos ng unang awtomatikong pagwawasto) ay ipapakita ulit kapag muling gumana ang bawat feature.",
        "I-reset",
        "Kanselahin",
        "Ang mga tip ay lalabas ulit kapag muling gumana ang bawat feature.",
    ),
    "values-sw": (
        "✨ Usahihishaji otomatiki: “%1$s” → “%2$s”",
        "Anza upya vidokezo",
        "Uanze upya vidokezo?",
        "Vidokezo vinavyoonyeshwa mara moja kwa kila kipengele katika ukanda wa mapendekezo (mfano baada ya usahihishaji wa kwanza wa otomatiki) vitaonyeshwa tena kila kipengele kikifanya kazi mara inayofuata.",
        "Anza upya",
        "Ghairi",
        "Vidokezo vitaonyeshwa tena kila kipengele kikifanya kazi mara inayofuata.",
    ),
    "values-uz": (
        "✨ Avtomatik tuzatish: “%1$s” → “%2$s”",
        "Maslahatlarni tiklash",
        "Maslahatlarni tiklashmi?",
        "Taklif panelida har bir funksiya uchun bir marta ko‘rsatiladigan maslahatlar (masalan, birinchi avtomatik tuzatishdan so‘ng) har bir funksiya yana ishga tushganda qaytadan ko‘rsatiladi.",
        "Tiklash",
        "Bekor qilish",
        "Maslahatlar har bir funksiya yana ishga tushganda qaytadan ko‘rsatiladi.",
    ),
}

NAMES = [
    "d559_tip_autocorrect_chip",
    "d559_reset_link",
    "d559_reset_dialog_title",
    "d559_reset_dialog_message",
    "d559_reset_dialog_confirm",
    "d559_reset_dialog_cancel",
    "d559_reset_done",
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
    # Byte-level, deliberately: the locale files are CRLF-dominant with a few tolerated LF lines
    # (the D-618 additions themselves). write_text's universal-newline handling would rewrite the
    # whole file and turn a 7-line addition into an 800-line diff - read and write raw bytes
    # instead, so the only change is the inserted block (CRLF line endings, the file's own style).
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
