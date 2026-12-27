# Übergabe: Task-Chip „Modell übertragen" (2026-12-12)

Dieses Dokument ist die vollständige Übergabe aus dem Vorgänger-Chat (der D-641-Geräterunde,
1.5.17/701). Alles hier ist Quellenmaterial und Auftrag — lies zuerst die Workspace-Regeln
(AGENTS.md-Kette ist automatisch geladen; dazu: `doc/plan/README.md`, `doc/books/AdaptKey-Topics.md`,
`rules/version-bump.md`, `doc/recipes/fdroid-release.md`) und fahre gemäß Auftrag fort.

## 1. Auftrag des Nutzers (2026-12-12, sinngemäß wörtlich)

> „Jetzt ist es aber so, dass ich nochmal mit Gemini recherchiert habe. Und wir sind offenbar die
> ganze Zeit in die falsche Richtung gelaufen. Man braucht nicht unbedingt ein stärkeres Modell. Man
> braucht zum einen das Foundation Model, nicht das Instruct Model. Das darf auch ein kleineres
> Modell sein. Aber SmolLM ist hauptsächlich auf Englisch trainiert. Also für meine primäre Deutsche
> Benutzung total ungeeignet und auch für den Multilingualen Ansatz der App. Besser ist offenbar
> Gwen 3 [gemeint: Qwen 3]. Außerdem muss man den KV-Cache im Speicher behalten und ihn inkrementell
> pflegen. Das beißt sich natürlich mit der Idee, dass man auch mal den Cursor umpositioniert. Aber
> auch dafür gibt es passende Lösungen.
>
> Ich habe mir von Gemini ein Konzept ausgeben lassen. Bitte schau es dir an. Beurteile, ob das
> Modell wirklich lizenztechnisch kompatibel ist und wie das Konzept mit dem von AdaptKey vereinbar
> ist. Entwickle daraus bitte einen konkreten Plan für die Integration in AdaptKey, den wir
> anschließend besprechen. Das eine oder andere im Konzept wird vermutlich nicht passen oder muss
> adjustiert oder überdacht werden, weil Gemini nicht viel über AdaptKey weiß.
>
> Die beiden SmolLM-Modelle können dann ersatzlos gestrichen werden.
>
> Mach das alles bitte in einem neuen Task-Chip (Modell übertragen), weil dieser Chat zu voll und
> vorbelastet ist."

Das Gemini-Konzept liegt komplett in: `scratchpad/qwen3-gemini-konzept.md` (V1 = Core ohne FIM,
V2 = FIM-Add-on; Qwen3-0.6B-Base GGUF über llama.cpp/JNI; KV-Cache über Tastenanschläge mit
LCP-Prefix-Matching; Wortgrenzen-Disziplin; V2 FIM mit strengen Triggern).

## 2. Aktueller Stand AdaptKey (diesen Stand nicht neu erfinden)

- HEAD: 1.5.17/701 — die gesamte D-641-Geräterunde (Befunde 1–11) ist committet (Code/Doku/Bumps
  692→701), Suite 2.504 Tests grün, Bücher aktuell bis History §658. Alles UNVERPUSHT.
- Plan `llm-casus-next-word.md` bleibt OFFEN (Geräte-Abnahme durch den Nutzer in der Praxis läuft
  gerade, Amber-Chips funktionieren); er wandert erst nach done/, wenn der Nutzer abnimmt.
- LLM-Stack heute: SmolLM2-360M/1.7B-Instruct q4f16 (ONNX, onnxruntime-android) →
  OnnxCausalLmSession (dims aus Session-Metadaten abgeleitet, position_ids, fp32-Logits,
  Early-Stop) → OnnxTier3Provider → Tier3Orchestrator/dedizierte Executoren → Parser → Merge mit
  Agreement-Boost + Amber-Markierung (finding-11-Grundlage: alles modellagnostisch außer der
  Modell-Datei selbst).
- Model-Screen: zwei Download-Buttons (360M + 1.7B), ein Modell-Slot (Import ersetzt), Crash-Guard
  mit Generierungs-Historie (Resett bei Re-Import).
- Noch offen aus der Geräterunde: Geräte-Abnahme des aktuellen Builds durch den Nutzer (in der
  Praxis laufend), erste ~1s-Latenz-Messung des 360M als Vergleichsbasis für das 1,7B-Testurteil.

## 3. Vorab-Bewertung (aus dem Vorgänger-Chat, hier zu verifizieren und zu vertiefen)

**Lizenz:** Qwen3-Familie ist Apache-2.0 (Gemini-Angabe + Familienwissen; die Websuche wurde im
Vorgänger-Chat zweimal abgebrochen — die FINALE Verifikation ist der erste Schritt hier: das
konkrete GGUF-Repo auf HF öffnen und Lizenz + Herkunft der Konversion prüfen). Apache-2.0 ist
F-Droid-kompatibel wie das aktuelle SmolLM2 (ebenfalls Apache-2.0). llama.cpp selbst ist MIT.

**Modellwahl:** Qwen3-0.6B-Base (nicht Instruct!) — deckungsgleich mit Befund 10: das INSTRUCT-
Modell ignorierte Anweisungen und ECHOt den Kontext, während die Roh-Fortsetzung die Stärke war.
Ein BASE-Modell macht Roh-Fortsetzung als native Aufgabe — plus Qwen3 ist multilingual (deutsch
deutlich stärker als SmolLM2s englischlastiges Training) — passt zum primär deutschen Nutzer und
zum multilingualen Ansatz der App. GGUF Q4_K_M (~430–470 MB) oder Q4_0.

**Der Runtime-Wechsel ONNX/ORT → llama.cpp/GGUF ist begründet, nicht kosmetisch:** die
Konzept-Features (LCP-Kürzung via llama_kv_cache_seq_rm, Parallel-Rollout auf seq_id=1 via
llama_kv_cache_seq_cp, RAM-Snapshots, Logit-Maskierung für Prefix-Completion) sind llama.cpp-
Primitive; ONNX Runtime bietet diese Cache-Chirurgie nicht. Preis: neuer Native-Build (CMake/NDK)
in Gradle — das F-Droid-Rezept (`doc/recipes/fdroid-release.md`) muss den NDK-Build
reproduzierbar abbilden; llama.cpp ist MIT, lizenztechnisch unkritisch.

## 4. AdaptKey-Anpassungen (was Gemini NICHT weiß) — die Verhandlungsmasse für den Plan

1. **Kontextquelle:** nicht rohes `getTextBeforeCursor(300)` — AdaptKey hat seinen eigenen
   Satz-Bau (tokenContextBefore inkl. Commit-Delimiter-Leerzeichen, 256-Zeichen-Fenster,
   satzalignierter Schnitt, D-530/D-651-Mechanik). syncContext bekommt AdaptKeys Satz-Feld; das
   Konzept-Token-Fenster (32–48 Tokens ab Satzzeichen) kann das Char-Fenster ersetzen.
2. **Cursor-/Reclaim-Integration:** AdaptKeys onUpdateSelection-Logik (Reclaim,
   Caret-Neu-Ableitung) existiert; der 180ms-Debounce des Konzepts passt dort hinein. Klären: wie
   Reclaim/Delete-Swipes den Cache-Kontext invalidieren (LCP kürzt korrekt, weil der Text compare
   über die InputConnection läuft).
3. **Prefix-Completion vs. Tier-1-Refine (DESIGNFRAGE an den Nutzer):** das Konzept vervollständigt
   angefangene Wörter per Logit-Maske ("gro" → "großen"). AdaptKey hat eine vollständige
   Tier-1-Completion-Engine. Optionen: (a) LLM-Completion ersetzt/beimischt das Refine (§2-Niveau),
   (b) LLM nur für Next-Word (der bewiesene Wert), Prefix-Completion später. Nutzer will
   verhandeln.
4. **KV-Cache über Wortenden hinaus:** heute startet JEDER Next-Word-Prompt neu; das Konzept hält
   den Cache über Tastenanschläge — der große Latenz-Hebel. Achtung AdaptKey-Details: der Kontext
   enthält das Composing NICHT (Wortgrenzen-Disziplin passt), aber Reclaim/Externe-Caret-Sprünge
   müssen den Cache korrekt kürzen (LCP über den echten Editor-Text, nicht über AdaptKeys
   internen Spiegel).
5. **Amber/Agreement/Merge bleibt modellagnostisch** (Befund-11-Grundlage): Modell-Folgewörter =
   LLM-only = amber; Fenster-Treffer = Agreement-Boost weiß. Der Parser bekommt die Roh-Fortsetzung
   (erste Wörter = Kandidaten) — der finding-10-Parser bleibt im Kern.
6. **FIM (V2):** streng hintanstellen — seltenes UX, eigener Cache-Modus, Voraussetzung
   FIM-Special-Tokens im Modell-Vokabular (Qwen3-Base hat KEINE FIM-Tokens! FIM ggf. über ein
   Qwen3-Coder/FIM-Checkpoint oder als selbst trainierte Lösung — kritisch prüfen, ggf. V2
   streichen).
7. **Battery/Thermal:** n_threads=4 auf Performance-Kernen pro Sync — Spin-Down-Policy klären.
8. **SmolLM2-Entfernung (ersatzlos, erst NACHdem Qwen3 läuft):** MODEL_URL/MODEL_URL_LARGE +
   beide Download-Buttons + 32-Locale-Strings, assets/tier3 (vocab.json/merges.txt — GGUF trägt
   den Tokenizer selbst), OnnxCausalLmSession (position_ids/fp32/Dims-Ableitung/Early-Stop),
   Tier3TokenizerParser/Loader/VocabJson/ByteLevel/Fp16, und die ORT-Abhängigkeit
   (libs.onnxruntime.android) selbst, wenn — wie zu prüfen — der Tier-3 der einzige ORT-Nutzer ist
   → APK schlanker, F-Droid einfacher. Die F-Droid-Rezept-Anpassung (NDK-Build) dafür einkalkulieren.

## 5. Offene Fragen für die Plan-Diskussion mit dem Nutzer

- Modellgröße: 0.6B Q4_K_M (~430 MB) als Start, 1.7B (~1,1 GB) als Qualitätsstufe — beides
  anbieten (zwei Download-Buttons bleiben) oder nur eine?
- llama.cpp-Anbindung: eigene schlanke JNI-Schicht (nur decode/seq-Primitive) vs. eine bestehende
  Wrapper-Library — F-Droid-Reproduzierbarkeit und Wartung abwägen.
- LLM-Prefix-Completion: Refine ersetzen, beimischen, oder (Empfehlung) erstmal nur Next-Word und
  die Completion später — die Tier-1-Engine ist stark und bewährt.
- FIM: V2 wie geplant, oder streichen (Qwen3-Base ohne FIM-Tokens)?
- Update-Pfad für Bestandsinstallationen: 360M-User müssen das Modell entfernen + das GGUF neu
  laden (~430 MB) — Migration-Hinweis auf dem Modell-Screen.

## 6. Nächste Schritte im CHIP

1. GGUF-Quelle + Lizenz verifizieren (HF: Qwen3-0.6B-Base GGUF-Konversionen, z. B. bartowski/
   LM-Studio-Konversionen — Apache-2.0 der Basis muss auf die Konversion durchschlagen).
2. Plan-Dokument nach Konvention anlegen: Nummer aus `doc/books/AdaptKey-Topics.md` (nächste
   freie D-Nummer!) holen, `doc/plan/README.md`-Lifecycle beachten, Status OFFEN.
3. Den konkreten Integrationsplan (llama.cpp-Bindung, NwpController-Schnittstellen,
   Tier3-Naht-Schnitte, Entfernungsliste, Migration, Tests) dem Nutzer zur DISKUSSION vorlegen —
   Implementierung erst nach Freigabe.
4. Erst-Implementierung dann in eigenen Bumps (Regeln: rules/version-bump.md).
