**Status: SUPERSEDED IN TEILEN (2026-12-14, D-654, plan `llm-casus-engine.md`) + die Geräte-Runden
1-8 dokumentiert — der Modell-Transfer selbst ist abgeschlossen und Gerät-verifiziert bis
1.5.31/715; die Rolle des LLMs wurde gepivotet: die freien Next-Word-Chips sind GESTRICHEN und
die Casus-Inflektion der gelieferten Chips ist KERNBESTANDTEIL des nächsten Releases (§3.8s
Nach-Release-Parking offiziell aufgelöst). Die Umsetzung läuft im Nachfolgeplan
`llm-casus-engine.md`; die unten dokumentierten Meilensteine M1-M6 und §0-§6 bleiben die
Runtime-Wahrheit, aber der Next-Word-Task dieses Plans ist inert ab der Pivot-Runde.

Die Geräte-Runden (alle im Nutzer-Log von Google Keep verifiziert; M1-M6 wie unten, §5):
- **Gerätebefund 1+2 (History §668/§669, Fix 1.5.24-25/708-709):** die Latenz (7-19 s → das
  Rollout-Budget 12, der Prime nur die Wortende-Form, FA AUTO) und die Qualität (die
  Ġ-Wortgrenzen-Dynamik: der Kontext darf NICHT mit dem abschließenden Leerzeichen gefüttert
  werden — "eines grünen" → " Reißverschlusses…", desktop-verifiziert; der Provider trimmt die
  aligned window vor dem Sync, der Prime dieselbe Form).
- **Gerätebefund 3 (History §670, Fix 1.5.25/709):** das Echo ist MODELL-WIEDERHOLUNG, kein
  Doppel-Feed — die Hebel: der Echo-Filter im Parser + das Konfidenz-Gate im JNI.
- **Runde 710 (History §671, Fix 1.5.26/710):** der Floor 0.10 fraß die gute Klasse
  (seedTop1=0.05 war der kasus-richtige Kopf) → Floor 0.03 + der No-Word-Stall-Abbruch.
- **Runde 711 (History §672, Fix 1.5.27/711):** der Drucker-Fall pinnte den Satz-Streukram
  (die Chips [Jahrhunderts, der, sich, mit] sind die Wortpositionen 1-4 EINES Satzes) → der
  Trigramm-Loop-Filter + der Dokument-Form-Guard (desktop-verifiziert: Einzeiler =
  kasus-richtig, der Mehrzeilen-Kleber = das Echo, die Glättung WIDERLEGT).
- **Runde 712 (History §673, Fix 1.5.28/712):** das Gate fraß genau die vom Dokument-Guard
  befreiten Köpfe (conf~0.03) → das Gate FLIEGT KOMPLETT (Wahrscheinlichkeit hat keine
  Trennschärfe), Ziffern zählen als Wörter, das Refine loggt seine Antworten.
- **Runde 713 (History §674, Fix 1.5.29/713):** "auf der Stelle" pinnte den DESIGN-Fehler:
  die Chips waren EINER Fortsetzung sequenzielle Wörter → das ALTERNATIVEN-ROLLOUT (die
  besten Buchstaben-initialen Start-Token, der Wort-Erweiterungs-Index für die
  Zero-Decode-Completions, das Fragment-Verwerfen; die ms fielen auf 211).
- **Runde 714 (History §675, Fix 1.5.30/714):** "viel besser" — und die Kasus-Markierung der
  Refine-Completions (türkischen/dritten/kaufmännischen) gegen die Dict-Grundformen → die
  KASUS-VERDRÄNGUNG (tier3Weight 1.25) + der Kandidaten-Knauf (numCandidates 10 → 4, die ms
  fielen auf 211).
- **Runde 715 (History §676, Fix 1.5.31/715):** der GARBAGE ECHO (die Fragmente "dmm",
  "di'''", "ft'l'" wurden treuherzig vervollständigt und das Gewicht beförderte sie auf
  Platz 1) → das COMPLETION GATE (completionKnown über den Dictionary-Store: isKnownWord +
  der Lowercase-Fallback — unbekannte Completions fallen vor dem Merge).
- **Die Qwen2.5-0.5B-Messung (History §677, docs-only):** Kasus-Parität, KEIN
  Geschwindigkeitsvorteil (11.3 vs 10.8 ms/Token auf dem Desktop — gewichtsgebunden, beide
  Dateien ~378 MB) → der Modell-Wechsel nicht gerechtfertigt; die Datei bleibt im Inventar.

Die Modell-Evaluation daneben (Gemma licence:gemma + gated → Plan-Regel-FAIL; EuroLLM-1.7B
Apache-2.0 mit dem besten faktischen Deutsch, aber langsamer; Salamandra Apache-2.0 nur 2B/7B;
die Flach-Kontext-Grenze gilt für alle kleinen Modelle — der Kasus-Hebel ist die Inflektion,
nicht der Modellwechsel).**
