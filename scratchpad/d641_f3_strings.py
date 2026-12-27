# D-641 finding 3: the model screens report the RUNTIME build state - three new strings in all 32 locales.
# D-559/D-619/D-632/D-642/D-641-M1 precedent: the base EN lines go into values/strings.xml, the 31
# translations into their locale files - each file gains EXACTLY three lines before </resources>,
# CRLF-preserving (the files are CRLF; the byte-level shape stays untouched otherwise).
# Drafts follow the D-478 rule (plain, compact, the feature's own wording).
import glob
import sys

sys.stdout.reconfigure(encoding='utf-8')

# key -> {folder -> text}
NEW_STRINGS = {
    'c06_model_pref_installed': {
        'values': 'Installed',
        'values-az': 'Quraşdırılıb',
        'values-bs': 'Instalirano',
        'values-cs': 'Nainstalováno',
        'values-da': 'Installeret',
        'values-de': 'Installiert',
        'values-el': 'Εγκαταστάθηκε',
        'values-es': 'Instalado',
        'values-et': 'Paigaldatud',
        'values-fi': 'Asennettu',
        'values-fil': 'Naka-install',
        'values-fr': 'Installé',
        'values-hr': 'Instalirano',
        'values-hu': 'Telepítve',
        'values-id': 'Terpasang',
        'values-it': 'Installato',
        'values-lt': 'Įdiegta',
        'values-lv': 'Instalēts',
        'values-ms': 'Dipasang',
        'values-nb': 'Installert',
        'values-nl': 'Geïnstalleerd',
        'values-pl': 'Zainstalowany',
        'values-pt': 'Instalado',
        'values-ro': 'Instalat',
        'values-ru': 'Установлено',
        'values-sk': 'Nainštalované',
        'values-sr': 'Инсталиран',
        'values-sv': 'Installerad',
        'values-sw': 'Imesakinishwa',
        'values-tr': 'Yüklendi',
        'values-uk': 'Встановлено',
        'values-uz': 'O\u2018rnatilgan',
    },
    'c06_model_pref_runtime_failed': {
        'values': 'Start failed',
        'values-az': 'İşə salma alınmadı',
        'values-bs': 'Pokretanje nije uspjelo',
        'values-cs': 'Spuštění se nezdařilo',
        'values-da': 'Start mislykkedes',
        'values-de': 'Start fehlgeschlagen',
        'values-el': 'Αποτυχία εκκίνησης',
        'values-es': 'Error al iniciar',
        'values-et': 'Käivitamine ebaõnnestus',
        'values-fi': 'Käynnistys epäonnistui',
        'values-fil': 'Nabigo ang pag-start',
        'values-fr': 'Échec du démarrage',
        'values-hr': 'Pokretanje nije uspjelo',
        'values-hu': 'Indítás sikertelen',
        'values-id': 'Gagal memulai',
        'values-it': 'Avvio non riuscito',
        'values-lt': 'Nepavyko paleisti',
        'values-lv': 'Startēšana neizdevās',
        'values-ms': 'Permulaan gagal',
        'values-nb': 'Starten mislyktes',
        'values-nl': 'Starten mislukt',
        'values-pl': 'Uruchamianie nie powiodło się',
        'values-pt': 'Falha ao iniciar',
        'values-ro': 'Pornirea a eșuat',
        'values-ru': 'Не удалось запустить',
        'values-sk': 'Spustenie sa nepodarilo',
        'values-sr': 'Покретање није успело',
        'values-sv': 'Starten misslyckades',
        'values-sw': 'Imeshindikuanza',
        'values-tr': 'Başlatma başarısız',
        'values-uk': 'Не вдалося запустити',
        'values-uz': 'Ishga tushirish amalga oshmadi',
    },
    'c06_model_runtime_failed': {
        'values': 'Model installed, but starting it failed.',
        'values-az': 'Model quraşdırılıb, lakin işə salma alınmadı.',
        'values-bs': 'Model je instaliran, ali ga pokretanje nije uspjelo.',
        'values-cs': 'Model je nainstalován, ale jeho spuštění se nezdařilo.',
        'values-da': 'Modellen er installeret, men den kunne ikke startes.',
        'values-de': 'Modell installiert, aber der Start ist fehlgeschlagen.',
        'values-el': 'Το μοντέλο εγκαταστάθηκε, αλλά η εκκίνηση απέτυχε.',
        'values-es': 'Modelo instalado, pero no se pudo iniciar.',
        'values-et': 'Mudel on paigaldatud, kuid selle käivitamine ebaõnnestus.',
        'values-fi': 'Malli on asennettu, mutta sen käynnistys epäonnistui.',
        'values-fil': 'Naka-install ang model, ngunit nabigo itong i-start.',
        'values-fr': 'Modèle installé, mais son démarrage a échoué.',
        'values-hr': 'Model je instaliran, ali ga pokretanje nije uspjelo.',
        'values-hu': 'A modell telepítve van, de az indítása nem sikerült.',
        'values-id': 'Model terpasang, tetapi gagal dimulai.',
        'values-it': 'Modello installato, ma l\u2019avvio non è riuscito.',
        'values-lt': 'Modelis įdiegtas, tačiau jo paleisti nepavyko.',
        'values-lv': 'Modelis instalēts, taču to neizdevās startēt.',
        'values-ms': 'Model dipasang, tetapi gagal dimulakan.',
        'values-nb': 'Modellen er installert, men startet ikke.',
        'values-nl': 'Model geïnstalleerd, maar het starten is mislukt.',
        'values-pl': 'Model zainstalowany, ale jego uruchomienie nie powiodło się.',
        'values-pt': 'Modelo instalado, mas falhou ao iniciar.',
        'values-ro': 'Modelul este instalat, dar pornirea a eșuat.',
        'values-ru': 'Модель установлена, но её запуск не удался.',
        'values-sk': 'Model je nainštalovaný, ale jeho spustenie sa nepodarilo.',
        'values-sr': 'Модел је инсталиран, али његово покретање није успело.',
        'values-sv': 'Modellen är installerad, men startningen misslyckades.',
        'values-sw': 'Modeli imesakinishwa, ila kuanzisha kwake kumeshindikana.',
        'values-tr': 'Model yüklendi, ancak başlatılamadı.',
        'values-uk': 'Модель встановлено, але запустити її не вдалося.',
        'values-uz': 'Model o\u2018rnatilgan, lekin ishga tushirish amalga oshmadi.',
    },
}

files = sorted(glob.glob('app/src/main/res/values*/strings.xml'))
assert len(files) == 32, f'expected 32 string files, found {len(files)}'

changed = 0
for path in files:
    path = path.replace('\\', '/')
    folder = path.replace('app/src/main/res/', '').split('/')[0]
    raw = open(path, 'rb').read()
    s = raw.decode('utf-8')
    missing = [k for k in NEW_STRINGS if f'name="{k}"' not in s]
    if not missing:
        print(f'SKIP (all present): {path}')
        continue
    lines = ''.join(
        f'    <string name="{k}">{NEW_STRINGS[k][folder]}</string>\r\n'
        for k in NEW_STRINGS if k in missing
    )
    closer = '</resources>'
    idx = s.rfind(closer)
    assert idx != -1, f'no </resources> in {path}'
    new = s[:idx] + lines + s[idx:]
    open(path, 'wb').write(new.encode('utf-8'))
    changed += 1
    print(f'UPDATED ({len(missing)} keys): {path}')

print(f'done: {changed} files changed')
