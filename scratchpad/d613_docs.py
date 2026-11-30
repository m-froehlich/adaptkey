# D-613 docs pass: Topics row + footer, History §614, Progress bullet.
import io

# --- 1. Topics: D-613 row after D-612, footer D-613 -> D-614
p = 'doc/books/AdaptKey-Topics.md'
lines = io.open(p, encoding='utf-8', newline='').read().splitlines(True)
out, done_row, done_footer = [], False, False
ROW = ('| D-613 | German Name Pair Marcin/Marvin | data-only de dictionary fix: the Polish name "Marcin" '
       '(15, bare NOUN, ungebr\u00e4uchlich in the entire German Sprachraum) leaves the dictionary and the '
       'genuinely German-used 90s first name "Marvin" enters at 400 (NOUN,PROPER_NOUN) - the v/c '
       'QWERTZ-adjacent typo "Marcin" can no longer block autocorrect and now silently corrects to the '
       'bundled "Marvin" (confidence 0.788 >= MEDIUM\'s 0.75), de pack 62 | \u2190 User request (2026-11-30) |\n')
for l in lines:
    out.append(l)
    if l.startswith('| D-612') and not done_row:
        out.append(ROW)
        done_row = True
    if l.startswith('**N\u00e4chste freie Nummer: D-613.**'):
        out[-1] = '**N\u00e4chste freie Nummer: D-614.** (H\u00f6chste vergebene: D-613.)\n'
        done_footer = True
assert done_row and done_footer, (done_row, done_footer)
io.open(p, 'wb').write(''.join(out).encode('utf-8'))
print('topics ok')

# --- 2. History: append §614
p = 'doc/books/AdaptKey-History.md'
text = io.open(p, encoding='utf-8', newline='').read()
sec = '''
## \u00a7614 - D-613: the German dictionary loses "Marcin" and gains "Marvin" - the v/c name-typo pair can no longer block autocorrect

User request (2026-11-30): the user keeps mistyping "Marvin" as "Marcin" (v/c are QWERTZ-adjacent keys) and nothing ever corrects it. He suspected the name's own dictionary entry was the blocker, asked for a check and removal, considered and rejected a frequency downgrade himself ("gewonnen w\u00e4re damit auch nichts"), and accepted that the (very few) Polish users of the German surface learn the name locally instead.

Confirmed against the data before touching anything: "Marcin" (15, bare NOUN) was bundled, while "Marvin" was NOT bundled at all - so two independent mechanisms guaranteed the reported dead end. (1) A-01: a known typed word is never autocorrected, so the typo "Marcin" was verbatim-protected forever. (2) The D-473 dich/dir downgrade lever the user considered ("abstufen") is structurally useless here: the \u00a744 known-word override needs the candidate at a 500x frequency ratio over the typed word, and the only "Marvin" frequency any device can hold is a learned reinforcement count starting at 1 - no downgrade of "Marcin" could ever be overcome, and even bundling "Marvin" at any plausible name frequency could not have fired it either. Removal is the only fix, exactly as the user concluded. The Polish pack keeps its own "marcin" (1076, PROPER_NOUN) untouched.

The addition closes the second half the removal alone would not have covered: with "Marcin" gone, typed "Marcin" is unknown and the fuzzy search needs a target - so "Marvin" enters the dictionary at 400 (NOUN,PROPER_NOUN, the Martin/Maria convention for genuine German-used person names). The frequency is deliberate behaviour, not corpus mimicry: ln(400)/ln(2000) ~ 0.788 clears MEDIUM's 0.75 auto threshold with a buffer above the exact mathematical floor of 300 (the D-473 "small buffer rather than riding the boundary" precedent), so the silent correction fires at the default level; comparable 90s German first names in the corpus (Mike 162, Dennis 89, Marvel 85) set the plausibility band, D-545 the raise-to-behave precedent. Collision-checked before the value was picked: the only Levenshtein-1 neighbours are "Martin" (2062; ratio 5.2 -> confidence 0.265) and "Marin" (63; ratio 6.3 -> 0.297), both far below every silent-override bar (AGGRESSIVE 0.70), and the QWERTZ confusables scan stays at exactly zero silent pairs (403 chip-only, unchanged) - the D-586 invariant is untouched.

Data-only round (the D-567/D-577 precedent, no app version bump): dict.tsv 184,223 -> 184,223 rows (one out, one in, sorted insertion after "Base 400"), `dictionaries/de/version.txt` 61 -> 62, pack rebuilt and verified byte-identical after unzip with version 62 inside, `LanguagePackCatalog` version 61 -> 62 with the change documented in the de entry's comment block. Tests: DeploymentPinsTest (the D-588 catalog==version.txt==archive pins), PackQualityLedgerTest, LanguagePackCatalogTest, GermanChatEvaluationTest (the real-dict golden set) - 21 tests, 0 failures; quality_score --check and the QWERTZ confusables scan pass. Topics D-613 row (next free D-614), Progress D-613 entry.
'''
if not text.endswith('\n'):
    text += '\n'
io.open(p, 'wb').write((text + sec).encode('utf-8'))
print('history ok')

# --- 3. Progress: D-613 bullet before the D-554 bullet
p = 'doc/books/AdaptKey-Progress.md'
lines = io.open(p, encoding='utf-8', newline='').read().splitlines(True)
idx = next(i for i, l in enumerate(lines) if l.startswith('- **D-554'))
bullet = (
    '- **D-613 [German Name Pair Marcin/Marvin] - IMPLEMENTED (\u00a7614) - data-only, NOT yet device-confirmed: '
    '"Marcin" (15, bare NOUN) fliegt raus, "Marvin" (400, NOUN,PROPER_NOUN) kommt rein - der v/c-Vertipper '
    'blockiert die Autokorrektur nicht mehr und korrigiert jetzt still zum geb\u00fcndelten Namen.**\n'
    '  Nutzer-Request (2026-11-30): beim Tippen von "Marvin" rutscht \u00f6fter das QWERTZ-nachbarliche c rein '
    '-> "Marcin", und nichts korrigiert; der Nutzer selbst verwarf die Abstuf-Alternative ("gewonnen w\u00e4re '
    'damit auch nichts") und ordnete Pr\u00fcfung + Entfernung an. Datencheck vor der \u00c4nderung: "Marcin" war '
    'geb\u00fcndelt (A-01 sch\u00fctzt das getippte Wort verbatim), "Marvin" dagegen GAR NICHT - damit war die '
    'D-473-Abstufe strukturell wirkungslos (die \u00a744-Override-Quote von 500x erreicht ein gelernter Name mit '
    'Verst\u00e4rkungsz\u00e4hlung ab 1 nie), Entfernung war der einzige Hebel; das polnische Pack beh\u00e4lt sein '
    '"marcin" (1076, PROPER_NOUN) - die wenigen polnischen Nutzer der deutschen Tastatur lernen den Namen '
    'lokal (Nutzer-Anruf).\n'
    '  Die Erg\u00e4nzung schlie\u00dft die zweite H\u00e4lfte: getipptes "Marcin" ist jetzt unbekannt, und der '
    'Fuzzy-Suche fehlte sonst das Ziel - "Marvin" kommt bei 400 rein (ln(400)/ln(2000) ~ 0,788 >= Mittel 0,75 '
    'mit Puffer \u00fcber dem exakten Floor 300, D-473-Pr\u00e4zedenz; Vergleichsband der 90er-Namen im Korpus: '
    'Mike 162, Dennis 89, Marvel 85). Kollisionsgepr\u00fcft VOR der Wertwahl: einzige Lev-1-Nachbarn "Martin" '
    '(2062; Ratio 5,2 -> 0,265) und "Marin" (63; Ratio 6,3 -> 0,297), beide weit unter jeder Silent-Bar '
    '(Aggressiv 0,70); QWERTZ-Konfusabel-Scan bleibt bei exakt null Silent-Paaren (403 chip-only, '
    'unver\u00e4ndert), D-586-Invariante unber\u00fchrt.\n'
    '  Data-only (D-567/D-577-Pr\u00e4zedenz, kein App-Bump): dict.tsv 184.223 -> 184.223 Zeilen (eins raus, '
    'eins rein, sortiert hinter "Base 400"), version.txt 61 -> 62, Pack neu gebaut und byte-identisch nach '
    'dem Entpacken verifiziert (Version 62 im Archiv), LanguagePackCatalog 61 -> 62 samt Kommentarblock. '
    'Tests: DeploymentPinsTest (D-588-Pins), PackQualityLedgerTest, LanguagePackCatalogTest, '
    'GermanChatEvaluationTest (Golden-Set \u00fcber die echten Daten) - 21 Tests, 0 Fehler; quality_score '
    '--check gr\u00fcn.\n'
)
lines[idx:idx] = [bullet, '\n']
io.open(p, 'wb').write(''.join(lines).encode('utf-8'))
print('progress ok')
