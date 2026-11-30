# -*- coding: utf-8 -*-
# D-586: insert the Progress entry after the D-585 entry, and update the plan header + §5.
from pathlib import Path

# ---- Progress
p = Path(r'doc/books/AdaptKey-Progress.md')
data = p.read_text(encoding='utf-8')
entry = Path(r'scratchpad/d586_progress_entry.md').read_text(encoding='utf-8')
anchor = 'Nächste Runde per §5: M6 (D-586, DE-Konfusables-Audit).'
i = data.find(anchor)
assert i >= 0, 'progress anchor not found'
insert_at = data.find('\n', i) + 1
data = data[:insert_at] + '\n' + entry + data[insert_at:]
p.write_text(data, encoding='utf-8', newline='\n')
print('Progress D-586 inserted:', data.count('D-586 [German Confusables Audit]'))

# ---- Plan header: M6 entry after the M5 entry, before "Origin:"
plan = Path(r'doc/plan/dictionary-quality-next-level.md')
pdata = plan.read_text(encoding='utf-8')
if 'M6 (D-586) erledigt' not in pdata:
    m6_header = (
        '**M6 (D-586) erledigt 2026-11-29 (§600): der Konfusables-Audit nach dem EN-D-573-Präzedenz -\n'
        '658 stille Paare (>= AGGRESSIVEs 0.70) auf 0 außerhalb der kuratierten Blacklist geheilt\n'
        '(521 Raises auf ceil(safeFreq/75): werfen/uns/hab/gebt/wen/wem-Klasse + Register-Floors\n'
        'geschützt; 112 Junk-Zeilen raus: Fragmente, EN-Strays on/do/his-Klasse, archaische\n'
        'Schreibungen, gemintete Falschformen; 7 Junk-Bigramme mit), Gate +D-586-Invariante\n'
        '(de-Cut, 4-Wort-Spiegel exakt gepinnt), Golden-Set 210->238 (aks/kannen gemessen-gepinnt,\n'
        '26 Kopfpaar-no_silent, safe_known 19->47 exakt sauber, alle Floors Vorher=Nachher),\n'
        'Q10 de gebucht (34->37, Core-Referenz +Q10 geweitet), Pack 59 byte-verifiziert, beide\n'
        'Gates grün. Nächste Runde: M7 (D-587, Veto-Frequenzschwelle, kleine Code-Runde).**\n'
    )
    anchor2 = 'Origin: Nutzer-Anfrage (2026-11-26).'
    j = pdata.find(anchor2)
    assert j >= 0, 'plan origin anchor not found'
    pdata = pdata[:j] + m6_header + pdata[j:]
# ---- §5 item 6 annotation (the plan's dash is an en-dash - find by prefix)
k = pdata.find('6. **M6** (D-586)')
assert k >= 0, '§5 item 6 not found'
line_end = pdata.find('\n', k)
old_line = pdata[k:line_end]
assert 'DE-Konfusables-Audit' in old_line, old_line
annotation = ('\n'
              '   - **ERLEDIGT 2026-11-29 (§600): 658 stille Paare -> 0 außerhalb der Blacklist,\n'
              '   DE 189.698 -> 189.586 Zeilen/78.254 Bigramm-Rows, Pack 59, Q10 de 34 -> 37,\n'
              '   Gate-Invariante im de-Cut, Golden-Set 210 -> 238.**')
pdata = pdata[:line_end] + annotation + pdata[line_end:]
plan.write_text(pdata, encoding='utf-8', newline='\n')
print('plan header + §5 updated; M6-erledigt:', pdata.count('M6 (D-586) erledigt'),
      '| ERLEDIGT-annotations for M6:', pdata.count('ERLEDIGT 2026-11-29 (§600)'))
