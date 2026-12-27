# -*- coding: utf-8 -*-
# D-669 round closure: append History §703 in BINARY mode - the file carries mixed legacy
# encodings (old sections have cp1252 §-bytes), so it must never be decoded wholesale.
import os

PATH = r"D:\workspace-ai\adapt-key\doc\books\AdaptKey-History.md"

SECTION = """
## §703 - D-669: Incognito-Flag-Compliance + manueller Inkognito-Toggle — das Plattform-Flag wird zum eigenen Feldmodus, die Extra-Row trägt den Schalter (1.5.54/739)

Origin: die Gap-Analyse (`doc/analysis/feature-gap-vs-mainstream-keyboards.md`, Tier 2, "Incognito
flag compliance", S) — Plattform-Erwartung (private Browser-Tabs und viele Apps senden
`IME_FLAG_NO_PERSONALIZED_LEARNING`), exakte USP-Passung ("provably offline"), F-Droid-Reviewer-Punkt.
Verifiziert vor der Planung: das Flag wurde nie gelesen (die einzige `imeOptions`-Lektüre war G-07s
Enter-Action). Die Naht war D-650s (Passwortfeld-Hygiene) Feldkonzept-Architektur: `isPasswordField`
in `onStartInput`, `DeferredSpacePolicy` als reine Entscheidungsklasse, der D-150-diag-Choke-Point,
der geräumte Feldwechsel-Block, das Audit-Tabellenformat aus `password-field-hygiene.md` §4.

**Die Design-Calls (Planungs-Chat 2026-12-21, alle bestätigt):** F1-B — in einem Flag-Feld wird
nichts gelernt UND nichts Persönliches gelesen: Kandidaten nur aus gebündeltem Wörterbuch +
gebündelten Bigrammen, der gelernte Store bleibt für das Feld draußen, Autocorrect bleibt
bündelbasiert, der Mini-LLM bleibt AKTIV (reine Inferenz, keine Persistenz; seine Chips leiten sich
aus den bündelbasierten Kandidaten). F2-A (Nutzer-Call, gegen die Empfehlung) — auch das
Touch-Zonen-Lernen friert (die weite Lesart: in diesem Feld wird gar nichts Persönliches
geschrieben); bewusst write-only, und der Nutzer schärfte im Nachhinein: Tipp-Profil (Seed) UND
gelernte Zonen wirken weiter, "sonst könnte ein Incognito-Feld unbenutzbar werden" — der Code tat
das bereits, der Katalog-Text sagte es falsch und wurde korrigiert. F3-B (Nutzer-Call, gegen die
Empfehlung) — Diagnostics loggt weiter ("Wer es braucht, will es auch hier"; default off,
nur auf dem Gerät; als datierter Call dokumentiert für Reviewer-Fragen). F4 — die Sichtbarkeit
ergibt sich aus der Steuerung: der Inkognito-Toggle in der Extra-Row (Slot 2 neben 🔑) ist Kontrolle
UND Indikator desselben Modus. F5-B abgeleitete Schutzbegriffe statt verstreuter ifs; F6-A reine
Policy-Klasse + plain JUnit statt Robolectric-Harness (D-619/D-632/D-642/D-647-Präzedenz). Fünf
nachgeschärfte Calls: der manuelle Session-Zustand persistiert über Feldwechsel (Row gepinnt), das
Flag drückt den Button automatisch mit und ein Tap setzt nur ein Feld-Override OFF (stirbt bei jedem
Feldwechsel), der Credential-Toggle kann Inkognito nicht überstimmen, G-04-Blacklist-Schreibaktionen
sind im Modus unterdrückt, Glyph 🕶 mit Vektor-Fallback.

**Umsetzung:** `IncognitoPolicy` (rein, LoginFieldDetector/DeferredSpacePolicy-Präzedenz) — Flag-
Dekodierung vom rohen `imeOptions` (javap-gegen-android-35 verifiziert: 0x1000000, NICHT die im
Diskussions-Chat vermuteten 0x400000) und die Tap-Zustandsmaschine. Service: das Flag in
`onStartInput` neben `isPasswordField`; `learningSuppressed` als der eine Term aller Lern-Schreib-
pfade (learnWord/learnWordStrong/reinforceFromTier3 inkl. PendingLearnStore, Credential-Capture,
G-04-Blacklist, die D-646-Store-Schreibaktionen hinter dem sichtbaren Double-Shift-Flip — der Flip
selbst bleibt erlaubt, anders als im maskierten Passwortfeld); `candidatesBundledOnly` als
Provider-Call-Parameter über alle sieben worttragenden Antworten (learned-only Kandidaten raus,
LearnedFrequencyBoost/LearnedBigramBoost und der persönliche Trigramm-Pass übersprungen, Flächen
bündelbasiert aufgelöst, Continuation-Memo mit Flag geschlüsselt, PipelineSnapshot/CommitPlanKey
fassen es pro Token); der Credential-Toggle no-ops im Modus, `showCredentialSuggestions` fällt auf
die leere Leiste; Extra-Row-Toggle mit Pressed-Optik nach dem Credential-Muster, Row-Pinning als
explizite §48-Ausnahme ("effective ⇒ Row offen, wann immer die Tastatur präsentiert"),
Swipe-down-Suspension beidseitig (View-Intercept + `dismissKeyboardOrCloseExtraRow`), Touch-Gate
`touchLearningFieldAllowed` neben C-26. Strings × 32 Locales: `d669_extra_row_incognito` und — auf
den Nutzer-Nachtrag hin, das APK war noch nicht installiert — der Katalog-Eintrag f50 "Incognito
fields learn nothing" (Sicherheit & Kontrolle, direkt unter f46 "Passwortfelder lernen nichts",
43 Einträge statt 42). Tests: `IncognitoPolicyTest` +11 (Dekodierung, der Fünf-Zeilen-Tap-Tisch,
die Schutzbegriffe) und 5 Provider-Read-Gate-Pins (gelernt-only nie vorgeschlagen, der gelernte
Bigramm-Boost kann die bündelbasierte Rangfolge nicht kippen, Next-Word nur aus den gebündelten
Tabellen, Autokorrektur zielt nie auf gelernt-only, die persönliche Casus-Fläche unterdrückt);
2.636 Tests grün in beiden Varianten, assembleRelease grün. Bump 1.5.54/739 als eigener Commit vor
dem Device-Build.

**Die CRLF-Lektion:** das erste Strings-Skript schrieb die 32 Locale-Dateien mit LF statt CRLF —
Ganzdatei-Diffs (985 Zeilen je Datei) und verlorene blame-Zuordnung. Entdeckt am Diffstat des
Code-Commits; die Reparatur über Fixup-Rebase scheiterte zweimal lehrreich (ein Fixup der erst NACH
dem Intro existierenden f50-Strings lässt sich nicht auf den Code-Commit anwenden — die Reihenfolge
der Bäume zählt, nicht die der Commits; der erste Lauf crashte zudem vor dem ersten Schreiben, also
ohne Schaden), dann sauber durch byte-genauen Wiederaufbau der vier Runden-Commits vom Intro aus:
die Zeilenenden sind CRLF in JEDEM Zwischenstand, die Diffstats sind wieder 1–2 Zeilen je Datei,
der Finalbaum ist byte-identisch mit dem getesteten Stand. Die Nachbesserungen aus der Vorbereitung
des Geräte-APKs (Nutzer, 2026-12-21): (1) der Deaktivierungs-Tap schließt die Row erst nach einem
sichtbaren Beat (350 ms — instant würde die 180-ms-Slide das Ungedrückt-Zustand nie zeigen;
Re-Aktivierung und Feldwechsel kündigen den ausstehenden Close, der Callback prüft den Modus selbst
nochmal); (2) der f50-Text korrigiert ("dein Tipp-Profil und die gelernten Tastenzonen wirken wie
gewohnt — nur ihr Lernen pausiert"). Alles im selben unveröffentlichten 1.5.54-Slot — kein zweiter
Bump. Commits: (a) Intro (Plan, Topics-Zeile D-669 mit Footer zu D-670, Policy + Tests), (b) Code,
(c) Bump, (d) Docs (Audit-Grenzen + f50), (e) Abschluss. Push rides the user.

**§703-Gerätebestätigung (2026-12-21) - GERÄTE-BESTÄTIGT, Thema geschlossen.** Der Nutzer:
"Perfekt! Schließe den Plan bitte ab und verschiebe ihn nach done." — die §7-Checkliste bestätigt
(Flag-Feld: Toggle drückt sich, Row öffnet, bündelbasierte Leiste ohne gelernte Chips; kein
"Gelernt"-Chip, kein Store-Eintrag, Pending unberührt; gelerntes Bigramm nur im Normalfeld; Session
pinnt über Feldwechsel; Feld-Override nur für das eine Feld; Touch-Zonen: Auflösung unverändert,
Statistik friert; Passwortfeld mit Flag unverändert; LLM-Chips bündelbasiert; Diag loggt weiter;
🕶-Rendering). Der Plan `incognito-flag-compliance.md` ist mit dem ABGESCHLOSSEN-Header nach
`doc/plan/done/` verschoben; Progress und Topics tragen denselben Stand. Push rides the user.
"""

with open(PATH, "rb") as f:
    data = f.read()
if "## §703".encode("utf-8") in data:
    print("ALREADY PRESENT")
else:
    with open(PATH, "ab") as f:
        f.write(b"\n" + SECTION.encode("utf-8"))
    print("appended §703,", len(SECTION), "chars")
