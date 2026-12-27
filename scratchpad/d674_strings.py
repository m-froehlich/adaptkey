# D-674 strings: the one calculator error chip string, in all 32 locale files.
# Inserted right after each file's d670_tip_double_space_period_chip line (the last round's
# insertion anchor), preserving each file's dominant EOL and its own indentation.
import os

TRANSLATIONS = {
    'values':  "Can\\'t compute this",          # en (default) - the one XML-escaped apostrophe
    'values-az': "Hesablamaq mümkün deyil",
    'values-bs': "Nije moguće izračunati",
    'values-cs': "Nelze vypočítat",
    'values-da': "Kan ikke beregnes",
    'values-de': "Nicht berechenbar",
    'values-el': "Δεν υπολογίζεται",
    'values-es': "No se puede calcular",
    'values-et': "Ei saa arvutada",
    'values-fi': "Ei voida laskea",
    'values-fil': "Hindi kayang kalkulahin",
    'values-fr': "Calcul impossible",
    'values-hr': "Nije moguće izračunati",
    'values-hu': "Nem számítható ki",
    'values-id': "Tidak dapat dihitung",
    'values-it': "Impossibile da calcolare",
    'values-lt': "Nepavyksta apskaičiuoti",
    'values-lv': "Nevar aprēķināt",
    'values-ms': "Tidak dapat dikira",
    'values-nb': "Kan ikke beregnes",
    'values-nl': "Kan niet worden berekend",
    'values-pl': "Nie można obliczyć",
    'values-pt': "Não é possível calcular",
    'values-ro': "Nu poate fi calculat",
    'values-ru': "Невозможно вычислить",
    'values-sk': "Nie je možné vypočítať",
    'values-sr': "Није могуће израчунати",
    'values-sv': "Kan inte beräknas",
    'values-sw': "Haiwezi kuhesabiwa",
    'values-tr': "Hesaplanamıyor",
    'values-uk': "Неможливо обчислити",
    'values-uz': "Hisoblab bo‘lmadi",           # typographic apostrophe, no XML escape
}

BASE = 'app/src/main/res'
KEY = 'd674_calc_not_computable'
ANCHOR = 'name="d670_tip_double_space_period_chip"'

for folder, value in TRANSLATIONS.items():
    path = os.path.join(BASE, folder, 'strings.xml')
    with open(path, 'rb') as f:
        raw = f.read()
    crlf = raw.count(b'\r\n') >= raw.count(b'\n') // 2 and raw.count(b'\r\n') > 0
    nl = '\r\n' if crlf else '\n'
    text = raw.decode('utf-8')
    lines = text.split(nl)
    if any(KEY in line for line in lines):
        print('skip (present):', folder)
        continue
    idx = next((i for i, line in enumerate(lines) if ANCHOR in line), None)
    assert idx is not None, 'anchor missing in ' + folder
    anchor_line = lines[idx]
    indent = anchor_line[:len(anchor_line) - len(anchor_line.lstrip())]
    lines.insert(idx + 1, f'{indent}<string name="{KEY}">{value}</string>')
    with open(path, 'wb') as f:
        f.write(nl.join(lines).encode('utf-8'))
    print('ok:', folder, '(crlf)' if crlf else '(lf)')
print('done')
