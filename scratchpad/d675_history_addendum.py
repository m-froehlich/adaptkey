# -*- coding: utf-8 -*-
# D-675 Nachbesserung: append the History §706 addendum (binary mode, mixed legacy encodings).
PATH = r"D:\workspace-ai\adapt-key\doc\books\AdaptKey-History.md"

ADDENDUM = """
**§706-Nachbesserung (2026-12-22, später) - GERÄTE-FEEDBACK: der Schalter hatte keine Wirkung.**
Der Nutzer auf dem 742er-Geräte-Build: "Das Setting ist da, hat aber keine Wirkung. Das Log wird
munter weiter aufgezeichnet." Diagnose aus dem Code: der D-675-Gate saß nur am Service-Choke-Point
(die inhaltsführenden diag()-Zeilen - die WAREN still), aber die Touch-Stream-Zeilen (`AdaptKeyTouch`,
D-655/D-631: Koordinaten + Bar-Chip-Labels bei JEDEM Tap) laufen direkt in `DiagnosticLog.record` und
umgehen den Choke-Point über ihre dokumentierte Surface-Facts-Logik - die Masse des Log-Volumens, die
der Nutzer sah. Fix an der SENKE selbst: `DiagnosticLog.incognitoSuppressed` (volatil) - gesetzt vom
Service bei jedem Feldwechsel, jedem Toggle-Tap und jedem Settings-Reload (der Switch wirkt damit
live im fokussierten Inkognito-Feld); während des Flags droppt `record()` alles und `active` liest
false, sodass auch die Debug-Build-Logcat-Diagnostik pausiert. Die Passwort-Ausschluss bleibt am
Service-Choke-Point unangetastet (beide Ausgaben, unconditional); die Surface-Facts-Logik der
Touch-Streams bleibt für Passwortfelder dokumentiert, für Inkognito übernimmt die Senke. Kein
retroaktives Clear (D-651-Ehrlichkeit: bereits aufgezeichnete Normalfeld-Zeilen sind nicht als
Lösch-Subjekt identifizierbar). Tests: `DiagnosticLogRoboTest` neu +5 (Robolectric für SystemClock im
record-Pfad - der erste Plain-JUnit-Versuch scheiterte am "not mocked", die zwei reinen active-Pins
blieben die Blaupause); 2.721 Tests grün in beiden Varianten. Der 742er-Build war bereits
installiert, daher eigener Nachbesserungs-Slot 1.5.58/743. Commits: (a) Fix + Tests, (b) Bump,
(c) dieses Addendum. Push rides the user.
"""

with open(PATH, "rb") as f:
    data = f.read()
if "§706-Nachbesserung".encode("utf-8") in data:
    print("ALREADY PRESENT")
else:
    with open(PATH, "ab") as f:
        f.write(b"\n" + ADDENDUM.encode("utf-8"))
    print("appended §706 addendum")
