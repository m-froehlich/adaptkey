# -*- coding: utf-8 -*-
# D-675 round: append History §706 (binary mode - the file carries mixed legacy encodings).
PATH = r"D:\workspace-ai\adapt-key\doc\books\AdaptKey-History.md"

SECTION = """
## §706 - D-675: Inkognito-Diagnose-Opt-In — der Schalter, der D-669s Log-Call reviewer-fest macht (1.5.57/742)

Nutzer-Anfrage (2026-12-22): die D-669-Entscheidung, dass das Diagnose-Log im Inkognito-Modus
weiterläuft ("Wer es braucht, will es auch hier"), soll reviewer-fest gemacht werden — ein expliziter
Schalter auf der Diagnose-Seite, ob das Log im Inkognito-Modus aufzeichnet, **Default: aus**. Der
Nutzer vermutete ein 2-Minuten-Fenster — verifiziert: D-150s Fenster ist eine Minute (DiagnosticLog
und der Settings-Text sagen es seit D-150), der neue Text nennt dieselbe Minute.

**Umsetzung:** `d_diag_incognito_logging` (C-30, Export-ausgeschlossen wie der Log-Schalter selbst —
gerätelokales Debug-State) als `SwitchPreferenceCompat` direkt unter dem D-139-Schalter, mit
`android:dependency="d_diag_enabled"` (ohne Aufnahme sinnlos, also ausgegraut); der Service-Choke-
Point konsolidiert die drei Gates auf einen `diagLineAllowed`-Term (Aufnahme an, kein Passwortfeld,
kein Inkognito-Feld außer explizit erlaubt) — mit dem Switch aus erzeugt ein Inkognito-Feld GAR
KEINE Log-Zeile mehr, nicht nur keine inhaltsführenden; die Passwort-Ausschluss bleibt
bedingungslos unabhängig vom Schalter. Die D-655/D-631-Touch-Stream-Zeilen (Bar/View, Koordinaten +
Bar-Chip-Labels) bleiben außerhalb des Choke-Points bei ihrer dokumentierten Surface-Facts-Logik —
exakt wie sie schon für Passwortfelder nie geguardet waren. Tests: `SettingsMapperTest` +1 (Default
aus, Pass-through), Hierarchy-Pins (Key + Default). Strings × 32 (Titel + Summary; die UK-Summary
trug ein unmaskiertes пам'яті-Apostroph — der Ressourcen-Compiler fing es, byte-fix am File); 2.716
Tests grün in beiden Varianten. **Glyph-Nachbesserung (Nutzer-Geräte-Feedback, gleiche Runde):** 🕶
las sich im Augenwinkel wie drei Punkte (Ellipsis/pending-Form — "da wartet etwas"); der Inkognito-
Toggle wechselt auf 🕵️ (U+1F575 + VS16, der komplette Kopf mit Hut, Kragen und Sonnenbrille, ein
Codepoint über 🕶 im selben Block, Teil des D-664-RGI-Sets). D-669s Vektor-Fallback-Notiz trägt
weiter. Bump 1.5.56/741 -> 1.5.57/742 als eigener Commit vor dem Device-Build. Kein eigener Plan —
Mini-Runde (ein Schalter, ein Gate-Term, zwei Strings), dokumentiert in Topics/History/Progress.
Commits: (a) Code + Strings + Topics-Zeile (Footer zu D-676), (b) Bump, (c) Docs (Spec P-07+C-30,
dieser Abschnitt, Progress). Push rides the user.
"""

with open(PATH, "rb") as f:
    data = f.read()
if "## §706".encode("utf-8") in data:
    print("ALREADY PRESENT")
else:
    with open(PATH, "ab") as f:
        f.write(b"\n" + SECTION.encode("utf-8"))
    print("appended §706,", len(SECTION), "chars")
