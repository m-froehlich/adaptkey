# D-645 close docs: History closing paragraph + Progress RESOLVED flip and Abschluss paragraph (LF-only, byte-precise).
from pathlib import Path

# 1) History: append the closing device-round paragraph at EOF
h_path = Path('doc/books/AdaptKey-History.md')
h = h_path.read_bytes().decode('utf-8')
assert h.endswith('\n')
closing = '\n**Device round (2026-12-10, user on 1.4.43/679) - the round closes: "Gut, so gefaellt mir das. Bitte abschliessen."** The corrected shape is confirmed - the @ key committing the recipient separator directly on a straight long-press release (no popup), the dash key owning the address punctuation (`-` tap, `+` left / `_` right with the underscore release default untouched), every character visible exactly once. Plan `email-mode-comma.md` moved to done/ with the ABGESCHLOSSEN header (folder and header in sync per the plan README\'s rule 9 - the one-file git mv, nothing else changes); the topic is closed. Push rides the user\'s explicit instruction.\n'
h_path.write_bytes((h + closing).encode('utf-8'))

# 2) Progress: flip the D-645 status and append the Abschluss paragraph inside the entry
p_path = Path('doc/books/AdaptKey-Progress.md')
p = p_path.read_bytes().decode('utf-8')

old_status = '] - IMPLEMENTIERT (2026-12-10), Geräte-Abnahme ausstehend: die E-Mail-Unterreihe hatte nie ein Komma'
new_status = '] - RESOLVED, device-confirmed (2026-12-10, Gerätezyklus auf 1.4.43/679: "Gut, so gefällt mir das. Bitte abschließen."): die E-Mail-Unterreihe hatte nie ein Komma'
assert p.count(old_status) == 1
p = p.replace(old_status, new_status)

anchor = 'griechische Stichprobe). Push fährt der Nutzer selbst.'
assert p.count(anchor) == 1
abschluss = '\n  Abschluss (2026-12-10, 1.4.43/679): "Gut, so gefällt mir das. Bitte abschließen." - die korrigierte Form ist damit bestätigt (@ mit dem Komma als einzelner rechter Ecke und Direkt-Commit auf den Geradeaus-Release ohne Popup; Minus-Taste mit `-` Tap, `+`/`_` Ecken und unverändertem Release-Default; alle vier Zeichen je genau einmal sichtbar). Plan `email-mode-comma.md` nach done/ verschoben (ABGESCHLOSSEN-Header, ein-Datei-git-mv), History §639 + Abschluss-Absatz. Thema geschlossen.'
p = p.replace(anchor, anchor + abschluss)
p_path.write_bytes(p.encode('utf-8'))
print('applied')
