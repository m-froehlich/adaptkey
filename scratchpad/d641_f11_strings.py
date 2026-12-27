# D-641 finding 11: the larger model variant's download button - one new string in all 32 locales.
# D-559/D-641-M1 precedent: the base EN line goes into values/strings.xml, the 31 translations into
# their locale files - each file gains EXACTLY one line before </resources>, CRLF-preserving.
import glob
import sys

sys.stdout.reconfigure(encoding='utf-8')

KEY = 'c06_model_download_large'

TRANSLATIONS = {
    'values': 'Download model (1.7B · ~1.1 GB)',
    'values-az': 'Modeli endir (1.7B · ~1,1 QB)',
    'values-bs': 'Preuzmi model (1.7B · ~1,1 GB)',
    'values-cs': 'Stáhnout model (1.7B · ~1,1 GB)',
    'values-da': 'Download model (1.7B · ~1,1 GB)',
    'values-de': 'Modell herunterladen (1,7 B · ~1,1 GB)',
    'values-el': 'Λήψη μοντέλου (1.7B · ~1,1 GB)',
    'values-es': 'Descargar modelo (1.7B · ~1,1 GB)',
    'values-et': 'Laadi mudel alla (1.7B · ~1,1 GB)',
    'values-fi': 'Lataa malli (1.7B · ~1,1 Gt)',
    'values-fil': 'I-download ang model (1.7B · ~1.1 GB)',
    'values-fr': 'Télécharger le modèle (1.7B · ~1,1 Go)',
    'values-hr': 'Preuzmi model (1.7B · ~1,1 GB)',
    'values-hu': 'Modell letöltése (1.7B · ~1,1 GB)',
    'values-id': 'Unduh model (1.7B · ~1,1 GB)',
    'values-it': 'Scarica il modello (1.7B · ~1,1 GB)',
    'values-lt': 'Atsisiųsti modelį (1.7B · ~1,1 GB)',
    'values-lv': 'Lejupielādēt modeli (1.7B · ~1,1 GB)',
    'values-ms': 'Muat turun model (1.7B · ~1.1 GB)',
    'values-nb': 'Last ned modellen (1.7B · ~1,1 GB)',
    'values-nl': 'Model downloaden (1.7B · ~1,1 GB)',
    'values-pl': 'Pobierz model (1.7B · ~1,1 GB)',
    'values-pt': 'Descarregar o modelo (1.7B · ~1,1 GB)',
    'values-ro': 'Descarcă modelul (1.7B · ~1,1 GB)',
    'values-ru': 'Скачать модель (1.7B · ~1,1 ГБ)',
    'values-sk': 'Stiahnuť model (1.7B · ~1,1 GB)',
    'values-sr': 'Преузми модел (1.7B · ~1,1 ГБ)',
    'values-sv': 'Hämta modell (1.7B · ~1,1 GB)',
    'values-sw': 'Pakua modeli (1.7B · ~1.1 GB)',
    'values-tr': 'Modeli indir (1.7B · ~1,1 GB)',
    'values-uk': 'Завантажити модель (1.7B · ~1,1 ГБ)',
    'values-uz': 'Modelni yuklab olish (1.7B · ~1,1 GB)',
}

files = sorted(glob.glob('app/src/main/res/values*/strings.xml'))
assert len(files) == 32, f'expected 32 string files, found {len(files)}'

changed = 0
for path in files:
    path = path.replace('\\', '/')
    folder = path.replace('app/src/main/res/', '').split('/')[0]
    raw = open(path, 'rb').read()
    s = raw.decode('utf-8')
    if f'name="{KEY}"' in s:
        print(f'SKIP (already present): {path}')
        continue
    line = f'    <string name="{KEY}">{TRANSLATIONS[folder]}</string>\r\n'
    closer = '</resources>'
    idx = s.rfind(closer)
    assert idx != -1, f'no </resources> in {path}'
    new = s[:idx] + line + s[idx:]
    open(path, 'wb').write(new.encode('utf-8'))
    changed += 1
    print(f'UPDATED: {path}')

print(f'done: {changed} files changed')
