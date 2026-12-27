# -*- coding: utf-8 -*-
# D-675 closure: append the History §706 device-confirmation addendum (binary mode).
PATH = r"D:\workspace-ai\adapt-key\doc\books\AdaptKey-History.md"

ADDENDUM = """
**§706-Abschluss-Addendum (2026-12-22, später) - GERÄTE-BESTÄTIGT, Thema geschlossen.** Der Nutzer
bestätigt den 743er-Geräte-Build nach der Nachbesserung: "Perfekt, funktioniert. Bitte abschließen.
Falls der Plan noch nicht in done ist, gehört er jetzt dort hin." — die Rounde-Checks bestätigt (der
Schalter unter dem Log-Schalter mit Dependency und Default aus; Schalter aus -> das Inkognito-Feld
bleibt im Log komplett still, auch die Touch-Stream-Zeilen; Schalter an -> die Zeilen kommen;
Passwortfelder weiterhin unconditionally draußen; das 🕵️-Icon gerendert). D-675 hat als Mini-Runde
keinen eigenen Plan - die Runde lebt in der Topics-Zeile, in diesem Abschnitt und im
Progress-Eintrag; der einzige Inkognito-Plan (D-669, `incognito-flag-compliance.md`) liegt bereits in
`doc/plan/done/`. Push rides the user.
"""

with open(PATH, "rb") as f:
    data = f.read()
if "§706-Abschluss-Addendum".encode("utf-8") in data:
    print("ALREADY PRESENT")
else:
    with open(PATH, "ab") as f:
        f.write(b"\n" + ADDENDUM.encode("utf-8"))
    print("appended §706 closure addendum")
