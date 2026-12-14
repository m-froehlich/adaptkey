# AdaptKey — Plan: Modell übertragen — Qwen3-0.6B-Base (GGUF/llama.cpp) ersetzt SmolLM2 (ONNX/ORT)

**Status: V1-CODE KOMPLETT (M1–M6) + Gerätebefunde 1–2 (Hotfixes) — wartet auf den F-Droid-Release
des Nutzers (Rezept `doc/recipes/fdroid-release.md`; dort ist Pushen/Taggen Teil des Prozesses).
M1–M6 wie unten; Gerätebefund 1 (History §668): die Latenz — Rollout-Budget 12, Prime nur die
Wortende-Form, FA AUTO. Gerätebefund 2 (History §669): die QUALITÄT — der Nutzer trug Gemini's
Hinweis zu, desktop-verifiziert und universal bestätigt: die Ġ-Wortgrenzen-Dynamik der GPT-2-BPE-
Tokenizer (der Kontext darf NICHT mit dem abschließenden Leerzeichen gefüttert werden — mit dem
Space kollabiert die Fortsetzung in Web-Text, ohne sie kasus-perfektes Genitiv-Deutsch
(„eines grünen“ → „ Reißverschlusses…“)); der Provider trimmt die aligned window vor dem Sync,
der Prime dieselbe Form, kein JNI-Eingriff. Gerätebefund 3 (History §670): das Echo ist
MODELL-WIEDERHOLUNG, kein Doppel-Feed (die raw=-Zeilen zeigen Selbstwiederholung INNERHALB
einzelner Fortsetzungen; die Prime/Dispatch-Sync-Parität (dieselben Builder + Trim) und die
LCP-Logik schließen die Doppelfütterung aus; alle Echo-Antworten ritten auf dem
Mehrzeilen-Notiz-Kontext, alle guten auf
Einzelsatz-Kontexten) — die beiden Hebel sind gebaut: der Echo-Filter im Parser (Wörter des
exakt gefütterten Fensters sind das Echo, nie die Prediction; echoDropped reist mit der
Antwort) und das Konfidenz-Gate im JNI (Top-1-Softmax an Wortanfang-Entscheidungen, Floor
0.10 konservativ; flacher Seed → keine Chips ohne einen einzigen Rollout-Decode, flacher
Schritt im Rollout → früher Abbruch; das Seed-Reading reist als conf= in die Diagnosezeilen).
Die '\n'-Hart-Schnitt-Lead wurde in Runde 4 umgesetzt (siehe dort).

Geräterunde 4 (710 → 1.5.27, History §672): die flach-guten Köpfe kamen zurück
(conf=0.05 → „ Kreises ist 10 cm² groß…", amberInBar=3 — der desktop-argmax sagte
„Reißverschlusses", das Gerät „Kreises", beides Genitiv), der Stall-Abbruch schnitt den
Markdown-Run auf 4 Tokens, aber die letzte Degenerationsklasse wiederholte ihren EIGENEN
Wortlauf („ Wir haben uns für Wir haben uns für Wir" — nur teilweise Kontextwörter, das Echo-
Filter ließ „haben"/„für" als kasus-falsche Chips durch), und das Nutzer-Drucker-Beispiel pinnte
beide Hälften: das Next-Word-Echo nach „Das Kabel des" und der verpasste „Druc"→„Druckers"-
Refine auf dem geklebten Fenster. Desktop-Verifikation VOR jedem Code (llama-server /completion,
die exakte Telefon-Datei, greedy): Einzeiler-Kontexte fortsetzen grammatisch kasus-richtig
(„Das Kabel des" → Genitiv; „Das ist das Werk des" → „ 19. Jahrhunderts"), der Mehrzeilen-Kleber
reproduzierte das Geräte-Echo EXAKT, und die Glättungs-Variante wurde GEMESSEN und WIDERLEGT
(„ Kabelkabelkabel…"). Zwei Hebel: (1) der Trigramm-LOOP-FILTER im Parser — ein im Raw
zweimal vorkommendes Trigramm killt die ganze Antwort (loopDetected/loop= in der Diagnose);
das Bigramm war zu scharf gemessen (die gute „…sondern auch für die Lehr"-Fortsetzung
wiederholt „für die"); (2) der DOKUMENT-FORM-GUARD (Tier3ContextShape, gemeinsam für Next-Word,
Refine und per Konstruktion den Prime): ein Fenster mit ≥2 Zeilenumbrüchen kollabiert auf seine
AKTUELLE Zeile — die Einzeiler-Form, die das Modell kasus-richtig beantwortet; ein Umbruch
(der Prosatumbruch, den die Next-Word-Alignment schon als Grenze behandelt) bleibt unangetastet;
leere kollabierte Fenster liefern die leere Antwort OHNE Sync (der warme Cache überlebt den
Frische-Zeilen-Moment). Suite grün (2531 Tests, 0 Fehler); kein C++-Change. Die Geräterunde
liest conf=/echoDropped=/loop=/raw=: die „Drucker“/„Druckers“-Klasse muss auf der
Notiz-Aktivzeile erscheinen, Loops sterben als loop=1.

  Geräterunde 5 (711 → Hotfix 1.5.28, History §673): das Nutzerurteil „kann nicht sagen, dass
  es besser geworden ist“ — und das Log zeigt den Grund präzise: der Dokument-Guard WORKT (alle
  gefütterten Kontexte waren die Aktivzeilen) und das Modell lieferte grammatische Kasus-
  Antworten — und das Gate köpfte sie alle: „Das Kabel des“ (der Drucker-Fall) → Seed-Gate-Tod
  bei conf=0.03 (desktop-verifiziert „ 1. Kriegsmonarchen…“ = ein GENITIV bei ~3% Masse);
  „Das ist das Werk des“ → Seed knapp durch (0.0304), „ 19.“ decodiert, dann köpfte das
  Mid-Rollout-Gate den Rest (desktop: „ 19. Jahrhunderts…“); „Wir treffen uns am“ (×2) →
  conf=0.28, raw „ 15.“ — das Modell setzte ein DATUM fort („ 15.03.2019 um 18:00 Uhr…“, die
  exakte Desktop-Form), das zweimal starb. Die Gate-Bilanz über alle Runden: NULL messbare
  schlechte Chips gerettet (Echos sterben an Loop-/Echo-Filter, Whitespace/Markdown-Runs am
  Stall-Abbruch), drei gute Köpfe allein diese Runde geköpft; der Floor wurde zweimal gesenkt
  (0.10 → 0.03) und die guten Köpfe saßen jedes Mal knapp darunter. URTEIL: das Gate fliegt
  komplett (Seed- und Mid-Rollout-Checks weg) — Wahrscheinlichkeit hat keine Trennschärfe
  zwischen gut-flach und Müll-flach; die Degenerationsklassen bleiben beim Stall-Abbruch, dem
  Loop-Filter und dem Echo-Filter. Das Seed-Top-1-Reading bleibt als conf=/seedTop1=-Diagnostik
  (das Vergleichsinstrument der Modell-Entscheidungsrunde Qwen3 vs. EuroLLM). Zwei Begleiter:
  (1) der native Rollout-Wortzähler zählt jetzt ZIFFERN als Wörter (isWordByte) — eine
  Datum-Fortsetzung „ 15.03.2019 um 18:00 Uhr…“ überlebt den No-Word-Stall und der Parser chippt
  ihre Buchstaben-Wörter („um/Uhr/in/der/Kantine…“); die Chip-Regel selbst bleibt
  Buchstaben-only. (2) Das REFINE loggt endlich seine Antworten („tier3Refine: answer
  words=[…]“) — sie waren unsichtbar (nur Skips/Failures wurden geloggt), damit war die
  „Druc“→„Druckers“-Erwartung aus einer Paste unverifizierbar. Tests unverändert (2531, 0
  Fehler — das Gate war native); der Native-Build neu. Bump 1.5.27 → 1.5.28 (711 → 712). Die
  Geräterunde liest conf=/echoDropped=/loop=/raw= und die neue tier3Refine-Zeile: die Chips
  müssen auf den Aktivzeilen erscheinen — ihre semantische Qualität ist die Eingabe der
  Modell-Entscheidungsrunde (Qwen3 halten vs. EuroLLM-1.7B).

  Geräterunde 6 (712 → 1.5.29, History §674): das Nutzerurteil benannte alle drei Schmerzen
  („auf der Stelle“, „oft gar keine Amber Chips“, „die Chips eines ganzen Satzes eingestreut“,
  „die Latenz grenzwertig — ein Schnelltipper wartet nie so lange“), und das Log legte den
  DESIGN-Fehler unter den fünf Filterrunden frei: der Next-Word-Parser nahm die ersten K Wörter
  EINER greedy-Fortsetzung — das sind die SEQUENZIELLEN Satzwörter, keine unabhängigen
  Predictionen (die gemessenen Chips „Jahrhunderts, der, sich, mit“ nach „Das ist das Werk des“
  sind die Wortpositionen 1-4 eines Satzes), und die Fortsetzungslänge machte jede Antwort zu
  einer ~750-ms-Antwort (7-8 frische Decodes × ~100 ms; die Zwei-Stelligen-Zusage hält für den
  Cache-Append — der Prime macht den Dispatch-Sync zum No-op — die Rollout-Decodes sind die
  Latenz). DAS ALTERNATIVEN-ROLLOUT (das C++-Redesign): die besten BUCHSTABEN-INITIALEN
  Start-Token der Seed-Verteilung (Ziffern/Zeichensetzung können nicht chippen) sind die
  Kandidaten, jeder zu seinem Wortende vollendet. Decode-sparsam über den Wort-Erweiterungs-
  Index (einmal beim Load gebaut: jede Vocab-Piece-BODY sortiert; ein Body, den der Tokenizer
  nicht mitten im Wort erweitern kann, ist ein VOLLSTÄNDIGES Wort und chippt mit NULL weiteren
  Decodes — die Prüfung ist exakt, nicht heuristisch), erweiterbare kosten einen Start-Decode
  plus begrenzte Completions, und ein Wort, das innerhalb der Cap nicht ENDet, wird VERWORFEN
  (die „Ges“-Fragmentklasse stirbt an der Quelle). Typisch 1-3 Decodes (~200-400 ms); die
  Wörter sind UNABHÄNGIG (das Echo kann sich als wiederholte Zeile nicht mehr manifestieren),
  der Satz-Streukram stirbt an der Quelle, und das Refine (topK=1) reitet denselben Mechanismus.
  Daneben: die Refine-Diagnose trägt jetzt die LLM-EIGENEN Wörter (outcome.tier3) — die Runde-5-
  Zeile druckte das Merge, was den LLM-Beitrag unsichtbar machte (die pasteten
  „answer words=[den,denn,denen,…]“ waren reines Tier-1). Suite unverändert grün (2531, 0
  Fehler — das Native-Interface ist unberührt); der Native-Build neu. Bump 1.5.28 → 1.5.29
  (712 → 713). Die Geräterunde liest: das raw= ist jetzt die leerzeichen-verbundenen
  Alternativen, die ms= muss auf 200-400 ms landen, und das tier3Refine llm=[...] zeigt endlich,
  was das Refine-Modell sagt (die "Druckers"-Frage zur Tippanlaufzeit).

  Geräterunde 7 (713 → 1.5.30, History §675): das Nutzerurteil zum Alternativen-Rollout „viel
  besser — die Next-Word-Chips sind viel besser geworden, und ich glaube, sie ist sogar etwas
  schneller da“ (der Schnelltipper-Zweifel bleibt), und die neue Schwäche war präzise: die
  Refine-Completions nach „Das Kabel des“ waren KASUS-MARKIERT („türkischen“, „dritten“,
  „kaufmännischen“ — deklinierte Formen, die Kasus-Kompetenz des Modells arbeitet), während die
  Wörterbuch-Chips Grundformen waren (Tod/Teil/Tag — im Genitiv-Slot falsch), und das Merge
  reihte die Kasus-Form hinter sie. DIE KASUS-VERDRÄNGUNG (der Nutzer-Call): das Refine-Merge
  gewichtet die Completion über das normalisierte Wörterbuch-Maximum (tier3Weight 1.25) — die
  Completion ist KONTEXT-KONDITIONIERT (das Modell sah den ganzen Satz), die
  Wörterbuch-Completions sind kontextfreie Grundformen; das C-06-Gate macht die Verdrängung
  sicher (das Modell spricht nur, wenn das Wörterbuch unsicher war). Die Nutzer-Einschätzung
  („das Wörterbuch muss die Kasus sauber katalogisieren“) ist in der Konstruktion beantwortet:
  die Wörterbuch-Qualität entscheidet nur, ob die Completion mit einem Dict-Eintrag
  ÜBEREINSTIMMT (gemerged, nicht-amber) oder allein steht (amber) — die Verdrängung hält in
  beiden Fällen, sprachunabhängig (eine spärlich katalogisierte Sprache gewinnt am meisten).
  Der Latenz-Knauf (der Schnelltipper-Zweifel): NEXT_WORD.numCandidates 10 → 4 — die
  Alternativen-Anzahl IST die variable Decode-Anzahl des Rollouts (ein Start-Decode je
  Kandidat; 10 Kandidaten maßen 643-883 ms), 4 landet die Chips im ~400-550-ms-Band (die
  Zwei-Stelligen-Floor bleibt der Seed-Decode; das Tier-1-Fenster füllt den Rest der Leiste).
  Ein Runde-7-Test-Fix en route: die Kandidatenzahl-Änderung enthüllte eine Parser-Blindheit —
  das Cap stoppte den Scan, BEVOR das Echo-Trigramm (Wort 5-7) vollendet war; das Cap cappt
  jetzt nur die KANDIDATEN, die Trigramm-Scan läuft über die ganze Generierung. Tests: der
  Kasus-Verdrängungs-Pin (die Completion führt, die Grundformen folgen in Dict-Reihenfolge),
  der Kandidatenzahl-Pin, der Cap-Blindheits-Pin. Suite grün (2532 Tests, 0 Fehler); kein
  C++-Change. Bump 1.5.29 → 1.5.30 (713 → 714). Die Geräterunde liest die tier3Refine
  llm=[...]/merged=[...]-Zeilen (der Kasus-Chip muss führen) und die ms=-Werte.

  Geräterunde 8 (714 → 1.5.31, History §676): der GARBAGE ECHO — das Nutzer-Log (Fragmente
  „dmm“, „di'''“, „ft'l'“, „amgrf“ als Test-Eingaben) zeigte die Completion-Amplifikation: das
  Modell setzt JEDES Fragment mit einem plausiblen Buchstaben fort („dmm“ → „dmmk“), der
  Completion-Parser präpendet blind das Input, und das Refinement-Gewicht beförderte das Echo
  auf den ERSTEN Leisten-Slot (das gemessene merged=[dmmk] — ein Müll-Chip füllte die ganze
  Leiste). DER COMPLETION GATE: der Orchestrator nimmt ein completionKnown-Prädikat (der Service
  verdrahtet den Dictionary-Store: isKnownWord + den Lowercase-Fallback für die unkapitalisierten
  Modell-Formen) und droppt jede Completion, die das Wörterbuch nicht besitzt, VOR dem Merge —
  eine unbekannte Completion ist das Modell, das Rauschen verstärkt, kein Wort vervollständigt.
  Die bekannten Kasus-Formen (türkischen/dritten/steckt/sinnlos) überleben und führen; der Müll
  stirbt (der dmm-Fall zeigt ohnehin die leere Tier-1-Liste — sauber leere Leiste statt Müll).
  Sprachunabhängig: das Gate fragt das Wörterbuch, keine Kasus-Tabelle. Die Nutzungs-Ecke
  ehrlich: Kolloquial-Apostroph-Formen („di'ne“) sind selten Dict-Wörter und fallen mit — sie
  werden manuell getippt, wenn gewollt. Tests: die Gate-Pins (die unbekannte Completion droppt
  vor dem Führungs-Slot, die bekannte führt und überlebt im tier3-Feld). Suite grün (2534
  Tests, 0 Fehler); kein C++-Change. Bump 1.5.30 → 1.5.31 (714 → 715). Die Geräterunde liest
  die tier3Refine llm=[...]-Zeilen: die Müll-Echos müssen weg, die Dict-bekannten Kasus-Formen
  führen.
Geräterunde 3 (709, History §671): die Hebel funktionieren MECHANISCH (Echo gefangen:
echoDropped=3 bei conf=0.33; sechs von acht Antworten am Seed gestoppt, null Rollout-Decodes)
— aber der Floor 0.10 fraß die gute Klasse: der desktop-verifizierte Kasus-Kontext liest
seedTop1=0.05, Wahrscheinlichkeit trennt gut-flach NICHT von willkürlich-flach. Fix
(1.5.26/710): Floor 0.10 → 0.03 (unter dem gemessenen guten Kopf; das Echo bei 0.33+ gehört
dem Filter) + der No-Word-Stall-Abbruch (kein Wortanfang in 4 Tokens = stopp; der konfidente
Whitespace-Run bei conf=0.65 drainierte 12 Tokens).
Modell-Evaluation daneben dokumentiert (Gemma
licence:gemma + gated → Plan-Regel-FAIL; EuroLLM-1.7B Apache-2.0 mit dem besten faktischen Deutsch;
Salamandra Apache-2.0 nur 2B/7B; die Flach-Kontext-Grenze gilt für alle kleinen Modelle).
Build + Suite grün (2522 Tests, 0 Fehler), 2026-12-12, Stand 1.5.25/709. Nach dem Release: die zurückgestellten Evaluierungen und der
Folgeplan `qwen3-fim-infill.md`. §6-Calls geklärt (2026-12-12); V1-only (Nutzer-Entscheid: zwei
Pläne). Lizenz-Verifikation abgeschlossen (§2, grün).**

Origin: Nutzer-Auftrag (2026-12-12, übergeben per `scratchpad/modell-uebertragen-handoff.md` aus dem
Vorgänger-Chat der D-641-Geräterunde): „Man braucht nicht unbedingt ein stärkeres Modell. Man braucht
zum einen das Foundation Model, nicht das Instruct Model … SmolLM ist hauptsächlich auf Englisch
trainiert … Besser ist offenbar Qwen 3. Außerdem muss man den KV-Cache im Speicher behalten und ihn
inkrementell pflegen." — mit dem Gemini-Konzept (`scratchpad/qwen3-gemini-konzept.md`) als
Ausgangsmaterial (V1 = Core ohne FIM, V2 = FIM-Add-on) und dem expliziten Auftrag: Lizenz prüfen,
Konzept gegen AdaptKey adjustieren, konkreten Integrationsplan zur Diskussion vorlegen. Die beiden
SmolLM-Modelle sollen ersatzlos gestrichen werden. Dieses Dokument ist die Adjustierung des
Gemini-Konzepts an AdaptKey — das Konzept selbst bleibt unangetastetes Quellenmaterial.

---

## 0. Kurzfassung

- **Lizenz: GRÜN.** Qwen3-0.6B-Base ist Apache-2.0 (offizielles HF-Repo, verifiziert 2026-12-12); die
  GGUF-Konversion von mradermacher ist Apache-2.0 und führt die base_model-Kette sauber durch.
  Gleiche Lizenzklasse wie das heutige SmolLM2; llama.cpp ist MIT. Für F-Droid ändert sich nichts
  Grundsätzliches — das Modell bleibt nutzer-heruntergeladen (Browser + SAF-Import, kein
  INTERNET-Permission-Touch), neu ist nur der NDK-Build im Rezept (M6).
- **FIM-Korrektur der Übergabe:** Qwen3-Base hat DOCH FIM-Tokens im Vokabular
  (`<|fim_prefix|>` 151659, `<|fim_middle|>` 151660, `<|fim_suffix|>` 151661, `<|fim_pad|>` 151662).
  Was undokumentiert ist, ist das FIM-TRAINING des Base-Checkpoints. V2 ist damit ein günstiges
  Experiment mit Geräte-Gate (der Folgeplan `qwen3-fim-infill.md`, Call 6), weder ein blindes
  Bauen noch ein vorschnelles Streichen.
- **Der Runtime-Wechsel ONNX/ORT → llama.cpp/GGUF ist begründet, nicht kosmetisch:** der Kernwert des
  Konzepts (inkrementeller KV-Cache über Tastenanschläge, LCP-Kürzung via `llama_kv_cache_seq_rm`,
  Parallel-Rollout via `llama_kv_cache_seq_cp`, Logit-Maskierung) sind llama.cpp-Primitive; ONNX
  Runtime bietet diese Cache-Chirurgie nicht. Heute re-preüllt JEDE Anfrage den ganzen Prompt — der
  persistente Cache ist der Latenz-Hebel (Ziel: warme Anfragen im zweistelligen ms-Bereich gegen
  die gemessenen ~1 s des 360M).
- **Die Naht bleibt:** ein `LlamaTier3Provider` implementiert das bestehende `Tier3Provider`-Interface
  (`prediction/Tier3Provider.kt`) — Orchestrator, Merge mit Agreement-Boost, Amber-Markierung
  (D-648), Parser (Roh-Fortsetzung, Befund-10-Form), Gates (C-06, Setting, Batteriesparmodus,
  Passwortfeld, Crash-Guard) bleiben unverändert modellagnostisch. Der Befund-11-Grundsatz (alles
  modellagnostisch außer der Modell-Datei) hält in die neue Runtime hinein.
- **Zwei echte Design-Lücken, die das Gemini-Konzept nicht sehen konnte:** (1) die Wortfamilien-
  Generierung (`predictFamily`) sitzt auf einem Instruktions-Prompt — Befund 10 hat gezeigt, dass
  selbst das Instruct-Modell Listenanweisungen ignoriert und ECHOt; ein BASE-Modell wird schlechter,
  nicht besser. Empfehlung: Familien-Generierung zurückstellen (gelernte Familien + Bigramm-Lernen
  bleiben). (2) Der Refine-Pfad läuft als Roh-Fortsetzung weiter (Befund 8: Vervollständigung-only);
  die Konzept-Logit-Maske (echte Präfix-Vervollständigung) ist eine optionale spätere Stufe.
- **Größenkorrektur:** Q4_K_M ist real **~378 MB** (396.704.960 Bytes, gebündelte Embeddings:
  `tie_word_embeddings=true`), nicht 430–470 MB wie im Konzept geschätzt.
- **SmolLM2-Entfernung erst NACHdem Qwen3 am Gerät läuft und abgenommen ist** (§5, M5) — und sie
  schließt das Aufräumen der bereits installierten Alt-Modelle ein (Nutzer-Anforderung, 2026-12-12:
  „Es wäre schlecht, wenn 280 MiB + 1,1 GiB still liegen bleiben würden, nachdem sie nicht mehr
  gebraucht werden"): die Alt-ONNX-Dateien (360M q4f16 ≈ 280 MiB, 1.7B q4f16 ≈ 1,1 GiB) werden
  automatisch entfernt — beim GGUF-Import (M4) und als Startup-Reconcile nach der Runtime-
  Umschaltung (M5). Grenze: nur AdaptKeys eigener Speicher (`filesDir/tier3-model`); Kopien im
  Download-Verzeichnis des Nutzers (der finding-11-Fallback) sind dessen eigene Dateien und bleiben
  unangetastet.
- **Released-Fakt (Nutzer, 2026-12-12):** das LLM hat in KEINEM releasten Stand je funktioniert
  (die Compile-Error-Kette der D-641-Befunde 1–8 lebte nur auf unveröffentlichten Geräteste-Ständen;
  die ganze Runde 1.5.5–1.5.17 ist unveröffentlicht). Folge: es gibt kein Brücken-Verhalten, keine
  Parallel-Lauf-Phase, keine Deprecation — das ONNX-Stack fliegt gnadenlos komplett, sobald Qwen3
  am Gerät läuft (M5). Und: das erste F-Droid-Release nach dieser Runde ist das ERSTE überhaupt
  mit einem funktionierenden Mini-LLM.
- **V1-only Scope (Calls, §6):** nur der 0.6B (ein Download-Button), Q4_K_M, eigene dünne JNI;
  Refine bleibt Roh-Fortsetzung; Familien-Generierung parkt (§3.8 — die Cloze-Idee des Nutzers ist
  geprüft und realistisch, Umsetzung als eigene Runde nach dem Release); FIM ausgegliedert nach
  `qwen3-fim-infill.md`; die 1.7B-/Quantisierungs-/Masken-Evaluationen laufen bewusst NACH dem
  F-Droid-Release.

## 1. Verifizierte Fakten (Stand 2026-12-12)

- **Was GGUF ist** (Nutzer-Frage vom 2026-12-12, hier für die Bücher beantwortet): das Single-File-
  Modellformat von llama.cpp — EINE binäre Datei, die alles trägt, was die Runtime braucht: die
  quantisierten Gewichte (z. B. 4-Bit statt 16-Bit — deshalb 378 MB statt ~1,2 GB), den Tokenizer
  (Vocab + Merges) und die Metadaten (Architektur, Kontextlänge, Quant-Typ). Der Name ist die
  Nachfolge-Form von GPT-Generated Unified Format. Konsequenz für AdaptKey: die neue Runtime lädt
  nur die eine `.gguf`-Datei, und die getrennten Tokenizer-Assets (`vocab.json`/`merges.txt`)
  sterben mit dem ONNX-Stack (M5).

- **Modell (offiziell):** `Qwen/Qwen3-0.6B-Base` — License **apache-2.0** (Modellkarte), Pre-Training
  36T Tokens über 119 Sprachen (dreifache Sprachabdeckung gegenüber Qwen2.5; Multilingual-These des
  Konzepts bestätigt, Deutsch deutlich stärker als SmolLM2s englischlastiges Training). Architektur:
  28 Layer, 8 KV-Heads, Head-Dim 128, hidden 1024, Vocab 151.936, `tie_word_embeddings=true`,
  Kontext 32.768 (wir kappen auf `n_ctx=512`), eos/bos `<|endoftext|>` (151643).
- **Kein offizielles Base-GGUF:** Qwen liefert GGUF nur für die Instruct-Varianten
  (`Qwen/Qwen3-0.6B-GGUF`, ebenfalls Apache-2.0) — für das Base-Modell ist eine Drittkonversion nötig.
- **Gewählte Konversion:** `mradermacher/Qwen3-0.6B-Base-GGUF` — **Apache-2.0** (cardData.license),
  `base_model: Qwen/Qwen3-0.6B-Base` dokumentiert, etablierter Quantisierer, Architektur-Metadatum
  `qwen3`. Dateien (exakt, mit LFS-sha256 je Datei im Repo): **Q4_K_M 396.704.960 Bytes ≈ 378 MB**
  (sha256 `1c728e4fe4abb28cde33b59cd66396e62b2ef755f53db44cdb54e9655b863782`), Q4_K_S ≈ 365 MB,
  IQ4_XS ≈ 352 MB (imatrix), Q5_K_M ≈ 424 MB, Q8_0 ≈ 610 MB, f16 ≈ 1,12 GB. **Kein Q4_0** in diesem
  Repo (Konzept-Alternative entfällt dort; Q4_K_M ist die Empfehlung — Standard-Güte, größte
  Community-Basis).
- **Qualitätsstufe:** `mradermacher/Qwen3-1.7B-Base-GGUF` existiert, ebenfalls Apache-2.0
  (Q4_K_M-Erwartung ~1,1 GB; exakte Dateiliste wird in M4 verifiziert).
- **Tokenizer:** Qwen2Tokenizer (byte-level BPE, Ġ-Wortanfangs-Marker) — die Ġ-Annahmen des Konzepts
  halten. Das GGUF trägt den Tokenizer selbst (deshalb sterben `vocab.json`/`merges.txt` aus den
  Assets mit, M5).
- **FIM-Tokens im Base-Vokabular (Korrektur der Übergabe):** `<|fim_prefix|>` 151659,
  `<|fim_middle|>` 151660, `<|fim_suffix|>` 151661, `<|fim_pad|>` 151662 — in
  `tokenizer_config.json` des offiziellen Base-Repos (added_tokens, `special:false`). Dokumentiertes
  FIM-Training des Base-Checkpoints: NICHT (Qwen dokumentiert FIM für die Coder-Linie). Folge: das
  Geräte-Gate öffnet den Folgeplan `qwen3-fim-infill.md` (siehe §3.6).
- **GGUF-Metadaten-Note:** die mradermacher-Konversion trägt `eos_token = <|im_end|>` (Konversions-
  Artefakt des Chat-Templates; der Base-eos ist `<|endoftext|>`). Die Engine behandelt beide als
  EOG und stoppt ohnehin über ihre eigenen Kriterien (Wortgrenze, Budget, Early-Stop) — Details
  pinned M2.
- **llama.cpp:** MIT, Release v1.1.1 (2026-12-04), nightly b12977; das offizielle Android-Beispiel
  `examples/llama.android` (Kotlin + JNI, gepflegt) dient als Template, nicht als Abhängigkeit.
- **RAM-Ehrlichkeit:** 0.6B Q4_K_M ≈ 378 MB Datei (mmap) + KV-Cache @512 f16 ≈ 56 MB
  (28×2×8×128×2×512 Bytes) + Compute-Buffer → **~450–500 MB resident (Peak)**. Der 1.7B landet bei
  ~1,2 GB resident — auf 4-GB-Geräten eng; der Modell-Screen trägt den Hinweis (M4).

## 2. Lizenz-Fazit

Apache-2.0 durchschlagen Modell → Konversion → App-Nutzung lückenlos; gleiche Klasse wie das
heutige SmolLM2 (ebenfalls Apache-2.0, siehe AdaptKey-Progress.md > Release Channels, dort auch der
F-Droid-Grundsatz „jede Runtime-Abhängigkeit Apache-2.0/MIT, jedes gebündelte Asset freie Lizenz").
llama.cpp (MIT) wird als QUELLE gebaut (gepinnter Stand, M1) — keine vorkompilierte .so/AAR, also
kein F-Droid-Reproduzierbarkeits-Problem. Das Modell selbst wird nicht gebündelt (nutzer-herunter-
geladen wie heute), `CREDITS.md` bekommt sein Addendum in M4. **Kein `NonFreeAssets`-Anlass, keine
Lizenz-Offene-Frage mehr.**

## 3. Das Gemini-Konzept gegen AdaptKey — Übernahmen, Anpassungen, Korrekturen

Das Konzept ist in V1 (Core) substantiell richtig, aber es schreibt gegen eine generische Tastatur.
Gegenüber AdaptKey gilt:

### 3.1 Kontextquelle — AdaptKeys Satz-Feld statt `getTextBeforeCursor(300)`

Das Konzept liest roh 300 Zeichen und schneidet am Satzende. AdaptKey hat genau diese Mechanik
schon: der M1-Next-Word-Pfad baut `Tier3NextWordRequest(sentence, previousWord)` mit dem
256-Zeichen-Fenster und satzaligniertem Schnitt
(`prediction/Tier3NextWordPrompt.kt`, `sentenceAlignedWindow()`), inklusive D-651-Mechanik
(Commit-Delimiter-Leerzeichen; Komma bricht die Kette nie, ein Satzpunkt schon).
**syncContext bekommt genau dieses Satz-Feld** — kein zweites Kontext-Lesen im Service. Die
Konzept-Kappung auf 32–48 Tokens ab dem letzten Satzzeichen wandert als TOKEN-Kappung in die
JNI-Schicht (nach dem Tokenisieren), das Char-Fenster (256) bleibt die Service-Quelle.

### 3.2 Cursor-/Reclaim-Integration — die 180 ms in `onUpdateSelection`

AdaptKeys `onUpdateSelection` (`AdaptKeyService.kt:2729`) kennt Reclaim, Caret-Neu-Ableitung und
Composing-Grundwahrheit (D-139-Folge: Ground-Truth-Verification). Der Konzept-Debounce (180 ms)
landet dort als verzögerter Re-Sync-Auftrag. Die LCP-Invalidierung vergleicht IMMER gegen den
echten Editor-Text (InputConnection-Lesung — `reclaimSurroundingWord` liest ohnehin über die
InputConnection, 256-Zeichen-Fenster), nie gegen AdaptKeys internen Spiegel: Reclaim, Delete-Swipes
und externe Caret-Sprünge kürzen den Cache damit korrekt. Das Composing ist nicht Teil des
LLM-Kontexts — die Wortgrenzen-Disziplin des Konzepts passt exakt zur bestehenden Trennung.

### 3.3 Prefix-Completion vs. Tier-1-Refine — Call 4: V1 bleibt roh, die Maske nach dem Release

Das Konzept vervollständigt angefangene Wörter per Logit-Maske über einen Vokabular-Trie
(151.936 Einträge). AdaptKey hat eine vollständige, bewährte Tier-1-Completion-Engine, und der
Befund-8-Vertrag („Refine ist Vervollständigung-only") ist frisch gerätebestätigt. Übergangsform:
der Refine läuft über die Roh-Fortsetzung weiter (gleiche Parser, gleiche Chips, amber wenn
LLM-only) — die Logit-Maske ist eine optionale spätere Stufe (Kandidaten: JNI-seitiger Trie beim
Modell-Load). Nutzer-Call (Nr. 4, 2026-12-12): V1 fährt mit der Roh-Fortsetzung, die Maske rückt
bewusst hinter das F-Droid-Release — keine Doppelarbeit; sie steht in der Nach-Release-Liste (§5).

### 3.4 KV-Cache über Wortenden hinaus — der große Hebel, jetzt konkret

Heute re-preüllt JEDER Next-Word-Prompt (und jeder Refine) den ganzen Prompt-Fenster — das ist der
Hauptanteil der gemessenen ~1 s. Mit persistenter Sequenz wird ein Tastenanschlag zum Append von
1–2 Tokens; der LCP-Vergleich (neue Target-Tokens gegen `cached_tokens`, Kürzung via
`llama_kv_cache_seq_rm`, Append via Batch-Decode) macht den Rest. Parallel-Rollout für mehrteilige
Wortkandidaten auf `seq_id=1` via `llama_kv_cache_seq_cp` (Kontext-Konstruktion mit
`n_seq_max >= 2`), inkl. Aufräumen (`seq_rm` auf 1) — genau die Konzept-Mechanik, übernommen.
RAM-Snapshots (`llama_state_seq_save_file`) sind bewusst NICHT Teil der ersten Stufe (der LCP-Weg
reicht; Snapshots bleiben als spätere Optimierung notiert).

### 3.5 Amber/Agreement/Merge bleibt modellagnostisch — die Naht

`LlamaTier3Provider` implementiert `Tier3Provider` (`prediction/Tier3Provider.kt`: `isAvailable`,
`predict`, `predictFamily`, `predictNextWord`) und ersetzt `OnnxTier3Provider` an derselben
Stelle (`loadTier3ProviderAsync`, `AdaptKeyService.kt:1214`). `SuggestionMerger` (Agreement-Boost),
`Tier3OriginMarking` (Amber, D-648), `applyTier3Outcome`/`applyTier3NextWordOutcome`, die Gates
(C-06 ≠ DISABLED, Setting, Batteriesparmodus, Passwortfeld D-650, Crash-Guard) und die
Diagnose-Zeilen (`ms=`/`raw=`) bleiben unberührt. Die Roh-Fortsetzungs-Parser
(`Tier3ResponseParser`, `Tier3NextWordResponseParser`) bekommen dieselbe Roh-Text-Antwort wie heute
— sie sind bereits modellagnostisch (Befund 11).

### 3.6 FIM (V2) — korrigiert: Experiment-Gate statt Streichen

Die Übergabe-Prämisse „Qwen3-Base hat KEINE FIM-Tokens" ist falsch (§1: die Tokens existieren).
Offen ist allein, ob der Base-Checkpoint FIM-nützlich fortsetzt. V2 bleibt strikt hinter V1
(gleiche Trigger-Disziplin wie im Konzept: Suffix existiert, Cursor-Pause ≥250 ms, separater
Cache-Modus), wird aber als Geräteprobe des Folgeplans `qwen3-fim-infill.md` entschieden: ein
Debug-Prompt
(`<|fim_prefix|>…<|fim_suffix|>…<|fim_middle|>`) gegen das geladene Modell — brauchbare
Einfügungen → V2-Plan-Addendum; Unsinn → V2 ad acta mit dokumentiertem Befund. Kosten der Probe:
ein Log-Ausdruck, null Produktionscode.

### 3.7 Battery/Thermal — übernommen mit AdaptKey-Gates

`n_threads=4`, keine Wake-Locks, Worker-Threads parken zwischen Anfragen; mmap statt Voll-Lesen.
Die bestehenden Gates bleiben: Batteriesparmodus-Pause, Passwortfeld-D-650, C-06, Crash-Guard
(`Tier3RuntimeState` — bewusst zu erhalten, M5). Netto-Bilanz vs. heute: der persistente Cache
ENTFÄLLT die Per-Anfrage-Voll-Prefills — trotz größeren Modells weniger Rechenarbeit je Anfrage.

### 3.8 Wortfamilien unter einem BASE-Modell — die Cloze-Idee des Nutzers (geprüft: realistisch, mit Randbedingungen)

`predictFamily` sitzt heute auf dem Instruktions-Prompt-Muster (`Tier3FamilyPrompt`). Befund 10
bewies am 360M-INSTRUCT, dass Listenanweisungen ignoriert und der Kontext ECHOt wird — ein
BASE-Modell folgt ihnen schon gar nicht. Der Nutzer (2026-12-12) brachte den richtigen
Alternativansatz ein: keine Anweisung („Gib mir die Wortfamilie zu foo"), sondern PRO
Familienmitglied ein Satzgerüst zum Vervollständigen, das das Wort im entsprechenden Casus
unmissverständlich erzeugt — klassische Cloze-Elicitation mit einem Roh-Fortsetzer, exakt die
Aufgabe, die ein BASE-Modell nativ kann (Befund 10s „Tors." war kasus-perfekt).

**Prüfung: realistisch, mit drei Randbedingungen.**

1. **POS-spezifische Gerüste.** Adjektive sind der stärkste Fall: die Endung ist reine
   Next-Token-Grammatik über die Determiner-Maschine („ein __ Hund" → großer, „der __ Hund" →
   große, „einen __ Hund" → großen, „mit einem __ Hund" → großen, „die __ Hunde" → großen).
   Nomen brauchen Gerüste nur für die tatsächlich DISTINKTEN Formen (Genitiv -s/-es über das
   Besitz-Gerüst nach „des"; Dativ-Plural -n nach „den/die … ___"; Nominativ/Akkusativ Singular
   sind formgleich mit dem Stem — dort ist das Gerüst der Stem selbst, kein Decode nötig).
   Verben sind der schwächste Fall (der Stamm muss in den Kontext: „Ich laufe. Wir ___" →
   Verbformen); Verb-Paradigmen bewusst klein halten oder zunächst auslassen.
2. **Stem-Validierung mit Verwerfen.** Jede Antwort muss mit dem erwarteten Stamm beginnen
   (fuzzy, case-aware), sonst wird die Form verworfen — sparse Familien sind akzeptabel, falsche
   nicht. Seltenen Wörtern/Pluralformen kann das Modell einfach keine plausible Form entlocken:
   dann bleibt die Familie eben klein.
3. **Kosten.** N Mini-Decodes je 1–3 Tokens, je Form ein kurzer Prefill (~10–20 Tokens) mit
   eigenem Kontext — warm im zweistelligen ms-Bereich je Form; der LCP-Cache hilft hier kaum
   (verschiedene Gerüste), muss aber auch nicht.

**V1-Entscheid (Calls 5+6, finalisiert 2026-12-12):** die Cloze-Umsetzung läuft als eigene Runde
nach dem F-Droid-Release. Der Nutzer hat die Platzierung an ein Kriterium gebunden: sie gehört
nur dann in V1, wenn ihr Fehlen nach einem Release nicht mehr sauber als fehlend erkennbar wäre.
Prüfung: sauber fehlend, denn die Familien-Generierung ist reines Hintergrund-Lernen ohne eigene
sichtbare Oberfläche — das Feature-Katalog-Einträge keine LLM-Familien versprechen (geprüft: kein
d89-Eintrag zu LLM/KI/Familien) — und der einzige textliche Verweis (`c06_model_details`,
„Mini-LLM im Detail") in V1 angepasst wird: er schreibt heute dem LLM die Stammform-/POS-/-
Beugungs-Ableitung zu; mit `predictFamily` = EMPTY tut das nur noch die Listen-Heuristik, und der
Satz muss das in V1 ehrlich sagen (32 Locales, M4). Damit ist das Fehlen unsichtbar-sauber, und
die Nutzer-Einschätzung trägt („die Wortfamilien werden derzeit ohnehin noch gar nicht produktiv
genutzt"). Bis dahin gilt in V1: `predictFamily` → EMPTY (der Family-Reprocess-Kanal verläuft
inert), während das Familien-LERNEN aus angenommenen Chips und echten Fortsetzungen — Ernten
statt Anweisen, kein Instruktions-Pfad — und `LearnedLemmaLinking` unverändert weiterarbeiten
(inkl. Backup-Export der gelernten Lemma-Links). Frame-Templates je POS/Genus, Validierung und
Caching sind Inhalte der eigenen Nachfolge-Runde.

## 4. Runtime-Wechsel — warum er sich lohnt (und kostet)

- **Lohnt:** warme Next-Word-Anfragen fallen von ~1 s (vollständiger ONNX-Prefill je Anfrage) auf
  Append-Kosten (1–2 Token-Decode, zweistellige ms) plus kurze Rollouts; Deutsch/Multilingual
  substanzell stärker; BASE-Modell macht Roh-Fortsetzung zur nativen Aufgabe (deckungsgleich mit
  Befund 10); Q4_K_M bei 378 MB ist handhabbar; Kaltstart (Modell-Load) ~1–3 s, danach dauerhaft
  warm im Prozess.
- **Kostet:** neuer Native-Build (CMake/NDK) in Gradle — kein `externalNativeBuild` existiert heute;
  llama.cpp-Stand muss gepinnt und vom F-Droid-Rezept reproduzierbar gebaut werden (M6); die
  GGUF-Konversion ist Drittleistung (mradermacher) mit eigener Risikobetrachtung (Repo-Verschieben/
  Löschen → URL-Wechsel wie heute bei SmolLM2 auch); plus/minus 16-KB-Page-Alignment für
  Android-15+-Geräte (Linker-Flag, Standard ab NDK r27).

## 5. Der konkrete Integrationsplan (je Meilenstein eigener Bump)

### M1 — llama.cpp einbinden (Native-Grundlage, kein Verhaltenswechsel)

- llama.cpp als GESCHENKTE QUELLE (vendored Snapshot, Stand gepinnt — Ziel: aktuelles Release v1.1.1
  oder nächstes stabiles), kein Git-Submodule (F-Droid klont das Repo allein), kein Binary.
- Eigene, schlanke JNI-Schicht (nur die Primitive, bewusst KEIN generisches Llama-API):
  `loadModel(path, nCtx, nThreads)`, `close()`, `syncContext(tokens)` (tokenisieren + LCP +
  `seq_rm` + Batch-Decode), `predictNextWords(prefix, topK)` (Logits + Rollout auf seq_id=1),
  `getVocabDebug()`. Template: `examples/llama.android` des llama.cpp-Repos (Kotlin/JNI-Muster),
  aber eigene Dateien im Projekt (`app/src/main/cpp/`).
- Gradle: `externalNativeBuild` CMake in `app/build.gradle.kts`, `ndkVersion` gepinnt,
  `abiFilters` bleibt `arm64-v8a, armeabi-v7a` (Zeile :468), 16-KB-Page-Linker-Flags,
  `ANDROID_STL=c++_shared`-Entscheidung im Chip.
- Kontext-Parameter: `n_ctx=512`, `n_batch=128`, `flash_attn=true`, `n_seq_max=2` (Rollout-Sequenz),
  `embeddings=false`.
- Tests: JVM-Tests für die Kotlin-Wrapper-Verträge (Fake-JNI), Build grün je Variante; Gerät:
  Modell lädt, Diagnose-Zeile mit geladenem Stand.

### M2 — LlamaTier3Provider an der bestehenden Naht

- `LlamaNwpEngine` (Kotlin-Wrapper, eigener Single-Thread-Executor — das Konzept-Prinzip; getrennt
  vom bestehenden `tier3Executor` nur wenn die Messung es verlangt, sonst derselbe).
- `LlamaTier3Provider implements Tier3Provider`: `predictNextWord` (Roh-Fortsetzung, bestehender
  `Tier3NextWordResponseParser`), `predict` (Refine, completion-only, bestehender
  `Tier3ResponseParser`), `predictFamily` → EMPTY solange §3.8-Empfehlung gilt.
- KV-Cache-Sync: je Anfrage `syncContext` mit den Tokens aus `Tier3NextWordRequest.sentence`
  (tokenisiert in der JNI-Schicht, 32–48-Token-Kappung ab letztem Satzzeichen, §3.1); LCP-Kürzung;
  Rollout auf `seq_id=1`; EOG-Behandlung `<|endoftext|>` + `<|im_end|>`.
- Merge/Amber/Orchestrator/Gates/Diagnose: unberührt (§3.5).
- Tests: Provider-Verträge (Fake-JNI-Signonatur), Orchestrator-/Merger-Pins bleiben grün,
  Parser-Tests unverändert grün; Gerät: `ms=`/`raw=`-Zeilen messen — der Mehrwert-Beweis.

### M3 — Cursor-/Reclaim-Invalidierung

- `onUpdateSelection`-Hook: Caret-Bewegung ohne eigenen Commit → 180-ms-Debounce-Re-Sync gegen das
  frische InputConnection-Fenster; Reclaim/Delete-Swipes kürzen via LCP (echter Editor-Text, §3.2);
  veraltete Ergebnisse fallen via `GenerationGate`-Frische-Check (existiert).
- Tests: Service-Level-Robo-Tests für die Sync-Aufträge (Debounce-Koaleszenz, Caret-Sprung,
  Reclaim-Schnitt), JNI-LCP-Pins im Fake.

### M4 — Modell-Screen, Download, Migration

- `MODEL_URL` (`settings/Tier3ModelActivity.kt:184-185`) → die mradermacher-Q4_K_M-URL des 0.6B
  (378 MB, sha256 gepinnt); **nur EIN Download-Button** (Call 1: die 1.7B-Stufe wird erst nach dem
  F-Droid-Release evaluiert — der zweite Button aus der Befund-11-Runde entfällt wieder, und
  `MODEL_URL_LARGE` :193-194 stirbt spätestens in M5); Browser-Download + SAF-Import bleiben
  (kein INTERNET-Permission-Touch).
- `prediction/Tier3ModelFiles.kt`: `MODEL_FILE = "model.gguf"`, Import-Prüfung auf GGUF-Magic
  (statt ONNX-Kennung), Größen-Sanity gegen die gepinnte Erwartung; RAM-Hinweis (0.6B ~0,5 GB,
  1.7B ~1,2 GB resident) auf dem Modell-Screen.
- **Aufräumen beim Import (Nutzer-Anforderung):** der erfolgreiche GGUF-Import löscht die Alt-
  ONNX-Datei im Slot-Verzeichnis (`model.onnx`) automatisch und sofort — der Single-Slot trägt nur
  eine Datei, und nach dem Namenswechsel würde die Alt-Datei (≈280 MiB bzw. ≈1,1 GiB) sonst still
  liegen bleiben. Reuse der bestehenden Entfernungs-Mechanik (`Tier3ModelInstaller.clear` +
  Tier3RuntimeState-Reconcile), erweitert um „Import einer neuen Form räumt die alte Form weg“;
  die Diagnose-Zeile des Imports meldet den freigegebenen Speicher.
- Migration Bestandsinstallationen: Hinweis-Zeile (32 Locales) — „GGUF laden (~378 MB); das alte
  Modell wird beim Import automatisch entfernt und der Speicher freigegeben“; der Import ersetzt
  weiterhin im Single-Slot, Re-Import cleart die Generierungs-Historie (Crash-Guard-Recycle-Pfad,
  existiert).
- **Text-Ehrlichkeit (32 Locales, in derselben Strings-Runde):** (a) die Größen-Hinweise
  `c06_model_intro` und `onboarding_model_body` sagen heute „~273 MB“ — V1 lädt das Q4_K_M-GGUF
  mit ~378 MB, die Zahl muss nachziehen; (b) `c06_model_details` schreibt dem Mini-LLM die
  Stammform-/POS-/Beugungs-Ableitung gelernter Wörter zu — mit `predictFamily` = EMPTY (§3.8)
  leistet das in V1 nur die Listen-Heuristik, der Satz wird entsprechend ehrlich formuliert (das
  ist die Bedingung dafür, dass das Fehlen der Familien-Cloze-Runde nach dem Release sauber
  fehlend bleibt).
- `CREDITS.md` + AdaptKey-Progress.md > Release Channels: Qwen3/llama.cpp-Lizenznotizen.

Die FIM-Geräteprobe ist mit den Calls (Nr. 6) aus dieser V1-Runde ausgegliedert — sie lebt als
Eröffnungs-Gate des Folgeplans `qwen3-fim-infill.md` und wird erst nach dem ersten Qwen3-F-Droid-
Release angefasst. V1 endet hier bewusst ohne FIM.

### M5 — SmolLM2/ONNX-Entfernung (gnadenlos, sobald Qwen3 am Gerät abgenommen ist)

- **Warum gnadenlos möglich ist (Nutzer-Fakt, 2026-12-12):** das LLM hat in KEINEM releasten Stand
  je funktioniert — die Befund-Kette 1–8 der D-641-Runde lebte ausschließlich auf unveröffent-
  lichen Geräteste-Ständen, und die ganze Runde (1.5.5–1.5.17) ist unveröffentlicht. Es gibt also
  kein Brücken-Verhalten zu wahren: keine Parallel-Lauf-Phase, keine Deprecation, keine Fallbacks —
  ALT fliegt komplett, sobald NEU am Gerät läuft. Die Befund-2-Keep-Regel stirbt mit der Pipeline.
- Löschen: `prediction/onnx/OnnxCausalLmSession.kt`, `OnnxTier3Provider.kt`, `BpeTokenizer.kt`,
  `Tier3TokenizerLoader.kt`, `Tier3TokenizerParser.kt`, `VocabJson.kt`, `ByteLevel.kt`,
  `Fp16.kt` + deren Tests (`OnnxCausalLmSessionTest`, `BpeTokenizerTest`, `BpeTokenizerParityTest`,
  `Tier3TokenizerLoaderRoboTest`, `Tier3TokenizerParserTest`), die Assets
  `app/src/main/assets/tier3/vocab.json` + `merges.txt`, und die ORT-Abhängigkeit
  (`app/build.gradle.kts:556`, Katalog `gradle/libs.versions.toml:12/:25`) — NACH der Prüfung, dass
  Tier-3 der einzige ORT-Nutzer ist (verifizieren per Import-Grep vor dem Löschen).
- Erhalten (format-agnostische Infrastruktur, bewusst nicht anfassen):
  `Tier3ModelInstaller`, `Tier3ModelStorage`, `Tier3RuntimeState` + deren Tests (Paketzugehörigkeit
  `prediction/onnx/` wird optional kosmetisch umbenannt, kein Sachzwang).
- **Startup-Reconcile für Restbestände (Nutzer-Anforderung, Abschluss des Aufräumens):** der Nutzer,
  der NIE neu importiert hat, trägt sein Alt-ONNX weiter mit sich — nach der ORT-Entfernung ist die
  Datei durch nichts mehr ladbar. Der erste Start nach dieser Umschaltung löscht jedes Alt-ONNX im
  Slot-Verzeichnis (`*.onnx`-Prüfung per Magic, nicht nur Dateiname), räumt den „installiert“-Zustand
  über den bestehenden Entfernungs-Reconcile weg (inkl. Tier3RuntimeState-Clear) und der Modell-
  Screen liest ehrlich „nicht eingerichtet“. Damit liegen die ~280 MiB / ~1,1 GiB spätestens hier
  nicht mehr herum — auch ohne dass der Nutzer aktiv wird.
- Effekt: APK schlanker (ORT-~20 MB-Klasse), ein Manifest less risk (Befund-2-Keep-Regel-Klasse
  entfällt mit der Pipeline).

### M6 — F-Droid-Rezept-Anpassung (Begleiter von M1/M5)

- fdroiddata-Metadaten: NDK-Vermerk (der Bot-Build zieht den Native-Build automatisch mit dem
  Gradle-Build); RECIPE-Ablauf (`doc/recipes/fdroid-release.md`) bleibt unverändert (frischer Clone,
  `assembleRelease`), nur die NDK-Version muss im Repo gepinnt sein.
- Kontroll-Verifikation je Release: Zip-Einträge ohne vcs-/dependency-Blöcke (D-481) — gilt für die
  native .so genauso.

### Bewusst NACH dem ersten Qwen3-F-Droid-Release zurückgestellt (keine Meilensteine hier)

- **1.7B-Qualitätsstufe** (Call 1): zweite Download-Stufe evaluieren, dann entscheiden.
- **Quantisierungs-Evaluation** (Call 2): Q4_K_M vs. Q4_K_S/IQ4_XS am Gerät vergleichen.
- **Logit-Masken-Refine** (Call 4): die Konzept-Mechanik für echte Präfix-Vervollständigung
  (Vokabular-Trie JNI-seitig beim Modell-Load) — nur wenn die Roh-Fortsetzung sichtbar Lücken
  lässt.
- **Wortfamilien-Cloze-Runde** (Call 5 + §3.8): POS-Gerüste, Stem-Validierung, Caching als eigene
  Runde — vom Nutzer bestätigt (2026-12-12): sauber fehlend/unsichtbar nach dem Release (nur der
  `c06_model_details`-Text wird in V1 M4 ehrlich umformuliert), die Familien sind derzeit nicht
  produktiv im Nutzungsfeld.
- **FIM**: eigener Plan `qwen3-fim-infill.md` (Eröffnungs-Gate: die Geräteprobe).

## 6. Entschiedene Calls (Nutzer, 2026-12-12)

1. **Modellstufen: nur der 0.6B** — ein Download-Button; die 1.7B-Qualitätsstufe wird nach dem
   F-Droid-Release evaluiert.
2. **Quantisierung: Q4_K_M** (Empfehlung übernommen); die Evaluation anderer Quants ebenfalls nach
   dem Release.
3. **JNI-Anbindung: in meiner Hand** („das, was für dich einfacher ist, es sei denn, das hat harte
   Nachteile") — Entscheidung: die EIGENE dünne JNI-Schicht über dem gepinnten Quellenstand (M1).
   Eine Wrapper-Library brächte Abhängigkeits- und F-Droid-Reproduzierbarkeits-Risiken ohne echte
   Erleichterung — keine harten Nachteile auf der eigenen-Schicht-Seite, also ist das hiermit
   entschieden.
4. **Refine-Form: Roh-Fortsetzung für V1**; die Konzept-Logit-Maske (echte Präfix-Vervoll-
   ständigung inkl. Endung) nach dem F-Droid-Release — keine Doppelarbeit.
5. **Wortfamilien: die Cloze-Idee geprüft, für realistisch befunden** (§3.8, mit den drei
   Randbedingungen); die eigene Umsetzungs-Runde läuft nach dem F-Droid-Release; V1 fährt mit
   `predictFamily` = EMPTY und weiterlernenden Familien aus echten Chips. Finalisierung (2026-12-12,
   zweite Nutzer-Rückmeldung): die Platzierung nach dem Release ist mit dem Nutzer-Kriterium
   abgeglichen — das Fehlen ist sauber fehlend (reines Hintergrund-Lernen, kein UI-Versprechen;
   die eine textliche Ausnahme `c06_model_details` wird in V1 M4 ehrlich umformuliert), die
   Wortfamilien sind derzeit ohnehin nicht produktiv im Nutzungsfeld, also V2-Phase ohne
   V1-Pflicht.
6. **Zwei Pläne (Nutzer-Entscheid):** dieser Plan = V1 sauber zu Ende, dann das F-Droid-Release
   (bewusst ohne FIM); danach „entspannt" FIM im Folgeplan `qwen3-fim-infill.md`.
7. **Modellgröße: ok** („Das Modell ist so groß wie es eben ist").
8. **Migrationstext: ok.**

Dazu zwei Nutzer-Fakten, die den Plan schärfen: das LLM hat in KEINEM releasten Stand je
funktioniert (Compile-Error-Kette der Befunde 1–8; die ganze D-641-Runde ist unveröffentlicht) —
folglich gnadenloses Aufräumen ohne Brücken-Bedarf (M5), und das erste Release nach V1 ist das
erste mit funktionierendem Mini-LLM. Und das F-Droid-Release selbst soll „bald" nach V1 kommen.

## 7. Docs, Nummern, Commits, Version

- **D-652** (Topics-Zeile gebucht) + **D-653** (der ausgegliederte FIM-Folgeplan) — History §659
  (Verifikations-/Diskussionsrunde) und §660 (Calls-/Umstellungsround) dokumentieren die Runde.
- Je Meilenstein: eigener Abschluss-Bump (nächste Zahl nach 1.5.17/701) als eigener Commit nach
  grünem Build (rules/version-bump.md), History § + Progress-Addendum.
- Nach V1-Abschluss fährt der Nutzer das F-Droid-Release (Rezept `doc/recipes/fdroid-release.md`,
  Pushen/Taggen dort ausdrücklich Teil des Prozesses).
- Der Plan wandert per `git mv` nach done/, sobald die Runde abgenommen ist (README-Lifecycle,
  Status-Header anpasst).
- Push fährt immer der Nutzer selbst.
