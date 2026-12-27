# D-674 docs: insert the Progress entry (before the D-670 entry) and append History §705,
# byte-preserving (both files carry legacy non-UTF-8 bytes; pure read/replace on bytes).
import os

PROGRESS_ENTRY = """- **D-674 [Calculator Evaluation (=) - the bare `=` commits verbatim everywhere AND arms the one additive evaluation chip: backward term-boundary walk (SignFlip precedent) + recursive-descent grammar (locale decimal separator, + \\u2212 \\u00d7 \\u00f7 /, ^ right-assoc above unary minus, implicit multiplication, superscript powers, % postfix \\u00f7100, \\u00b0 as a degrees annotation, sin/cos/tan/log with last-wins deg/rad tokens and the degrees default, lowercase letter-run segmentation so "degsin30" parses while blog/Rad/radar/tangent/logic reject), 12-significant-digit result formatting (0,1+0,2 \\u2192 0,3, ASCII minus, no scientific notation), the chip tap inserting the result behind the committed `=` (typed spaces kept as-is, one mirror space when whitespace sat immediately before the `=`), the chip surviving spaces and whitespace-only backspaces behind the `=` and dying on non-whitespace input, backspace past the `=`, caret away, field change or a fresh `=`, \\u00f70/\\u221e/NaN as an error chip (one new string \\u00d7 32), unparseable terms staying literal without a chip, A-07 never arming and nothing learning (the six function tokens locked out in learnWord AND learnWordStrong), field gates login/URL/no-suggestions/password (D-650 hygiene, the one deliberate narrowing of the plan's literal "any field"), no setting, no new keys, D-635 untouched, C-09-off leaving prose without the `=` (documented dependency)] - IMPLEMENTIERT (2026-12-22, History \\u00a7705) - NOT yet device-confirmed:**
  Origin: die Gap-Analyse (Tier 3, "Calculator evaluation (=)", S-M); der Plan `calculator-evaluation.md` aus dem Planungs-Chat 2026-12-21/22 mit den verbindlichen Nutzer-Calls (additiver Chip statt Commit-Ersatz, Ein-Handler-ueberall statt Feld-Gates dank der 0-links-`=`-Korrektur, Leerzeichen-/Backspace-Überleben hinter dem `=` als feste Vorgabe, ^ rein, Fehler-Chip mit Meldung).
  Umsetzung: `MathTerm` (rein, SignFlip-Praezedenz) + `MathTermTest` +63; Service: der Abfangpunkt am Ende von `handlePunctuationDelimiter` (der eine Punkt, den Mathe-Seiten-Tap UND der Zahlenreihen-0-links-Slide erreichen; Login/URL/Keine-Vorschlaege fegen vorher ab), `showCalcEvalChip` als viertes Geschwister der Delimiter-Kette (ein Space hinter dem `=` re-assertiert statt zu loeschen), der `CALC_EVAL`-Kind im SuggestionController (direkt gebaut, nicht in STALE_BAR_WORD_KINDS, Anchor-Re-Derivation an jedem Render und beim Tap - D-657-Disziplin), Lern-Sperre x 2, clearSuggestions-Raeumung.
  Strings: `d674_calc_not_computable` x 32 Locales (nach der d670-Tip-Zeile je Datei, dominierendes EOL, CRLF durchgehend).
  Tests: `MathTermTest` +63 (Grenz-Walk, Grammatik-Matrix, Locale, Formatierung, Anker, Lern-Set); volle Suite 2.712 gruen (0 Fehler), assembleRelease gruen. Bump 1.5.56 (741) als eigener Commit vor dem Device-Build. Geraetelaeufe: Plan §13. Push faehrt der Nutzer.

"""

HISTORY_ENTRY = """## §705 - D-674: Rechner-Auswertung (=) — das verbatim-= mit dem additiven Ergebnis-Chip (1.5.56/741)

Origin: die Gap-Analyse (doc/analysis/feature-gap-vs-mainstream-keyboards.md, Tier 3, "Calculator
evaluation (`=` computes)", S-M). Der Plan (calculator-evaluation.md) entstand über zwei Chat-Tage; die
weltbewegenden Nutzer-Korrekturen: die „=" ist seit D-511 auch im Fließtext erreichbar (0-links der
Zahlenreihe — die erste Recherche hatte das fälschlich nur auf Seite 1 verortet; grep-Lücke: die
Eckbelegungen sind String-Werte einer Map, keine Char-Literale), daraus folgte der
Ein-Handler-überall-Entwurf; und der Chip ist rein ADDITIV — das „=" commitet immer verbatim, nichts wird
zurückgehalten (das ersetzte den ursprünglichen „Chip statt Commit"-Entwurf; ein literals „=" hat keinen
Edge-Case mehr). Die Lebensdauer-Regel kam als feste Nutzer-Vorgabe: Leerzeichen hinter dem „=" bleiben,
töten den Chip nicht und werden beim Einfügen respektiert; Backspaces, die nur diese Leerzeichen
entfernen, lassen ihn ebenfalls leben.

**Design-Calls (alle im Planungs-Chat beantwortet):** Trigger nur das explizite bare-= (keine
Fließtext-Erkennung — die „3-4"/„2012-2015"-False-Positives-Variante wurde abgelehnt); ^ als Operator
rein (seit D-511 auf 6-links erreichbar), * und & bleiben literal; Fehler-Chip mit Meldung (1 String × 32)
statt stumm; deg/rad-Default = Grad (das Label der Winkel-Taste), letzter Token gewinnt; ° als
Grad-ANNOTATION („90°=" druckt 90, erst trig rechnet um — sin90° = 1 in beiden Modi); % =
÷100-Postfix (Gboard/Samsung-Konvention, bewusst nicht die additive Lesart); Grenz-Walk mit
case-sensitiver Voll-Segmentierung der Letter-Runs (degsin30 parst, blog/Rad/radar/tangent/logic nicht);
Lern-Sperre inkl. der sechs Funktionstoken; C-09-off lässt Fließtext ohne „=" (akzeptierte Abhängigkeit);
kein Setting, keine neuen Tasten, D-635 unberührt, kein Feature-Tip in Runde 1.

**Umsetzung:** `MathTerm` (rein) mit Grenz-Walk, rekursiv-absteigender Grammatik (Präzedenz postfix > ^
[right-assoc, fester als unäres Minus: -2^2 = -4] > unäres Minus > implizite Multiplikation [π / ( / √ /
Funktion, nie bare Zahl] > × ÷ / > + −), 12-signifikanten-Stellen-Formatierung (BigDecimal-Rundung,
0,1+0,2 → 0,3, ASCII-Minus im Output, keine wissenschaftliche Notation) und dem Anchor (Leerzeichen
hinter dem „=" überleben, Nicht-Whitespace/„="-Löschung/Caret-weg/Feldwechsel töten; Mirror-Lücke =
Leerzeichen DIREKT vor dem „="). Service: der Abfangpunkt am Ende von handlePunctuationDelimiter —
Mathe-Seiten-Tap und 0-links-Slide laufen beide dort ein; Login/URL/Keine-Vorschläge fegen vorher ab (kein
Chip), Passwort gated in showCalcEvalChip selbst (D-650-Hygiene; die eine bewusste Präzisierung des
Plan-Wortlauts „beliebiges Feld", dokumentiert im Plan §6); showCalcEvalChip als viertes Geschwister der
Delimiter-Kette (ein Space hinter dem „=" re-assertiert statt clearSuggestions); der CALC_EVAL-Kind im
SuggestionController (D-657-Form: direkt gebaut, nicht in STALE_BAR_WORD_KINDS, der Tap re-deriviert
frisch), Takeover-Block in showSuggestions vor dem Zeit-Block (das Label spiegelt die lebende
Whitespace-Lücke); Tap: commitText(prefix + Ergebnis), kein Undo-State, kein Lernen; Fehler-Chip nur
informativ (Tap verwirft). Lern-Sperre: learnWord (SKIPPED-Shape, das die A-07-Undo-Maschinerie kennt)
UND learnWordStrong. Strings × 32 nach der d670-Tip-Ankerzeile (dominierendes EOL je Datei, CRLF
durchgehend). Tests: MathTermTest +63; volle Suite 2.712 grün, assembleRelease grün. Bump 1.5.56 (741)
als eigener Commit vor dem Device-Build. Geräteläufe: Plan §13. Push fährt der Nutzer.
"""

def splice(path, old, new):
    with open(path, 'rb') as f:
        raw = f.read()
    nl = b'\r\n' if b'\r\n' in raw else b'\n'
    anchor = old.encode('utf-8')
    assert anchor in raw, 'anchor missing in ' + path
    replacement = new.replace('\n', nl.decode('ascii')).encode('utf-8')
    raw = raw.replace(anchor, replacement, 1)
    with open(path, 'wb') as f:
        f.write(raw)
    print('ok:', path)

# Progress: insert the entry right before the D-670 entry line.
splice(
    'doc/books/AdaptKey-Progress.md',
    '- **D-670 [Double-Space',
    PROGRESS_ENTRY.replace('\n', '\n') + '- **D-670 [Double-Space',
)

# History: append §705 at the end (after the final §704 line's paragraph, one blank line ahead).
with open('doc/books/AdaptKey-History.md', 'rb') as f:
    raw = f.read()
nl = b'\r\n' if b'\r\n' in raw else b'\n'
entry = HISTORY_ENTRY.replace('\n', nl.decode('ascii')).encode('utf-8')
if not raw.endswith(nl):
    raw += nl
raw += nl + entry
with open('doc/books/AdaptKey-History.md', 'wb') as f:
    f.write(raw)
print('ok: History appended')
