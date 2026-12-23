# D-685: apply the 5 slider-undo strings to all 31 locale files, preserving each file's
# line endings (the D-681 scripted-pass pattern). values/strings.xml was edited by hand.
import io
import os

RES = os.path.join("app", "src", "main", "res")
LOCALES = ["az", "bs", "cs", "da", "de", "el", "es", "et", "fi", "fil", "fr", "hr", "hu",
           "id", "it", "lt", "lv", "ms", "nb", "nl", "pl", "pt", "ro", "ru", "sk", "sr",
           "sv", "sw", "tr", "uk", "uz"]

# snackbar_changed, undo, menu_undo, menu_default, suffix_days
STRINGS = {
    "az": ("%1$s dəyişdirildi: %2$s", "Geri al", "Geri al: %1$s", "Standart: %1$s", "gün"),
    "bs": ("%1$s promijenjeno: %2$s", "Vrati", "Vrati: %1$s", "Zadano: %1$s", "dana"),
    "cs": ("%1$s změněno: %2$s", "Zpět", "Zpět: %1$s", "Výchozí: %1$s", "dní"),
    "da": ("%1$s ændret: %2$s", "Fortryd", "Fortryd: %1$s", "Standard: %1$s", "dage"),
    "de": ("%1$s geändert: %2$s", "Rückgängig", "Rückgängig: %1$s", "Standard: %1$s", "Tage"),
    "el": ("%1$s άλλαξε: %2$s", "Αναίρεση", "Αναίρεση: %1$s", "Προεπιλογή: %1$s", "ημέρες"),
    "es": ("%1$s cambiado: %2$s", "Deshacer", "Deshacer: %1$s", "Predeterminado: %1$s", "días"),
    "et": ("%1$s muudetud: %2$s", "Võta tagasi", "Võta tagasi: %1$s", "Vaikeseade: %1$s", "päeva"),
    "fi": ("%1$s muutettu: %2$s", "Kumoa", "Kumoa: %1$s", "Oletus: %1$s", "päivää"),
    "fil": ("Napalitan ang %1$s: %2$s", "Ibalik", "Ibalik: %1$s", "Default: %1$s", "araw"),
    "fr": ("%1$s modifié : %2$s", "Annuler", "Annuler : %1$s", "Par défaut : %1$s", "jours"),
    "hr": ("%1$s promijenjeno: %2$s", "Vrati", "Vrati: %1$s", "Zadano: %1$s", "dana"),
    "hu": ("%1$s módosítva: %2$s", "Visszavonás", "Visszavonás: %1$s", "Alapértelmezett: %1$s", "nap"),
    "id": ("%1$s diubah: %2$s", "Urungkan", "Urungkan: %1$s", "Bawaan: %1$s", "hari"),
    "it": ("%1$s modificato: %2$s", "Annulla", "Annulla: %1$s", "Predefinito: %1$s", "giorni"),
    "lt": ("%1$s pakeista: %2$s", "Atšaukti", "Atšaukti: %1$s", "Numatytoji: %1$s", "dienos"),
    "lv": ("%1$s mainīts: %2$s", "Atsaukt", "Atsaukt: %1$s", "Noklusējums: %1$s", "dienas"),
    "ms": ("%1$s diubah: %2$s", "Buat asal", "Buat asal: %1$s", "Lalai: %1$s", "hari"),
    "nb": ("%1$s endret: %2$s", "Angre", "Angre: %1$s", "Standard: %1$s", "dager"),
    "nl": ("%1$s gewijzigd: %2$s", "Ongedaan maken", "Ongedaan maken: %1$s", "Standaard: %1$s", "dagen"),
    "pl": ("%1$s zmieniono: %2$s", "Cofnij", "Cofnij: %1$s", "Domyślne: %1$s", "dni"),
    "pt": ("%1$s alterado: %2$s", "Desfazer", "Desfazer: %1$s", "Predefinido: %1$s", "dias"),
    "ro": ("%1$s modificat: %2$s", "Anulare", "Anulare: %1$s", "Prestabilit: %1$s", "zile"),
    "ru": ("%1$s изменено: %2$s", "Отменить", "Отменить: %1$s", "По умолчанию: %1$s", "дней"),
    "sk": ("%1$s zmenené: %2$s", "Späť", "Späť: %1$s", "Predvolené: %1$s", "dní"),
    "sr": ("%1$s promenjeno: %2$s", "Vrati", "Vrati: %1$s", "Podrazumevano: %1$s", "dana"),
    "sv": ("%1$s ändrad: %2$s", "Ångra", "Ångra: %1$s", "Standard: %1$s", "dagar"),
    "sw": ("%1$s imebadilishwa: %2$s", "Batilisha", "Batilisha: %1$s", "Chaguo-msingi: %1$s", "siku"),
    "tr": ("%1$s değiştirildi: %2$s", "Geri al", "Geri al: %1$s", "Varsayılan: %1$s", "gün"),
    "uk": ("%1$s змінено: %2$s", "Скасувати", "Скасувати: %1$s", "За замовчуванням: %1$s", "днів"),
    "uz": ("%1$s o\\'zgartirildi: %2$s", "Bekor qilish", "Bekor qilish: %1$s", "Standart: %1$s", "kun"),
}

NAMES = ["d685_snackbar_changed", "d685_undo", "d685_menu_undo", "d685_menu_default", "d685_suffix_days"]

for locale in LOCALES:
    path = os.path.join(RES, "values-" + locale, "strings.xml")
    with io.open(path, "r", encoding="utf-8", newline="") as handle:
        content = handle.read()
    newline = "\r\n" if "\r\n" in content else "\n"
    if "d685_snackbar_changed" in content:
        raise SystemExit("locale already carries the D-685 strings: " + locale)
    lines = ['<string name="%s">%s</string>' % (name, value)
             for name, value in zip(NAMES, STRINGS[locale])]
    block = newline.join("    " + line for line in lines)
    marker = "</resources>"
    if marker not in content:
        raise SystemExit("no resources end marker in " + path)
    content = content.replace(marker, block + newline + marker, 1)
    with io.open(path, "w", encoding="utf-8", newline="") as handle:
        handle.write(content)
    print("ok " + locale)
print("done: 31 locales")
