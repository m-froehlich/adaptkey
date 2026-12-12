# AdaptKey — Plan: Modell übertragen — Qwen3-0.6B-Base (GGUF/llama.cpp) ersetzt SmolLM2 (ONNX/ORT)

**Status: OFFEN — Plan zur Diskussion vorgelegt (2026-12-12); Implementierung erst nach Freigabe
durch den Nutzer. Kein Code gebaut. Lizenz-Verifikation abgeschlossen (§2, grün).**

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
  INTERNET-Permission-Touch), neu ist nur der NDK-Build im Rezept (§5.7).
- **FIM-Korrektur der Übergabe:** Qwen3-Base hat DOCH FIM-Tokens im Vokabular
  (`<|fim_prefix|>` 151659, `<|fim_middle|>` 151660, `<|fim_suffix|>` 151661, `<|fim_pad|>` 151662).
  Was undokumentiert ist, ist das FIM-TRAINING des Base-Checkpoints. V2 ist damit ein günstiges
  Experiment mit Geräte-Gate (M5), weder ein blindes Bauen noch ein vorschnelles Streichen.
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
- **SmolLM2-Entfernung erst NACHdem Qwen3 am Gerät läuft und abgenommen ist** (§5.6) — und sie
  schließt das Aufräumen der bereits installierten Alt-Modelle ein (Nutzer-Anforderung, 2026-12-12:
  „Es wäre schlecht, wenn 280 MiB + 1,1 GiB still liegen bleiben würden, nachdem sie nicht mehr
  gebraucht werden"): die Alt-ONNX-Dateien (360M q4f16 ≈ 280 MiB, 1.7B q4f16 ≈ 1,1 GiB) werden
  automatisch entfernt — beim GGUF-Import (M4) und als Startup-Reconcile nach der Runtime-
  Umschaltung (M6). Grenze: nur AdaptKeys eigener Speicher (`filesDir/tier3-model`); Kopien im
  Download-Verzeichnis des Nutzers (der finding-11-Fallback) sind dessen eigene Dateien und bleiben
  unangetastet.

## 1. Verifizierte Fakten (Stand 2026-12-12)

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
  Assets mit, §5.6).
- **FIM-Tokens im Base-Vokabular (Korrektur der Übergabe):** `<|fim_prefix|>` 151659,
  `<|fim_middle|>` 151660, `<|fim_suffix|>` 151661, `<|fim_pad|>` 151662 — in
  `tokenizer_config.json` des offiziellen Base-Repos (added_tokens, `special:false`). Dokumentiertes
  FIM-Training des Base-Checkpoints: NICHT (Qwen dokumentiert FIM für die Coder-Linie). Folge: M5
  Geräte-Gate, siehe §4.6.
- **GGUF-Metadaten-Note:** die mradermacher-Konversion trägt `eos_token = <|im_end|>` (Konversions-
  Artefakt des Chat-Templates; der Base-eos ist `<|endoftext|>`). Die Engine behandelt beide als
  EOG und stoppt ohnehin über ihre eigenen Kriterien (Wortgrenze, Budget, Early-Stop) — Details
  pinned M2.
- **llama.cpp:** MIT, Release v1.1.1 (2026-12-04), nightly b12977; das offizielle Android-Beispiel
  `examples/llama.android` (Kotlin + JNI, gepflegt) dient als Template, nicht als Abhängigkeit.
- **RAM-Ehrlichkeit:** 0.6B Q4_K_M ≈ 378 MB Datei (mmap) + KV-Cache @512 f16 ≈ 56 MB
  (28×2×8×128×2×512 Bytes) + Compute-Buffer → **~450–500 MB resident (Peak)**. Der 1.7B landet bei
  ~1,2 GB resident — auf 4-GB-Geräten eng; der Modell-Screen trägt den Hinweis (§5.4).

## 2. Lizenz-Fazit

Apache-2.0 durchschlagen Modell → Konversion → App-Nutzung lückenlos; gleiche Klasse wie das
heutige SmolLM2 (ebenfalls Apache-2.0, siehe AdaptKey-Progress.md > Release Channels, dort auch der
F-Droid-Grundsatz „jede Runtime-Abhängigkeit Apache-2.0/MIT, jedes gebündelte Asset freie Lizenz").
llama.cpp (MIT) wird als QUELLE gebaut (gepinnter Stand, §5.1) — keine vorkompilierte .so/AAR, also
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

### 3.3 Prefix-Completion vs. Tier-1-Refine — DESIGNFRAGE, Empfehlung: erstmal roh

Das Konzept vervollständigt angefangene Wörter per Logit-Maske über einen Vokabular-Trie
(151.936 Einträge). AdaptKey hat eine vollständige, bewährte Tier-1-Completion-Engine, und der
Befund-8-Vertrag („Refine ist Vervollständigung-only") ist frisch gerätebestätigt. Übergangsform:
der Refine läuft über die Roh-Fortsetzung weiter (gleiche Parser, gleiche Chips, amber wenn
LLM-only) — die Logit-Maske ist eine optionale spätere Stufe (Kandidaten: JNI-seitiger Trie beim
Modell-Load). Diese Frage ist bewusst an den Nutzer zurückgestellt (§6, Frage 4).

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
Cache-Modus), wird aber als M5-Geräteprobe entschieden: ein Debug-Prompt
(`<|fim_prefix|>…<|fim_suffix|>…<|fim_middle|>`) gegen das geladene Modell — brauchbare
Einfügungen → V2-Plan-Addendum; Unsinn → V2 ad acta mit dokumentiertem Befund. Kosten der Probe:
ein Log-Ausdruck, null Produktionscode.

### 3.7 Battery/Thermal — übernommen mit AdaptKey-Gates

`n_threads=4`, keine Wake-Locks, Worker-Threads parken zwischen Anfragen; mmap statt Voll-Lesen.
Die bestehenden Gates bleiben: Batteriesparmodus-Pause, Passwortfeld-D-650, C-06, Crash-Guard
(`Tier3RuntimeState` — bewusst zu erhalten, §5.6). Netto-Bilanz vs. heute: der persistente Cache
ENTFÄLLT die Per-Anfrage-Voll-Prefills — trotz größeren Modells weniger Rechenarbeit je Anfrage.

### 3.8 Neu gegenüber dem Konzept: Wortfamilien unter einem BASE-Modell

`predictFamily` sitzt heute auf dem Instruktions-Prompt-Muster (`Tier3FamilyPrompt`). Befund 10
bewies am 360M-INSTRUCT, dass Listenanweisungen ignoriert und der Kontext ECHOt wird — ein
BASE-Modell wird dort nicht besser. Empfehlung: LLM-Familien-Generierung zurückstellen; der
Familien-Store, das Bigramm-Lernen aus angenommenen Chips (M1/M3 von `llm-casus-next-word.md`) und
`LearnedLemmaLinking` bleiben, nur die LLM-Quelle verschwindet. Alternative (Roh-Fortsetzungs-
Historie) liest §6, Frage 5.

## 4. Runtime-Wechsel — warum er sich lohnt (und kostet)

- **Lohnt:** warme Next-Word-Anfragen fallen von ~1 s (vollständiger ONNX-Prefill je Anfrage) auf
  Append-Kosten (1–2 Token-Decode, zweistellige ms) plus kurze Rollouts; Deutsch/Multilingual
  substanzell stärker; BASE-Modell macht Roh-Fortsetzung zur nativen Aufgabe (deckungsgleich mit
  Befund 10); Q4_K_M bei 378 MB ist handhabbar; Kaltstart (Modell-Load) ~1–3 s, danach dauerhaft
  warm im Prozess.
- **Kostet:** neuer Native-Build (CMake/NDK) in Gradle — kein `externalNativeBuild` existiert heute;
  llama.cpp-Stand muss gepinnt und vom F-Droid-Rezept reproduzierbar gebaut werden (§5.7); die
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

- `MODEL_URL`/`MODEL_URL_LARGE` (`settings/Tier3ModelActivity.kt:184-194`) → mradermacher-Q4_K_M-
  URLs (0.6B 378 MB; 1.7B ~1,1 GB, Dateiliste+sha256 davor verifiziert und hier gepinnt);
  Browser-Download + SAF-Import bleiben (kein INTERNET-Permission-Touch).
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
- `CREDITS.md` + AdaptKey-Progress.md > Release Channels: Qwen3/llama.cpp-Lizenznotizen.

### M5 — FIM-Geräteprobe (V2-Gate, nicht V2-Bau)

- Debug-only Probe: FIM-Prompt je §3.6 gegen das geladene Modell, Ausgabe in die Diagnose-Log-Zeile;
  Ergebnis dokumentiert (Plan-Addendum) → entweder V2-Addendum als eigener Design-Nachtrag oder
  V2 ad acta.

### M6 — SmolLM2/ONNX-Entfernung (ERST nach Geräte-Abnahme von Qwen3)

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

### M7 — F-Droid-Rezept-Anpassung (Begleiter von M1/M6)

- fdroiddata-Metadaten: NDK-Vermerk (der Bot-Build zieht den Native-Build automatisch mit dem
  Gradle-Build); RECIPE-Ablauf (`doc/recipes/fdroid-release.md`) bleibt unverändert (frischer Clone,
  `assembleRelease`), nur die NDK-Version muss im Repo gepinnt sein.
- Kontroll-Verifikation je Release: Zip-Einträge ohne vcs-/dependency-Blöcke (D-481) — gilt für die
  native .so genauso.

## 6. Diskussionsfragen an den Nutzer (vor M1)

1. **Modellstufen:** zwei Buttons wie heute (0.6B-Base Q4_K_M 378 MB + 1.7B-Base Q4_K_M ~1,1 GB,
   Empfehlung) oder nur eine?
2. **Quantisierung:** Q4_K_M (378 MB, Empfehlung) vs. Q4_K_S (365 MB) vs. IQ4_XS (352 MB, imatrix)?
   (Q4_0 existiert im gewählten Repo nicht.)
3. **llama.cpp-Anbindung:** eigene dünne JNI-Schicht über gepinntem Quellenstand (Empfehlung —
   F-Droid-reproduzierbar, Wartung = Pin-Bump) vs. bestehende Wrapper-Library (Abhängigkeit +
   Reproduzierbarkeits-Risiko)?
4. **Refine-Form:** Roh-Fortsetzung wie heute (Empfehlung, Parser bleibt) oder die Konzept-Logit-
   Maske (echte Präfix-Vervollständigung inkl. Endung, größere Native-Mechanik) — letztere erst
   später?
5. **Wortfamilien unter Base:** Generierung zurückstellen (Empfehlung, §3.8) oder
   Roh-Fortsetzungs-Historie als Familienquelle versuchen?
6. **FIM:** M5-Geräteprobe (Empfehlung) oder V2 sofort streichen?
7. **Download-Akzeptanz:** ~378 MB (0.6B) ok? Die Konzept-Schätzung (430–470 MB) war zu hoch — die
   Real-Größe ist kleiner.
8. **Migrationstext:** Bestands-360M/1.7B-Nutzer laden das GGUF neu — das Aufräumen selbst ist
   beschlossen (Alt-ONNX wird beim Import und spätestens beim ersten Start nach der Umschaltung
   automatisch entfernt, §5.4/§5.6); zu formulieren bleibt nur der Hinweistext auf dem Modell-Screen
   (32 Locales).

## 7. Docs, Nummern, Commits, Version

- **D-652** (Topics-Zeile gebucht in diesem Docs-Commit); History §659 dokumentiert diese Runde
  (Lizenz-Verifikation, FIM-Korrektur, Konzept-Adjustierung, Plan vorgelegt).
- Je Meilenstein: eigener Abschluss-Bump (nächste Zahl nach 1.5.17/701) als eigener Commit nach
  grünem Build (rules/version-bump.md), History § + Progress-Addendum.
- Der Plan wandert per `git mv` nach done/, sobald die Runde abgenommen ist (README-Lifecycle,
  Status-Header anpasst).
- Push fährt immer der Nutzer selbst.
