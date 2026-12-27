# D-674 round-1 docs: append the History Nachbesserung, insert the Progress NACHBESSERUNG line,
# byte-preserving (both files carry legacy non-UTF-8 bytes).

NACHBESSERUNG_HISTORY = """

**Nachbesserung (Geräte-Runde 1, 2026-12-22):** „Eingebettet funktioniert es noch nicht. Roh, geht es." —
der Log-Befund bestätigt beide Hälften: „15 + 13 =" (roh) armierte und der Chip-Tap insertierte korrekt
„ 28" (barTap → Caret 9→12: Mirror-Space + Ergebnis — die ganze Arm→Render→Tap→Insert-Kette funktioniert
am Gerät); „Das ist 15 + 13 =" armierte nie (nur items=0 hinter dem 0-links-Slide). Ursache: der Grenz-Walk
REJECTETE den ganzen Term, wenn ein Letter-Run nicht segmentierte (return null statt break) — hinter Prosa
(„Das") traf das jeden eingebetteten Term; „Blog 100=" war nur zufällig gleich richtig (dort war das
intendierte Ergebnis zufällig ebenfalls null). Fix: der nicht-segmentierende Run BEENDET den Walk (break
mit Zurücksetzen auf die Position nach dem Run) und der gesammelte Term bleibt — „Das ist 15 + 13=" walkt
auf „15 + 13" runter. Akzeptierte Kante, neu im Test dokumentiert: ein Satz-Wort, das im Vokabular liegt
(„Das tan 30="), bleibt Term-Bestandteil — feuert nur hinter dem expliziten „=". MathTermTest +3; Suite
2.715 grün. Kein zweiter Bump (derselbe unveröffentlichte 1.5.56-Slot).
"""

NACHBESSERUNG_PROGRESS = "  NACHBESSERUNG (Geräte-Runde 1, 2026-12-22): der Grenz-Walk rejectete den ganzen Term, wenn ein Letter-Run nicht segmentierte (return null statt break) — „Das ist 15 + 13 =“ armierte nie, während roh „15 + 13 =“ ging (der Tap insertierte korrekt „ 28“: Mirror-Space + Ergebnis); Fix: der nicht-segmentierende Run BEENDET den Walk (Reset auf die Position nach dem Run), der gesammelte Term bleibt; MathTermTest +3, Suite 2.715 grün; derselbe unveröffentlichte 1.5.56-Slot, kein zweiter Bump.\n"

# History: append at the end.
with open('doc/books/AdaptKey-History.md', 'rb') as f:
    raw = f.read()
nl = b'\r\n' if b'\r\n' in raw else b'\n'
entry = NACHBESSERUNG_HISTORY.replace('\n', nl.decode('ascii')).encode('utf-8')
if not raw.endswith(nl):
    raw += nl
raw += entry
with open('doc/books/AdaptKey-History.md', 'wb') as f:
    f.write(raw)
print('ok: History Nachbesserung appended')

# Progress: insert the NACHBESSERUNG line into the D-674 entry (before its trailing blank + D-670).
with open('doc/books/AdaptKey-Progress.md', 'rb') as f:
    raw = f.read()
nl = b'\r\n' if b'\r\n' in raw else b'\n'
anchor = 'Plan \u00a713. Push f\u00e4hrt der Nutzer.\n\n- **D-670 [Double-Space'.encode('utf-8')
assert anchor in raw, 'progress anchor missing'
insertion = ('Plan \u00a713. Push f\u00e4hrt der Nutzer.\n' +
             NACHBESSERUNG_PROGRESS.replace('\n', nl.decode('ascii')) + '\n' +
             '- **D-670 [Double-Space').encode('utf-8')
raw = raw.replace(anchor, insertion, 1)
with open('doc/books/AdaptKey-Progress.md', 'wb') as f:
    f.write(raw)
print('ok: Progress NACHBESSERUNG inserted')
