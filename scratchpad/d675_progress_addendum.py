# -*- coding: utf-8 -*-
# D-675 Nachbesserung: append the addendum sentence to the Progress D-675 entry (CRLF file).
PATH = r"D:\workspace-ai\adapt-key\doc\books\AdaptKey-Progress.md"

ADD = (
    "  NACHBESSERUNG (2026-12-22, Geräte-Feedback: \"Das Setting ist da, hat aber keine Wirkung - das "
    "Log wird munter weiter aufgezeichnet\"): der D-675-Gate saß nur am Service-Choke-Point; die "
    "Touch-Stream-Zeilen (AdaptKeyTouch, D-655/D-631) liefen direkt in DiagnosticLog.record und trugen "
    "das Log-Volumen weiter. Fix an der SENKE: DiagnosticLog.incognitoSuppressed (volatil), gesetzt bei "
    "jedem Feldwechsel/Toggle/Settings-Reload - record() droppt und active() liest false, das ganze Log "
    "geht still, auch die Debug-Logcat-Diagnostik pausiert; kein retroaktives Clear (D-651-Ehrlichkeit). "
    "DiagnosticLogRoboTest neu +5 (Robolectric für SystemClock); 2.721 Tests grün in beiden Varianten. "
    "Der 742er war schon installiert - Nachbesserungs-Slot 1.5.58/743. Commits: (a) Fix + Tests, "
    "(b) Bump, (c) History-Addendum.\r\n"
)

with open(PATH, "rb") as f:
    data = f.read()
if b"NACHBESSERUNG (2026-12-22" in data:
    print("ALREADY PRESENT")
else:
    marker = "D-675 [Incognito Diagnostics".encode("utf-8")
    i = data.find(marker)
    assert i > 0, "D-675 entry not found"
    line_end = "\r\n".encode("utf-8")
    # The entry's LAST line ends with "Push fährt der Nutzer." + CRLF - find it after the marker.
    tail_marker = "Push fährt der Nutzer.".encode("utf-8")
    j = data.find(tail_marker, i)
    assert j > 0, "entry tail not found"
    insert_at = data.find(line_end, j) + len(line_end)
    data = data[:insert_at] + ADD.encode("utf-8") + data[insert_at:]
    with open(PATH, "wb") as f:
        f.write(data)
    print("inserted addendum after the D-675 entry")
