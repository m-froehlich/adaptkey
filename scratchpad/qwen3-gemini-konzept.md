# Qwen3-Konzept (von Gemini, 2026-12-12) — QUELLENMATERIAL für den Task-Chip „Modell übertragen"

# Hinweis: von Gemini generierte Spezifikation, vom Nutzer als Ausgangsmaterial für die AdaptKey-
# Integration übergeben. Nicht als verbindlicher Plan behandeln — AdaptKey-spezifische Punkte sind
# im Task-Chip zu verhandeln (Gemini kennt AdaptKey nicht).

# Zwei klar getrennte, direkt umsetzbare Spezifikationen (V1 als Core-Architektur ohne FIM, V2 als
# isoliertes Add-on mit FIM), die du 1:1 an deine Entwicklungs-KI übergeben kannst.

## Spezifikation V1: On-Device Next-Word-Prediction (Core-Architektur ohne FIM)

### 1. Ziel & Systemübersicht

Implementiere eine latenzarme, mehrsprachige Next-Word-Prediction (NWP) für eine Android-Tastatur auf
Basis eines lokalen Base-LLMs (Qwen3-0.6B-Base, quantisiert als Q4_K_M oder Q4_0 im GGUF-Format,
Apache-2.0-Lizenz) über llama.cpp (C++/JNI).

Kernprinzipien:

- Kein Chat-/Instruct-Template: Roher Text wird direkt als Prefix an das Base-Modell übergeben.
- Kein freies generate(): Es wird ausschließlich der Forward-Pass (llama_decode) ausgeführt und
  direkt auf die Logits des letzten Tokens zugegriffen.
- Inkrementelles KV-Caching: Der KV-Cache bleibt über Tastenanschläge hinweg im Speicher und wird
  bei Cursor-Bewegungen per Prefix-Matching gekürzt statt neu berechnet.
- Wortgrenzen-Disziplin: Der KV-Cache speichert ausschließlich vollständige Tokens bis zur letzten
  Wortgrenze (Leerzeichen/Satzzeichen). Ein bereits begonnener Wortanfang wird nicht in den KV-Cache
  geladen, sondern als Logit-Maske (Prefix-Filter) verwendet.

### 2. Architektur-Komponenten

#### A. Native C++/JNI-Schicht (LlamaNwpEngine)

Kapselt den llama_model und llama_context Lebenszyklus sowie den Zustand des KV-Caches.

Initialisierung (initModel):

- Lade Modell mit n_ctx = 512, n_batch = 128, n_threads = 4 (auf Performance-Kerne pinnen, falls
  möglich), flash_attn = true.
- Setze embeddings = false.

Interner Cache-Zustand:

- std::vector<llama_token> cached_tokens: Die exakt im aktuellen KV-Cache (Sequenz 0) liegenden
  Tokens.
- Optionaler Snapshot (snapshot_tokens, llama_state_seq_save_file / RAM-Buffer) für schnelles
  Zurückspringen ans Textende.

Kontext-Synchronisation & Prefill (syncContext(const std::string& left_context_up_to_boundary)):

1. Tokenisiere left_context_up_to_boundary (ohne BOS/EOS-Chat-Wrappers, max. die letzten 32–48
   Tokens ab dem letzten Satzzeichen . ! ? \n).
2. Longest Common Prefix (LCP) berechnen: Vergleiche die neuen target_tokens mit cached_tokens ab
   Index 0. Sei common_len die Anzahl identischer führender Tokens.
3. Cache-Truncating: Falls common_len < cached_tokens.size():
   Rufe llama_kv_cache_seq_rm(ctx, 0, common_len, -1) auf. Kürze cached_tokens auf common_len.
4. Inkrementeller Decode: Falls common_len < target_tokens.size():
   Erstelle einen llama_batch nur für die fehlenden Tokens target_tokens[common_len ... end] mit den
   Positionen common_len ... target_tokens.size() - 1. Setze logits[last_idx] = true (nur für das
   allerletzte Token des Batches). Führe llama_decode(ctx, batch) aus.
5. Aktualisiere cached_tokens = target_tokens.

Wort-Kandidaten-Extraktion (predictNextWords(const std::string& current_word_prefix, int top_k)):

- Lies float* logits = llama_get_logits_ith(ctx, -1) (Logits der letzten Position in cached_tokens).
- Wenn current_word_prefix leer ist (Cursor steht direkt nach Leerzeichen/Satzzeichen):
  Wähle die Top-K-Tokens mit den höchsten Logits, die ein gültiger Wortanfang sind (beginnen im
  Tokenizer mit Wortanfangs-Marker Ġ bzw. Leerzeichen, keine Steuerzeichen). Führe für jeden der
  Top-K-Kandidaten ein kurzes Greedy-Rollout (max. 2–3 Tokens) auf einer temporären KV-Cache-Sequenz
  (seq_id = 1, kopiert via llama_kv_cache_seq_cp(ctx, 0, 1, 0, -1)) aus, bis das nächste Token mit Ġ
  (Leerzeichen) oder Satzzeichen beginnt. So werden mehrteilige deutsche Wörter inklusive
  Kasus-Endung (z. B. groß + en -> großen) vollständig zusammengebaut. Lösche seq_id = 1 anschließend
  (llama_kv_cache_seq_rm(ctx, 1, -1, -1)).
- Wenn current_word_prefix nicht leer ist (Nutzer tippt mitten im Wort, z. B. "gro"):
  Iteriere über das Vokabular (oder einen vorberechneten Prefix-Trie über alle Tokenizer-Strings) und
  maskiere alle Tokens auf -INFINITY, deren dekodierter String (nach Entfernen eines führenden Ġ)
  nicht mit current_word_prefix beginnt (Case-Insensitive-Fallback erlauben, falls kein exaktes
  Case-Match existiert). Führe auch hier das 2–3-Token-Greedy-Rollout bis zur Wortgrenze aus, um das
  angefangene Wort inklusive korrekter Flexionsendung zu vervollständigen.

#### B. Kotlin-Integration in der InputMethodService (NwpController)

Steuert das Threading, Debouncing und die Extraktion des Textfensters aus der InputConnection.

Single-Thread-Executor: Alle Aufrufe an LlamaNwpEngine laufen strikt sequenziell auf einem dedizierten
Background-Thread (Executors.newSingleThreadExecutor()), um Race Conditions auf dem llama_context
auszuschließen.

Text-Extraktion bei Cursor-Update (onUpdateSelection):

1. Hole ic.getTextBeforeCursor(300, 0).
2. Schneide den Text am letzten Satzende (., !, ?, \n) ab, sodass nur der aktuelle Satz (max. ~250
   Zeichen) übrig bleibt.
3. Trenne diesen String am letzten Whitespace in:
   - contextBeforeWord: Alles bis inklusive des letzten Leerzeichens.
   - currentWordPrefix: Der angefangene Wortteil rechts vom letzten Leerzeichen (leer, wenn der
     Cursor direkt nach einem Leerzeichen steht).

Debouncing & Execution:

- Bei Tastenanschlag (Zeichen eingetippt): contextBeforeWord hat sich meist nicht geändert ->
  syncContext ist ein 0-ms-No-Op (LCP == 100 %), es wird sofort predictNextWords(currentWordPrefix)
  ausgeführt.
- Bei Leerzeichen eingetippt: contextBeforeWord ist um genau 1 Wort gewachsen -> LCP greift, nur das
  neue Wort wird per llama_decode angehängt (~15–25 ms), danach sofort predictNextWords("").
- Bei Cursor-Sprung (ohne Textänderung): Starte einen Debounce-Timer von 180 ms. Erst nach Ablauf
  wird syncContext(contextBeforeWord) + predictNextWords(currentWordPrefix) ausgeführt.

#### C. Akzeptanzkriterien für V1

- Kein Absturz bei schnellen Cursor-Sprüngen (Thread-Safety + Debounce + Abbruch veralteter Jobs).
- Dekodierte Vorschläge enthalten keine rohen BPE-Artefakte (Ġ, Ċ) und keine abgeschnittenen
  Wortstämme ohne Endung.
- Latenz beim normalen Weitertippen (Warm-Cache): < 40 ms bis zur UI-Anzeige der Top-3-Wortvorschläge.

## Spezifikation V2 (Add-on): Fill-in-the-Middle (FIM) für mittige Satzeinfügungen

### 1. Ziel & Abgrenzung zu V1

V2 erweitert die bestehende LlamaNwpEngine aus V1 um kontextsensitive Vorhersagen unter
Berücksichtigung des rechten Satzteils (Suffix), wenn der Nutzer den Cursor mitten in einen bereits
geschriebenen Satz setzt (z. B. Ich sehe einen | Hund. -> Vorschlag: großen).

Wichtige Design-Entscheidung: FIM invalidiert den linearen Left-to-Right-KV-Cache aus V1, weil der
Suffix-Text im Prompt vor der Cursor-Position platziert werden muss. Daher wird FIM nicht im
normalen Schreibfluss am Textende verwendet, sondern als separater Modus mit strengen
Aktivierungsregeln zugeschaltet.

### 2. Aktivierungsbedingungen (Trigger-Regeln)

Der FIM-Modus wird vom NwpController nur dann aktiviert, wenn alle 4 Bedingungen gleichzeitig
erfüllt sind:

1. Rechts vom Cursor existiert Text im selben Satz (textAfterCursor bis zum nächsten . ! ? \n
   enthält mindestens 1 Wort, max. 15 Wörter).
2. Der Cursor steht an einer gültigen Einfügeposition (entweder direkt nach einem Leerzeichen oder
   mitten in einem neu begonnenen Wort, das durch Leerzeichen vom rechten Text getrennt ist).
3. Der Nutzer hat seine Cursor-Bewegung beendet (Debounce-Pause >= 250 ms).
4. Das geladene Modell unterstützt FIM-Control-Tokens (<|fim_prefix|>, <|fim_suffix|>,
   <|fim_middle|> im Vokabular vorhanden).

In allen anderen Fällen (Cursor am Textende, oder textAfterCursor im aktuellen Satz ist leer) läuft
ausschließlich V1 (Standard Left-to-Right).

### 3. Technische Umsetzung in LlamaNwpEngine

#### A. FIM-Prompt-Konstruktion

1. Extrahiere in Kotlin zusätzlich textAfterCursor via ic.getTextAfterCursor(150, 0), abgeschnitten
   am ersten Satzende (. ! ? \n).
2. Baue in C++ den FIM-Prompt exakt in dieser Token-Reihenfolge zusammen:

   <|fim_prefix|>{contextBeforeWord}<|fim_suffix|>{textAfterCursor}<|fim_middle|>

   (Hinweis: currentWordPrefix wird wie in V1 nicht in den Prompt aufgenommen, sondern erst beim
   Logit-Filtering angewendet).

#### B. KV-Cache-Management im FIM-Modus

Cache-Modus-Flag: Führe in LlamaNwpEngine ein Enum CacheMode { STANDARD_L2R, FIM } ein.

Wechsel STANDARD_L2R -> FIM:

- Falls ein STANDARD_L2R-Cache vorhanden ist, sichere ihn optional als RAM-Snapshot (für die
  sofortige Wiederherstellung, wenn der Nutzer ans Satzende zurückspringt).
- Lösche den aktiven KV-Cache (llama_kv_cache_seq_rm(ctx, 0, 0, -1)), baue den FIM-Prompt und führe
  einen vollständigen Prefill (llama_decode) aus.

Weitertippen im FIM-Modus:

- Solange der Nutzer an dieser Stelle ein Wort tippt (currentWordPrefix wächst) oder ein komplettes
  Wort mit Leerzeichen abschließt (contextBeforeWord wächst, textAfterCursor bleibt unverändert),
  bleibt der FIM-Prompt ein reines Append am Ende (<|fim_middle|>...)!
- Das heißt: LCP-Prefix-Matching aus V1 funktioniert auch innerhalb des FIM-Modus, solange sich
  textAfterCursor nicht ändert. Erst wenn textAfterCursor sich ändert (z. B. durch Vorwärts-Löschen
  Delete oder erneuten Cursor-Sprung), wird der FIM-Cache neu aufgebaut.

Wechsel FIM -> STANDARD_L2R:

- Sobald der Cursor wieder ans Satzende bewegt wird (textAfterCursor leer), stelle den gespeicherten
  STANDARD_L2R-Snapshot wieder her oder führe einen regulären V1-syncContext aus.

#### C. Anpassung des Rollouts bei FIM

Im FIM-Modus kann das Modell nach dem eingefügten Wort das <|endoftext|> / <|fim_pad|> Token
generieren, statt mit einem Leerzeichen zum Suffix überzuleiten.

Stopp-Kriterium im 2–3-Token-Rollout: Beende das Zusammenbauen eines Wortkandidaten nicht nur bei
Leerzeichen (Ġ) oder Satzzeichen, sondern zusätzlich sobald ein Spezial-/EOS-Token
(llama_vocab_is_eog) erreicht wird.

### 4. Akzeptanzkriterien für V2

- Steht der Cursor am Textende, wird V2 niemals getriggert (keinerlei Latenz- oder Cache-Verlust
  gegenüber V1).
- Springt der Cursor mitten in einen Satz (z. B. Ich fahre mit | Auto.), liefert das Modell nach
  250 ms Pause grammatikalisch passende Artikel/Präpositionen (dem, meinem, einem) unter
  Berücksichtigung des rechts stehenden Nomens (Auto).
- Tippt der Nutzer das eingefügte Wort weiter, greift das LCP-Caching ohne erneuten Prefill des
  Suffix-Blocks.
