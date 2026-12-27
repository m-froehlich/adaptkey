# AdaptKey — Plan: First-Key Neighbour Confidence (Ersttasten-Slips mit hoher Konfidenz still korrigieren)

**Status: ABGESCHLOSSEN — Umsetzung abgeschlossen: Code + Unit-Tests grün (2026-11-30, 2102 Tests,
v1.4.17/versionCode 653), assembleDebug grün. Eine eigene Geräteabnahme (§7) ist nicht dokumentiert;
auf Nutzer-Anweisung 2026-12-27 nach `done/` verschoben.**

Origin: Nutzer-Anfrage (2026-11-30) — der Nutzer tippt mit dem linken Zeigefinger (Muster-Tippzonen
entsprechend verschoben) und verliert trotzdem dauerhaft Wörter wie `"Ofeffer"` statt `"Pfeffer"`:
das falsch aufgelöste O am Wortanfang wird nie still korrigiert, obwohl der Slip Kosten 1 hat.
Gleiche Klasse spiegelbildlich für Rechts-Zeigefinger: q/w. Die Reihen darunter sind beim Nutzer
nicht betroffen (weniger Reichweite, keine einseitige Reichweiten-Bias — passend zum
PatternSeed-Modell, D-068/D-071). Autokorrektur steht auf Mittel (Default).

---

## 0. Kurzfassung

Zwei Kernänderungen, beide deterministisch (kein LLM, kein neues Setting):

- **A — Positionsbonus im Vertrauensmodell (D-353/D-407):** eine Kosten-1-Substitution, deren
  *einzige* Differenz am **ersten Zeichen** liegt und deren Erstbuchstaben echte Tastatur-Nachbarn
  sind, bekommt in `forUnknownToken` einen begrenzten Bonus von **+0.10**. Das hebt genau die
  Klasse, die der Nutzer meint, über Mittels Auto-Schwelle — und trennt sich sauber vom
  geschützten D-114-Horrorfall `"Virhin"` → `"Virgin"`, dessen Differenz **mitten im Wort**
  liegt (Position 3) und der deshalb keinen Bonus erhält.
- **B — Bucket-Marge (D-209-Familie):** die Nachbarn-Buckets in `correctionCandidates` bekommen
  eine feste Untergrenze von 300 pro Bucket (bislang `CANDIDATE_LIMIT / firstChars.size` = 222 für
  9 Buckets), finanziert über ein eigenes kleines Digit-Budget. Gesamtkandidatenvolumen bleibt
  konstant (D-160/D-208-neutral). Ohne B ist der Kandidat `"pfeffer"` mit Rang **217 von 222**
  nur 5 Plätze vor dem stummen Verhungern — B macht den Effekt von A robust.

Explizit **nicht** Teil dieses Plans: Tap-Evidenz-Fusion in den Wörterbuchpfad und die
Trainings-Asymmetrie des Touch-Modells (beides §6).

---

## 1. Befund (Analyse vom 2026-11-30)

Für `"ofeffer"` (unbekanntes Token) läuft heute:

1. **Kandidat wird gefunden:** `candidateFirstChars` (D-038) sucht in `{o, ö, i, p, k, l, 8, 9, 0}`
   — 9 Buckets à `2000 / 9 = 222` (Nachbarn-Buckets gekappt, D-209; eigenes Zeichen o ungekappt).
   `"Pfeffer"` (freq **157**, NOUN, `dictionaries/de/dict.tsv:11794`) ist in seinem p-Bucket der
   Länge 6–8 **Rang 217 von 1941** — drin, mit 5 Plätzen Marge.
2. **Kosten sind 1:** o→p ist QWERTZ-nachbar (`ADJACENT_SUB_COST = 1`,
   `app/src/main/kotlin/de/froehlichmedia/adaptkey/dictionary/DictionarySuggestionProvider.kt:1398`).
   Das Kostenmodell verhält sich also exakt wie vom Nutzer erwartet.
3. **Konfidenz scheitert:** `forUnknownToken` = Kostenfaktor 1,0 × Nomen-Frequenzfaktor
   ln(157)/ln(**2000**) ≈ **0,665** (`CorrectionConfidence.kt:233–240, 285`). Mittel verlangt
   **0,75** (`AutocorrectAggressiveness.kt:48`) — durchgefallen. Sogar Aggressiv (0,70) scheitert.
   Chip-Schwelle 0,30 erreicht → „Pfeffer" erscheint nur als Chip.
4. **D-039-Rettungsanker versagt praktisch:** der Rohkoordinaten-Pfad läuft (Wörterbuchpfad fand
   nichts, `AdaptKeyService.kt:5924`) und würde `"pfeffer"` sogar mit voller Konfidenz 1,0 still
   anwenden (`forRawCoordinateCorrection` ohne Präfixverschiebung, `AdaptKeyService.kt:6188–6196`)
   — aber er erzeugt `"pfeffer"` nur, wenn an der ersten Position **exakt p** der Zweitplatzierte
   des gelernten Modells ist (`RawCoordinateCorrection.kt:66–82`). Dieselbe Modellinstanz, die das
   o falsch aufgelöst hat, ist auch der Richter. Versagt sie (Runner-up ≠ p), bleibt „Ofeffer".
5. **Selbstverstärkung:** Rohtipps werden unter der **geometrisch getroffenen** Taste trainiert
   (`AdaptKeyboardView.kt:2179–2192`), commited wird aber über den kompansierten Modell-Pick
   (`AdaptKeyboardView.kt:3562–3583`). Grenzflächen-Tipps, die für p gemeint waren, lehren also
   o eine Rechtsdrift und p nie die echte Unterziehung — der Seed-Bias (INDEX_SHIFT_GAIN 0,5 bei
   voller Reichweite, `PatternSeed.kt:148`) wird an der Kappe `DEFAULT_MAX_OFFSET_FACTOR = 0.5`
   (`OffsetModel.kt:500`) nicht ausreichend wirksam.

**Warum genau die äußeren Buchstaben der zweiten Reihe:** der linke Zeigefinger hat Heimat bei
1/6 der Tastaturbreite (`PatternSeed.INDEX_HOME_FRACTION`), p ist seine maximale Reichweite →
größte seeded Streuung (1,25 halbe Breiten) und größte einseitige Unterziehung. q/w ist das
Spiegelbild für den rechten Zeigefinger. Untere Reihen: geringere Reichweite, und Finger bekommen
vertikal gar keinen Richtungs-Bias gesseedet (nur flache Streuung) — deckt sich mit der
Nutzerbeobachtung.

---

## 2. Woher die Nomen-Abstufung kommt — und warum sie berechtigt ist

Die Abstufung ist kein Grammatik-Konzept, sondern **Korpus-Epistemics**: sie modelliert, wie
verlässlich die Frequenzzahl eines Eintrags als Beleg dafür ist, dass der Nutzer *dieses* Wort
gemeint haben kann.

- **D-114 (Auslöser):** `"Virhin"` → `"Virgin"` (freq 62, NOUN) wurde still korrigiert — ein
  englischer Eigenname, ein Wikipedia-Korpus-Artefakt (siehe `doc/books/AdaptKey-History.md`,
  §D-114). Folge: ein Korrekturkandidat darf nie still greifen, wenn sein eigenes Verdienst zu
  dünn ist; zuerst als flaches Frequenz-Floor.
- **D-227 (Verfeinerung):** derselbe Floor blockierte `"übrigebs"` → `"übrigens"` (freq 79, OTHER,
  Kosten 1). Eine pauschale Kosten-1-Ausnahme hätte den D-114-Fall **wieder geöffnet** — beide
  sind Kosten-1-Slips (`h`/`g` ist genauso QWERTZ-nachbar wie `b`/`n`). Was sie unterscheidet,
  ist nicht die Kosten, sondern der POS-Tag: **ein seltenes Nomen in diesem Wikipedia-abgeleiteten
  Korpus ist unverhältnismäßig oft ein Eigenname-/Fremdwort-Artefakt; ein seltenes Nicht-Nomen bei
  Kosten 1 ist viel eher ein echtes Alltagswort, das der Korpus nur unterzählt.**
- **D-353/D-407 (heutige Form):** aus der ja/nein-Schwelle wurde die stetige Kurve
  `frequencyFactor`: Nomen werden gegen die Referenz **2000** bewertet („Jahren" mit 2000 geht
  durch, „Virgin" mit 62 bleibt außen), Nicht-Nomen gegen **25** (praktisch jedes ordentliche Wort
  ≥ 25 sättigt auf 1,0).

**Was das für diesen Plan bedeutet:** „Pfeffer" (157) ist exakt der Fall „echt gebräuchliches
Nomen", den die Kurve laut eigenem KDoc nicht strafen will — aber die Mittels-Schwelle (~300 für
Nomen) liegt über 157. Und entscheidend: der D-114-Horrorfall unterscheidet sich vom Nutzersfall
**nicht** über Frequenz oder POS, sondern über die **Position** (Position 3 vs. Position 0) —
genau die Evidenz, die die heutige Formel ignoriert. Das ist der Ansatzpunkt von Änderung A.

---

## 3. Design

### A. Positionsbonus in `forUnknownToken`

`app/src/main/kotlin/de/froehlichmedia/adaptkey/dictionary/CorrectionConfidence.kt`:

- Neue Konstante `FIRST_KEY_NEIGHBOUR_BONUS = 0.10` mit KDoc-Begründung (die Arbeitszahlen aus
  §3-A unten gehören dorthin, nach dem Konventionsmuster der Datei).
- `forUnknownToken` bekommt einen Parameter `firstKeyNeighbour: Boolean = false`:
  `raw = costFactor(cost) × frequencyFactor(...)`; wenn `firstKeyNeighbour && cost <= ADJACENT_COST`,
  `raw += FIRST_KEY_NEIGHBOUR_BONUS`, dann `raw.coerceAtMost(1.0)`, danach unverändert `capped(...)`
  — Prefix- und Digit-Cap gewinnen weiter (min), ein Präfixverschiebe-Fall bleibt also in jedem
  Fall ≤ 0,55.
- Der Provider
  (`app/src/main/kotlin/de/froehlichmedia/adaptkey/dictionary/DictionarySuggestionProvider.kt`,
  `bestCorrection`) setzt das Flag: gefaltete Token und Kandidat haben **gleiche Länge**, weichen
  **genau an Index 0** ab, und `keyboardProximity.adjacent(erstesTyped, ersterKandidat)`.
  Kosten 1 impliziert bereits gleiche Länge + einzelne Nachbar-Substitution (Einfügungen/Löschungen
  kosten 2), die Positionsprüfung ist also billig.
- **Nicht anfassen:** `forKnownWordOverride` (D-113/D-244-Ratio-Pfad, dort liegt Ohren/Ihren),
  `forSplit`, `forRawCoordinateCorrection`, alle Schwellen in `AutocorrectAggressiveness`.

**Arbeitszahlen (Mittel = 0,75, Aggressiv = 0,70, Vorsichtig = 0,90):**

| Fall | heute | mit Bonus | Wirkung |
|---|---|---|---|
| `"ofeffer"` → `"Pfeffer"` (157, NOUN, Pos. 0) | 0,665 → nur Chip | **0,765 → still ab Mittel** ✓ das Ziel | Nomen ab freq **≥ 140** still ab Mittel (bislang ≥ 300); ab **≥ 96** ab Aggressiv; ab **≥ 439** erst ab Vorsichtig — Abstufung bleibt erhalten |
| `"Virhin"` → `"Virgin"` (62, NOUN, Pos. 3) | 0,54 | **unverändert 0,54** | D-114-Schutz bleibt intakt — getrennt über die Position, nicht über Frequenz-Feintuning |
| Nicht-Nomen, Kosten 1, Pos. 0 | still ab freq 12 | still ab freq 9 | Band 9–11, konsistent mit D-227s „unterzählte echte Wörter"-Lesart |
| Nicht-Nomen/Nomen ≥ 25 bzw. ≥ 2000 | schon 1,0 | geklemmt auf 1,0 | kein Verhalten |

**Verworfene Alternative:** Nomen-Referenz nur für diese Klasse auf 500 relaxen (Pfeffer 0,813,
Virgin unverändert). Effektiv gleichwertig — der Bonus bewegt praktisch nur Nomen, da Nicht-Nomen
schon sättigen — aber sie bräuchte zwei statt einem Drehknopf und eine verschachteltere Formel;
der additive Bonus ist einfacher dokumentierbar und testbar.

### B. Bucket-Marge: feste Untergrenze für Nachbarn-Buckets

`app/src/main/kotlin/de/froehlichmedia/adaptkey/dictionary/SqliteDictionaryStore.kt`
(`correctionCandidates`, Zeile 1237–1248):

- Neue Konstante `FIRST_CHAR_NEIGHBOUR_MIN_LIMIT = 300`: `perBucketLimit =
  maxOf(FIRST_CHAR_NEIGHBOUR_MIN_LIMIT, CANDIDATE_LIMIT / firstChars.size)`.
- Für „ofeffer" (9 Buckets) steigt das Limit von 222 auf **300** — `"pfeffer"` (Rang 217) hat
  dann ~83 Plätze Marge statt 5. Eigene-Zeichen-Bucket bleibt ungekappt (D-209 unverändert).
- **Kostenseite:** der Anfrage-Umfang wächst von 9 × 222 = 1998 auf 9 × 300 = 2700 Kandidaten
  (+35 %) — die Kostenprüfung (banded DP) läuft pro Kandidat, und `bestCorrectionMs` wird bereits
  pro Commit geloggt (`AdaptKeyService.kt:6000–6003`); auf dem Gerät gegen den Ist-Wert prüfen.
  Falls das messbar springt: schmalerere Variante — Ziffern-Buckets (8/9/0, praktisch leer im
  deutschen Lexikon) auf ein eigenes kleines Budget (z. B. 50) setzen und den Rest auf die
  Buchstaben-Buckets verteilen ((2000 − 150) / 6 ≈ 308) — dann bleibt das Gesamtvolumen
  unverändert. Beide Varianten sind Ein-Zeilen-Änderungen; die zweite ist bevorzugt, wenn die
  Messung Anlass gibt.
- Randnotiz für die Ehrlichkeit: wenn der Nutzer `"pfeffer"` bereits **gelernt** hat, ist der
  Kandidat heute schon über die gelernte Tabelle erreichbar (pro Bucket eigene Abfrage,
  `SqliteDictionaryStore.kt:1321–1322`) — aber darauf zu bauen ist fragil (frische Installation,
  Verlernen, andere Pack-Versionen mit anderem Rang). B macht es zustandsunabhängig robust.

### C. Diag-Anreicherung (optional, eine Zeile)

Die D-172-Zeile (`AdaptKeyService.kt:5992–5996`) um `bestCorrectionCost`/`bestCorrectionConfidence`
erweitern, damit künftige Kalibrierrunden nicht wieder ohne die entscheidende Variable dastehen
(gleiches Motiv wie D-172 selbst).

---

## 4. Tests

Bestehende Suiten: `DictionarySuggestionProviderTest`, `AutocorrectAggressivenessTest` (die
Ohren/Ihren-Bodenkante), `SqliteDictionaryStoreTest`.

1. **Neues Golden:** `"ofeffer"` → `"Pfeffer"` (Einztrag freq 157, NOUN — reale Daten abbilden)
   wird bei **Mittel** still korrigiert; bei **Vorsichtig** nur Chip; bei **Aggressiv** still.
2. **D-114-Test bleibt unangetastet grün:** `"Virhin"` → `"Virgin"` wird bei keinem Level still
   angewendet (Position 3 → kein Bonus). Dieser Test darf **nicht** geändert werden — er ist die
   zentrale Schutzbehauptung von A.
3. **Neue Position-Nadel:** Nomen freq ~150, Kosten-1-Substitution **mitten im Wort** → nur Chip
   (beweist, dass die Position, nicht die Frequenz, die Klasse trennt).
4. **Prefix-Cap gewinnt:** unbekanntes Token mit plausiblem Präfix + Ersttasten-Nachbar-Slip
   bleibt ≤ 0,55 (nie still, jedes Level).
5. **B-Nadel:** Store mit > 222 häufigeren p-Wörtern (Länge 6–8) plus `"pfeffer"` (157) —
   `correctionCandidates("ofeffer", …)` enthält `"pfeffer"` weiterhin.
6. **D-041-Nadel:** ein Ziffern-Anfangs-Kandidat bleibt nach der Budget-Umverteilung erreichbar
   (Digit-Buckets nicht verhungern lassen).
7. **Vollständige Suite grün**; die acht goldenen Veto-Flächen (D-587) und die Split-Fälle
   D-473/D-504 liegen auf anderen Pfaden und müssen unverändert bleiben.

Nachtrag Umsetzung (2026-11-30): der bestehende D-221-Test
`diacriticCandidatesAreBoundedByFrequencyInAnOrdinaryKeyboardNeighbourBucket`
(`SqliteDictionaryStoreRoboTest`) behauptete bisher auch für `correctionCandidates` die reine
Anteilsteil-Kappung eines synthetischen Nachbar-Buckets — genau das hebt B absichtlich auf den
300-Floor. Der Test wurde geteilt: die diacriticCandidates-Hälfte (D-221, unveränderte Semantik)
bleibt als Kappungs-Nadel stehen, die Korrektur-Seite wird jetzt durch
`neighbourBucketFloorKeepsALowFrequencyCandidateReachable` mit realistischen Margen (290
Verdränger gegen 250-alte/300-neue Grenze) abgedeckt. Keine andere Bestandsassertion betraf die
geänderten Pfade; die volle Suite (2102 Tests) ist grün.

---

## 5. Umsetzung (Reihenfolge)

1. A umsetzen (Konstante + Parameter + Provider-Flag) mit Test 1–4.
2. B umsetzen (Untergrenze) mit Test 5–6.
3. C nach Bedarf.
4. `:app:testDebugUnitTest` grün; Version gemäß `rules/version-bump.md`.
5. Geräteabnahme (§7).

## 6. Anschluss-Themen (bewusst ausgeschlossen, keine Nummern vergeben)

- **Nomen-Strafe entfallen lassen / differenzieren — geprüft und verneint (2026-11-30).** Die
  These „die Bereinigungsrunden haben das Eigenname-Rauschen entfernt, die Strafe ist obsolet"
  hält der Datenprüfung nicht stand: (a) D-504/Q01 hat die *getaggte* PROPER_NOUN-Masse geräumt
  (3.802 Drops < 500, 1.625 Retags, hand-review der 300–499-Bande) und D-584/Q11 die geo-Lücken
  bei freq 200 gefüllt — die heutige PROPER_NOUN-Klasse ist klein und kuratiert (**0** Zeilen
  < 100). Aber (b) die eigentliche Schutzklasse ist **plain NOUN** (ohne PROPER_NOUN): 116.390
  Zeilen, davon 51.940 in freq 12–49, 9.971 in 50–99, 7.496 in 100–299 — Stichproben (55 Zeilen)
  zeigen weiterhin ~25–30 % Artefakte (Zeiss/Manhattan/Montaigne/Konbaung/Harappa/Thoma,
  cap/Services/PlayStation-EN-Strays, schnitzen-POS-Mistags, Benjaminen/Wassersporte-Junk). Und
  (c) der D-114-Patzenfall lebt: `"Virgin"` 62, plain NOUN, unverändert — bei Wegfall der Kurve
  wäre ln(62)/ln(25) → 1.0, `"Virhin"` → `"Virgin"` würde **auf jedem Level** still greifen, und
  beide gepinnten Tests
  (`CorrectionConfidenceTest` „D-114 a rare noun stays below every aggressiveness level's auto
  threshold - Virgin", `DictionarySuggestionProviderTest`-Repro) würden rot. Zusätzlich liefe
  `forSplit` über die Nicht-Nomen-Kurve (D-504s SPLIT-Schwellen sind gegen die Nomen-Kurve
  kalibriert). **Mögliche Folge-Runde** (größer als dieser Plan): Daten-Nachzug — plain-NOUN
  Fremd-Eigenname/Brand/Mistag-Retags → PROPER_NOUN (Einzelfälle `"Virgin"` → PROPER_NOUN,
  `"Vorhinein"` → OTHER stehen schon aus D-114 aus), danach Kurven-Split (PROPER_NOUN behält
  Referenz 2000, plain NOUN relaxiert). Verhalten heute neutral, weil `nounLike` beide Tags
  gleich behandelt; der Split ändert aber alle Nomen-Korrekturen global — bewusst nicht in
  D-609 gemischt.
- **Tap-Evidenz-Fusion in den Wörterbuchpfad** (bestCorrection sieht `composingTaps` heute nie;
  der `gap` aus D-039 könnte als Konfidenzterm einfließen): nur nachziehen, falls die
  Geräteerfahrung nach dieser Runde Restlücken zeigt (Nomen < 140, exotische q/w-Fälle).
- **Trainings-Asymmetrie des Touch-Modells** (Record unter geometrischer Taste vs. Commit unter
  dem kompensierten Pick; Selbstverstärkung der Fangerweiterung): eigenes Thema mit eigener
  Kalibrierung — das Touch-Modell ist das am feinsten abgestimmte Gebiet der App
  (D-109/D-133/D-140/D-231/D-233/D-397/D-474) und gehört nicht in diese Runde.

## 7. Abnahme (Gerät)

- Der Nutzer tippt eine kleine P-Wort-Liste (Pfeffer, Pfanne, Pullover, …) mit gewohntem
  Versatz: die Wörter committen korrekt; im Diagnose-Log steht `autocorrected=Pfeffer`
  (bzw. `rawCorrected=` für Restfälle), kein „Ofeffer" bleibt stehen.
- `bestCorrectionMs` im Diagnose-Log gegenüber Vorher-Niveau unverändert innerhalb Rauschen.
- A-07-Undo (Rückgängig + Verlernen) verhält sich unverändert; D-140-Buchhaltung unberührt.
- Chip-Leiste zeigt bei Vorsichtig weiterhin „Pfeffer" statt stiller Eingriff (Abstufung intakt).
