# D-611 phase gate: writes the review list for the second clean-up from the decision table.
R = [l.rstrip('\n').split('\t') for l in open('scratchpad/d611_decisions.tsv', encoding='utf-8')]
U = [l.rstrip('\n').split('\t') for l in open('scratchpad/d611_unknown_names.tsv', encoding='utf-8')]
B = ('<12', '12-49', '50-99', '100-299', '>=300')
G = (('name in lexicon', 'Im Lexikon nur als Name geführt'), ('mostly a name', 'Name und Nomen, der Name überwiegt klar'),
     ('name as false compound', 'Name, bisher als Kompositum missverstanden'), ('foreign word or name', 'Fremdwort oder Name'),
     ('no evidence', 'In keinem Lexikon belegt'), ('first part of a compound', 'Vorderteil eines Kompositums, wie "Rettungs-"'))
out = ['# D-611 Review-Liste: zweite Bereinigung der Nomen (Messung vom 2026-12-29, Pack 79)', '',
       'Nur ein Vorschlag, am Wörterbuch ist nichts geändert. Alle Zeilen mit Entscheidung: `scratchpad/d611_decisions.tsv`.', '',
       '## Messung', '', '| Band | Nomen | davon vorgeschlagen | Anteil |', '|---|---|---|---|']
for b in B:
    n = [p for p in R if p[6] == b and p[2][0].isupper()]
    c = [p for p in n if p[0] != 'KEEP']
    out.append(f'| {b} | {len(n)} | {len(c)} | {100 * len(c) / len(n):.1f} % |')
out += ['', 'Dazu kommen übersehene Fälle: In neuen Stichproben der verbleibenden Nomen (300 je Band von 12 bis 299) waren nach Augenmaß etwa',
        '1 bis 2 % Namen oder Fremdwörter. Vor der Bereinigung liegt die Rate damit bei rund 7 %, danach bei 1 bis 2 %.', '',
        '## Löschen', '', 'Von dir genannt: Hubbard, Hubbards', '', 'Erfundene Mehrzahlformen: ' + ', '.join(p[2] for p in R if p[0] == 'DROP'), '',
        '## Wortart ändern', '', 'Vorhinein: `NOUN` wird `OTHER`', '', '## Umstufen auf `PROPER_NOUN`', '',
        'Die Wörter bleiben bekannt und als Chip möglich. Sortiert nach Häufigkeit, ab Frequenz 12.', '']
for key, title in G:
    x = sorted((p for p in R if p[0] == 'RETAG' and p[1] == key), key=lambda p: -int(p[3]))
    s = [p[2] for p in x if int(p[3]) >= 12]
    out += [f'### {title} ({len(x)}, davon {len(s)} ab Frequenz 12)', '', ', '.join(s), '']
out += ['## Offen: seltene unbekannte Namen, die schon `PROPER_NOUN` sind', '',
        'Kein Lexikon kennt sie. Vollständig in `scratchpad/d611_unknown_names.tsv`.', '', '| Band | Zeilen |', '|---|---|']
for lo, hi, t in ((0, 12, '<12'), (12, 50, '12-49'), (50, 100, '50-99'), (100, 10 ** 9, '>=100')):
    out.append(f'| {t} | {sum(lo <= int(p[1]) < hi for p in U)} |')
open('scratchpad/d611_review_list.md', 'w', encoding='utf-8', newline='\n').write('\n'.join(out) + '\n')
