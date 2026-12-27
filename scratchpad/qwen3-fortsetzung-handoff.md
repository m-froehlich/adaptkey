# Übergabe: Qwen3-Modellübertragung — Gerätebefunde 1–3 bearbeitet (3 = Echo: diagnostiziert + Filter/Gate gebaut, 1.5.25/709)

**Für den frischen Chat:** Lies zuerst diese Datei, dann `doc/plan/qwen3-model-transfer.md` (Status:
V1-CODE KOMPLETT + Gerätebefunde 1–2) und die History §659–§669. Diese Datei ist der Anker für den
offenen Befund 3 (Echo) und die Modell-Evaluation. Workspace: `D:\workspace-ai\adapt-key`. Alles
lokal committet — **der Nutzer pusht immer selber**.

## 1. Erreichter Stand (Version 1.5.24 / versionCode 708, auf dem Gerät installiert)

- **M1–M6 komplett** (Qwen3-0.6B-Base GGUF über llama.cpp v1.1.1, vendored als Quelle unter
  `app/src/main/cpp/llama.cpp/`, eigene dünne JNI-Schicht `app/src/main/cpp/adaptkey-llm.cpp`,
  `LlamaNwpEngine`-Wrapper, `LlamaTier3Provider` an der unveränderten `Tier3Provider`-Naht,
  persistenter KV-Cache mit LCP-Kürzung, Caret-Prime, Modell-Screen auf GGUF, ONNX-Stack komplett
  entfernt, F-Droid-Rezept-Vermerk). ONNX-Reste: keine (APK 16 MB, nur `libadaptkey_llm.so`).
- **Gerätebefund 1** (History §668): Latenz 7–19 s → Rollout-Budget 64→12 Tokens, Prime nur die
  Wortende-Form, flash_attn AUTO. Ergebnis: Chips < 1 s sichtbar.
- **Gerätebefund 2** (History §669): QUALITÄT — der Nutzer trug Gemini's Hinweis zu, desktop-
  verifiziert und universal bestätigt: **die Ġ-Wortgrenzen-Dynamik**. GPT-2-BPE-Tokenizer
  (Qwen3/EuroLLM/SmolLM2/Salamandra) tragen die Wortgrenzen-Verteilung auf den
  Leerzeichen-vorangestellten (Ġ-)Stücken; ein Kontext MIT abschließendem Leerzeichen konsumiert
  die Wortgrenze als eigenes Token und kollabiert in Web-Text. Desktop-Beleg (llama-server
  `/completion` = exakt der JNI-Pfad, die Telefon-Datei Q4_K_M): MIT Space → „10x10 Zoll Quadrats…"
  (der Telefon-Müll exakt reproduziert); OHNE Space → „ Reißverschlusses ist ein Zeichen für eine
  gute Qualität" — **kasus-perfekter Genitiv aus derselben Datei**. Fix: der Provider trimmt das
  finale Leerzeichen vor dem Sync (`LlamaTier3Provider.predictNextWord`), der Prime dieselbe Form
  (`AdaptKeyService.primeTier3Cache`), kein JNI-Eingriff. Ergebnis des Nutzers: **gemischt** —
  teils sehr promising, teils Echo (siehe Befund 3).
- Suite: 2508 Tests, 0 Fehler. Commits bis ce24bd06 (lokal; Push fährt der Nutzer).

## 2. OFFEN — Gerätebefund 3: das Echo

**ERLEDIGT (Folge-Chat, 2026-12-12):** Befund 3 = **Modell-Wiederholung**, kein Doppel-Feed —
die raw=-Zeilen zeigen Selbstwiederholung INNERHALB einzelner Fortsetzungen („ Wir treffen uns
am Wir treffen uns am Wir“), alle sechs Echo-Antworten ritten auf dem Mehrzeilen-Notiz-Kontext
(ctxChars 111–134) während alle fünf guten auf Einzelsatz-Kontexten kamen (43–69), und die
Prime/Dispatch-Sync-Parität (dieselben Builder + Trim) macht die Doppelfütterung per LCP zur
Konstruktions-No-op. Beide Hebel sind gebaut und kamen als **1.5.25/709**: der Echo-Filter im
Parser (Wörter des exakt gefütterten satzalignierten Fensters sind das Echo, nie die Prediction;
`echoDropped` reist mit der Antwort) und das Konfidenz-Gate im JNI (Top-1-Softmax an
Wortanfang-Entscheidungen; das Seed-Reading reist als `conf=` in die Diagnosezeilen, nativ loggt
`seedTop1=`/`gate=` je Rollout).

**Geräterunde 3 (709) — Ergebnis + Nachjustage als 1.5.26/710:** die Hebel funktionieren
mechanisch (Echo gefangen: `conf=0.33 echoDropped=3`; sechs von acht Antworten am Seed gestoppt
mit NULL Decodes), **aber der Floor 0.10 fraß die gute Klasse**: der desktop-verifizierte
Kasus-Kontext („Der Anstrich eines grünen“ → „ Reißverschlusses…“) liest `seedTop1=0.05` —
Wahrscheinlichkeit trennt gut-flach NICHT von willkürlich-flach; das Echo sitzt bei 0.33+
(dem Filter gehörend), der konfidente Whitespace-Run bei 0.65 (12 Tokens ohne einen
Wortanfang). Fix: Floor **0.10 → 0.03** + `NO_WORD_TOKEN_BUDGET=4` (Stall-Abbruch) +
`stall=` in der nativen Zeile.

**Geräterunde 4 (710) — Ergebnis + die letzten beiden Hebel als 1.5.27/711:** die flach-guten
Köpfe kamen zurück („ Kreises ist 10 cm² groß…“ nach „eines grünen“, amberInBar=3 — kasus-
perfekt), der Stall-Abbruch schnitt den Markdown-Run auf 4 Tokens; aber das Modell wiederholte
seinen EIGENEN Wortlauf („ Wir haben uns für Wir haben uns für Wir“ → die Chips „haben/für“
kamen als kasus-falsch durch), und das Nutzer-Drucker-Beispiel pinnte: das Next-Word-Echo nach
„Das Kabel des“ + der verpasste „Druc“→„Druckers“-Refine auf dem geklebten Mehrzeilen-Fenster.
Desktop-Verifikation vor dem Code: Einzeiler → kasus-richtig („Das Kabel des“ → Genitiv),
Mehrzeilen-Kleber → das Echo exakt reproduziert, GLÄTTEN → WIDERLEGT („ Kabelkabelkabel…“).
Fix: (1) der Trigramm-LOOP-FILTER im Parser (zweimal dasselbe Trigramm im Raw = Loop = ganze
Antwort weg; `loopDetected`/`loop=` reisen mit; das Bigramm wäre zu scharf — die gute
„…sondern auch für die Lehr“-Fortsetzung wiederholt „für die“); (2) der DOKUMENT-FORM-GUARD
(`Tier3ContextShape`, geteilt von Next-Word, Refine und dem Prime): ein Fenster mit ≥2
Zeilenumbrüchen kollabiert auf seine aktuelle Zeile; ein Umbruch (Prosatumbruch) bleibt; leere
kollabierte Fenster = leere Antwort OHNE Sync (der warme Cache überlebt die Frische-Zeile).
Nächste Runde liest `conf=/echoDropped=/loop=/raw=`: die „Drucker“/„Druckers“-Klasse muss auf
der Notiz-Aktivzeile erscheinen, Loops sterben als loop=1.

**Geräterunde 5 (711) — das Gate fliegt komplett (1.5.28/712):** das Nutzerurteil „kann nicht
sagen, dass es besser geworden ist“ — der Grund steht in den Zahlen: der Dokument-Guard works
(alle Kontexte waren Aktivzeilen) und das Modell lieferte grammatische Kasus-Antworten, aber das
Gate köpfte sie alle — „Das Kabel des“ → Seed-Tod bei conf=0.03 (desktop: „ 1. Kriegsmonarchen…“
= Genitiv), „Das ist das Werk des“ → Mid-Rollout-Tod nach „ 19.“ (desktop: „ 19. Jahrhunderts…“),
„Wir treffen uns am“ → das DATUM „ 15.03.2019…“ (das zweimal starb). Die Gate-Bilanz: NULL
schlechte Chips gerettet, drei gute Köpfe geköpft — Wahrscheinlichkeit hat keine Trennschärfe.
Fix: Gate komplett raus (Seed- und Mid-Rollout-Checks; das Seed-Top-1-Reading bleibt als
`conf=`-Diagnostik für die Modell-Entscheidung), ZIFFERN zählen als Wörter im Rollout (eine
Datum-Fortsetzung „ 15.03.2019 um 18:00 Uhr…“ überlebt den Stall und die Buchstaben-Wörter
chippen), und das REFINE loggt endlich seine Antworten (`tier3Refine: answer words=[…]` — sie
waren unsichtbar, die „Druc“→„Druckers“-Erwartung war unverifizierbar). Nächste Runde: die Chips
müssen auf den Aktivzeilen erscheinen — ihre semantische Qualität ist die Eingabe der
Nächste Runde liest: der Kasus-Chip muss in tier3Refine merged=[...] führen, und die ms=-Werte.

**Geräterunde 8 (714) — das Completion-Gate (1.5.31/715):** der GARBAGE ECHO — beim Tippen von
Fragmenten („dmm“, „di'''“, „ft'l'“, „amgrf“) vervollständigte das Modell den Müll treuherzig
(`llm=[dmmk]`, `llm=[di'''nä]`, `llm=[ft'l'ft]`, `llm=[amgrössen]`) — der Completion-Parser
präpendet blind das Input — und das Refinement-Gewicht beförderte das Echo auf den ERSTEN
Leisten-Slot (`merged=[dmmk]`: ein Müll-Chip füllte die ganze Leiste). Fix: das COMPLETION-GATE
— der Orchestrator nimmt ein completionKnown-Prädikat (der Service verdrahtet den
Dictionary-Store: isKnownWord + den Lowercase-Fallback) und droppt jede Completion, die das
Wörterbuch nicht besitzt, VOR dem Merge. Die bekannten Kasus-Formen überleben und führen; der
Müll stirbt. Sprachunabhängig (das Gate fragt das Wörterbuch, keine Kasus-Tabelle); ehrliche
Ecke: Kolloquial-Apostroph-Formen fallen mit. Nächste Runde liest die tier3Refine llm=[...]-Zeilen.

**Geräterunde 7 (713) — die Kasus-Verdrängung + der Latenz-Knauf (1.5.30/714):** das Nutzerurteil
zum Alternativen-Rollout: „viel besser — die Next-Word-Chips sind viel besser geworden, und ich
glaube, sie ist sogar etwas schneller da“ (der Schnelltipper-Zweifel bleibt). Die neue Schwäche
präzise: die Refine-Completions nach „Das Kabel des“ waren KASUS-MARKIERT („türkischen“,
„dritten“, „kaufmännischen“ — die Kasus-Kompetenz des Modells arbeitet), während die
Wörterbuch-Chips Grundformen waren (im Genitiv-Slot falsch) — und das Merge reihte die
Kasus-Form hinter sie. Fix (der Nutzer-Call): das Refine-Merge gewichtet die Completion über
das Wörterbuch-Maximum (tier3Weight 1.25) — die Completion ist kontext-konditioniert (der
Kasus, den das Wörterbuch nicht kennen kann), das C-06-Gate macht die Verdrängung sicher. Die
Nutzer-Caveat (das Wörterbuch muss die Kasus katalogisieren) ist in der Konstruktion
beantwortet: die Dict-Qualität entscheidet nur Agreement (nicht-amber) vs. allein-stehend
(amber) — die Verdrängung hält beides, sprachunabhängig. Latenz-Knauf: NEXT_WORD.numCandidates
10 → 4 (die Alternativen-Anzahl IST die variable Decode-Anzahl; 10 maßen 643-883 ms, 4 landet
~400-550 ms). En route: das Cap cappt jetzt nur die Kandidaten, der Trigramm-Scan läuft über
die ganze Generierung (die Kandidatenzahl-Änderung hatte die Loop-Erkennung geblendet).
Nächste Runde liest: der Kasus-Chip muss in tier3Refine merged=[...] führen, und die ms=-Werte.

**Geräterunde 6 (712) — das Alternativen-Rollout (1.5.29/713):** das Nutzerurteil benannte alle
drei Schmerzen („auf der Stelle“, „oft gar keine Amber Chips“, „die Chips eines ganzen Satzes
eingestreut“, „die Latenz grenzwertig — ein Schnelltipper wartet nie so lange“), und das Log
fand den DESIGN-Fehler unter den fünf Filterrunden: der Next-Word-Parser nahm die ersten K
Wörter EINER greedy-Fortsetzung — die SEQUENZIELLEN Satzwörter, keine unabhängigen Predictionen
(„Jahrhunderts, der, sich, mit“ sind die Wortpositionen 1-4 eines Satzes), und die
Fortsetzungslänge machte jede Antwort zu einer ~750-ms-Antwort. Latenz ehrlich: die
Zwei-Stelligen-Zusage hält für den Cache-Append (der Prime macht den Dispatch-Sync zum No-op);
die Rollout-Decodes (~100 ms je) sind die Latenz, und die Antwort-Floor ist der eine Seed-Decode.
Fix: das ALTERNATIVEN-ROLLOUT — die besten Buchstaben-initialen Start-Token der Seed-Verteilung
sind die Kandidaten, jeder zu seinem Wortende vollendet; der Wort-Erweiterungs-Index (beim Load
gebaut) lässt trie-vollständige Wörter mit NULL weiteren Decodes chippen, erweiterbare kosten
einen Start-Decode, und ein Wort, das nicht ENDet, wird verworfen (die „Ges“-Fragmente sterben).
Typisch 1-3 Decodes ≈ 200-400 ms; die Wörter sind unabhängig (das Echo kann ohne Fortsetzung
nicht mehr manifestieren); das Refine (topK=1) reitet denselben Mechanismus. Daneben: die
Refine-Diagnose trägt jetzt die LLM-EIGENEN Wörter (`llm=[...]` — die Runde-5-Zeile druckte das
Merge und machte den LLM-Beitrag unsichtbar). Nächste Runde liest: raw= = die Alternativen,
ms= = 200-400 ms, und das tier3Refine llm=[...] beantwortet die „Druckers“-Frage.

**Symptom (Nutzer, 708)**: teils sehr promising (kasus-perfekte Fortsetzungen), teilweise wird der
eigenen Satz **Wort für Wort als Chips beigesteuert** — das Modell echot den Kontext.

**Diagnose-Leads (Reihenfolge):**
1. **Zuerst die `raw=`-Zeilen lesen** (die Antwort-Zeilen tragen den rohen Modelltext): echot die
   RAW-Fortsetzung den Kontext? Dann ist es das bekannte Wiederholungs-Verhalten kleiner
   Base-Modelle (siehe der erste Gerätelauf: „1999 Der Anstrich des grünen 1999…") — kein
   Pipeline-Bug.
2. **Der Echo-Filter als billiger Fix** (pure, testbar): Chips, die bereits im recenten
   Kontextfenster stehen, sind keine Prediction — der `Tier3NextWordResponseParser`/die
   Surface-Auflösung könnte Kontext-Wörter aus den Kandidaten ausfiltern (der Parser filtert
   bisher nur `previousWord`).
3. **Das Konfidenz-Gate** (der Plan-Post-Release-Hebel, C-06-Philosophie): das JNI rechnet die
   Logits ohnehin — die Top-1-Softmax-Wahrscheinlichkeit kostet nichts. Flache Verteilung → keine
   Chips; hohe Konfidenz → Chips. Adressiert Qualität UND Latenz (früher Rollout-Abbruch ~2–4
   Tokens statt 12 → ~200–400 ms pro Anfrage statt ~650–800).
4. **Nicht ausschließen**: ein Pipeline-Doppel-Feed (Prime + Request) — die LCP-Logik sollte das
   abdecken (der Prime synct dieselbe getrimmte Form), aber die `ms=`/`raw=`-Zeilen eines Echo-
   Falls entscheiden das.

## 3. Die Test-Traps (SPART Zeit im Folge-Chat!)

- **llama-cli / llama-completion in b12977 laufen mit Konversations-Semantik** (das GGUF-Chat-
  Template über ein Base-Modell, das nie ChatML lernte → derselbe Müll wie am Telefon, fälschlich
  als Konversions-Bug gelesen). **Das saubere Instrument: `llama-server.exe` + POST `/completion`**
  (raw, template-frei, exakt der JNI-Pfad). Die Binaries liegen in
  `C:\Users\mfroehlich\AppData\Local\Temp\opencode\llama-bin\` (b12977 = der v1.1.1-Commit
  1579b0254, kein Standversatz).
- **Die Ġ-Regel**: Kontexte für die llama-Familie NIEMALS mit abschließendem Leerzeichen füttern
  (Fix ist im Code; gilt für jeden GPT-2-BPE-Tokenizer — auch Salamandra/EuroLLM/SmolLM2).
- PowerShell verbiegt UTF-8 in Inline-JSON — Request-Bodies als UTF-8-Datei schreiben
  (`-InFile`).

## 4. Die Reproduktions-Werkzeuge (alle vorhanden)

- **Modelle auf C:\Users\mfroehlich\AppData\Local\Temp\opencode\** (C: hat ~8 GB frei; **der
  Workspace liegt auf D: mit 27 GB frei — künftige Downloads auf D:**): Qwen3-0.6B-Base Q4_K_M
  (Telefon-Datei) + Q8_0 + F16 (eigene Konversion), Qwen3-1.7B-Base Q4_K_M, EuroLLM-1.7B Q8_0,
  SmolLM2-360M-Instruct Q8_0, gemma-3-270m Q8_0, official-instruct Q8_0.
- **Diagnose-Skripte im scratchpad**: `qwen3_gguf_meta.py` (GGUF-KV-Dump), `qwen3_gguf_tensors.py`,
  `qwen3_gguf_shapes.py`, `qwen3_gguf_norms.py`, `qwen3_tokenizer_compare.py`,
  `qwen3_value_compare2.py` (Safetensors↔GGUF Wertevergleich), `qwen3_safetensors_compare.py`,
  `qwen3_transformers_test.py` (Referenz-Implementierung; torch 2.15.0+cpu + transformers 5.27.1
  installiert), `qwen3_m4_strings_apply.py` (+verify).
- **Die Runde-1-Erkenntnisse** (für das Modell-Verständnis): die mradermacher-Konversionen sind
  numerisch korrekt (F16↔BF16 byte-verifiziert; alle Norm-Gewichte exakt; Tokenizer-IDs matchen
  HF); die Norm-Gewichte des Base sind extrem (Layer 27 attn_norm bis 35.25, k_norm std 9.1) und
  IDENTISCH mit dem Instruct (Normen verschieben sich im Fine-Tune kaum).

## 5. Die Modell-Matrix (alle im Raw-Pfad getestet)

| Modell | Lizenz | Download | Faktischer Kontext | Kurzer literarischer Kontext |
|---|---|---|---|---|
| Qwen3-0.6B-Base Q4_K_M (Telefon) | Apache-2.0 | mradermacher, un-gated | — | Müll MIT Space; **kasus-perfekt OHNE** |
| Qwen3-0.6B-Base Q8_0 | Apache-2.0 | mradermacher | — | Müll MIT; „ Pflanzensatzes…" OHNE |
| Qwen3-0.6B-Base fp32 via transformers | Apache-2.0 | offiziell | ✓ („ Paris.") | mittel („3D-Modells…") |
| Qwen3-1.7B-Base Q4_K_M | Apache-2.0 | mradermacher | — | Müll („1000 m² großen Dach…") |
| SmolLM2-360M-Instruct Q8_0 (GGUF) | Apache-2.0 | HuggingFaceTB | — | Müll („100-Bronen…") |
| Gemma-3-270m-Base Q8_0 (ggml-org) | **license:gemma, gated=manual** | ggml-org Spiegel un-gated | ✓ („ Paris.") | **fließend Deutsch** („Kiefer ist ein echtes Highlight…") |
| **EuroLLM-1.7B-Base Q8_0** | **Apache-2.0** | mradermacher | **✓✓ bestes Deutsch** („ Paris. Die Stadt ist die größte…") | Müll („10-Euro-Scheins…") |

- **Gemma 3**: Lizenz-FAIL nach der Plan-Regel (nicht Apache/MIT; gated=manual bricht den login-
  freien Browser-Download; Spiegel sind Lizenz-Grauzone). Fähigkeit: bei 270M überraschend
  fließend — nur relevant, wenn der Nutzer die Lizenzregel explizit lockert.
- **EuroLLM-1.7B**: Lizenz ✓, bestes faktisches Deutsch, ABER ~2,7× langsamer pro Token
  (~270 ms geschätzt) und das Flach-Kontext-Problem bleibt.
- **Salamandra** (BSC-LT): Apache-2.0, un-gated ✓ — aber nur 2B/7B (keine kleine Klasse), gleiche
  Klasse wie EuroLLM-1.7B; nicht getestet (D: hat Platz — auf Wunsch nachholen).
- **Die tiefe Erkenntnis**: kurze literarische Kontexte = flache Next-Word-Verteilung = das Top-1
  ist willkürlich; Numerik-Unterschiede drehen das Ergebnis (das D-641-„Tors." war der
  ONNX-Glückspfad). **Kein Modellwechsel bei dieser Größe löst das — der Hebel ist das
  Konfidenz-Gate (+ Echo-Filter).**

## 6. Die Architektur-Optionen (Nutzer-Fragen aus der Runde, bewertet)

- **KenLM**: N-Gramm-Trie = **architektonisch Tier-1** (unser SqliteDictionaryStore +
  Bigramm/Trigramm). Ein KenLM-Backend wäre eine Tier-1-Verstärkung (Korpus-Skala, Smoothing),
  kein Tier3Provider-Tausch; winzig+schnell ✓, aber keine neue Fähigkeit über Tier-1 hinaus.
- **DeBERTa / EuroBERT / ELECTRA** (maskierte Encoder): **das architektonisch richtige Werkzeug
  für Slot-Prädiktion** — EIN Forward-Pass (~100–200 ms gesamt, kein autoregressiver Rollout),
  Wortwahrscheinlichkeiten pro Slot gratis (Konfidenz inklusive). EuroBERT (210M/610M/2.1B,
  europäisch-multilingual). Der Haken: llama.cpp kann keine MLM-Heads generieren → neue Runtime
  (ONNX käme zurück = M5 teilweise revidiert) oder eine andere Inferenz-Bibliothek. **Die
  Tier3Provider-Naht schluckt das** (eine neue Provider-Implementierung); gut abgegrenzter Spike,
  falls der LLM-Weg nach dem Echo-Fix weiter enttäuscht.
- **Die Naht ist sauber (verifiziert)**: der M2-Tausch (Onnx→Llama) berührte genau Provider-Klasse
  + Service-Import/Feld; beide Gerätebefund-Hotfixes änderten nur das llama-Paket + den Prime;
  Orchestrator/Merge/Amber/Parser/Gates/Diagnosezeilen unberührt (Befund-11-Grundsatz). Ein
  Runtime-Tausch = neue Tier3Provider-Implementierung + eigene dünne Native-Brücke.

## 7. Latenz-Fakten (ehrlich gegen die Plan-Zusage)

- Die Zwei-Stellige-ms-Zusage gilt für den **Cache-Append** (der Sync; ~100 ms/Token auf dem Gerät
  gemessen). Der **Rollout** kostet N frische Decodes × ~100 ms. Mit Budget 12: ~650–806 ms
  gemessen. Optionen: Budget weiter senken (2–3 Kandidaten ≈ 4–6 Tokens ≈ 400–600 ms), das
  Konfidenz-Gate bricht flache Rollouts früh ab, und der Echo-Filter verhindert nutzlose Chips.

## 8. Regeln (unverändert)

- Der Nutzer pusht immer selber (Ausnahme: F-Droid-Rezept). Bumps: eigener Commit nach grüner
  Suite (rules/version-bump.md); nächstfreie Version: **1.5.25/709**. D-Themen: `D-652
  (Qwen3 Model Transfer)`; History-§e angehängt; der Plan bleibt in doc/plan/ bis zur Abnahme.
- Die Bücher sind der Anker: History §668 (Latenz-Befund), §669 (Leerzeichen-Befund) + diese
  Datei; der Plan-Status trägt beide Befunde.
- Der Nutzer testet auf dem Gerät (Google Keep), die Log-Ausschnitte kommen als Paste.

## 9. Vorgeschlagene Reihenfolge für den Folge-Chat

1. **Befund 3 diagnostizieren**: die `raw=`-Zeilen eines Echo-Falls lesen (Echo im Modell oder
   Doppel-Feed?) → dann Echo-Filter (Parser) und/oder Konfidenz-Gate (JNI: Top-1-Softmax + früher
   Abbruch) bauen, je nach Befund.
2. **708-Ergebnis dokumentieren** (Gerätebefund-Abschluss in §669 oder neuem §).
3. **Modell-Entscheidung** mit der Matrix (§5): Qwen3-0.6B halten (mit Gate/Filter) vs. EuroLLM-
   1.7B (Lizenz ✓, langsamer) vs. Gemma (Lizenz-Ausnahme). Der EuroBERT-Spike als eigener Plan,
   falls der LLM-Weg verworfen wird.
