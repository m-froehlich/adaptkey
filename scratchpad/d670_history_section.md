## §704 - D-670: Doppel-Leertaste → Punkt — das zweite Space wird zum echten Punkt-Commit uminterpretiert (1.5.55/740)

Origin: die Gap-Analyse (`doc/analysis/feature-gap-vs-mainstream-keyboards.md`, Tier 1, "Double-space →
period", S — "pure muscle memory for millions", grep-verifiziert abwesend). Die Interaktion wurde komplett im
Planungs-Chat gegen die bestehende Mechanik entworfen (Plan `double-space-period.md`); die Nummer D-669 war
vom Parallel-Thema (Inkognito, §703) inzwischen belegt, der Plan zog auf D-670 um (Topics-Footer → D-671).

**Die Design-Calls (Planungs-Chat 2026-12-21, alle bestätigt):** F1-A — das zweite Space wird zu einem
ECHTEN Punkt-Commit uminterpretiert (trailing Space löschen, `"."` durch den gewöhnlichen
`handlePunctuationDelimiter`-Pfad), nicht zu einem physischen `". "`: der Nach-Geste-Zustand ist
byte-identisch mit einem manuell getippten Punkt, und JEDE nachgelagerte Mechanik fährt frei mit
(D-416-Arming mit Punkt-Indikator als sichtbarer Gesture-Bestätigung, §6-Cap-Arm, D-651-Kettenschnitt,
D-370-Anführungszeichen-Carry, die A-12-Backspace-Regel als Ein-Press-Cleanup). F2-B — Buchstaben + Ziffern
vor dem ersten Space (das `"1. "`-Listen-Idiom; D-320 unberührt, dort trennt ein Space). F7 — neuer Schalter
C-29, Default ON (C-20/D-490-Präzedenz). F6-A — kein eigenes Undo: der Non-Whitespace-Commit schließt ein
bewaffnetes A-07/D-348-Fenster von selbst (D-265-Regel in finalizeAndCommit), und EIN Backspace nimmt die
Geste komplett zurück (A-12-Mark-Regel); die akzeptierte Ecke (Nutzer-Call): Autokorrektur + sofortige Geste
kostet den Ein-Gesten-Revert. F5 — kein Sonderfall für `"Wort." + Space + Space` (die Präcondition liest den
Punkt → `"Wort.  "`, nie `".."`). F3 — das geteilte `doubleTapDelayMs`. F4 — D-489-Spiegel für alle
Bruchstellen. F8 — Tip ja (bewaffnet bei der ersten erfolgreichen Konvertierung; die Demonstration ist die
Lektion), Katalogeintrag NEIN: die D-661-Editorial-Schranke (Standard-Keyboard-Verhalten bekommt nie einen
eigenen Eintrag, binding) wurde vor der Umsetzung gegen den ursprünglichen Plan angewandt (Plan-Korrektur
dokumentiert). Zwei Plan-Präzisierungen: die D-416-Materialisierungsstellen sind bewusst KEINE Fensteranker
(der composing-Guard macht sie unerreichbar — keine toten State-Writes), und die Tests bleiben reines JUnit
statt Robolectric (D-669/D-619/D-632/D-642/D-647-Präzedenz).

**Umsetzung:** `DoubleSpacePeriodPolicy` (rein, DeferredSpacePolicy-Präzedenz) mit dokumentierter
Guard-Reihenfolge und der dokumentengeründeten Trailing-Space-Lektüre (die D-416-Disziplin: nie einem
Flag vertrauen); `DoubleSpacePeriodPolicyTest` +13 (Happy-Pair, C-29-aus, Feld-Gate, Fenster, leeres
Dokument, Nicht-Space-trailing, der D-416-Fall, Ziffern, alle Skripte, Interpunktion/Quote/Hyphen/zweites
Space, composing, T-05-Ambiguität, Trigger-Alphabet). Service: `lastSpaceWriteTime` (neben
`lastBackspaceTime`), die Konvertierung im `KeyCode.SPACE`-Zweig — `pendingSuggestionSpace` wird vor dem
Pre-Delete entwaffnet (der gelöschte Space IST der bewaffnete; D-29s Space-Eater darf nicht doppelt
löschen), der Tip armiert nach der Konvertierung; Bruchstellen nach D-489-Muster (handleKey-Kopf für jede
Nicht-Space-Taste, handleLongPress, handleLongPressAlternative, consumeSelection, onStartInput-Feldblock,
onUpdateSelection-Caret-Move mit D-123-Echo-Ausnahme); Bewaffnung im Space-Zweig und an den sieben
Chip/Glide-Commit-Stellen (das pendingSuggestionSpace-Muster: Glide-Grenze, verbatim, NORMAL, Split-Commit,
AMBIGUOUS_CASE, Glide-Release, D-657-Zeit-Chips). Settings: KEY/DEF_DOUBLE_SPACE_PERIOD in
Store+Mapper+toAdaptSettings+EXPORT-Order, der Schalter in settings_keys.xml direkt unter dem
Delay-Slider. Strings × 32 Locales: `d670_double_space_period_title/_summary`,
`d670_tip_double_space_period_chip` und die `double_tap_delay_summary`-Erweiterung je Sprache
(dominierendes EOL je Datei, CRLF durchgehend). Die AAPT-Falle der Runde: das erste Tip-Präfix `"? "` parst
der Ressourcen-Compiler als Theme-Attribut-Referenz (`?attr/...`) — die Hauskonvention ist das
✨-Präfix (d619/d647), gefixt über alle 32 Dateien. Tests: 2.649 grün (Debug-Variante, 0 Fehler). Bump
1.5.55 (740) als eigener Commit vor dem Device-Build. Geräteläufe: Plan §8 (13 Punkte). Push fährt der Nutzer.

**Nachbesserung (Geräte-Runde 1, 2026-12-21):** die Geste feuerte nie — der Log-Befund: 183 ms zwischen den
beiden Spaces (weit im Fenster), das zweite fiel als gewöhnliches Space durch (Caret 17→18, kein Punkt).
Ursache: die Caret-Move-Bruchstelle saß in `onUpdateSelection`, wo das Echo des ERSTEN Space-Commits
(composing leer, Caret bewegt) nicht von einer echten externen Bewegung zu unterscheiden ist — bei
gewöhnlichem Tippen ist das D-123-Suppress-Flag gar nicht gesetzt (es trägt nur die Chip-Commits), das
Fenster wurde also bei JEDEM Wort-Commit sofort wieder genullt. Fix: der Bruch wanderte in
`reclaimWordAtCaret`s Genuine-Move-Zweig, unter die Ledger-Frühausstiegs-Prüfung ("caret N is our own
commit's, nothing to reclaim"), die das Eigen-Echo bereits ausnimmt; `onUpdateSelection` bleibt bruchfrei
(D-489s eigene Feinheit: "caret taps into the text ... do not break the pair"). Spec, Topics-Zeile,
Policy-KDoc und der Status-Var-Kommentar angeschrieben; Plan um die Round-1-Notiz ergänzt. Kein zweiter
Bump (derselbe unveröffentlichte 1.5.55-Slot); Suite 2.649 grün.
