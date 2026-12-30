# AdaptKey — Plan: Passwortfelder-Hygiene (kein Auto-Space, keine Lern-/Anzeige-Nebenwirkungen)

**Status: ABGESCHLOSSEN (2026-12-11, device-confirmed auf 1.5.1/685: "Perfekt. Geht alles. Bitte
abschließen." - alle Geräteläufe bestätigt: Punkt/Komma + Folgezeichen ohne Space im Passwortfeld,
a.b/a,b durchgetippt bleibt exakt, das normale Feld daneben unverändert, der Gelernt-Editor ohne
Passwort-Inhalte, die Leiste ohne Passwort-Zeichen, der Feldwechsel lässt ausstehende Spaces sterben,
der Doppelt-Shift tut nichts im Passwortfeld). Umsetzung als Reihenfolge-Chip 15 der erweiterten
Runde; Geräteliste in §3, Audit-Addendum in §4.**

Origin: Nutzer-Anfrage (2026-12-11): „Derzeit gibt es offenbar kein spezielles Handling für Abschlusszeichen
wie den Punkt oder das Komma in Passwortfeldern. Wenn man in einem Passwortfeld einen Punkt oder ein Komma
eingibt, wird dahinter ein Leerzeichen erzeugt, zumindest bei Eingabe des Folgezeichens. Das ist natürlich
sehr schlecht. Wenn die App merkt, dass das aktuell bearbeitete Feld ein Passwortfeld ist, muss dieses
Verhalten unterdrückt werden. Evtl. trifft das auch noch auf andere Dinge zu."

---

## 0. Kurzfassung

- **M1 (der gemeldete Bug):** das automatische Leerzeichen nach Satzzeichen (D-262-Linie: D-416 verzögerte
  Auslösung, D-320 Komma-Parität — Punkt UND Komma armieren, exakt das gemeldete Symptom „bei Eingabe des
  Folgezeichens") ist in Passwortfeldern **vollständig unterdrückt** — weder Arming noch verzögertes
  Einfügen, auch nicht über Feldwechsel hinweg (ein armiertes Space aus einem normalen Feld darf im
  Passwortfeld nicht nachladen; der Chip prüft die Feldwechsel-Sequenz).
- **Feld-Erkennung:** ein eigener `isPasswordField`-Begriff im Service, berechnet in `onStartInput` neben
  `urlMode`/`emailMode` — aus dem InputType: `TYPE_TEXT_VARIATION_PASSWORD`, `TYPE_TEXT_VARIATION_VISIBLE_PASSWORD`,
  `TYPE_NUMBER_VARIATION_PASSWORD` sowie das Credentials-Umfeld (D-142-Präzedenz: die App erkennt
  Passwortfelder bereits für Zugangsdaten und den D-150-Log-Ausschluss — der Chip re-lokalisiert die
  bestehende Erkennung und hebt sie auf einen gemeinsamen Begriff, statt eine zweite zu erfinden).
- **M2 („Evtl. trifft das auch noch auf andere Dinge zu") — das Audit:** jeder Text-Manipulations-/
  Lern-/Anzeige-Mechanismus wird in Passwortfeldern geprüft und entweder als bereits geguardet bestätigt
  oder geguardet. Privatsphäre-Grundsatz: **nichts, was in einem Passwortfeld getippt wird, lernt die App,
  zeigt die Leiste außerhalb des Feldes an oder loggt sie** (D-150-Log-Ausschluss bleibt unberührt). Liste
  im Chip abarbeiten: stille Autokorrektur/Korrektur-Preview (S-05), Chips-Inhalt (woher speist sich die
  Leiste in Passwortfeldern heute — Vorschläge aus Feldinhalt? Clipboard-/Credential-Chips nach D-142
  bleiben, soweit heute vorhanden), Reclaim (D-62/D-414: ein Reclaim holt Passwort-Zeichen ins Composing →
  Chips würden Feldinhalt spiegeln), Lernpfade (learnWord/learnContext/reinforce/Pending — Passwort-Inhalte
  dürfen nie ins Wörterbuch), §6-Kapitalisierung, Glide-Commits, Doppel-Shift-Case-Migration (D-646 — ein
  Case-Flip in einem Passwortfeld darf nichts lernen).
- **Nutzer-Calls (gebündelt vor dem Bau):** (i) `VISIBLE_PASSWORD`-Felder („Passwort anzeigen"-Häkchen) —
  Empfehlung: wie Passwort behandeln (es bleibt ein Credential-Feld); (ii) Leisten-Verhalten im
  Passwortfeld — Empfehlung: keine Wort-Vorschläge/-Chips aus Feld-Inhalten, Cookie-/Credential-Fluss nach
  D-142 bleibt unverändert.
- Kein Setting (Korrektheit, hard-wired). Eine Runde, ein gemeinsamer Abschluss-Bump.

## 1. Befund (Analyse 2026-12-11; Chip re-lokalisiert vor dem Anfassen)

- Der gemeldete Space stammt aus der D-262/D-416/D-320-Linie: Satzzeichen armieren ein
  pendingSuggestionSpace-artiges Delayed-Insert („dahinter … zumindest bei Eingabe des Folgezeichens" ist
  das verzögerte Einfügen, nicht die sofortige Art). Die Arming-/Insert-Stellen sitzen im
  Commit-Pfad des Service; der Chip re-lokalisiert sie im heutigen Code.
- Passwort-Erkennung existiert heute im Credentials-Umfeld (D-142 Erkennung, D-150 „Passwortfelder nie
  geloggt — in Code und Settings-Text", D-169/D-190/D-224) — die Basis ist da, sie muss nur zum
  gemeinsamen Feld-Begriff verallgemeinert werden.
- Offene Verifikationsfragen an den Chip: was zeigt die Leiste heute in Passwortfeldern; lernen die
  Lernpfade heute aus Passwortfeldern; gibt es Reclaim/Autokorrektur-Guards dort bereits; wie verhält sich
  Glide.

## 2. Umsetzung

1. `isPasswordField` (oder Anschluss an die bestehende Credentials-Erkennung) in `onStartInput`, On-/Off-
   Übergänge räumen arming/resten Zustand auf (D-29/D-123-Interplay: ausstehende Spaces aus dem Vorgänger-
   Feld sterben beim Passwortfeld-Betreten).
2. M1: alle Auto-Space-Arming-/Insert-Stellen (D-262/D-416/D-320-Pfade) hinter den Guard.
3. M2: Audit-Tabelle je Mechanismus (Ist-Zustand → Maßnahme) als Plan-Addendum; fehlende Guards nach dem
   M1-Muster; Lernpfade: Passwort-Inhalte verlernen-frei (auch Pending-Zähler), Chips ohne Feld-Inhalte.
4. Tests: Service-nahe Robo/Gates für die Guard-Entscheidungen (Password-Feld → kein Arming, kein Insert,
   kein Learn, keine Feld-Inhalts-Chips; normales Feld unverändert), Vollsuite je Variante.

## 3. Docs, Nummern, Commits, Version

- Topics-Zeile D-650 im Einführungs-Commit gebucht; History § + Progress D-650 am Rundenende (mit der
  Audit-Tabelle als Befund).
- **`rules/version-bump.md` lesen und befolgen:** ein gemeinsamer Abschluss-Bump als eigener Commit NACH
  grüner Suite (beide Varianten), VOR dem Device-Glance-Build (Release-Variante, Zertifikat muss zur
  installierten App passen; Zahlen aus `app/build.gradle.kts` ablesen; Planungsstand: 1.5.0/684).
- Plan-Verschiebung nach dem etablierten Muster: Geräteabnahme ausstehend → IMPLEMENTIERT-Header, Plan
  bleibt in `doc/plan/`; nach Nutzer-Bestätigung `git mv` nach `done/` mit ABGESCHLOSSEN-Header.
- Gerät: Passwortfeld → Punkt/Komma tippen + Folgezeichen → **kein** Leerzeichen; normales Feld daneben
  unverändert (Auto-Space arbeitet wie gehabt); Gelernt-Editor enthält nichts aus dem Passwortfeld; Leiste
  spiegelt keine Passwort-Zeichen; Feldwechsel normales Feld → Passwortfeld lässt ausstehende Spaces
  sterben.

## 4. M2-Audit (Addendum, 2026-12-11; re-lokalisiert und umgesetzt auf 1.5.0/684 + M1/M2)

Nutzer-Calls (2026-12-11, beide Empfehlungen bestätigt): (i) VISIBLE_PASSWORD bleibt Credential-Feld —
`isPasswordField` deckt es über die bestehende Klassifizierung mit ab (0x90 → PASSWORD). (ii) Leiste wie
heute: keine Wort-Vorschläge/-Chips aus Feld-Inhalten, Credential-Fluss nach D-142 unverändert,
Clipboard-Paste-Chip (D-36) bleibt verfügbar.

| Mechanismus | Ist-Zustand (heutiger Code) | Maßnahme |
|---|---|---|
| Auto-Space-Arming (D-262/D-416/D-320) | `handlePunctuationDelimiter` kehrt für Login-/URL-/No-Suggestions-Felder früh zurück — kein Arming, kein Space-Dot | bestätigt-geguardet |
| Auto-Space-Materialisierung (das verzögerte Einfügen) | **unguarded**: CHAR-Zweig in `handleKey`, `appendLongPressLetter`, `commitEmoji` lasen das Dokument frisch — ein nackter `.`/`,` vorm Cursor armierte `commitText(" ")` ohne Feldbewusstsein (Komma bedingungslos, Punkt mit Shift bewaffnet oder an Nicht-Satzanfang-Position; auch aus vor Feldfokus vorhandenen Zeichen) | **geguardet (M1)**: neues `DeferredSpacePolicy` (reine Entscheidung, aus `shouldMaterializeSpace` extrahiert) mit `isPasswordField`-Gate — alle drei Stellen teilen sich eine Antwort; Normalfeld-Tabelle unverändert (Tests pinnen sie) |
| Feldbegriff | D-142-Klassifizierung (`loginFieldKind`) vorhanden, aber kein gemeinsamer Passwort-Begriff | **geguardet (M1)**: `LoginFieldDetector.isPasswordField(rawInputType)` + Service-Property in `onStartInput` neben `urlMode`/`emailMode`; deckt 0x80/0x90/0xe0 (die 0xe0 auch NUMBER_PASSWORD), konsistent mit `classify` dem Bau nach |
| Feldwechsel-Sequenz (D-29/D-123/D-416/D-416-Dot) | `pendingSuggestionSpace` starb im Feldwechsel bereits; `suppressNextReclaimSpaceReset` überlebte (nur zufällig harmlos), der Space-Dot räumte erst beim ersten `armShiftForNextWord` des neuen Felds ab | **geguardet (M1)**: expliziter, geordneter Räum-Block in `onStartInput` (beide Flags + Dot); der D-416-Pending-Zustand ist dokumentabgeleitet und kann den Dokumentwechsel nicht überleben |
| Stille Autokorrektur / Korrektur-Preview (S-05) | Login-Short-Circuit in `commitComposingToken` → `commitVerbatimFieldFragment` (kein Autocorrect/§6/Token-Repair); Leiste leer (kein Preview-Chip) | bestätigt-geguardet |
| Chips-Inhalt | Tippen hält die Leiste leer (`showCredentialSuggestions`: PASSWORD → leere Liste, sichtbar); beim Feld-Eintritt nur der D-36-Clipboard-Chip (Clipboard-Inhalt, bei sensiblen Inhalten maskiert — kein Feld-Inhalt); Credential-Chips nie bei PASSWORD | bestätigt-geguardet (Nutzer-Call ii: unverändert); seit D-676 (Clipboard History + Pin) wird die Zwischenablage hier gar nicht mehr gelesen, der Chip entfällt |
| Reclaim (D-62/D-414) | automatischer Caret-Move-Reclaim hinter `reclaimSuppressedForFieldKind` (D-492-Zweitgate an der Mutationsstelle), manueller Chip hinter `reclaimPossible` (dieselbe Bedingung); bewusste Ausnahme: der tipppfad-eigene Reclaim im CHAR-Zweig — das eigene Token der Tastatur bleibt in Besitz der Tastatur | bestätigt-geguardet (Ausnahme dokumentiert, unverändert) |
| Lernpfade (learnWord/learnContext/reinforce/PendingLearnStore) | alle sitzen hinter dem gewöhnlichen Commit-Pfad, den der Login-Short-Circuit überspringt; keine Chips → kein Chip-Tap-Lernen; kein Glide; kein Autocorrect-Undo-Relearn (Undo im Verbatim-Pfad nie bewaffnet, `clearUndo`) | bestätigt-geguardet |
| §6-Kapitalisierung | Verbatim-Commit (keine Transformation); Auto-Arm hinter D-288-Guard (`armShiftForNextWord`-Guard-Zweig: Shift aus, Dot aus); manueller Shift/Caps Lock bleibt bewusste Nutzerwahl | bestätigt-geguardet |
| Glide-Commits | `glideFieldAllowed = loginFieldKind == NONE && !urlMode && !emailMode && !noSuggestionsField` → false; `resetGlideStroke` beim Feld-Eintritt (D-534) | bestätigt-geguardet |
| Doppel-Shift-Case-Migration (D-646) | **unguarded**: Doppelt-Shift auf der Buchstabenfläche erreichbar; Composing kann Passwort-Text tragen (der tipppfad-eigene Reclaim besitzt es — `reclaimSuppressedForFieldKind` gated nur den Caret-Move-Pfad); der Flip hätte das maskierte Passwort stumm umgeschrieben und `migrateLearnedCasing` hätte Store-Zeilen aus Passwort-Text geschrieben (Override-Learn/Recase/Delete) | **geguardet (M2)**: ganze Aktion no-op hinter `isPasswordField`, vor Reclaim und Migration; USERNAME/EMAIL/urlMode/noSuggestions behalten bewusst das heutige D-646-Verhalten (Call-Site-Kommentar) |
| D-142 Credential-Capture | `captureCredentialIfLoginField` schließt PASSWORD bedingungslos aus (D-190/D-224) | bestätigt-geguardet |
| D-150 Log-Ausschluss | `diag()`-Choke-Point (beide Overloads) kehrt bei PASSWORD zurück — in Code und Settings-Text | bestätigt-geguardet, **unberührt** |
| D-639 Purge | store-seitig (Pack-Install/Reseed-Sweep), sieht nie Feldtext | bestätigt-geguardet (kein Feldbezug) |

Tests (Plan §2.4, umgesetzt): `DeferredSpacePolicyTest` +11 (Passwort-Gate materialisiert nie — Komma,
Punkt mit Shift, Punkt mid-word, Zeichen-unter-Quote, kein Zeichen; Normalfeld-Zeilen unverändert
gepinnt: kein Zeichen, Komma-Parität, Terminator mit Shift, D-416-followup-Override,
D-404-followup-Abkürzung, Terminatoren-Set wortgleich) und `LoginFieldDetectorTest` +6
(`isPasswordField` über den rohen InputType für alle drei Familien inkl. Number-PIN 0xe2 und dem
VISIBLE_PASSWORD-Call, gewöhnliche Felder false inkl. Caps/Autocorrect-Flags über der Maske,
classify-Konsistenz über jede Variation×Klasse-Kombination). Kein Service-Harness für die
Toggle-/Trigger-Stellen (D-619/D-632/D-642/D-647-Präzedenz) — die Feldwechsel-Sequenz und die
Leisten-/Lern-Guards sind service-seitige Zustände, abgedeckt durch die obigen Ist-Zustands-Zeilen und
die Geräteliste in §3. Vollsuite je Variante grün: 2.427 Tests, 0 Fehler (+17 gegenüber 2.410).

Honest-Grenze (beobachtet, bewusst nicht angefasst): außerhalb des Passwort-Scope materialisiert ein
Dokument-Zeichen (z. B. ein vor Feldfokus vorhandenes Komma in einem URL-/Benutzername-Feld) auch nach
dieser Runde seinen Space beim nächsten Buchstaben — der M1-Guard ist absichtlich schmal
(`isPasswordField`, nicht die volle Login-Bypass-Bedingung); der Space-Dot leuchtet dort ohnehin nie.
Falls das je auf dem Gerät auffällt, ist es ein eigener Mini-Topic, kein Teil dieser Runde.
