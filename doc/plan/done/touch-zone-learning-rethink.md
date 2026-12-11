# AdaptKey — Plan: Tippzonen-Lernen überdenken (Konvergent statt Fransend)

**Status: ABGESCHLOSSEN (2026-12-11, device-confirmed auf 1.5.0/684: "Das Feature können wir erstmal
abhaken. Das muss sich ohnehin langfristig bewähren. Es treten soweit keine Probleme auf." - die
Abnahme markiert das Thema als erledigt bei bewusstem Langzeit-Vorbehalt: die konvergente Dynamik
(Anker + Rückfeder) ist von der Konstruktion her graduell, die fünf benannten Tuning-Konstanten
sind gezielt einzelne Stellen für einen eventuellen Retune, falls das Langzeit-Bild widerspricht).
Umsetzung als Reihenfolge-Chip 14 der erweiterten Runde in zwei Phasen streng nach Nutzer-Vorgabe:
Phase 1 (ANALYSE-ERST, kein Code) benannte das Ist-Verhalten exakt und stellte die
Entscheidungsvorlagen A/B/C; der Nutzer gab Variante C („Deckel + Rückfeder kombiniert") mit Go
frei, Phase 2 setzte sie um. Geräteläufe auf dem Glance-Build (RELEASE-Variante, Zertifikat passend
zur installierten App): gefransete Tasten ziehen bei seed-nahem Tippen sichtbar auf den T-06-Seed-Ring
zurück, echter Bias bleibt unberührt, der Umgebungsbetrieb (Seiten-/Sprachwechsel, andere Tasten)
unverändert, der horizontale Deckel hält bei 0.3, Bestands-Fransen heilen ohne Reset (der D-237-Reset
bleibt Sofortmaßnahme für Extremfälle).

Origin: Nutzer-Anfrage (2026-12-10): „Das Lernverhalten der Tippzonen müssen wir generell überdenken.
Derzeit führt das Lernen dazu, dass die Tippzonen immer weiter ausfransen und manch Buchstaben unbedienbar
werden. Entweder müssen wir das Lernen generell sehr stark begrenzen wie das schon auf manchen Tasten der
Fall ist, oder wir müssen sehr klar auch das genauere Treffen einer Taste honorieren. Wenn ich also drei Mal
neben die Taste treffe, lernt die Taste, dass ich gerne weiter draußen tippe. Tippe ich aber zukünftig
zentraler, geht die Zone auch wieder zurück. Kalibriert man diese Triebfedern richtig aus, sollte sich
daraus eine realistische Tippzone ergeben. Im Chip muss das Ist-Verhalten analysiert und klar benannt
werden und dann diese Anpassung analysiert und die Wirkung bewertet werden. Erst dann handeln wir."

---

## 0. Kurzfassung

- **Phase 1 (dieser Chip, ohne Code):** (1) das Ist-Verhalten des Touch-Zonen-Lernens exakt benennen —
  Update-Regel, warum Off-Center-Treffer nach außen akkumulieren, ob es überhaupt einen Rückweg gibt; (2)
  das Inventar der bestehenden Begrenzungen (welche Tasten sind wieso wie gekappt); (3) den
  Konvergenz-Entwurf ausarbeiten: zentrale Treffer ziehen Offset/Spread zurück Richtung Seed,
  distanz-proportionale Triebfeder, Seed-Verankerung (Regularisierung), konsistente Bias-vs-Rauschen
  unterscheiden; (4) die Wirkung bewerten: heilen gefranste Bestandsinstallationen selbst? Konvergenz-
  zeiten? Schutz echter Schreib-Bias (der Kernzweck des Modells bleibt: sich an den realen Versatz des
  Nutzers anzupassen — die Rückfeder darf echten Bias nicht wegbügeln), Zusammenspiel mit Kalibrierung
  (D-237) und T-06-Visualisierung.
- **Phase 2 (nur auf Nutzer-Freigabe, eigener Folgebump):** Umsetzung des freigegebenen Entwurfs inkl.
  Tests und Geräte-Abnahme.
- Der Nutzer hat beide Richtungen genannt — starke Begrenzung überall ODER Honoring präziser Treffer. Der
  Entwurf soll beides kombinieren: harte Deckel wo sie heute schon bewährt sind, plus konvergente Rückfeder
  als das eigentliche Neue. Empfehlungs-Frage an den Nutzer nach Phase 1: keine neue Einstellung
  (Nutzer-Grundsatz: nicht überkomplex), hard-wired mit benannten Tuning-Konstanten — falls die Geräterunde
  widerspricht, Einstellung nachziehen.

## 1. Befund — Inventar der berührenden Runden (Chip verifiziert gegen den heutigen Code)

- T-06-Touch-Modell mit Visualisierung; Lernen mit Grenzen (D-109); untere Reihen: harte, richtungs-
  spezifische Untergrenze (D-133); robustes Huber-Downweighting für das Lernmodell (D-159); Per-Key-Kappen
  als etablierte Muster: Enter-Kappe gegen Backspace-Drift (D-231), m-Kappe horizontal (D-233); Seeded-
  Spread skaliert nicht gegen verbreiterte Tasten (D-235); CalibrationActivity + TouchModelActivity
  zusammengeführt, Reset-Weg (D-237); T-06-Visualisierungs-Fund (D-236).
- Was der Chip in Phase 1 exakt benennen muss (der eigentliche Analyse-Kern): die aktuelle Update-Regel —
  wie ein Treffer Offset/Spread der getroffenen (und Nachbar-)Taste verschiebt, welche Distanz-Gewichtung
  gilt, ob es einen Schrumpf-/Rückweg in irgendeiner Form gibt (oder ob das System monotone Außenfransung
  ist), wie Seed aus der Kalibrierung und Lernen zusammenwirken, und welche Kappen heute wo greifen (und
  warum genau diese Tasten und nicht alle).
- Diagnose-Basis: falls das Ist-Verhalten sich nicht rein aus dem Code sicher benennen lässt, darf Phase 1
  einen rein-diagnostischen read-only-Zusatz vorschlagen (z. B. T-06-Zonen-Dump ins Diagnose-Log) — aber
  erst als Vorschlag im Diskussionsteil, nicht gebaut.

## 2. Phase-1-Deliverable (Diskussionsvorlage für den Nutzer)

1. **Ist-Behandlung:** die Update-Regel in einem Satz-Bild („ein Treffer verschiebt X um Y; Z verhindert
   nichts"), die Frans-Mechanik klar benannt (warum drei Off-Center-Treffer dauerhaft nach außen ziehen),
   die heutigen Kappen tabellarisch (Taste/Muster/Quelle-Runde/Grund).
2. **Konvergenz-Entwurf:** Rückfeder-Formulierung — zentrale Treffer (kleine Center-Distanz) reduzieren
   Offset/Spread distanz-proportional; Seed-Anker (Sanfte Regularisierung Richtung Kalibrierungs-Zone);
   Deckel bleiben/verallgemeinern (D-133-Muster überall?); Huber (D-159) als Rauschen-Dämpfer bleibt und
   komponiert mit der Feder; konsistenter Bias-Schutz: nur der MEDIANS-Versatz vieler Treffer bewegt die
   Zone bleibend, Einzelausreißer nie (das unterscheidet echten Schreibstil von Frans-Rauschen).
3. **Wirkungsbewertung:** Bestandsinstallationen mit gefransten Zonen — Selbstheilung ja/nein, in welcher
   Zeit, oder Reset nötig (Empfehlung); frische Installationen; Kalibrierungs-Profile unberührt; Risiken
   (Oszillation, zu träger Rückweg, Bias-Ausradieren) je mit Gegenmittel; T-06 macht die Feder sichtbar
   (Vorschlag).
4. **Entscheidungsvorlagen:** Variante A „nur Deckel überall", Variante B „nur Rückfeder", Variante C
   „Deckel + Rückfeder kombiniert (Empfehlung?)" — miteinander verglichen nach Heilkraft, Bias-Schutz,
   Komplexität; Tuning-Konstanten benannt (nicht als Settings).

## 3. Phase 2 (nur nach Nutzer-Freigabe)

- Umsetzung des freigegebenen Variante nach dem etablierten Chip-Muster: Vollsuite je Variante, Docs-Runde
  (History § + Progress), **`rules/version-bump.md`** (Abschluss-Bump als eigener Commit nach grünem Build,
  VOR dem Device-Glance-Build), Geräteabnahme (fransete Taste zentral tippen → Zone zieht sichtbar zurück,
  T-06 zeigt es; echte Bias-Schreiber behalten ihre Zone; andere Tasten unberührt), Plan-Move nach done/
  erst nach der Nutzer-Bestätigung.

## 4. Docs, Nummern

- Topics-Zeile D-649 im Einführungs-Commit gebucht (`doc/books/AdaptKey-Topics.md`).
- Phase 1 endet mit einem Docs-Commit: Plan-Addendum mit dem Ist-Befund + den Entscheidungsvorlagen; kein
  Code, kein Bump in Phase 1 (das ist ausdrücklich Nutzer-Wille: „Erst dann handeln wir").

---

## 5. Phase-1-Addendum (2026-12-10): Ist-Befund, Konvergenz-Entwurf, Wirkung, Entscheidungsvorlagen

Verifiziert gegen den Code von 1.4.47/683 (main): `app/src/main/kotlin/de/froehlichmedia/adaptkey/touch/OffsetModel.kt`,
`touch/PatternSeed.kt`, `touch/OffsetStore.kt`, `touch/AmbiguityBands.kt`, `keyboard/AdaptKeyboardView.kt`
(`resolveKey`, `beginPress`, die Offset-Faktor-Funktionen, `drawTouchModel`) und `settings/CalibrationActivity.kt`.
**Das Ist-Verhalten ließ sich vollständig aus dem Code benennen — der Diagnose-Fallback aus §1 (read-only
T-06-Zonen-Dump) wird nicht benötigt und nicht gebaut.** Der Plan-Ansatz (§0: Deckel + konvergente Rückfeder
kombiniert) wird vom Befund getragen, nicht infrage gestellt.

### 5.1 Ist-Verhalten — die Update-Regel des heutigen Codes

Das Bild in einem Satz: **„Ein Treffer verschiebt die gelernte Mitte der getroffenen Taste um `w/W` seiner
Abweichung vom Zentrum Richtung Trefferpunkt — und nichts bewegt sie je zurück, außer weiteren Treffern,
deren Gewicht gerade kleiner ist als das der Frans-Treffer."**

- **record (T-03):** jeder bestätigte Tap (`beginPress` → `resolveKey`; T-05-ambige Taps und D-474-aus
  trainieren nie) wird als `(dx, dy) = touch − Tastenzentrum` in die `Stat` der **getroffenen** Taste gefaltet:
  gewichtetes Welford, `mean += (w/W) · (dx − mean)`. **Nachbar-Tasten werden nie direkt trainiert** — sie
  fransen nur zweithändig (s. u.).
- **Gewicht (D-159):** Huber-Kernel `w = max(0.1, exp(−0.5·r²))` unter dem aktuell gelernten Modell
  (Mahalanobis-Distanz der Abweichung zur gelernten Mitte, normiert mit der gelernten Streuung); Floor 0.1.
- **resolve:** nach Warmup (20 Taps gesamt) gewinnt der Kandidat mit höchster 2D-Gauß-Likelihood: erwarteter
  Treffpunkt = Zentrum + `(meanDx, meanDy)`, je Richtung auf den Kappen geclampt (§ 5.2); Varianz aus der
  gelernten Streuung mit Floor `0.1 · default` — **kein Deckel nach oben**.
- **Seed (D-68/D-71/D-235):** `PatternSeed` legt pro Taste `count=25`, pattern-spezifischen Richtungs-Bias
  (D-71-Undershoot als `meanDx`/`meanDy`) und Streuung (horizontal gegen die Median-Halbbreite, D-235) an;
  `SEED_COUNT=25 > warmup=20`, seeded Resolve greift sofort, die Seed-Streuung wird als „echt" vertraut.
  **Stilwechsel und Reset ersetzen komplett** (`persistPattern`/`confirmResetFinal` bauen ein neues `OffsetModel`
  und `restore`n den frischen Seed — „replacing (not merging)"); `OffsetModel.merge` (Chan-Form) existiert, ist
  im Produktionsfluss aber derzeit unbenutzt.
- **Rückweg: mathematisch vorhanden, praktisch tot.** Ein zentraler Tap (`dx≈0`) zieht `mean` im Welford-Update
  Richtung 0 — aber: **(a)** `W` (`weightSum`) wächst monoton und fällt nie; der Einzelschritt ist `w/W`, nach
  Wochen Hackgeschichte ~1/1000; **(b)** der Huber-Kernel bestraft genau die Korrektur: um das Frans-Cluster
  hat sich die gelernte Streuung zusammengezogen → der zentrale Tap ist „überraschend" → Floor 0.1, während
  Taps an der Frans-Position Gewicht ~1 bekommen (10:1-Asymmetrie); **(c)** Resolve-Feedback: das verschobene
  Gauss-Zentrum erklärt Rand-Taps als diese Taste → Frans-Nachschub. Konkret: der **erste** Tap einer Taste
  setzt `mean` exakt auf seine Abweichung (W=0-Fall — „first sample wins"); drei Off-Center-Taps brennen ein,
  der Rückbau bräuchte realistisch Zehntausende seed-nahe Taps. Aus Nutzersicht: monotone Außenfransung.
- **Streuung:** `m2` akkumuliert beobachtete Streuung; Floor ja, **Deckel und Rückweg nein** — eine breite
  Ellipse gewinnt im Likelihood-Wettbewerb zusätzlich Außenterritorium (für Taps jenseits der Vorhersage
  verbessert größere Varianz den Score). Fransing wirkt also über Mitte UND Streuung.
- **Nachbarn:** fransende Taste stiehlt im Resolve-Wettbewerb Nachbartaps; diese werden dann in die fransende
  Taste **hinein** trainiert (als große Abweichung, Huber-Floor 0.1), während der Nachbar verhungert — seine
  echten Rand-Treffer erreichen ihn gar nicht mehr. Zweithändig-Fransen ohne eigene Stat-Verschiebung.

### 5.2 Kappen-Tabelle (heute; Clamp bei Resolve/Visualisierung, nie store-seitig)

| Taste(n) | Richtung | Faktor (× Halbmaß) | Quelle | Grund |
|---|---|---|---|---|
| alle | alle 4 | 0.5 | D-109 | J-Key-Overdrift-Bericht; gelernte Mitte soll nicht ins Nachbarterritorium ragen |
| `c v b n m x` + Backspace | unten | 0.25 | D-133 | wiederholte Mistaps liefen in die Space-Leiste (T-05/A-05-Umfeld) |
| Enter | oben | 0.25 | D-231 | Drift in Backspace (direkt darüber, gleiche Spalte) |
| Backspace | unten | 0.25 | D-231 | Drift in Enter (direkt darunter) |
| `m` | rechts | 0.25 | D-233 | Drift in Backspace (direkt daneben, Reihenende) |
| Backspace | links | 0.25 | D-233 | Drift in `m` (Spiegel zu oben) |
| alle CHAR-Tasten mit echter Nachbarreihe (`RowGeometry`, nur LETTERS) | oben + unten | 0.3 | D-397 | `q`→`a`-Bericht; Verallgemeinerung ohne Per-Key-Listen |

**Warum nur diese:** jede Zeile ist reaktiv auf einen konkreten Gerätebericht entstanden; D-397 hat nur die
vertikale Richtung verallgemeinert (`RowGeometry` kennt Nachbarn zeilenweise, keine horizontalen Nachbarn) —
horizontal bleibt außen 0.5 (außer `m`/Backspace). **Weitere Begrenzungen ohne Offset-Kappe:** Varianz-Floor
(0.1 · default) ohne Ceiling; `MIN_SAMPLE_WEIGHT=0.1` (D-159); T-05-Bänder trainieren nie (Record-Gate);
D-27 Space resolves geometrisch zuerst; D-361 Backspace-Stickyzone; Warmup 20; D-474 Lern-Schalter
(`touchLearningEnabled`); Seed-Spread horizontal gegen Median-Halbbreite (D-235).

### 5.3 Konvergenz-Entwurf (Phase-2-Mechanik, den drei Varianten zu Grunde liegend)

- **Rückfeder (das Neue):** Seed-Referenzpunkt = Zentrum + Seed-Mitte (`PatternSeed` ist deterministisch aus
  gewähltem Stil + aktueller Geometrie reproduzierbar; UNKNOWN → (0, Default-Streuung)). Ein Tap gilt als
  **seed-bestätigend**, wenn seine (elliptisch normierte) Distanz zum Seed-Referenzpunkt unter
  `CENTER_GATE_FRACTION` (0.25) des Halbmaßes liegt. Dann zieht die Feder `(mean − seedMean)` um
  `SEED_SPRING_GAIN` (0.08) × Zentrality (linear 1 am Seed-Punkt → 0 am Gate-Rand) Richtung Seed zusammen und
  den Varianz-Überschuss um `SEED_SPREAD_SPRING_GAIN` (0.05) × Zentrality Richtung Seed-Streuung. Komponiert
  mit dem unveränderten Welford-Update.
- **Anker (Sanfte Regularisierung):** Nenner-Inflation — der Welford-Schritt wird `w/(W + ANCHOR_MASS)` statt
  `w/W` mit `ANCHOR_MASS = 25` (= SEED_COUNT, virtuelle Seed-Masse). Verdünnt Neuevidenz dauerhaft, **löscht
  nie Gelerntes** (dilution-only, kein Bias-Ausradieren) und macht den W=0-Erstsatz-Blitz („first sample wins")
  unmöglich: der erste Tap verschiebt `mean` nur noch um ~1/26 der Abweichung.
- **Deckel-Verallgemeinerung (D-133-Muster):** Bestand unverändert, plus horizontal: CHAR-Tasten mit echtem
  horizontalen Nachbarn (aus den live `keyRects` derselben Reihe ableitbar, wie D-361 es schon tut) bekommen
  `HORIZONTAL_OFFSET_FACTOR = 0.3` — das D-397-Abbild auf die x-Achse; die sechs bestätigten 0.25-Paare bleiben.
- **Huber komponiert weiter (D-159):** Kernel + Floor 0.1 bleiben der Rausch-Dämpfer des gewöhnlichen
  Lernens; die Feder ist eine eigene Kraft, kein zusätzlicher Datenpunkt — sie wird nicht vom Huber gedämpft
  (ein seed-naher Tap ist geometrisch kein Ausreißer, auch wenn das Frans-Modell ihn „verwundert").
- **Bias-Schutz:** die Feder feuert **nur bei Taps nahe dem Seed-Referenzpunkt**. Ein echter Schreib-Bias
  (Streiks konsequent außerhalb des Gates) löst sie nie aus — er gehört allein Welford/Huber. Der Anker
  verdünnt nur. „Nur der mediane Versatz vieler Treffer bewegt die Zone bleibend": der Huber-Kernel bleibt
  der Robustheits-Filter; Einzelausreißer tragen höchstens Floor-Gewicht × verdünnte Rate (~0.004 der Abweichung).
- **Tuning-Konstanten** (hard-wired, benannt, **keine Settings** — Nutzer-Grundsatz „nicht überkomplex";
  falls die Geräterunde widerspricht, Einstellung nachziehen): `CENTER_GATE_FRACTION = 0.25`,
  `SEED_SPRING_GAIN = 0.08`, `SEED_SPREAD_SPRING_GAIN = 0.05`, `ANCHOR_MASS = 25`,
  `HORIZONTAL_OFFSET_FACTOR = 0.3`. Kräftig genug: drei Frans-Taps auf frischem Seed verschieben `mean` nur
  noch um ~3·(1/26) der Abweichung ≈ 11 % und verfallen ohne Nachschub; träge genug: echter Bias baut sich in
  50–200 effektiven Taps voll auf und bleibt (der Anker nähert nur an, asymptotisch `n/(n+25)` → 1).
- **Umsetzungsnotizen:** Seed pro Layout frisch aus Stil + Geometrie ableiten (D-235-Median bleibt);
  Persistenzformat unverändert (`count/weightSum/mean/m2` — alte Blobs laden weiter); `unrecord` (D-140) rollt
  nur den Welford-Anteil exakt zurück, Feder-Schritte sind pfadabhängig und bleiben (≤ 1 Feder-Schritt pro
  Tap, dokumentiert); D-474/T-05-Gates unverändert (die Feder lebt in `record`, ambige Taps kommen nie an).

### 5.4 Wirkungsbewertung

- **Bestandsinstallationen (gefranst): Selbstheilung ja, ohne Reset-Pflicht.** Der Anker stoppt Frans-Nachschub
  sofort; die Feder heilt, sobald der Nutzer die Taste wieder seed-nah trifft — jeder solche Tap schließt ~8 %
  der Lücke: nach 10/20/30 zentralen Treffern bleiben noch 43/19/7 % des Frans-Offsets. Häufige Tasten heilen
  innerhalb eines Tages, seltene in 1–2 Wochen; das Resolve-Verhalten bessert sich unterwegs kontinuierlich.
  **Empfehlung: kein erzwungener Reset.** Der vorhandene D-237-Reset (doppelt bestätigt, Kalibrierung) bleibt
  die Sofortmaßnahme für Extremfälle — wer sofort saubere Zonen will, nutzt ihn (5 Sekunden), alle anderen
  lassen die Feder arbeiten.
- **Frische Installationen:** Seed + Anker verhindern den Erstsatz-Blitz; drei verirrte Taps ≈ 11 %-Effekt ohne
  Einbrennen; echter Bias baut sich wie gehabt auf — nur eben verdünnt um die Anker-Masse (~1/26 pro Schritt
  anfangs, asymptotisch vollständig).
- **Kalibrierung unberührt:** `PatternSeed`, Stilwechsel, D-237-Reset und die D-508-Profile (die nur Timing-/
  Skalen-Settings setzen — Long-Press, Double-Tap, Swipe-Skalen, Backspace-Repeat —, nie Zonen) bleiben, wie
  sie sind; die Feder **liest** den Seed nur ab.
- **Risiken mit Gegenmitteln:** *Oszillation* — die Feder zieht zu einem festen Ziel (Seed), nicht zu einem
  bewegten; Huber dämpft den Welford-Anteil; Gains ≤ 0.08 begrenzen die Amplitude; Gegenmittel: Gains klein +
  T-06-Beobachtung in der Geräteabnahme. *Träger Rückweg* — zu kleiner `SEED_SPRING_GAIN` verlängert die
  Heilzeit; Gegenmittel: Einzelkonstante, Geräteabnahme misst sie (fransete Taste zentral tippen → zieht
  sichtbar zurück). *Bias-Ausradieren* — Anker ist dilution-only; Feder gated am Seed-Referenzpunkt; Rest-
  Risiko: Habits **innerhalb** des Gates werden sanft Richtung Seed regularisiert — das ist die gewollte
  Seed-Verankerung, durch das Gate räumlich begrenzt, nie eine Verschiebung über die ganze Taste. *unrecord-
  Exaktheit* — nur der Welford-Anteil rollt exakt zurück (s. o.); vernachlässigbar, dokumentiert.
- **T-06 macht die Feder sichtbar (Vorschlag für Phase 2):** Seed-Referenzpunkt als kleiner Marker unter der
  gelernten Ellipse; „Feder-Spannung" (`|mean − seedMean|` jenseits des Gates) als Warn-Färbung — die
  Geräteabnahme kann die Heilung direkt zusehen.

### 5.5 Entscheidungsvorlagen

| Variante | Inhalt | Heilkraft (Bestand) | Bias-Schutz | Komplexität |
|---|---|---|---|---|
| **A „nur Deckel überall"** | horizontale 0.3-Generalisierung (D-397-Abbild) + Bestands-Kappen unverändert | **keine** — Fransen bleiben am Deckel eingefroren (falsch, aber begrenzt) | maximal (die Dynamik selbst bleibt unangetastet) | minimal |
| **B „nur Rückfeder"** | Feder + Anker (§ 5.3), Kappen unverändert | **hoch** — Bestand heilt selbst (§ 5.4) | gut — Feder gated am Seed, Anker dilution-only; die bekannte horizontale 0.5-Lücke bleibt offen (eine pathologische Taste kann zwischen den Heilungen bis 0.5 wandern) | mittel (Welford-Nenner, Feder, Seed-Ableitung) |
| **C „Deckel + Rückfeder kombiniert"** | A + B | **hoch** — wie B | **am stärksten** — auch die horizontale 0.5-Lücke zu | mittel + 1 (Nachbar-Ermittlung horizontal) |

**Empfehlung: C.** Der Plan vermutet es bereits (§0), der Befund trägt es: der Deckel allein heilt nichts (A
stutzt die schlimmsten Fälle, die Nutzerbeschwerde bleibt), die Feder allein lässt die bekannte schwache
horizontale Lücke offen (B), zusammen decken sie exakt die beiden vom Nutzer genannten Richtungen („generell
stark begrenzen" + „genaueres Treffen honorieren") — bei nur einer zusätzlichen Konstante gegenüber B.

### 5.6 Phase-2-Vormerkungen

- Abschließender Bump laut Nutzer-Entscheidung 2026-12-10 (in `rules/version-bump.md` verankert): **1.5.0**
  (versionCode 684), eigener Commit nach grüner Suite, VOR dem Release-Glance-Build.
- Geräteabnahme-Schritte (aus §3 präzisiert): gefransete Taste bewusst zentral/seed-nah tippen → Zone zieht
  sichtbar zurück, T-06 zeigt Seed-Marker + schließende Ellipse; echter Bias-Schreiber behält seine Zone;
  andere Tasten unberührt; Deckel: horizontaler Drift einer Reihenrand-Taste stoppt bei 0.3.
- Plan-Move nach done/ erst nach der Nutzer-Bestätigung (Geräteabnahme), dann `IMPLEMENTIERT` → Abschluss
  nach dem etablierten Muster.
