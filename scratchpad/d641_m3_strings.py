# D-641 M3: the stock-TSV export strings in all 32 locales (button label, done toast with count,
# failure toast). D-559/D-618/D-642 precedent: each file gains EXACTLY three lines before
# </resources>, CRLF-preserving.
import glob
import sys

sys.stdout.reconfigure(encoding='utf-8')

BUTTON = 'learned_words_export_button'
DONE = 'learned_words_export_done'
FAILED = 'learned_words_export_failed'

BUTTONS = {
    'values': 'Export as stock TSV',
    'values-az': 'Stock TSV kimi ixrac et',
    'values-bs': 'Izvezi kao stock TSV',
    'values-cs': 'Exportovat jako stock TSV',
    'values-da': 'Eksporter som stock-TSV',
    'values-de': 'Als Stock-TSV exportieren',
    'values-el': 'Εξαγωγή ως stock TSV',
    'values-es': 'Exportar como TSV base',
    'values-et': 'Ekspordi stock TSV-na',
    'values-fi': 'Vie stock-TSV:nä',
    'values-fil': 'I-export bilang stock TSV',
    'values-fr': 'Exporter en TSV de base',
    'values-hr': 'Izvezi kao stock TSV',
    'values-hu': 'Exportálás stock TSV-ként',
    'values-id': 'Ekspor sebagai TSV stok',
    'values-it': 'Esporta come TSV di base',
    'values-lt': 'Eksportuoti kaip stock TSV',
    'values-lv': 'Eksportēt kā stock TSV',
    'values-ms': 'Eksport sebagai TSV stok',
    'values-nb': 'Eksporter som grunn-TSV',
    'values-nl': 'Exporteren als stock-TSV',
    'values-pl': 'Eksportuj jako stockowy TSV',
    'values-pt': 'Exportar como TSV base',
    'values-ro': 'Exportă ca TSV de bază',
    'values-ru': 'Экспортировать как базовый TSV',
    'values-sk': 'Exportovať ako stock TSV',
    'values-sr': 'Извези као сток TSV',
    'values-sv': 'Exportera som bas-TSV',
    'values-sw': 'Hamisha kama TSV ya msingi',
    'values-tr': 'Stok TSV olarak dışa aktar',
    'values-uk': 'Експортувати як базовий TSV',
    'values-uz': 'Stock TSV sifatida eksport qilish',
}

DONES = {
    'values': 'Exported: %1$d entries.',
    'values-az': 'İxrac edildi: %1$d giriş.',
    'values-bs': 'Izvezeno: %1$d unosa.',
    'values-cs': 'Exportováno: %1$d položek.',
    'values-da': 'Eksporteret: %1$d poster.',
    'values-de': 'Exportiert: %1$d Einträge.',
    'values-el': 'Εξήχθησαν: %1$d καταχωρήσεις.',
    'values-es': 'Exportadas: %1$d entradas.',
    'values-et': 'Eksporditud: %1$d kirjet.',
    'values-fi': 'Viety: %1$d riviä.',
    'values-fil': 'Na-export: %1$d na entry.',
    'values-fr': 'Exporté : %1$d entrées.',
    'values-hr': 'Izvezeno: %1$d unosa.',
    'values-hu': 'Exportálva: %1$d bejegyzés.',
    'values-id': 'Diekspor: %1$d entri.',
    'values-it': 'Esportate: %1$d voci.',
    'values-lt': 'Eksportuota: %1$d įrašų.',
    'values-lv': 'Eksportēts: %1$d ierakstu.',
    'values-ms': 'Dieksport: %1$d entri.',
    'values-nb': 'Eksportert: %1$d oppføringer.',
    'values-nl': 'Geëxporteerd: %1$d items.',
    'values-pl': 'Wyeksportowano: %1$d wpisów.',
    'values-pt': 'Exportadas: %1$d entradas.',
    'values-ro': 'Exportate: %1$d intrări.',
    'values-ru': 'Экспортировано: %1$d записей.',
    'values-sk': 'Exportované: %1$d položiek.',
    'values-sr': 'Извезено: %1$d уноса.',
    'values-sv': 'Exporterade: %1$d poster.',
    'values-sw': 'Kuhamishwa: %1$d vifungu.',
    'values-tr': 'Dışa aktarıldı: %1$d kayıt.',
    'values-uk': 'Експортовано: %1$d записів.',
    'values-uz': 'Eksport qilindi: %1$d yozuv.',
}

FAILEDS = {
    'values': 'Export failed.',
    'values-az': 'İxrac alınmadı.',
    'values-bs': 'Izvoz nije uspio.',
    'values-cs': 'Export se nezdařil.',
    'values-da': 'Eksporten mislykkedes.',
    'values-de': 'Export fehlgeschlagen.',
    'values-el': 'Η εξαγωγή απέτυχε.',
    'values-es': 'Error al exportar.',
    'values-et': 'Eksport ebaõnnestus.',
    'values-fi': 'Vienti epäonnistui.',
    'values-fil': 'Nabigo ang pag-export.',
    'values-fr': 'Échec de l\u2019export.',
    'values-hr': 'Izvoz nije uspio.',
    'values-hu': 'Az exportálás nem sikerült.',
    'values-id': 'Ekspor gagal.',
    'values-it': 'Esportazione non riuscita.',
    'values-lt': 'Eksportas nepavyko.',
    'values-lv': 'Eksports neizdevās.',
    'values-ms': 'Eksport gagal.',
    'values-nb': 'Eksporten mislyktes.',
    'values-nl': 'Exporteren mislukt.',
    'values-pl': 'Eksport nie powiódł się.',
    'values-pt': 'Falha ao exportar.',
    'values-ro': 'Exportul a eșuat.',
    'values-ru': 'Не удалось экспортировать.',
    'values-sk': 'Export sa nepodaril.',
    'values-sr': 'Ивоз није успео.',
    'values-sv': 'Exporten misslyckades.',
    'values-sw': 'Kuhamisha kumeshindikana.',
    'values-tr': 'Dışa aktarma başarısız oldu.',
    'values-uk': 'Не вдалося експортувати.',
    'values-uz': 'Eksport amalga oshmadi.',
}

files = sorted(glob.glob('app/src/main/res/values*/strings.xml'))
assert len(files) == 32, f'expected 32 string files, found {len(files)}'

for path in files:
    path = path.replace('\\', '/')
    folder = path.replace('app/src/main/res/', '').split('/')[0]
    raw = open(path, 'rb').read()
    s = raw.decode('utf-8')
    if f'name="{BUTTON}"' in s:
        print(f'SKIP (already present): {path}')
        continue
    lines = (
        f'    <string name="{BUTTON}">{BUTTONS[folder]}</string>\r\n'
        f'    <string name="{DONE}">{DONES[folder]}</string>\r\n'
        f'    <string name="{FAILED}">{FAILEDS[folder]}</string>\r\n'
    )
    idx = s.rindex('</resources>')
    open(path, 'wb').write((s[:idx] + lines + s[idx:]).encode('utf-8'))
    print(f'inserted: {path} ({folder})')

for path in files:
    s = open(path, 'rb').read().decode('utf-8')
    for key in (BUTTON, DONE, FAILED):
        assert s.count(f'name="{key}"') == 1, f'{path}: {key} occurrence count'
print('verification pass done')
