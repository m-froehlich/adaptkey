# D-666: insert d666_favorite_confirm_delete into every locale strings.xml before </resources>,
# byte-preserving (CRLF kept, exactly one line added per file). Idempotent.
import io, os, sys
sys.stdout.reconfigure(encoding='utf-8', errors='replace')

ENTRIES = {
    'az': "Silmeği təsdiqlə",
    'bs': "Potvrdi brisanje",
    'cs': "Potvrdit smazání",
    'da': "Bekræft sletning",
    'de': "Löschen bestätigen",
    'el': "Επιβεβαίωση διαγραφής",
    'es': "Confirmar eliminación",
    'et': "Kustutamise kinnitamine",
    'fi': "Vahvista poisto",
    'fil': "Kumpirmahin ang pag-delete",
    'fr': "Confirmer la suppression",
    'hr': "Potvrdi brisanje",
    'hu': "Törlés megerősítése",
    'id': "Konfirmasi hapus",
    'it': "Conferma eliminazione",
    'lt': "Patvirtinti trynimą",
    'lv': "Apstiprināt dzēšanu",
    'ms': "Sahkan padaman",
    'nb': "Bekreft sletting",
    'nl': "Verwijderen bevestigen",
    'pl': "Potwierdź usunięcie",
    'pt': "Confirmar exclusão",
    'ro': "Confirmați ștergerea",
    'ru': "Подтвердить удаление",
    'sk': "Potvrdiť vymazanie",
    'sr': "Потврди брисање",
    'sv': "Bekräfta radering",
    'sw': "Thibita kufuta",
    'tr': "Silmeyi onayla",
    'uk': "Підтвердити видалення",
    'uz': "O'chirishni tasdiqlash",
}

NAME = 'd666_favorite_confirm_delete'

def esc(s):
    # A literal apostrophe in an Android string value is written \'.
    return s.replace("'", "\\'")

res_dir = os.path.join('app', 'src', 'main', 'res')
ok = 0
for locale, text in sorted(ENTRIES.items()):
    path = os.path.join(res_dir, 'values-' + locale, 'strings.xml')
    raw = io.open(path, 'r', encoding='utf-8', newline='').read()
    if ('name="' + NAME + '"') in raw:
        print(locale + ': already present, skipped')
        ok += 1
        continue
    crlf = raw.count('\r\n')
    entry = '    <string name="' + NAME + '">' + esc(text) + '</string>'
    closing = '</resources>'
    idx = raw.rindex(closing)
    body = raw[:idx]
    line_ending = '\r\n' if crlf > 0 else '\n'
    if not body.endswith(line_ending):
        body += line_ending
    new_raw = body + entry + line_ending + raw[idx:]
    expected_crlf = crlf + 1 if crlf > 0 else 0
    assert new_raw.count('\r\n') == expected_crlf, locale + ': CRLF count drifted'
    io.open(path, 'w', encoding='utf-8', newline='').write(new_raw)
    ok += 1
    print(locale + ': inserted, crlf=' + str(new_raw.count('\r\n')))

print('done: ' + str(ok) + '/31 files')
