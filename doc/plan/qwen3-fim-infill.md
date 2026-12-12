# AdaptKey — Plan: Qwen3 FIM Infill (V2) — mittige Satzeinfügungen als isoliertes Add-on

**Status: OFFEN — bewusst ZEITLICH hintanestellt (Nutzer-Entscheid, 2026-12-12): die Runde öffnet
erst nach dem ersten F-Droid-Release der Qwen3-V1 (Plan `qwen3-model-transfer.md`) und ihrem
Erfolg am Gerät. Kein Code.**

Origin: Nutzer-Entscheid im Task-Chip „Modell übertragen" (2026-12-12, Call 6): „Für's erste
sollten wir uns auf V1 (ohne FIM) konzentrieren. Denn ich will bald gerne ein neues F-Droid Release
bringen. Und das darf gerne erstmal ohne FIM sein. Ich empfehle deshalb, dass wir daraus zwei
Pläne machen, damit V1 sauber zu Ende entwickelt werden kann, dann das F-Droid-Release und danach
dann entspannt FIM." — ausgegliedert aus `qwen3-model-transfer.md`; Quellenmaterial ist V2 des
Gemini-Konzepts (`scratchpad/qwen3-gemini-konzept.md`, Spezifikation V2), adjustiert um die
AdaptKey-Nähte wie in der V1 (gleiche Kontextquelle, gleiche Invalidierungs-Disziplin, gleiche
Merge-/Amber-Naht).

## 0. Kurzfassung

- FIM (Fill-in-the-Middle) ergänzt die Next-Word-V1 um kontextsensitive Vorschläge an CURSOR-
  Positionen MITTEN im Satz: „Ich sehe einen | Hund." → „großen" — der rechte Satzteil (Suffix)
  geht als Bedingung hinein.
- Der Schritt kostet bewusst nichts im Schreibfluss: FIM ist ein SEPARATER Cache-Modus mit strengen
  Triggern; am Textende (der normale Fall) läuft ausschließlich V1 — keine Latenz-, kein Cache-
  Nachteil gegenüber V1.
- Eröffnungs-Gate (M1 hier): eine Debug-Geräteprobe entscheidet, ob das Qwen3-0.6B-Base-Modell FIM
  ÜBERHAUPT kann — die FIM-Tokens sind im Vokabular nachweislich vorhanden
  (`<|fim_prefix|>` 151659, `<|fim_middle|>` 151660, `<|fim_suffix|>` 151661, `<|fim_pad|>`
  151662; Korrektur der Handoff-Prämisse, verifiziert am offiziellen Base-Repo am 2026-12-12),
  aber ein dokumentiertes FIM-TRAINING des Base-Checkpoints existiert nicht (Qwen dokumentiert FIM
  für die Coder-Linie). Die Probe ist ein Log-Ausdruck, null Produktionscode; ihr Ausgang
  entscheidet „V2 bauen" oder „V2 ad acta (dokumentiert)".

## 1. Das Gate (Runde 1 — Debug-Geräteprobe)

- Auf dem V1-Build mit geladenem GGUF: FIM-Prompt exakt in der Konzept-Token-Reihenfolge
  `<|fim_prefix|>{links}<|fim_suffix|>{rechts}<|fim_middle|>` gegen Sätze mit klarer Einfüge-
  Grammatik („Ich fahre mit | Auto." → dem/meinem/einem; „Ich sehe einen | Hund." → großen).
- Auswertung über die Diagnose-Log-Zeile: sind die Einfügungen brauchbar (casus-passend,
  stem-stimmig), wird dieses Plan-Dokument zum V2-Bauplan ergänzt; sind sie Unsinn, wird V2
  ad acta gelegt — mit dokumentiertem Befund (die Tokens allein beweisen nichts).
- Optional zusätzlich auf derselben Probe: ein vergleichender Blick auf den nächsten freien
  Qwen3-Checkpoint (falls bis dahin ein offizielles Base-GGUF oder eine neue Generation existiert).

## 2. V2-Design (aus dem Konzept, adjustiert — nur nach bestandenem Gate relevant)

- **Trigger-Disziplin (alle vier Bedingungen gleichzeitig):** (1) rechts vom Cursor existiert Text
  im selben Satz (≥1 Wort, ≤15 Wörter), (2) gültige Einfügeposition, (3) Cursor-Pause ≥250 ms,
  (4) Modell-FIM-Tokens vorhanden (der Gate-Befund).
- **Cache-Modi:** `STANDARD_L2R` (V1, unverändert) vs. `FIM` (eigener Prefill, kein linearer
  Fortsetzungs-Cache); Wechsel sichert optional einen RAM-Snapshot des L2R-Caches (das V1-Konzept
  hält Snapshots bewusst hintan — hier sind sie der natürliche Mechanismus, ohne den der Rückweg
  ans Satzende einen vollen Re-Prefill kostet).
- **Append-Disziplin im FIM-Modus:** solange nur `textAfterCursor` konstant bleibt, ist der FIM-
  Prompt ein reines Append hinter `<|fim_middle|>` — der LCP-Mechanismus aus V1 funktioniert
  unverändert; erst eine Änderung des Suffixes (Delete vorwärts, erneuter Sprung) erzwingt den
  Neuaufbau.
- **AdaptKey-Naht (identisch zur V1):** Kontextquelle ist das eigene Satz-Fenster
  (`sentenceAlignedWindow`-Mechanik, links wie rechts geschnitten — rechts via
  `getTextAfterCursor` bis zum Satzende, im 256-Zeichen-Budget); Invalidierung immer gegen den
  echten InputConnection-Text; Merge/Amber/Gates (C-06, Setting, Batteriesparmodus, Passwortfeld,
  Crash-Guard) bleiben modellagnostisch unberührt; Rollout-Stopp zusätzlich bei
  Spezial-/EOG-Tokens (llama_vocab_is_eog).
- **Offene Designfragen für den Bauplan (erst nach dem Gate):** Amber-Semantik der Einfüge-Chips
  (LLM-only → amber, konsistent zur V1); Verhältnis zur Tier-1-Wortmitte-Engine (D-62-Familie —
  FIM-Kandidaten nur ZUSÄTZLICH oder gemischt); Extraktion des Einfügeworts aus dem Rollout
  (Komma/Satzzeichen-Schnitt); ob der Nutzer-Fallback „FIM-Aus"-Setting nötig ist.

## 3. Akzeptanzkriterien (aus dem Konzept, übernommen)

- Cursor am Textende: FIM wird NIE getriggert — keinerlei Latenz- oder Cache-Verlust gegenüber V1.
- Cursor mitten im Satz + Pause: grammatikalisch passende Artikel/Präpositionen/Adjektivformen
  unter Berücksichtigung des rechten Satzteils.
- Weitertippen an der Einfügeposition: LCP-Caching ohne erneuten Suffix-Prefill.

## 4. Docs, Nummern

- **D-653** (Topics-Zeile gebucht am 2026-12-12); die Eröffnungs-Gate-Probe dokumentiert History §
  bei Durchführung. Je Umsetzungs-Runde: eigener Bump nach rules/version-bump.md.
- Timing: nach dem ersten Qwen3-F-Droid-Release und der Geräte-Abnahme der V1 — keine Termin-
  Zusage, der Nutzer ruft die Runde.
- Push fährt immer der Nutzer selbst.
