# AdaptKey — Plan: Tippzonen-Seeds nachreichen (Apostroph, Backspace, Enter) + Lernverhalten-Analyse

**Status: GESCHLOSSEN (2026-12-17). Implementiert in History §692 (v1.5.44/versionCode 729,
2026-12-17) — Code + Tests committed, volle Suite grün (Debug-Variante, 2551 Tests, 0 Fehler), ein
Abschluss-Bump für die Runde. Geräte-bestätigt vom Nutzer 2026-12-17 („Die neuen Zonen sehen sehr
gut aus.“) gemäß der §5-Geräteabnahme-Checkliste. Die Runde ist geschlossen; Release nach RELEASE
RECIPE mit der nächsten Release-Runde.**

Origin: Nutzer-Anfrage (2026-12-17): „Wir müssen nochmal die Lernfunktion der Tippzonen überarbeiten.
… zunächst müssen wir für alle Layouts und Profile einen Seed für die neue Apostroph-Taste vorsehen.
Die ist erst später dazu gekommen und hat noch gar keinen Seed. Das müssen wir nachreichen. …
Backspace und Enter scheinen ebenfalls keinen Seed zu haben. … Backspace ist so klein im Seed, dass
man es anfangs kaum auslösen kann. Ich hacke dann dauernd dort hin und nichts passiert. Sehr lästig.
Das führt aber auch dazu, dass sich relativ schnell fake-Tippfehler auf diesen Tasten ansammeln und
die Tippzone auf die Nachbartasten blutet. … Das wirft die Frage auf, ob der Lernalgorithmus noch
generell ein Problem hat. Denn dieses extreme Ausbluten sollte gar nicht passieren. Korrekte Taps
sollten die Zone immer wieder ‚einordnen‘, so dass sie näher an realistischen Bereichen bleibt. Oder
passiert das nur genau wegen des super schlechten initialen Seeds, so dass alles für extreme
Fehltabs gehalten wird und die Zone für ‚muss so weit ausbluten‘ gehalten wird."

---

## 0. Kurzfassung

- **Befund (code-verifiziert, §1):** drei Tasten stehen strukturell ohne Seed da — die Apostroph-Taste,
  weil ihre Seed-Snapshot-Stellen (`CalibrationActivity`) nie dieselbe Geometrie wie die Live-Tastatur
  sehen (der Apostroph-Modus/die Tipp-Sprache werden dort nie hingeschoben), und Backspace/Enter, weil
  die seedbare Geometrie (`AdaptKeyboardView.charKeyGeometry()`) pauschal auf `KeyCode.CHAR` filtert.
- **Antwort auf die Kernfrage:** der Nutzer-Verdacht ist richtig — das extreme Ausbluten beginnt im
  kaputten Initialzustand, nicht in der D-649-Konvergenz. Ein seedloser Tastenkandidat tritt dem
  Likelihood-Wettbewerb mit einer engen Default-Gauß-Glocke (0.6σ, Mittel (0,0)) gegen pattern-weite
  Nachbar-Glocken an und verliert Randgebiet vom allerersten Tap an; jeder verfehlte Tap trainiert den
  **Gewinner** (Nachbar), nie die gemeinte Taste — die verhungert und kann sich nie selbst heilen, weil
  die D-649-Rückfeder nur im eigenen `record()` feuert. **Zusätzlich** gibt es genau ein echtes,
  allgemeines Loch im Lernalgorithmus: die gelernte **Varianz hat einen Floor, aber keinen Deckel** —
  das ist der Verstärker, der aus ein paar absorbierten Rand-Taps dauerhaft weites Nachbarterritorium
  macht.
- **Maßnahmen:** M1 die **Funktionstasten der Buchstabenseite** (⇧, ⌫, `!?#`, Emoji, ↵) in die
  seedbare Geometrie (alle Layouts, alle Tippstile — die Reichweiten-Ableitung liefert die Profilform
  automatisch; die Leertaste bleibt draußen, sie resolved geometrisch zuerst, D-27); M2
  Kalibrierungs-Geometrie = Live-Geometrie (Apostroph-Modus + Tipp-Sprache mitschieben); M3 Seed-Stats
  **nachreichen** (on-demand, Bestandsinstallationen heilen ohne Reset, Gelerntes wird nie angetastet);
  M4 Varianz-Deckel als die eine allgemeine Korrektur am Lernverhalten. Keine neue Einstellung
  (Nutzer-Grundsatz „nicht überkomplex“).

---

## 1. Befund (2026-12-17, main @ 1.5.x — verifiziert gegen den Code)

### 1.1 Warum die Apostroph-Taste keinen Seed hat

Die Apostroph-Taste selbst ist unschuldig: `KeyboardLayout.apostropheKey()`
(`app/src/main/kotlin/de/froehlichmedia/adaptkey/keyboard/KeyboardLayout.kt:600`) ist eine echte
CHAR-Taste (`id = c:'`) und wird — wo immer der Seed aus der **Live-**Buchstaben-Geometrie abgeleitet
wird — wie jeder Buchstabe geseedet. Die Lücke sitzt eine Ebene höher:

- Der Seed-Snapshot, den eine Installation wirklich trägt, entsteht ausschließlich in
  `app/src/main/kotlin/de/froehlichmedia/adaptkey/settings/CalibrationActivity.kt` — `persistPattern`
  (Stilwechsel), `confirmResetFinal` (D-237-Reset) und die Vorschau — jeweils via
  `model.restore(PatternSeed.seed(pattern, keyboard.charKeyGeometry()))`. **Restore ersetzt das ganze
  Modell** („replacing, not merging“), das Snapshot-Gebiet ist also identisch mit dem Gebiet, das die
  Kalibrierungs-Geometrie gerade zeigt.
- Diese Calibration-View bekommt **nie** `apostropheKeyMode`/`apostropheTypingEnglish` hingeschoben
  (die setzt nur `showNumberRow` + `showTouchModel`, D-72). Der Service schiebt beide nur in die
  Live-View (`AdaptKeyService.kt:2182–2184`). Default ist `ApostropheKeyMode.ENGLISH_ONLY`
  (`ApostropheKeyMode.showsKey`: nur QWERTY-Anordnung oder Englisch-Tippen) — auf einem deutsch
  gepinnten Gerät (D-400-Pin, `typingEnglish=false`) ist die Taste im Kalibrierungs-Layout **nicht
  da**, also nicht in `charKeyGeometry()`, also nicht im Snapshot.
- Konsequenz: nach jeder Kalibrierung/Reset/Stilwechsel fehlt `c:'` im persistierten Modell. Erscheint
  die Taste später live (Englisch-Tippen oder Modus `ALL`), startet sie **ohne Stat**. Der D-649-Seed-
  **Anker** existiert zwar (die Live-View leitet die Anker aus ihrer eigenen Geometrie ab, inkl.
  Apostroph, sobald sie gezeigt wird) — aber der Anker erzeugt keine Resolve-relevanten Stats, er
  dilutiert und federt nur.

### 1.2 Warum Backspace und Enter keinen Seed haben

`AdaptKeyboardView.charKeyGeometry()` (`AdaptKeyboardView.kt:3769`) filtert pauschal
`key.code == KeyCode.CHAR`. Backspace (`KeyCode.DELETE`, `id = DELETE`) und Enter (`KeyCode.ENTER`,
`id = ENTER`) — und die übrigen Aktionstasten — sind damit auf **jedem** Layout und bei **jedem**
Tippstil prinzipiell nie im Seed-Gebiet: keine Seed-Stats, kein Seed-Anker, kein T-06-Ring. Alle
Seed-Stellen (Kalibrierung ×3, `installSeedAnchors`) speisen sich aus genau dieser Funktion; die
einzige DELETE-Geometrie im Code (`deleteKeyGeometry()`, D-377) dient der A-13-Rettung, nicht dem
Seed.

### 1.3 Was „kein Seed“ im Likelihood-Wettbewerb bedeutet — die zu kleine Zone

`resolveKey` reicht **alle** gelegten Tasten als Kandidaten ins Modell
(`AdaptKeyboardView.kt:4192–4201`) — Backspace/Enter/Apostroph nehmen also am Wettbewerb teil, nur
halt nackt. Mit Seed-Stats (count 25) ist das Modell ab Tap 1 im Likelihood-Modus (Warmup 20 ist
durch die ~26×25 Buchstaben-Seed-Samples längst überschritten). Für eine stat-lose Taste gilt dann
`OffsetModel.logLikelihood`: erwarteter Treffpunkt = geometrische Mitte, Varianz =
`defaultVariance` = (0.6 · eigene Halbbreite)². Die geseedeten Nachbarn treten dagegen an mit:

- **pattern-weiter Streuung** (`PatternSeed.shapeFor`): horizontale σ bis 0.55 + 1.1·Reichweite
  (Daumen) bzw. 0.35 + 0.9·Reichweite (Finger) × Referenz-Halbbreite — am Reihenrand bis ~1.65×,
- **D-71-Unterschiebe-Bias**: ihr erwarteter Treffpunkt ist Richtung Heimat verschoben,
- **sofort vertrauter Varianz** (Seed-Masse 25 > MIN_VARIANCE_SAMPLES 5).

Die Entscheidungslinie zwischen zwei Gauß-Glocken liegt nicht an der Kante zwischen den Tasten,
sondern dort, wo sich ihre Dichten schneiden — und die enge Nackt-Glocke verliert diese Linie
**innerhalb der eigenen Tastenbreite**: die effektive Zone der Taste ist ab dem ersten Tap kleiner
als die gezeichnete Taste. Das ist der Befund „Backspace ist so klein im Seed, dass man es anfangs
kaum auslösen kann“ — und in der T-06-Visualisierung ist es buchstäblich sichtbar: `drawTouchModel`
zeichnet nur Tasten mit `spreadFor != null` (`AdaptKeyboardView.kt:1789`) — Backspace/Enter zeigen
gar keine Ellipse, bis zufällig echte Taps bei ihnen landen; der D-649-Seed-Ring erscheint nur, wo
ein Anker installiert ist (CHAR-only) — also nie für beide.

### 1.4 Der Blutungs-Kreislauf (warum die Nachbartasten „bluten“)

1. Ein für Backspace/Apostroph gemeinter Tap wird vom Nachbar gewonnen (§1.3) → „fake-Tippfehler“
   (Buchstabe statt Löschen/Enter/‘).
2. Der Tap wird unter dem **Gewinner** trainiert (`beginPress` recordet den *aufgelösten* Key,
   `AdaptKeyboardView.kt:2616`); das T-05-Ambiguitäts-Gate kennt nur Raum/Unterreihen-Bänder —
   Backspace/Apostroph-Regionen sind immer trainierbar.
3. Huber-Floor 0.1 (D-159) hält den Nachschub am Leben; der Seed-Anker (D-649) verdünnt nur, er
   stoppt nicht. Die großen Abweichungen wachsen in den **m2** des Nachbarn → dessen gelernte
   Varianz steigt (nach 5 Samples „vertraut“) → die Glocke wird breiter → das Likelihood-Territorium
   wächst weiter.
4. Die Opfer-Taste bekommt nur die Taps, die zufällig ihr winziges Zentrum treffen — ihre Stat
   bleibt klein und zentral, ihre Glocke eng. **Die Rückfeder kann das nicht heilen:** sie feuert
   ausschließlich im eigenen `record()` (`applySeedSpring`), und für eine Taste, die nie gewinnt,
   wird nie gelernt. Der Kreislauf verstärkt sich selbst.

Der Nutzer-Satz „dann kann man diese Nachbartasten wieder extrem schlecht bedienen, weil man immer
die gebluteten Zonen erwischt“ ist die Spiegelseite desselben Kreislaufs: die geblutete Zone des
Nachbarn ist ja genau das Territorium, das die Opfer-Taste verloren hat.

### 1.5 Antwort auf die Kernfrage: hat der Lernalgorithmus generell ein Problem?

- **Nein, nicht in der Konvergenz.** D-649 (Anker + Rückfeder + Kappen) ist für **geseedete** Tasten
  korrekt und gerätebestätigt: korrekte, seed-nahe Taps ordnen die Zone wieder ein, echter Bias
  bleibt. An dieser Mechanik wird nichts gedreht.
- **Ja, in genau zwei Punkten:**
  1. **Seed-Abdeckung (primäre Ursache):** drei Tasten stehen außerhalb jedes Seed-Pfads (§1.1/§1.2).
     Der schlechte Initialzustand macht aus jedem gemeinten Tap der Opfer-Taste einen „extremen
     Fehltab“ des Nachbarn — exakt des Nutzers Hypothese. Es ist *nicht* so, dass korrekte Taps die
     Zone nicht einordnen würden; es ist, dass die korrekten Taps **nie bei der Opfer-Taste
     ankommen**, um sie einzuordnen.
  2. **Varianz-Deckel fehlt (Verstärker):** die gelernte Varianz hat einen Floor (0.1×, `variance()`)
     aber **keinen Deckel** — der einzige Kanal ohne obere Grenze. Solange der Nachbar die Rand-Taps
     absorbiert, wächst sein Territorium praktisch unbeschränkt; die D-649-Streu-Feder schrumpft den
     Überschuss nur bei seed-zentralen Taps *des Nachbarn selbst* und verliert das Rennen gegen den
     ständigen Frans-Nachschub. Ein Deckel macht das „extreme“ Ausbluten konstruktiv unmöglich.

### 1.6 Punkt und Komma (Nutzer-Nachfrage, 2026-12-17): ein anderes, aber verwandtes Problem

Der Nutzer vermutete, Punkt- und Kommatasten hätten „vermutlich das gleiche Problem“. Code-verifiziert:

- **Sie sind seit D-68 immer geseedet gewesen** — echte CHAR-Tasten in der Kalibrierungs-Geometrie,
  auf jedem Layout, in jedem Tippstil. Die „gar kein Seed“-Lücke (§1.1/§1.2) haben sie **nicht**.
- **Aber ihre Außenkanten liegen genau an den ungeseedten Funktionstasten**, und dort schlägt dieselbe
  Strukturasymmetrie zu — nur gespiegelt: D-235 hält ihr Seed bewusst auf **Referenz-Halbbreite**
  (die absichtliche Verbreiterung darf sich keine proportional größere Zone „erspielen“), während die
  ungeseedten Nachbarn (`!?#` links am Komma, `↵` rechts am Punkt) mit der vollen Default-Gauß-Glocke
  0.6 × der **eigenen** (verbreiterten) Halbbreite antreten — beim 1.3/1.4-fachen Gewicht also
  *breiter als das gezielt knappe Seed der Nachbartaste*. Der Likelihood-Wettbewerb gibt die äußeren
  Randzonen von Komma (links, `!?#`) und Punkt (rechts, `↵`) dadurch an die Nachbarn, bevor echte
  Nutzung die Zone je korrigieren kann; die verlorenen Taps trainieren wieder den falschen Gewinner
  (§1.4-Kreislauf). Beim Zwei-Daumen-Stil (D-73-Default) ist der Effekt am deutlichsten, weil das
  flache 0.65-Seed gegen die breiten Defaults der 1.3–1.4-Gewicht-Nachbarn steht.
- **Konsequenz für die Maßnahmen:** M1 wird zur Regel „**jede** aimierbare Taste der Buchstabenseite
  bekommt ein Muster-Seed, außer der Leertaste (resolved geometrisch zuerst, D-27)“ — damit tritt der
  gesamte Wettbewerb symmetrisch an: ↵ ist als Punktnachbar abgedeckt, `!?#` (und die D-555-Emoji-
  Taste, ⇧) kommen hinzu; Punkt/Komma selbst brauchen keinen neuen Seed, nur die Nachbarn. Die
  ⌫/↵-Fälle des Nutzers sind Sonderfälle derselben Regel.

---

## 2. Maßnahmen

### M1 — Seedbare Geometrie: alle aimierbaren Buchstabenseiten-Tasten

Neue View-Methode `seedGeometry()` = `charKeyGeometry()` + die Funktionstasten **⇧, ⌫ (DELETE),
`!?#` (SYMBOL), Emoji (EMOJI), ↵ (ENTER)** — auf der Buchstabenseite jede Taste außer der
Leertaste (D-27 resolved sie geometrisch zuerst, sie braucht keine Modellzone). **`charKeyGeometry()`
selbst bleibt unverändert CHAR-only** — ihre anderen zwei Aufrufstellen sind der D-39-Rohkoordinaten-Pfad
(`AdaptKeyService.kt:7357`, `:7428`), der ausdrücklich nur Buchstaben will. Verbraucher der neuen
Geometrie:

- `AdaptKeyboardView.installSeedAnchors()` → `model.installSeeds(typingPattern, seedGeometry(), charKeyGeometry())`
- die drei `PatternSeed.seed(...)`-Stellen in `CalibrationActivity` (Vorschau, persistPattern,
  confirmResetFinal)

`PatternSeed` selbst bleibt geometrie-generisch — die Reichweiten-Ableitung liefert die
Profilform automatisch („den Seed je Profil entsprechend wählen“ ergibt sich aus der Physik des
Modells): die Reihenrand-Tasten liegen am rechten Ende → für einseitige Muster weite Streuung +
Unterschieben Richtung Heimat, für TWO_THUMBS flach ohne Bias. **Invarianz-Garantie:** die
Referenzstatistik (`keyboardWidth`, `minY`/`maxY`-Spanne, `referenceHalfWidth`-Median) wird
weiterhin **nur über die CHAR-Untermenge** berechnet, nur die Tasten-Schleife läuft über die
erweiterte Menge — dadurch bleibt der Seed *jeder bestehenden Taste byte-identisch* (Unit-Test
festnageln). Die Funktionstasten teilen ihre Reihen mit CHAR-Tasten (⌫ in der dritten Reihe, ↵
neben Komma/Punkt in der unteren), die Spanne bleibt also praktisch unverändert — die
Referenz-Untermenge macht daraus eine Garantie.

### M2 — Kalibrierungs-Geometrie = Live-Geometrie

`CalibrationActivity` schiebt derselben Logik folgend (D-72-Zahlenreihen-Präzedenz) `apostropheKeyMode`
und `apostropheTypingEnglish` in ihre View (Modus aus dem Settings-Store, Tipp-Sprache aus der aktiv
gewählten Sprache — dieselbe Auflösung wie `AdaptKeyService.kt:2182–2184`). Damit umfasst der
Seed-Snapshot bei Kalibrierung/Reset/Stilwechsel die Apostroph-Taste genau dann, wenn die Live-
Tastatur sie auch zeigt — auf jedem Layout, in jedem Modus (`NEVER`/`ENGLISH_ONLY`/`ALL`).

### M3 — Nachreichen: Seed-Stats on-demand (Bestandsinstallationen)

Der Nutzer verlangt es ausdrücklich („Das müssen wir nachreichen“). Die View-Installationsstelle
(erweitertes `installSeedAnchors`) füllt für jede Taste der **aktuellen** Seed-Geometrie, für die das
Modell **keine Stat** hat, die PatternSeed-Stat ein (count 25, pattern-Form). Regeln:

- **Nur Lücken füllen** — eine Taste mit vorhandener Stat (gelernt oder bereits geseedet) wird nie
  angetastet. Ein gefransetes Backspace wird also nicht plötzlich überschrieben; es heilt weiter über
  die D-649-Feder, jetzt mit echtem Seed-Anker + Seed-Ring.
- Läuft bei denselben Triggern wie die Anker (Modell-Anhang, Musterwechsel, Layoutwechsel) und ist
  idempotent + billig (nur wenn IDs fehlen).
- Persistenz kostet keine neue Leitung: die Service-Instanz hält dasselbe Modellobjekt
  (`reloadOffsetModel`, `AdaptKeyService.kt:4288–4295`), der nächste `persistOffsetModel()`-Schreib-
  punkt (D-74-Pattern-Guard bleibt intakt) persistiert die gefüllten Stats automatisch.
- `TypingPattern.UNKNOWN` füllt nichts (konsistent mit `PatternSeed`s UNKNOWN-Vertrag; durch D-73s
  Skip-Default ist UNKNOWN in der Praxis selten).

Damit holt sich eine Bestandsinstallation (Nutzergerät!) ohne jeden Reset nach: Backspace/Enter beim
ersten Tastaturstart nach dem Update, die Apostroph-Taste beim ersten Englisch-Tippen.

### M4 — Varianz-Deckel (die eine allgemeine Korrektur am Lernverhalten)

`OffsetModel.variance()` bekommt eine obere Grenze: die vertraute Sample-Varianz wird auf
`VARIANCE_CEILING_FACTOR` × die eigene Priorität der Taste geclampt — Priorität = Seed-Streuung²
(Anker installiert) sonst `defaultVariance` (geometrische Fallback-Streuung, identisch zur
UNKNOWN-Prior der Feder). Konstante `VARIANCE_CEILING_FACTOR = 2.0` (Startwert, hart verdrahtet,
benannt, retune-fähig — Hausstil; 2× ist großzügig: für einen Reihenrand-Daumen ist die Seed-Streuung
schon ~1.65× Referenz-Halbbreite, der Deckel erlaubt also noch echtes breites Schreib-Bias, aber kein
unbegrenztes Territorium mehr). Floor (0.1×) und alles andere unverändert.

- **T-06-Wahrhaftigkeit:** `spreadFor` berechnet die Ellipse heute aus m2/weightSum **ohne** Floor
  und Deckel — sie zeigt also Ellipsen, die resolve nie nutzt. `spreadFor` wird auf dieselbe
  Clamp-Logik (Floor + Deckel) gestellt, sodass Visualisierung und Verhalten wieder dasselbe Modell
  zeichnen (D-236-Präzedenz: Visualisierung muss zeigen, was resolve tut).
- **Interaktion unverändert:** `unrecord` rollt exakt zurück (Deckel/Floor sind read-time Clamps,
  kein Zustand); Huber, Anker, Rückfeder, Richtungs-Kappen (D-109/D-133/D-231/D-233/D-397) bleiben.

**Explizit geprüft und verworfen (Runde 1):** Record-Gating „trainiere die aufgelöste Taste nicht,
wenn der Tap geometrisch tief im Rect einer anderen Taste landete“. Abgelehnt: es würde echtes
breites Schreib-Bias (den Kernzweck des Modells) aushungern und die D-39-Rohkoordinaten-Evidenz
verfälschen; M1–M4 treffen die berichtete Dynamik an der Wurzel. Erst eine Geräte-Suite entscheidet,
ob das Thema je einen eigenen Folgebump braucht.

---

## 3. Wirkungsbewertung

- **Neuinstallationen:** Apostroph/Backspace/Enter starten mit pattern-formiger Zone (T-06 zeigt
  Ellipse + Seed-Ring sofort); der Wettbewerb ist ab Tap 1 symmetrisch — auch für Punkt/Komma, deren
  D-235-knappe Außenkanten jetzt von geseedeten (`!?#`/↵) statt von breiten Default-Nachbarn begrenzt
  werden; das „Gehacke auf Backspace löst nichts aus“ ist konstruktiv weg.
- **Bestandsinstallationen (Nutzergerät):** M3 reicht nach, ohne Reset; bereits gefransete Nachbar-
  Zonen heilen über die bestehende D-649-Feder, und M4 deckelt den Frans-Nachschub statisch ab —
  „es kann nicht mehr so weit ausbluten“ wird eine Konstruktionseigenschaft, keine Hoffnung. Auch
  Punkt/Komma erben den Deckel und ihre Nachbar-Funktionstasten-Seeds über M3 automatisch.
- **Kalibrierung/D-508-Profile unberührt:** die D-508-Profile setzen nur Timing-/Skalen-Slider, nie
  Zonen; Stilwechsel/Reset ersetzen weiterhin komplett — jetzt nur über die vollständige Geometrie.
- **Risiken mit Gegenmitteln:** *Seeded Backspace stiehlt m-Taps?* — die Seed-Form ist
  muster-gerecht (nicht überdimensioniert), ihr D-71-Mittel zeigt Richtung Heimat (weg von m) und
  der D-233-Kappen (0.25 links) begrenzt den Drift; Geräteabnahme prüft genau diese Paarung.
  *Deckel zu eng für echte Daumen-Schreiber?* — 2× Seed-Streuung liegt über jeder berichteten
  echten Streuung; Einzelkonstante, Geräteabnahme misst sie. *Nachfüll-Trigger feuert zu oft?* —
  nur fehlende IDs, idempotent, O(fehlende).

---

## 4. Umsetzungsdetails

- Dateien: `app/src/main/kotlin/de/froehlichmedia/adaptkey/touch/PatternSeed.kt` (nur KDoc/Vertrag:
  Referenzstatistik explizit CHAR-subset), `touch/OffsetModel.kt` (M4-Deckel in `variance()`,
  `spreadFor`-Alignment), `keyboard/AdaptKeyboardView.kt` (`seedGeometry()`, `enterKeyGeometry()`,
  `installSeedAnchors` → Anchor-Install + Stat-Nachfüllung), `settings/CalibrationActivity.kt`
  (M2-Schiebungen, drei Seed-Stellen auf `seedGeometry()`).
- Neue Konstanten: `OffsetModel.VARIANCE_CEILING_FACTOR = 2.0`. Keine Settings.
- Persistenzformat unverändert (`count/weightSum/mean/m2`-Blob; gefüllte Stats sind gewöhnliche
  Stats — alte Blobs laden weiter).

## 5. Tests + Geräteabnahme

- `PatternSeedTest`: (a) erweiterte Geometrie — Stats bestehender CHAR-Tasten byte-identisch zu
  char-only-Geometrie; (b) DELETE/ENTER existieren (count 25), Reihenrand-Form je Muster (einsitig:
  weite Streuung + Unterschieben Richtung Heimat; TWO_THUMBS: flach, kein Bias); (c) rowFraction-
  Spanne bleibt CHAR-subset.
- `OffsetModelTest`: (a) Deckel — nach vielen Frans-Taps bleibt die genutzte Varianz ≤ 2× Prior;
  Floor unverändert; (b) `spreadFor` zeigt denselben Clamp; (c) `unrecord` unverändert exakt.
- Nachfüll-Test (Robolectric, `OffsetStoreRoboTest`-Umfeld): fehlende IDs werden gefüllt, vorhandene
  (auch fransete) nie überschrieben, idempotent, UNKNOWN füllt nichts.
- Geräteabnahme: Seed frisch (Reset) → T-06 zeigt für Backspace/Enter/Apostroph Ellipse + Ring;
  „Gehacke“ auf Backspace löst ab dem ersten Tap aus; m/Apostroph bleiben normal bedienbar;
  Bestandsinstallation ohne Reset: Blutung wächst nicht weiter (Deckel), Heilung läuft (Feder).

## 6. Docs, Nummern, Bump

- Themen-Zeile **D-656 (Touch-Zone Seed Gaps)** im Einführungs-Commit gebucht
  (`doc/books/AdaptKey-Topics.md`, englischer Kurzbezeichner gemäß Konvention).
- Umsetzungs-Chip folgt dem etablierten Muster: Vollsuite grün, Docs-Runde (History § + Progress),
  Abschluss-Bump als eigener Commit nach `rules/version-bump.md` (1.5.x, versionCode +1), danach
  Geräteabnahme; Plan-Move nach done/ erst nach der Nutzer-Bestätigung.
