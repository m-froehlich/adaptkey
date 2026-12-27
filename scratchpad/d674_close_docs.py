# D-674 closing docs: Progress entry to RESOLVED/GERÄTE-BESTÄTIGT + History Gerätebestätigung,
# byte-preserving (both files carry legacy non-UTF-8 bytes).

OLD_STATUS = "] - IMPLEMENTIERT (2026-12-22, History \u00a7705) - NOT yet device-confirmed:**"
NEW_STATUS = ("] - RESOLVED, GER\u00c4TE-BEST\u00c4TIGT (2026-12-22, History \u00a7705; der Nutzer: \u201eJetzt "
              "funktioniert es wunderbar. Bitte abschlie\u00dfen und den Plan nach done verschieben.\u201c) - "
              "die \u00a713-Checkliste best\u00e4tigt inklusive der Round-1-Nachbesserung (der Grenz-Walk beendet "
              "den Walk am nicht-segmentierenden Letter-Run statt den Term zu verwerfen):**")

CLOSING_HISTORY = """

**§705-Gerätebestätigung (2026-12-22) - GERÄTE-BESTÄTIGT, Thema geschlossen.** Der Nutzer: „Jetzt
funktioniert es wunderbar. Bitte abschließen und den Plan nach done verschieben." — die §13-Checkliste
bestätigt (der Fließtext-Term „Das ist 15 + 13 =" mit dem Chip-Tap hinter dem verbatim-=, die
Leerzeichen-/Backspace-Überleben-Regel hinter dem „=" mit der gespiegelten Einfügung, der Roh-Fall als
Regression, die Mathe-Seite mit sin30/sin90°/2^10/0,1+0,2, der Fehler-Chip bei ÷0, die Nicht-Chip-Fälle
„Blog 100 ="/„42 =", die Zahlenreihe aus ohne Fließtext-„="), inklusive der Round-1-Nachbesserung (der
Grenz-Walk beendet den Walk am nicht-segmentierenden Letter-Run statt den Term zu verwerfen). Der Plan
`calculator-evaluation.md` ist mit dem ABGESCHLOSSEN-Header nach `doc/plan/done/` verschoben; Progress,
Spec und Topics tragen denselben Stand. Push fährt der Nutzer.
"""

# Progress: flip the status in the D-674 entry header line.
with open('doc/books/AdaptKey-Progress.md', 'rb') as f:
    raw = f.read()
old = OLD_STATUS.encode('utf-8')
assert old in raw, 'progress status anchor missing'
new = NEW_STATUS.encode('utf-8')
raw = raw.replace(old, new, 1)
with open('doc/books/AdaptKey-Progress.md', 'wb') as f:
    f.write(raw)
print('ok: Progress status flipped')

# History: append the closing paragraph.
with open('doc/books/AdaptKey-History.md', 'rb') as f:
    raw = f.read()
nl = b'\r\n' if b'\r\n' in raw else b'\n'
entry = CLOSING_HISTORY.replace('\n', nl.decode('ascii')).encode('utf-8')
if not raw.endswith(nl):
    raw += nl
raw += entry
with open('doc/books/AdaptKey-History.md', 'wb') as f:
    f.write(raw)
print('ok: History closing appended')
