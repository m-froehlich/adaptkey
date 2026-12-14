# AdaptKey — Plan: Mini-LLM für Next-Word-Chips (Casus) + Amber-Herkunft — Design-Diskussion + Ausbau

**Status: OFFEN — Umsetzung (2026-12-11); §2-Fragen mit dem Nutzer geklärt (Calls in §2a). Meilenstein-
Stände: M0 IMPLEMENTIERT (Geräte-Abnahme ausstehend) · M1 IMPLEMENTIERT (Geräte-Abnahme ausstehend) ·
M2 IMPLEMENTIERT (Geräte-Abnahme ausstehend) · M3 IMPLEMENTIERT (Geräte-Abnahme ausstehend) — alle
vier gebaut; der Umzug nach done/ fährt erst nach der Nutzer-Bestätigung.
(2026-12-07 geplant,
Amber-Nachtrag 2026-12-10, Nutzer-Entscheid 2026-12-10: D-648 (Amber) ist aus dem separaten Plan hier
hinein vereinigt (`llm-chip-amber.md` eingestellt), denn beide Hälften arbeiten an derselben Tier-3-Naht.
Diskussionsplan: die Fragen in §2 zuerst mit dem Nutzer klären, dann M0–M3 bauen.)
SUPERSEDED in weiten Teilen (2026-12-14, Nutzer-Entscheid in der Qwen3-Runde-8-Auswertung): die freien
Next-Word-Chips (dieses Plans Kernmechanik) sind GESTRICHEN — das LLM wird Casus-Engine (die
Kasus-Korrektur der gelieferten Chips + die kasusbewusste Vervollständigung des getippten Fragments).
Der Nachfolgeplan ist `llm-casus-engine.md` (D-654); die Umzugs-Entscheidung (done/ vs. notieren) trifft
der Nutzer dort.**

Origin: Nutzer-Anfrage (2026-12-07), Kernzitate: "Bei den next word Chips sollte der Casus mit berücksichtigt
werden. Das ist eindeutig das Terrain des Mini-LLM. Derzeit wird das LLM gefühlt noch gar nicht verwendet.
Ich mag mich täuschen. Aber genau hier, also bei der next word Produktion, sollte das LLM eigentlich stark
helfen und durch gute Vorschläge die Speicherung eigener Bigramme vorantreiben und damit immer weiter zurück
gedrängt werden. Diesen Effekt merke ich gar nicht. Das sollten wir prüfen. Ich will das LLM an dieser Stelle
gerne wieder stärker in den Fokus bringen. Wenn ich ein Wort schreibe, das einen klaren Casus im nächsten
Wort verlangt, und das LLM stark genug ist, um genau das zu leisten, bekommen wir hier einen echten, enormen
Vorteil und ein Alleinstellungsmerkmal gegenüber anderen Apps. Denn das macht niemand. Wichtig ist hierbei,
dass das LLM evtl. den Akkuverbrauch erhöht. Deshalb könnte hierfür ein Extra Setting sinnvoll sein. Es ist
dabei auch zu beachten, dass so ein Setting dem ursprünglichen Plan, dass das LLM sich selbst mit der Zeit
überflüssig(er) macht, entgegen wirken. Denn mit dieser Anforderung bleibt das LLM immer wichtig, auch mit
gut gefüllten Bigrammen. Den Casus kann die App nicht ohne LLM erraten. Die Wortfamilien haben wir im
Wörterbuch bereits gut bestückt. Diese sollten on the fly weiter gefüllt werden. Evtl. ist es hier sinnvoll,
dass diese Familien sogar exportierfähig sind, so dass ich sie ins Stock-Wörterbuch aufnehmen kann."

Origin-Nachtrag (2026-12-10): „Jeder Chip, der vom LLM kommt, soll Amber gefärbt werden, damit ich erkennen
kann, dass er nicht aus dem dict oder den learnt words kommt." — mit der Nutzer-Entscheidung, diese Hälfte
in diesen Schlussakt zu vereinigen statt sie als eigene Runde zu fahren.

---

## 0. Kurzfassung

- **Erstbefund (gegen die Sorge "wird gar nicht verwendet"):** das LLM IST verdrahtet und aktiv — aber
  ausschließlich für Composing-Refine (Completion-Vorschläge + §6-Kapitalisierungs-Proposal +
  Wortfamilien). **An den Next-Word-Chips beteiligt es sich NICHT**: der stärkste Hebel (leeres Composing =
  der Next-Word-Moment) ist LLM-frei. Die Wahrnehmung ist also fast korrekt — nur eben "fast".
- Diese Runde ist bewusst **Design-erst**: §2 klären, dann die Meilensteine bauen (mit M0-Amber
  realistisch 4–6 Sessions, je eigener Bump).
- Akkuschutz: neues Setting "LLM-Wortvorschläge" (Name im Call) + Batteriesparmodus-Pause; philosophischer
  Konflikt (LLM bleibt dauerhaft wichtig) wird bewusst angenommen und dokumentiert — der Nutzer hat den
  Trade-off selbst benannt.
- **Feature-Tip: ja (M1)** — armiert bei der ersten Annahme eines LLM-getriebenen Next-Word-Chips.
- **Amber-Herkunft (D-648, M0):** jeder LLM-stämmige Chip trägt eine Amber-Färbung — als visuelle
  Kennzeichnung gegen die dict-/learned-Chips, als eigenständiger Meilenstein vor M1 (er funktioniert schon
  mit den heutigen Refine-Chips) und als visuelles Fundament der M1-Chips.

## 1. Befund (Analyse 2026-12-07)

- Tier-3-Architektur: `prediction/Tier3Provider.kt` (`isAvailable`, `predict(Tier3Request)`,
  `predictFamily` D-404), inertes `NoopTier3Provider`; Orchestrierung `prediction/Tier3Orchestrator.kt:
  52-67` (Tier1Confidence vs. `LlmActivationThreshold`, Merge via `SuggestionMerger.merge`);
  Outcome-Verarbeitung `applyTier3Outcome` (`AdaptKeyService.kt:7815-7828`, dort auch der D-624-Tip-Haken).
  `predict` wird nur mit nicht-leerem Composing gerufen (`:7694` Inline-Nein, `:7713` async realer Backend).
  Modell: SmolLM2-360M ONNX, Import via SAF (`settings/Tier3ModelActivity.kt`), C-06-Schwelle
  `c06_llm_threshold` mit DISABLED-Eintrag (D-297).
- **Next-Word ist LLM-frei:** `showNextWordPredictions()` (`AdaptKeyService.kt:8347`) setzt
  `lastTier3Result = Tier3Result.EMPTY` (`:8349`); KDoc (`:8338`): das LLM verfeinert erst, wenn der Nutzer
  das nächste Token anfängt. Next-Word-Chips kommen aus `DictionarySuggestionProvider.nextWordSuggestions()`
  (Trigramm-/Bigramm-Pässe + D-603-Dedup + D-617/D-629-Casing-Resolution).
- Familien-Lernen heute: `dictionary/LearnedLemmaLinking` (ohne LLM, konservativ, Lookup-only) +
  `prediction/Tier3FamilyApplier` (mit LLM: lernt Familienformen, verlinkt zum LLM-Lemma, Backfill
  `:1070`, `:1076ff`). Lemma-Spalte gebündelt (D-412) und gelernt (D-404).
- **Export-Lücke bestätigt:** der Backup-Codec (`backup/BackupJsonCodec.kt`) exportiert `learnedWords`/
  `learnedBigrams`/`learnedTrigrams`/Blacklist — aber **keine Lemma-Links** (grep: kein `lemma` in
  `backup/*.kt`). Familien sind heute weder backup-fähig noch stock-exportierbar.
- Kontextangebot: der Service liest beim Wortende ohnehin Lookback-Kontext (D-530-Muster der
  Zeit-/Tempo-Trigger) — ein Next-Word-Prompt hat mehr als nur das letzte Wort zur Verfügung.
- Amber-Befund (2026-12-10): die D-624-Entscheidung „Suggestion stays origin-free" steht der Färbung im
  Weg — die schmalste Form ist ein Nebenkanal am Merge/Render-Naht (der Merger/Orchestrator liefert die
  tier-3-stämmigen Surfaces als flankierende Info bis zur Leiste), `Suggestion` selbst bleibt rein und die
  origin-free Pins bleiben grün. Rendering läuft seit PR 30 über In-Place-Chip-Reuse + Skin-Palette
  (D-644-Skins, `chipTextColor`-Weg) — Amber muss als neues Farb-Semantik-Paar je Skin (hell/dunkel) durch
  denselben Fluss, nach dem D-564-Präzedenz (Feature-Tip-Violett), nicht als Farb-Literal in `bindChip`.
  Farbkollisions-Check Pflicht: die Leiste kennt Blau (Verbatim), Grün (Gelernt/Confirm), Orange
  („läuft"-Klasse), Rot (Entscheidung), Violett (Feature-Tip) — Amber muss sich vom bestehenden Orange
  deutlich distanzieren; der Chip stellt die konkreten Werte gegenüber und dokumentiert die neue Semantik
  in den Büchern.

## 2. Design-Fragen an den Nutzer (vor M1)

1. **Default des neuen Settings:** AN (der Nutzer will es sichtbar arbeiten) oder AUS (Akku-Schutz für
   Bestandsinstallationen)? Empfehlung des Chips mit Begründung vorlegen; Nutzer entscheidet.
2. **Platzierung der LLM-Vorschläge:** gemischt ins Ranking (`SuggestionMerger`) oder eigener Slot hinter
   den Bigramm-Trios? Empfehlung: gemischt, mit eigener Origin-Markierung (für Lern-Signal und Diagnose),
   ohne die D-629/D-630-Casing-Regeln zu unterlaufen.
3. **Reichweite/Gates:** nur wenn Modell installiert UND C-06 ≠ DISABLED UND neues Setting AN UND nicht im
   Batteriesparmodus; sonst null Overhead (keine Anfrage). Asynchron wie `:7713`, Latenz-Ziel ≤ ~300 ms
   nach Wortende.
4. **Casus-Spezifik:** Prompt-/Dekodier-Rahmen (deutscher Satzkontext → Fortsetzungen in korrektem
   Kasus/Genus; max N Vorschläge; Prompt-Budget) im Chip präzisieren, bevor M1 baut.
5. **Familien-Export (M3):** gelernte Lemma-Links in den Backup-Codec aufnehmen UND separaten Stock-Export
   (TSV im `dict.tsv`-Format: word/freq/POS/lemma) aus dem Gelernt-Editor — Spalten/Filter mit dem Nutzer
   klären.
6. **Selbstabschaffungs-Spannung:** dokumentieren, nicht lösen — der Nutzer hat die Bewertung selbst
   gegeben; das Setting macht die Wahl explizit.

## 2a. Geklärte Calls (Nutzer, 2026-12-11)

Die §2-Fragen sind entschieden; M0–M3 bauen gegen genau diese Antworten:

1. **Setting-Default: AN.** Akku-Schutz kommt über die Batteriesparmodus-Pause und die kleinen
   Decode-Budgets; der Nutzer will das LLM an dieser Stelle sichtbar arbeiten sehen.
2. **Ranking: gemischt via `SuggestionMerger`.** Übereinstimmung floatet nach oben; die Fensterregeln
   (A-04-Blacklist, S-02, Formfilter, D-603-Fold-Dedup gegen das Tier-1-Fenster,
   D-617/D-629-Surface-Resolution) gelten auch für LLM-Kandidaten.
3. **Gates: Modell installiert + C-06 ≠ DISABLED + Setting AN + kein Batteriesparmodus + kein
   Passwortfeld (narrow, D-650: nichts aus Passwortfeldern wird je verarbeitet).** USERNAME/EMAIL-
   Felder behalten die gerätebestätigte D-646-Behandlung (kein eigenes Gate). PR-33-Ordnung: M1
   komponiert mit eigenem Single-Thread-Executor + eigenem GenerationGate (eine Familien-Generierung
   bis 64 Token darf die Wortende-Leiste nie blockieren), Apply nur am Main-Thread mit Frische-Check,
   stale Ergebnisse fallen gratis weg.
4. **Amber-Grenze: nur LLM-only.** Amber markiert genau die Chips, die ohne das LLM nicht in der
   Leiste wären; Agreement-Wörter (parallel im Tier-1-Fenster) bleiben ungefärbt — dem Wortlaut des
   Nutzers („erkennen, dass er nicht aus dem dict oder den learnt words kommt") folgend.
5. **Casus-Prompt: Instruct + Bigramm-Injektion** im `Tier3FamilyPrompt`-Muster (rigides Format, der
   Parser scheitert offensichtlich statt subtil; das importierte Modell ist bereits die Instruct-
   Variante — MODEL_URL = SmolLM2-360M-Instruct). Bekannte Bigramm-Fortsetzungen gehen als Eingabe
   hinein; die Antwort ist eine kommaseparierte Liste, positionsbasiert ausgelesen (die ersten K
   Antworten = die bekannten Fortsetzungen, vom Modell in den Satz-Kasus gebracht; der Rest = bis
   zu 3 eigene Wörter). Unveränderte Formen = Merge-Übereinstimmung (Boost), veränderte Kasus-Formen
   = zusätzliche amber Chips — die Tier-1-Fenster-Oberflächen werden nie ersetzt. Kontext: ein
   **eigenes 256-Zeichen-Lese-Budget am Wortende** (der bestehende tokenContextBefore-Cap ist 80,
   der D-530-Wortende-Lookback 16 — zu kurz für Kasus-Kontext), satzalignierter Schnitt statt blindem
   `takeLast`. Decode-Budget ~12–16 Tokens. Nutzer-Nachfrage zur 256-Kappe (2026-12-11) mit dieser
   Antwort beantwortet: die Kappe selbst ist kein praktisches Problem (sie schneidet am Anfang weg,
   der Kasus-Träger liegt fast immer in den letzten ~35–45 Wörtern), der echte Engpass waren die
   Service-Lese-Budgets — genau die bekommt das eigene Budget.
6. **Familien-Export: Backup mit optionalem lemma-Feld je gelerntem Wort** (D-606-Präzedenz, alte
   Dateien laden weiter) **+ Stock-TSV aus dem Gelernt-Editor** im dict.tsv-Format
   (`word\tfreq\tpos\tlemma`), alle gelernten Einträge, lemma leer wo kein Link.
7. **Philosophie-Spannung:** dokumentiert, nicht gelöst (§0 bleibt maßgeblich; das Setting macht die
   Wahl explizit).

## 3. Meilensteine (nach den Calls)

- **M0 — Herkunfts-Kanal + Amber (D-648):** der Nebenkanal am Tier-3-Merge/Render-Naht (tier-3-stämmige
  Surfaces bis zur Leisten-Injektion kenntlich, `Suggestion` bleibt origin-free), Amber als Skin-Palette-
  Farb-Semantik-Paar durch den PR-30-In-Place-Fluss, Abstands-Dokumentation gegen die Orange-Semantik;
  funktioniert schon mit den heutigen Refine-Chips und ist das Fundament der M1-Färbung. Eigener Bump.
- **M1 — Next-Word-Verdrahtung:** Anfrage am Wortende (leeres Composing, Kontext über den bestehenden
  Lookback), async; Outcome durch denselben `applyTier3Outcome`-Kanal mit Next-Word-Suggestions; Merge +
  Lern-Signal (angenommene Chips lernen Bigramme — genau der Selbstverstärkungs-Effekt, den der Nutzer
  will); die M0-Markierung färbt die neuen Chips amber; FeatureTipId neu + 32-Locale-String via
  Scratchpad-Skript (D-559-Präzedenz).
- **M2 — Setting + Akku:** neuer Switch End-to-End (D-618-Präzedenz: SuggestionConfig/SettingsStore/
  SettingsMapper/XML/32-Locale-Strings/Export), Batteriesparmodus-Pause, Diagnose-Zeilen (Anfragen/
  Antworten/Latenz) im bestehenden Diagnose-Kanal.
- **M3 — Familien on the fly + Export:** Familienformen aus angenommenen Chips/Continuations im
  `Tier3FamilyApplier`-Stil lernen (ohne manuelle Links zu überschreiben); Lemma-Links in den Backup-Codec
  + Stock-TSV-Export im Gelernt-Editor.

## 4. Tests

- Orchestrator-/Merger-Tests (reine JVM): Next-Word-Outcome mergt korrekt, Gates (Setting AUS / Noop /
  DISABLED / Batteriespar) erzeugen null Anfragen; Amber-Pins: tier-3-stämmige Surfaces sind markiert und
  Nie-tier-3 nie, Farbrolle je Skin und über Skin-Wechsel stabil, die origin-free Pins bleiben unverändert
  grün; Backup-Codec-Tests für Lemma-Feld; Strings-Parität (`UiLocaleConsistencyTest`). Vollsuite je
  Variante als Runden-Gate je Meilenstein.

## 5. Docs, Nummern, Commits, Version

- Topics-Zeilen D-641 + D-648 im Einführungs-Commit gebucht (D-648 zeigt nach diesem Plan); je Meilenstein
  History § + Progress; die Amber-Farb-Semantik (Amber = LLM-Herkunft) im Spec/Feature-Katalog-Addendum
  festhalten.
- **`rules/version-bump.md` lesen und befolgen:** je Meilenstein ein eigener Abschluss-Bump als eigener
  Commit nach grünem Build (Zahlen aus `app/build.gradle.kts` ablesen).
- Plan nach Abschluss aller Meilensteine per `git mv` nach `done/`, Status-Header anpassen.

### §5-Addendum (Umsetzungsnnotes, 2026-12-11)

- **M1, Auslesen identitätsbasiert statt rein positionell:** die §2a-Call-Formulierung
  („positionsbasiert ausgelesen") wurde beim Bauen verfeinert, als der erste Testlauf die
  Bruchstelle zeigte - lässt das Modell einen bekannten Eintrag aus, hätte jede spätere Antwort in
  den falschen Slot gerutschen können, lautlos. Jetzt beansprucht jede Antwortzeile per
  Identität (case-insensitiv) höchstens eine noch offene bekannte Fortsetzung; alles Übrige ist ein
  eigenes Wort des Modells. Eine echt kasus-veränderte Form („Wald" → „Waldes") matcht nichts und
  taucht als LLM-only-Kandidat auf — exakt die Behandlung, die das Design ihr gibt; eine vom Store
  unter einer Fenster-Oberfläche geführte Form wird durch die geteilte D-617/D-629-Auflösung auf
  genau diese Oberfläche normalisiert und kombiniert im Merge ohnehin in den Agreement-Slot.
  Dieselbe Beobachtungsform, strikt robust gegen Auslassung und Umordnung.

- **Geräterunde, Befund 1 (2026-12-11, 1.5.5/689) + Instrumentierung:** der Nutzer meldet „vom LLM
  bemerke ich nichts" (Modell-Screen „Bereit", Schwelle Mittel, kein Amber sichtbar; die Leisten
  identisch mit Setting AUS). Drei stille Löchen machten den Wortende-Pfad aus der App allein
  undiagnosierbar und sind jetzt geschlossen: jedes Gate loggt seinen Skip (model=absent /
  c06=disabled / setting=off / batterySaver=on), Generierungs-Fehler traveln zur Log (statt
  verschluckt), und die Antwort trägt den ROHEN Modelltext (geglättet, 240-Zeichen-Cap) — plus
  prepared-Zeile (gefilterte/aufgelöste Oberflächen + dropped) und Apply-Zeile mit amber= /
  amberInBar= (der direkte Gegenbeweis zu „nichts vom LLM" gegen „vom vollen Bigramm-Fenster
  verdrängt"). Auch der Provider-BAU loggt jetzt (modelInstalled/built/error): der Settings-Screen
  liest die DATEI („Bereit"), während der Runtime-Bau trotzdem still scheitern kann — der
  Primär-Verdächtige für das gemeldete Bild. Vollsuite je Variante grün (2.473, 0 Fehler, +1);
  Folge-Bump 1.5.5 -> 1.5.6 (689 -> 690) für den Geräte-Glance. Die Diagnose-Lektüre entscheidet
  dann zwischen Modell fehlt/beim Bau gescheitert, schwacher Generierung (Prompt-Runde:
  ChatML-Vorlage + Antwortdisziplin) und Verdrängung am Slot-Limit (§2-Niveau-Anpassung:
  reservierter Amber-Slot).
- **Geräterunde, Befund 2 (2026-12-11, 1.5.6/690) + Keep-Regel:** die Diagnose-Lektüre verzweigt den
  Entscheidungsbaum unerwartet: die Provider-Bau-Zeile liest bei jedem Versuch `modelInstalled=true
  built=false error=NoClassDefFoundError: de.froehlichmedia.adaptkey.prediction.onnx.BpeTokenizer` —
  der Neu-Import-Zweig („Modell fehlt/beim Bau gescheitert") greift in seiner angenommenen Form nicht:
  die Modell-DATEI ist in Ordnung („Bereit" war ehrlich), der Runtime-BAU scheitert an einer zur
  Laufzeit unladbaren Klasse, jeder Wortende-Aufruf endet im `model=absent`-Gate — das LLM (Refines
  wie Next-Word) ist im Release auf dem Gerät mutmaßlich NIE gelaufen, was auch die Ursprungs-
  Wahrnehmung „wird gar nicht verwendet" als Release-Symptom neu liest, nicht als Verdrahtungs-Lücke.
  Vor jedem Eingriff verifiziert: keine Reflection (die Kette ist statisch), R8 aktiv seit D-482 mit
  Keep-Regeln nur für Service/Settings/ai.onnxruntime, und zwei Dex-Inspektionen (dexdump gegen den
  690-Rebuild aus dem exakten Commit sowie den 691-Glance) zeigen BpeTokenizer jeweils GESUND
  (class def + clinit, der Companion sauber elidiert, null hängende Referenzen), während R8s
  Merge-Freiheit im Paket real ist (Tier3TokenizerLoader/Tier3ModelStorage/VocabJson injiziert und
  entfernt). Der Einzel-Nachweis „R8 hat die Klasse entfernt" gelingt nicht — die Risikoklasse schon.
  Antwort: die ganze `prediction.onnx`-Pipeline bekommt die `ai.onnxruntime`-Behandlung
  (`-keep class ...prediction.onnx.** { *; }` — in sich geschlossenes Blatt hinter C-06 + Modell-Import,
  winzig gegen 37 MB; die ausgelieferten Klassen sind ab jetzt exakt die getesteten Quellklassen), und
  die Bau-Fehler-Zeile reist künftig mit den ersten 6 Frames + voller Cause-Kette (die Nachrichten-
  allein-Form konnte „fehlt im APK" gegen „vorhanden, aber auf dem Gerät unladbar" nicht unterscheiden).
  Keine neuen Tests (Keep-Regel = Packaging, Catch-Format ohne Pins). Bump 1.5.7 -> 1.5.8 (691 -> 692)
  als eigener Commit — der 691er-Slot (D-651) ist am Gerät noch nicht abgenommen und fährt unverändert
  auf 692 mit (Slot-Kollisions-Präzedenz fc9c31cc). Geräteläufe: 692 FRISCH installieren (die Neu-
  installation baut auch die optimierten Artefakte des Geräts neu) → Provider-Zeile muss `built=true`
  lesen; Refine-Wort → Amber-Chips; „Der Anstrich eines grünen " → amber Kasus-Fortsetzungen. Kehrt
  der Fehler trotz Keep-Regel zurück, entscheidet die neue Frames+Cause-Zeile.
- **Geräterunde, Befund 3 (2026-12-11) + Screen-Ehrlichkeit:** der Nutzer liest den Befund-2-Bericht
  und stellt die richtige Produkt-Frage: „Dann sollte der Status in den Settings nicht ‚Bereit' sein,
  sondern dieser Zustand sauber dort gemeldet werden." Genau die FILE-vs-Runtime-Lücke, die Befund 1
  diagnostizierbar machte und Befund 2 beißend bewies, wird damit aus der UI geschlossen: der neue
  reine `Tier3RuntimeState`-Store (eigene Prefs-Datei nach dem OffsetStore-Präzedenz — bewusst NICHT
  in SettingsStore: Runtime-Telemetrie, keine Nutzereinstellung, keine Hierarchy-Pins, kein Backup)
  hält den letzten Provider-Bau-Versuch in drei Zuständen — UNKNOWN (nie versucht: die Screens fallen
  auf die ehrliche Datei-Formulierung zurück), BUILT (der einzige Zustand, über dem „Bereit" stehen
  darf) und FAILED (kurzer Fehler mit) —, der Service schreibt jeden Versuch in
  `loadTier3ProviderAsync` (NUR bei installiertem Modell: ohne Modell liefert createIfAvailable null
  OHNE Exception, „built" wäre dort exakt die Lüge dieser Runde) und räumt bei Modell-Entfernung im
  Reconcile auf. Der Pref-Button sagt dreistufig wahr (die reine `setupLabelFor`-Entscheidung):
  „Jetzt einrichten" / „Bereit" NUR über BUILT / „Start fehlgeschlagen" / „Installiert" (unverifizierte
  Datei); der Modell-Screen zeigt im FAILED-Fall die Statuszeile plus den kurzen Fehler. Drei neue
  Strings in 32 Locales (d641_f3_strings.py, CRLF-Präzedenz). Tests: `Tier3RuntimeStateRoboTest` +5
  (drei Zustände, Erfolg löscht Fehler, clear, 160-Zeichen-Cap), `Tier3ModelPreferenceTest` +4 (die
  reine Label-Entscheidung — „Bereit" nur über BUILT gepinnt), `Tier3ModelStatusRoboTest` +4 (die
  Statuszeile je Zustand, FAILED mit Fehler-Text). Bump 1.5.8 -> 1.5.9 (692 -> 693) als eigener
  Commit — der 692er-Slot (Befund 2) ist am Gerät noch nicht abgenommen und fährt mit; das Gerät
  nimmt beide Runden auf einem 693-Frischinstall ab (built=true, Amber-Chips, „Der Anstrich eines
  grünen ", und der Button sagt „Bereit" nur, wenn der Provider wirklich steht).
- **Geräterunde, Befund 4 (2026-12-11, 1.5.9/693) + Regex-Flag-Abschied:** die Screen-Ehrlichkeit
  lieferte sofort die ursprüngliche Ursache: der Modell-Screen zeigte `ExceptionInInitializerError:
  null`, die Log-Zeile mit frames+cause den vollen Tatbestand — `NoClassDefFoundError: BpeTokenizer
  frames=[Tier3TokenizerParser.parse <- Tier3TokenizerLoader.load <- createIfAvailable <- ...]
  cause=ExceptionInInitializerError: null cause=IllegalArgumentException: UNICODE_CHARACTER_CLASS flag
  not supported`. Damit ist die ganze Kette seit dem allerersten Import erklärt: BpeTokenizer's
  statischer Initialisierer kompiliert den GPT-2-Pre-Tokenisierungs-Regex mit dem
  UNICODE_CHARACTER_CLASS-Flag, die Runtime des Geräts (API 37) lehnt das Flag ab, die Klasse stirbt
  beim ersten Berühren, ART markiert sie fehlerhaft, jeder weitere Versuch sieht nur noch den
  NoClassDefFoundError-Schatten (Befund 2) — das LLM ist auf diesem Gerät nie gelaufen, die
  Ursprungs-Wahrnehmung vom 7.12. war exakt richtig. Die Reparatur nimmt dem Pattern die
  Plattform-Abhängigkeit ganz: das Flag wirkt nur auf \s/\S, und genau deren Unicode-Semantik
  (White_Space plus Pythons 001C-001F) steht jetzt als explizite Zeichenbereiche im Pattern —
  referenzgetreu, auf jeder Plattform identisch, ohne jedes Flag, keine Fallback-Kaskade: ein Pattern,
  überall dasselbe, und die Parity-Tests (golden vectors) laufen mit exakt dem, was das Gerät
  kompiliert. Test: `BpeTokenizerTest` +1 (der scharfe Pin — NBSP spaltet vor der Satzeichen-Gruppe
  wie die Referenz; der optionale Leading-Space des Musters schluckt die harmlosen Fälle, nur diese
  Konstellation unterscheidet die Semantiken sichtbar). Bump 1.5.9 -> 1.5.10 (693 -> 694) als eigener
  Commit — die 693er-Runden (Befund 2+3) fahren unverändert mit; das Gerät nimmt alles auf einem
  694-Frischinstall ab: Provider-Zeile `built=true` (die ONNX-Session selbst ist danach die nächste
  unbestätigte Station), Button „Bereit", Amber-Chips.
- **Geräterunde, Befund 5 (2026-12-11, 1.5.10/694) + Generierungs-Crash-Guard:** „Bereit" mit Substanz —
  `built=true`, das LLM läuft erstmals wirklich an — und die Tastatur stürzt „bei jedem zweiten Zeichen"
  ab (Prozesstod ohne Java-Spur, Restart-Schleife mit vier Provider-Bauten pro Sekunde). Der erste
  Generierungs-Pfad, der eine native ONNX-Berechnung anstößt, ist auf dem Gerät tödlich; der App-eigene
  Log-Kanal kann einen nativen Crash nicht sehen, und der Familien-Backfill — der automatisch nach
  jedem Provider-Bau ohne Gate läuft — stieß ihn schon vor dem ersten Wort-Commit an. Antwort in zwei
  Schichten. (1) **Generierungs-Crash-Guard:** Tier3RuntimeState hält einen persistenten In-Flight-
  Marker, den JEDE Generierung vor dem Run() setzt und jede überlebte (auch eine mit behandelter
  Java-Fehler) wieder räumt; ein hängen gebliebener Marker = der Prozess starb in der Generierung,
  jeder solche Tod erhöht die persistente Serie, und ab zwei parkt die Session die Generierung
  komplett (crashGuard-Skips in allen vier Pfaden: Refine, Familien-Backfill, Familien-Lernen,
  Next-Word) — die Tastatur bleibt benutzbar, das LLM parkt; eine überlebte Generierung oder ein
  Modell-Re-Import (der Recovery-Pfad, der die Historie cleart) geben eine frische Probe. (2) **volle
  Sichtbarkeit:** First-Generation-Canary („first generation starting (native run)" / „… survived"),
  je Pfad Failure-Zeilen mit Klasse+Meldung — der Refine-Predikt lief VORHER UNBEHANDELT auf dem
  Executor-Thread (ein Java-Fehler dort war ebenfalls Prozesstod) —, Reprocess-Start/Done-Zähler
  statt des stummen getOrNull-Schluckens, dazu der Build-In-Flight-Guard gegen die Vierfach-Bauten.
  Tests: `Tier3RuntimeStateRoboTest` +6 (Marker/Serie/Limit/Reset/Recovery-Pfad). Bump 1.5.10 ->
  1.5.11 (694 -> 695) als eigener Commit — die 694er-Runde (Regex-Flag-Abschied) fährt mit. Gerät:
  695 frisch installieren — bis zu zwei Abstürze erwarten (die Serie muss sich erst füllen), dann
  parkt der Guard: Tastatur stabil, Log sagt `suspended=true`; war der Absturz ein Java-Fehler, steht
  jetzt seine Ursache in der Log — sonst zeigt alles auf natives Run() (q4f16/INT4-Kernel der
  gebündelten ORT-Version gegen das Modell), dann ORT-Version/Modell-Variante prüfen.
- **Geräterunde, Befund 6 (2026-12-11, 1.5.11/695) + position_ids:** der Canary hielt, was er versprach
  — der erste überlebte Lauf loggte die Ursache namentlich: `OrtException: ... RotaryEmbedding ...
  Missing Input: position_ids`, identisch in Refine und Next-Word. Das q4f16-Export verlangt EXPLIZIT
  ein position_ids-Input (die KDoc der Session-Klasse hatte „kein position_ids" angenommen — ein
  anderes Export-Format war deren Grundlage). Fix: position_ids wird je Schritt als absolute
  Positionen der aktuellen Tokens gebaut (pastLength + i, aligned mit input_ids' Sequenzlänge) und
  gefüttert; attention_mask und position_ids werden nur angehängt, wenn der Graph sie deklariert
  (andere Export-Varianten bleiben unverändert). Test: `OnnxCausalLmSessionTest` +2 (die
  Positions-Semantik — erster Schritt = voller Prompt ab 0, Decode-Schritt = absolute Position des
  neuen Tokens). Bump 1.5.11 -> 1.5.12 (695 -> 696) als eigener Commit. Gerät: 696 frisch
  installieren, Setting „Wortvorschläge des LLM" AN — dann sind die Beispielsätze der Wahrheit:
  „Der Anstrich eines grünen " (amber Genitiv-Chips neben den eigenen Bigrammen), „Ich habe den "
  (amber Akkusativ-Chips), „Wir treffen uns am " (amber „Freitag"/„Bahnhof"-Klasse); Refine: „Anstri"
  / „Regenb" tippen → amber Vervollständigungen. Amber nur für LLM-only-Wörter — Agreement bleibt weiß.
- **Geräterunde, Befund 7 (2026-12-11, 1.5.12/696) + Logits-Dtype:** zwei Schritte weiter mit Namen:
  die position_ids-Reparatur greift (das Modell RECHNET jetzt), und die nächste Schicht legt sich offen —
  `OrtException: ORT_INVALID_ARGUMENT ... embed_tokens/Gather ... indices element out of data bounds,
  idx=89320 must be within [-49152, 49151]`. Vokabular 49152, Index ~2×49152: die Logits-Ausgabe des
  q4f16-Exports ist FLOAT32, nicht FLOAT16 — der Argmax las sie als fp16-Halbwords, verdoppelte das
  scheinbare Vokabular und wählte 89320 aus dem Nichts, das embed_tokens zurückwies. (Die sichtbaren
  Leisten waren folgerichtig reine Bigramm-/Relikt-Inhalte, kein LLM.) Fix: dtype-bewusster Argmax —
  der Session wird der Ausgabetyp abgefragt (getOutputInfo), FLOAT16 geht den alten fp16-Pfad,
  alles andere liest plain Floats; der pure `argmax`-Helfer ist gepinnt. Tests:
  `OnnxCausalLmSessionTest` +2 (float32- und fp16-Pfad je ein Pin). Bump 1.5.12 -> 1.5.13 (696 -> 697)
  als eigener Commit. Gerät: 697 frisch installieren — die WAHRHEITSSÄTZE fahren: „Der Anstrich eines
  grünen " (amber Genitiv-Chips neben den weißen Bigrammen), „Ich habe den " (amber Akkusativ-Chips),
  „Wir treffen uns am " (amber „Freitag"/„Bahnhof"-Klasse); Refine „Anstri"/„Regenb". Im Log sind
  jetzt `tier3NextWord: answer … raw=…` und `ms=… amber=… amberInBar=…` die Richter — wenn die raw
  Texte Unsinn wären (Valid-token, sinnfrei), wäre das Modellqualität statt Infrastruktur.
- **Geräterunde, Befund 8 (2026-12-11, 1.5.13/697) + Refine ist Vervollständigung-only:** Amber steht
  endlich — und der Nutzer meldet die nächste präzise Beobachtung: beim Tippen eines UNVOLLSTÄNDIGEN
  Wortes schlägt das LLM „bereits das nächste Wort" vor statt Vervollständigungen. Prüfungs-Befund:
  dokumentiertes Alt-Design — der D-4xx-Refine-Parser produzierte aus der Modell-Fortsetzung die
  Vervollständigung PLUS alle restlichen Wörter als Next-Word-Kandidaten (`"wor"` + `"ld is round"` →
  `["world", "is", "round"]`); zu seiner Bauzeit hatte das LLM KEINEN eigenen Next-Word-Pfad, das
  Überspill war die einzige Wortgrenzen-Quelle. Heute besitzt der M1-Pfad diese Produktion — das
  Überspill ist redundant und genau der gemeldete Störfall (Modell-Folgewörter als amber Chips
  mitten im Wort). Fix: **Refine ist Vervollständigung-only** — mit Composing-Token liefert der
  Parser nur `input + letter-head` (oder nichts, wenn das Modell die Token-Grenze selbst überspringt);
  die Next-Word-Produktion gehört dem Next-Word-Pfad; der Empty-Input-Contract (D-4xx-Ära) bleibt
  unverändert. Refine-Qualitäts-Nachjustierung (Prompt-Disziplin) bleibt verfügbar, falls die
  Vervollständigungen enttäuschen. Tests: Tier3ResponseParserTest — zwei Pins auf den neuen Vertrag
  umgeschrieben (completion-only; boundary-initial beim Composing = leer statt Next-Words), der Rest
  steht. Bump 1.5.13 -> 1.5.14 (697 -> 698) als eigener Commit. Gerät: 698 frisch installieren —
  beim Tippen jetzt NUR Vervollständigung-Chips (amber wenn LLM-only), keine Modell-Folgewörter mehr
  mitten im Wort; Wortende unverändert amber Next-Word-Chips.
- **Geräterunde, Befund 9 (2026-12-11, 1.5.14/698) + ChatML-Disziplin + Early-Stop:** zwei Befunde
  auf einen Streich: die Next-Word-Chips sind inhalte schwach („Dies ist die Nachricht des" →
  „bekannt" statt kasus-passender Wörter) und sie poppen erst nach ~2 Sekunden in die Leiste. Zwei
  Ursachen, zwei Hebel. (1) **ChatML-Disziplin:** das Modell ist SmolLM2-INSTRUCT, wurde aber als
  Roh-Text-Fortsetzer gefüttert — der Prompt steht jetzt in seinem nativen ChatML-Frame (System-Linie
  mit der Antwort-Disziplin: ausschließlich kommagetrennte deutsche Wörter, ohne Sätze; User-Turn mit
  Satz/Fortsetzungen/Auftrag; Assistant-Opener als Antwort-Seeding). Die Specials (<|im_start|>/
  <|im_end|>) encodiert der Tokenizer ohnehin verbatim, und die Decode-Schleife stoppt seit jeher auf
  <|im_end|> — ein disziplinierter Lauf endet damit natürlich früh. (2) **Early-Stop + Budget:** die
  Decode-Schleife nimmt eine Form-Prüfung je Token entgegen (`answerShapeReached`: die dekodierte
  Antwort enthält ≥ bekannte Fortsetzungen + eigene Wörter, kommagetrennt) — der Lauf endet, SOBALD
  die Antwort-Form vollständig ist, statt das Budget zu verdrücken; das Next-Word-Budget sinkt 16 ->
  12 (Worst-Case-Kappe). Reprocess-Konkurrenz als Latenz-Beitrag noted (der 64-Token-Backfill läuft
  nach jedem Provider-Bau parallel; nach seinem ersten vollen Durchlauf verstummt er). Tests:
  Tier3NextWordPromptTest — ChatML-Pin (Frame + Disziplin + Assistant-Opener) ersetzt den
  „Antwort:"-Pin, Satz/Fenster-Pins stehen; answerShapeReached-Pins +3 (erreicht bei bekannt+eigenen,
  kürzer nicht erreicht, blanke Segmente zählen nicht); Tier3DecodingTest +1 (Budget 12 gepinnt).
  Bump 1.5.14 -> 1.5.15 (698 -> 699) als eigener Commit. Gerät: 699 frisch installieren — Latenz
  messen (die ms=-Zeile im Log ist der Richter) und Antwortqualität lesen (raw=-Zeile); die
  Mehrwert-Frage entscheidet sich auf dem Gerät, nicht im Code.
- **Geräterunde, Befund 10 (2026-12-11, 1.5.15/699) + Roh-Fortsetzung statt Instruktionsrahmen:** die
  Geräte-Antwort auf die Beispielsätze (Nutzer-Call A): „keine Amber-Chips" — und das Log zeigt den
  Grund: `answer empty raw=Der Anstrich eines grünen Tors.` — das Modell ECHOt den Kontext statt der
  Komma-Antwort. Der ChatML-Frame ist token-seitig intakt (die Assets-vocab trägt die Specials mit
  ids 0/1/2 — der erste Grep war ein Fehlmuster), aber der 360M folgt der Listenanweisung schlicht
  nicht und tut das Einzige, was ein Sprachmodell kann: den Text fortsetzen. Dabei ist genau diese
  Roh-Fortsetzung seine Stärke — „Der Anstrich eines grünen " → „Tors." war grammatisch perfekt.
  Nutzer-Entscheid (Frage A/B): **A — Roh-Fortsetzung**. Der Umbau: Tier3NextWordRequest verliert
  knownContinuations (Request = sentence + previousWord); Tier3NextWordPrompt.build ist das reine
  Roh-Fenster (kein ChatML, keine Anweisung, keine Bekannten-Zeile); answerShapeReached zählt
  Buchstaben-Läufe statt Komma-Segmente (Early-Stop sobald die gewünschte Wortzahl existiert);
  Tier3NextWordResponseParser wird Roh-Fortsetzungs-Parser (erste Wörter = Kandidaten, Mindestlänge
  2, Apostroph-Wörter ganz, Kontextwort-Rauschen raus, Dedup, Cap mit frühem Abbruch);
  Tier3NextWordAnswer verliert knownCount/knownForms/newWords; der Service-Dispatch ohne
  Known-Injektion (TIER3_NEXTWORD_KNOWN_INJECTION entfällt), Diagnose-Zeilen ohne claimedKnown.
  Agreement-Boost und Amber-Kennzeichnung funktionieren unverändert im Merge (Modell-Folgewörter =
  LLM-only = amber; Fenster-Treffer = Agreement-Boost weiß). Rediscovering mit einem stärkeren Modell
  bleibt möglich (die finding-9-Infrastruktur ist als dokumentierte Geschichte erhalten). Tests:
  Tier3NextWordPromptTest (Roh-Fenster-Pins + Wortzahl-Pins) und Tier3NextWordResponseParserTest
  (komplett auf Roh-Fortsetzung umgeschrieben, neue Pins u. a. Kasus-Fortsetzung „Tors.",
  Apostroph-Wort, Cap) — unterwegs zwei eigene Testfehler korrigiert (Ein-Zeichen-Wörter gegen die
  Mindestlänge; maxWords=0 muss nichts hinzufügen — der Cap-Check vor dem Add). Bump 1.5.15 ->
  1.5.16 (699 -> 700) als eigener Commit — die 699er-Runde (ChatML/Early-Stop) fährt mit. Gerät:
  700 frisch installieren — die WAHRHEITSSÄTZE fahren wieder; die Mehrwert-Frage (Latenz via ms=,
  Qualität via raw=) entscheidet auf dem Gerät.
- **Geräterunde, Befund 11 (1.5.16/700) + Modell-Austauschbarkeit:** die Wahrheitssätze stehen — Amber
  kommt — und der Nutzer peilt das größere Modell an: „Zumindest sollten wir es einmal einbauen
  parallel zum 360M. Ist es schnittstellenkompatibel?" Antwort verifiziert: Tokenizer (gleiches
  Vokabular), Prompts, Parser, Gates, Guard, Merge — alles modellunabhängig ✓; die EINE Ausnahme war
  die hart verdrahtete Architektur in OnnxCausalLmSession (32 Layer / 5 KV-Heads / Head-Dim 64 =
  360M; der 1,7B hat andere Abmessungen). Fix: die Architektur wird aus den Session-Metadaten
  ABGELEITET (Layer-Anzahl aus der past_key_values.N.key-Familie, KV-Heads/Head-Dim aus der
  deklarierten Shape des ersten Key-Inputs, Legacy-Fallbacks 32/5/64) — die Session ist damit
  modellagnostisch, und die Provider-Bau-Zeile trägt die abgeleitete Architektur (arch=…) zur
  Geräteseit-Verifikation. Dazu der zweite Download-Button auf dem Modell-Screen:
  SmolLM2-1.7B-Instruct q4f16 (~1,1 GB, gleiche Export-Pipeline, auf HF verifiziert) neben dem 360M —
  gleiche Tokenizer-Assets, gleicher Import-Fluss, Austausch = Datei austauschen. Latenz-Erwartung
  ehrlich: ~4× Parameter → spürbar trägere Decode; der Early-Stop dämpft. Tests:
  OnnxCausalLmSessionTest +3 (Ableitung aus 1,7B-Metadaten 24/8/64, aus 360M-Metadaten 32/5/64,
  Fallback bei unbekannten Dims). Bump 1.5.16 -> 1.5.17 (700 -> 701) als eigener Commit. Gerät:
  701 installieren, den 1,7B herunterladen und importieren (360M bleibt als Datei im
  Download-Verzeichnis zurückwechselbar), `built=true arch=layers=24 kvHeads=8 headDim=64` im Log
  lesen und die Qualität gegen die ~1s-Messung des 360M stellen.
- Gerät (M0): installiertes Modell + aktives C-06 → Wort tippen, das Refines auslöst → LLM-Chips stehen
  amber, dict-/learned-Chips unverändert, Skin-Wechsel hält die Rolle, dunkles Theme liest sich sauber.
- Gerät (M1-M3): "Ich habe den" → amber Chip mit akkusativisch-maskuliner Fortsetzung; Annahme lernt das
  Bigramm; Tip erscheint einmal; im Batteriesparmodus keine LLM-Anfragen (Diagnose belegt es).
