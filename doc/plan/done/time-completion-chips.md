# AdaptKey — Plan: Time Completion Chips (Ziffernfolgen → Uhrzeit-Chips, D-657)

**Status: GESCHLOSSEN (2026-12-17). Implementiert in History §693 (v1.5.45/versionCode 730,
2026-12-17) — Code + Tests committed, volle Suite grün (Debug-Variante, 2570 Tests, 0 Fehler), ein
Abschluss-Bump für die Runde. Drei Geräte-Fund-Nachbesserungen derselben Sitzung (Echo-Render-Wisch,
Stale-Chip bei Backspace, fehlende Übernahme des verkürzten Runs — §7) fuhren im selben
unveröffentlichten 1.5.45-Slot. Geräte-bestätigt vom Nutzer 2026-12-17 („Perfetto!"). Die Runde ist
geschlossen; Release nach RELEASE RECIPE mit der nächsten Release-Runde.**

Origin: Nutzer-Anfrage (2026-12-17) — Komfort-Feature für die Vorschlags-Chips: beim Tippen
einer drei- oder vierstelligen Zahl im Wertebereich soll **vor** jedem Trennzeichen ein Chip
entstehen, der daraus eine Uhrzeit macht (`0825` → Chip `08:25 Uhr`/`08:25`, `1603` →
`16:03`, `3516` → kein Chip). Dreistellig mit beiden Null-Varianten (`825` → volle Matrix),
und die Punkt-Schreibweise wird identisch bedient (`08.25` → `08:25`) — die inzwischen
verbreitete „faule" Uhrzeit-Schreibweise ohne Doppelpunkt. Zweiter Nutzer-Vorschlag
(2026-12-17, eingearbeitet): zusätzlich zum Suffix-Chip immer ein **nackter Chip** ohne
„ Uhr" — für Leute, die das Suffix nicht verwenden, aber den Doppelpunkt-Sparer schätzen.
Hartes Gebot des Nutzers: daraus darf **nie** eine Auto-Korrektur werden, der Chip wirkt
ausschließlich per Tipp.

---

## 0. Kurzfassung

- Beim Tippen einer reinen Ziffernfolge (oder `Ziffern.Punkt.Ziffern`-Form) erscheint im
  Moment des **letzten Tastenschlags** — Cursor direkt hinter der letzten Ziffer, noch ohne
  jedes Trennzeichen — ein tap-only-Chip, der die getippten Ziffern in `h:mm`-Form bringt.
- Zwei Chip-Familien: der **nackte Chip** (nur Doppelpunkt-Ersatz) universell in allen
  Sprachen, der **Suffix-Chip** („ Uhr") zusätzlich in Sprachen mit Konvention (V1: Deutsch).
- Umsetzung als **dritte Schwester** an der bestehenden Lookback-Auswertung neben D-137
  (Ziffern erreichten Fix-Pfad nie: `14:30␣` → „Uhr"-Chip) und D-376 (S-12: Tempo-Chip
  (km/h)): neue reine Objekt-Klasse, ein zusätzlicher Zweig im vorhandenen Gate, ein
  eigener Kind-Typ für den Tap-Commit. Keine Änderung an Composing, Autokorrektur oder
  Commit-Pfaden — der Nutzer will es explizit einfach und ohne Berührung bestehender
  Mechaniken (2026-12-17).

---

## 1. Befund — die Anbindung existiert bereits

1. **Ziffern bilden nie einen Composing-Span.** Eine führende/alleinstehende Ziffer gilt als
   Trennzeichen (`AdaptKeyService.kt`, KeyCode.CHAR-Zweig: `extendsToken` verlangt für Ziffern
   ein bereits nicht-leeres Composing); `0825` landet damit als Kette **unsichtbarer
   Einzel-Commits** im Feld. Nutzer-sichtbar gibt es keinen „Commit-Moment" — die Zahl liegt
   nach dem letzten Schlag hart im Text, ohne Unterstreichung.
2. **Genau dort sitzt das Gate.** Der Trennzeichen-Zweig von `finalizeAndCommit` liest seit
   D-137/D-376 den geteilten Lookback (D-530, Geteilte Lookback-Lesung:
   `ic.getTextBeforeCursor(TIME_LOOKBACK, 0)`) und ruft `showTimeSuggestion` /
   `showSpeedUnitSuggestion`. Der neue Trigger hängt als `showTimeCompletionSuggestion` an
   derselben Stelle — synchron zum Tastenschlag, kostet nur einen Regex auf einem kurzen
   String, keine Store-Abfragen.
3. **Klärung „Commit" (Diskussion mit dem Nutzer, 2026-12-17):** Der Chip erscheint
   nutzersichtbar **beim Tippen**, nie nach einem Trennzeichen. Der interne Einzel-Commit je
   Ziffernschlag ist technisch unvermeidlich und unsichtbar. Die Alternative — echte
   Composing-Spans für Ziffern-Züge — wurde bewertet und **abgelehnt**: tiefer Eingriff ins
   Eingabe-Herzstück (führende-Ziffer-Regel, „W8rt"-Typo-Pfad, Reclaim, Feldtypen) für null
   sichtbaren Unterschied; der Nutzer segnete die einfache Variante ausdrücklich ab
   („so erstellen wir den Plan … keine bestehenden Mechaniken anfassen").
4. **„Nie Auto-Korrektur" ist strukturell erfüllt.** Chips sind in AdaptKey grundsätzlich
   display-only; der neue Chip wird rein als Extra-Angebot gebaut (D-238-Präzedenz: Frühe
   Implementierung (Referenz)) — nicht als S-06-Pending-Preview, ohne jede Änderung an
   `finalizeAndCommit`/`commitComposingToken`. Es existiert schlicht kein Punkt, an dem er
   automatisch anwendbar wäre. Gelernt wird bewusst nichts (`learnWord` nimmt ohnehin nur
   reine Buchstabenwörter — ein Uhrzeit-Chip würde das Wörterbuch auch nie verdünnen).
5. **Kein Konflikt mit D-137.** Dessen Muster verlangt bereits getippten Doppelpunkt plus
   nachlaufendes Whitespace (`\d{1,2}:\d{2}\s+$`); das neue Muster verlangt Ziffern/Punkt
   direkt vor dem Cursor ohne Whitespace — disjunkte Zustände, nie beide gleichzeitig. Die
   D-141-Falle (Uhr-Vorschlag zu früh: Chip nie ohne trennendes Leerzeichen anwendbar) stellt
   sich hier gar nicht: der Chip **ersetzt** die Ziffern komplett und trägt seine interne
   Formatierung in sich. Bei reinen Ziffern ist die Leiste sonst leer — die Chips verdrängen
   keine Wort-Chips.

---

## 2. Verhalten (V1)

| Eingabe (Cursor direkt dahinter, kein Trennzeichen getippt) | Chips (Suffix-Varianten nur in Konventionssprachen, V1: Deutsch) |
|---|---|
| `0825` | `08:25 Uhr` und `08:25` |
| `1603` | `16:03 Uhr` und `16:03` |
| `3516` | — (Stunde 35) |
| `2400` | — (Stunde 24) |
| `0875` | — (Minute 75) |
| `825` | `8:25 Uhr`, `08:25 Uhr`, `8:25`, `08:25` |
| `08.25` | `08:25 Uhr` und `08:25` |
| `8.25` | `8:25 Uhr`, `08:25 Uhr`, `8:25`, `08:25` |
| `10115` (5+ Ziffern, PLZ) | — (zwischendrin kurzes Aufblinken, s. u.) |

- **Wertebereich strikt** (h 0–23, m 0–59): anders als bei D-137 (bewusst form-only, weil ein
  Nachbarwort-Chip harmlos ist) schreibt dieser Chip aktiv Text um — die Prüfung ist Pflicht,
  vom Nutzer so benannt (`3516`), und billig.
- **4-stellig = getippte Form** (führende Null bleibt, `0825` → `08:25…`), **3-stellig = beide
  Null-Varianten** — exakt die Nutzer-Beispiele; jede Variante erscheint als Suffix- und als
  nackter Chip (dazu s. u.).
- **Punkt-Variante** mit gleicher 3/4-Regel; Grenzfall `025` → `0:25`/`00:25` (beide Varianten
  fallen fast zusammen, ist ok).
- **Zwei Chip-Familien** (Nutzer-Vorschlag + Bestätigung, 2026-12-17):
  - **Nackter Chip, universell** in allen Sprachen (`08:25`) — er spart nur den Doppelpunkt
    und hängt von keiner Sprachkonvention ab. Er ist damit der Nachfolger der ersten Runde
    „generisch ohne Suffix": jener Beschluss bleibt inhaltlich erhalten, wird aber nicht mehr
    als Ausschluss des Suffixes gelesen, sondern als Definition des nackten Chips.
  - **Suffix-Chip, nur in Konventionssprachen** (`08:25 Uhr`) — V1 Deutsch, über die bestehende
    `timeSuggestionWord`-Naht (D-410, LanguageRules-Schnitt); Sprachen mit `null` bekommen
    ausschließlich nackte Chips. Andere Formate („8:25 AM") bleiben mögliche spätere
    Erweiterung, kein V1-Bestandteil.
  - **Volle Matrix bei dreistellig** (Nutzer-Entscheidung 2026-12-17): {wie getippt, mit Null}
    × {Suffix, nackt} = 4 Chips bei `825`; die Leiste ist bei reinen Ziffern sonst leer.
- **Unterscheidbarkeit in der Leiste** (Nutzer-Gebot „sauber unterscheidbar"): Suffix-Chip auf
  Position 1 in normaler Chip-Farbe, nackter Chip dahinter gedimmt/Sekundärton über die
  vorhandene `chipTextColor`-Mechanik (pro Kind-Typ); Amber bleibt den LLM-Chips vorbehalten
  (D-648, LLM Chips Amber) und wird nicht recycelt; kein neues Farb-/Skin-System. Stabile
  Positionen (S-02/S-03), und das bewaffnete A-07-Undo-Fenster fängt einen Veripper sofort ab.
- **Nach dem ersten Trennzeichen entfallen die Chips** („beim Commit kommt kein Chip") — dort
  bleibt es ausschließlich beim D-137-Verhalten für den Doppelpunkt-Fall (`08:25␣` → „Uhr").
- **Transientes Aufblinken** bei längeren Ziffernfolgen (PLZ `10115`: bei `101` kurz Chips,
  bei `1011` → `10:11`, bei `10115` → weg; Jahre `2026` → `20:26` wird *angeboten*) ist
  akzeptiert: nur angeboten, mit dem nächsten Schlag wieder weg, nie erzwungen.
- **Kein Komma als Trenner** (Nutzer-Entscheidung 2026-12-17): das Komma ist das deutsche
  Dezimaltrennzeichen, `12,50` ist überwiegend ein Preis — Rauschen. Der Punkt dagegen ist im
  Deutschen als Dezimalzeichen unüblich, `08.25` ist dort überwiegend wirklich eine Uhrzeit.

---

## 3. Umsetzung (minimal, additiv)

1. **Neu:** `app/src/main/kotlin/de/froehlichmedia/adaptkey/suggestion/TimeCompletion.kt` —
   reines Objekt, Schwester von `SpeedUnitCompletion`: Lookback-Schwanz parsen
   (`(\d{4}|(\d)\.(\d{2})|(\d)(\d{2}))$`-Familie, Details frei) → Liste von Chip-Strings +
   Länge des zu ersetzenden Zeichen-Runs. Nackte Varianten immer; Suffix-Varianten nur, wenn
   `LanguageRulesRegistry.rulesFor(activeLanguage).timeSuggestionWord()` nicht `null`
   liefert (V1: Deutsch). Unit-testbar wie `TimePatternTest`.
2. **Hook:** im bestehenden Empty-Composing-Gate (`finalizeAndCommit`-Trennzeichen-Zweig,
   `AdaptKeyService.kt` ~6806) eine dritte Schwester `showTimeCompletionSuggestion(
   beforeCursor)`, die per `controller.clear()`/`update` direkt pusht (Muster der
   Geschwister) und am kombinierten Gate teilnimmt. Eine zusätzliche Bedingung in der
   vorhandenen Bedingungskette — sonst wird nichts an der Commit-Logik angerührt.
3. **Tap-Commit:** eigener Kind-Typ (z. B. `TIME_COMPLETION`) mit eigenem Zweig in
   `onSuggestionClicked`: `deleteSurroundingText` der erkannten Run-Länge,
   `commitText(Chip + suggestionTrailingSpace)`. Eigener Kind ist Pflicht: `NORMAL` fügt nur
   an (kann die Ziffern nicht ersetzen) und die `contains(' ')`-Route ist für Wort-Splits
   reserviert. Vorbilder für das Ersetzen committeden Textes: `applyMerge`/`applySplit`.
   Dazu wie bei den Geschwistern: `pendingSuggestionSpace`,
   `suppressNextReclaimSpaceReset`, `armShiftForNextWord`; **A-07-Undo-Fenster bewaffnen**
   (COMPOUND-Präzedenz: ein Chip, der Text umschreibt, verdient die Rückhol-Möglichkeit);
   **nichts lernen**, keine Kapitalisation (Ziffern haben keinen Kasus). Beide Chip-Familien
   committen identisch (gleicher Run, gleicher Chip-Text) — ein Commit-Pfad genügt; die
   Trennung für Farbe/Reihenfolge läuft über Style-Flag am `DisplayItem` oder zwei Kind-Werte
   mit gemeinsamem Zweig, entschieden nach der vorhandenen `SuggestionBarView`-Mechanik
   (`chipTextColor` pro Kind).
4. **Tests:** `TimeCompletionTest` (3/4 Ziffern, Punkt-Varianten, beide Chip-Familien,
   Suffix-los für `null`-Sprachen, Bereichs-Grenzen `0000`/`2359` ✓, `2400`/`3516`/`0875` ✗,
   ≥5 Ziffern ✗, Trennzeichen dahinter ✗, Reihenfolge Suffix vor nackt); je nach Machbarkeit
   ein Controller-/Tap-Test des neuen Zweigs.
5. **Offen bis zur Implementierung (klein):** ob die Nummern-/Taschenrechner-Oberfläche durch
   denselben Gate-Pfad committet wie die Long-Press-Ziffern der Buchstabenseite
   (`initialSurfaceFor` routet Zahlen-Felder direkt auf Symbole/Taschenrechner). Falls nicht:
   dokumentieren und als Folge-Thema entscheiden — V1 lebt ggf. nur auf der Buchstabenseite.

---

## 4. Nicht-Ziele (V1)

- Sprach-Formate jenseits des deutschen „ Uhr"-Suffixes (12 h, „8:25 AM", eigene
  Suffix-Wörter anderer Sprachen) — mögliche Folge über `LanguageRules`.
- Komma als Trenner.
- Datum-Erkennung (`TT.MM`), sonstige Zahlen-Completes.
- Jegliche Änderung an Composing-Architektur, Autokorrektur, S-06-Preview oder dem
  D-137/D-376-Verhalten selbst.

---

## 5. Nutzer-Entscheidungen (recorded)

- 2026-12-17: **nur Punkt** als Trenner, kein Komma (V1).
- 2026-12-17: **nackter Chip zusätzlich zum Suffix-Chip**, in der Leiste sauber
  unterscheidbar — Leute, die das Suffix nicht möchten, bekommen den Doppelpunkt-Sparer
  trotzdem.
- 2026-12-17: **Suffix-Chip nur in Konventionssprachen** (V1 Deutsch, `timeSuggestionWord`),
  nackter Chip universell — bewusste Teil-Aufhebung der ersten Runde „generisch ohne
  Suffix".
- 2026-12-17: **volle Matrix bei dreistellig** (4 Chips: `8:25 Uhr`, `08:25 Uhr`, `8:25`,
  `08:25`).
- 2026-12-17: **Chip beim letzten Tastenschlag, vor jedem Trennzeichen**; keine
  Composing-Architektur-Umstellung — „Wir wollen es einfach halten und keine bestehenden
  Mechaniken anfassen."
- 2026-12-17: Plan erstellt (D-657) und mit dem zweiten Vorschlag in einem Docs-Commit
  fertiggestellt.

---

## 6. Der angekündigte weitere Vorschlag — eingearbeitet

Der in Aussicht gestellte weitere Vorschlag (2026-12-17) war die zweite Chip-Familie: nach
`0825` nicht nur `08:25 Uhr`, sondern zusätzlich ein nacktes `08:25` — für Nutzer, die das
Suffix nicht verwenden wollen, aber den Doppelpunkt-Sparer schätzen; in der Leiste sauber
unterscheidbar zu machen. Er ist in §2 (Verhalten), §3 (Umsetzung) und §5 (Entscheidungen)
eingearbeitet und mit dem Nutzer ausdiskutiert — das Aussetzen ist damit aufgehoben; die
Umsetzung startet auf explizites Go des Nutzers.

---

## 7. Geräte-Runde (2026-12-17, 1.5.45/730)

Die Nutzerrunde auf 1.5.45/730 (Google Keep) bestätigt das Feature abschließend mit „Perfetto!".
Drei Geräte-Funde derselben Sitzung, alle drei noch am selben Tag durch Nachbesserungen geschlossen
(alle in History §693 dokumentiert, alle im selben unveröffentlichten 1.5.45-Slot):

1. **Keine Chips sichtbar** — der bloße `setSuggestionBarItems`-Direkt-Push wurde von den
   Commit-Echo-Renders (D-123 Reclaim/Shift-Arm-Renders + entprellter Reclaim-Render) aus dem
   leeren Controller-Zustand sofort wieder überbaut. Fix: die Chips liegen im Feld
   `timeCompletionItems`, und `showSuggestions()` behauptet sie über einen eigenen Takeover-Zweig.
2. **Stale-Chip bei Backspace** — „1536" + Backspace ließ „15:36 Uhr" über dem dreistelligen
   „153" stehen (die Backspace-Wege werten den Lookback nicht neu aus). Fix: die Takeover-
   Neubehauptung validiert jeden Render frisch gegen das Live-Dokument.
3. **Kein neuer Chip nach dem Backspace** — die Validierung des zweiten Fixes verwarf einen
   abweichenden Zustand nur. Fix: voller Abgleich — identischer Chip-Satz neu behauptet, anderes
   gültiges Run übernommen („153" zeigt sofort die „1:53 Uhr"-Familie), kein Run verworfen.

Die Offen-Punkte des Plans sind damit alle beantwortet: die Nummern-/Taschenrechner-Oberfläche
läuft über denselben Gate-Pfad (die Feature lebt auf beiden Oberflächen), und die drei
Nutzer-Entscheidungen aus §5 sind implementiert wie beschlossen. Die Runde ist geschlossen.
