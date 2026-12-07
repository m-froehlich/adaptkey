# AdaptKey — Plan: Mini-LLM für Next-Word-Chips (Casus) — Design-Diskussion + Ausbau

**Status: OFFEN — Planung (2026-12-07); Reihenfolge-Chip 10 von 10 (die größte Runde, bewusst zuletzt).
Diskussionsplan: die Fragen in §2 zuerst mit dem Nutzer klären, dann M1/M2/M3 bauen.**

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

---

## 0. Kurzfassung

- **Erstbefund (gegen die Sorge "wird gar nicht verwendet"):** das LLM IST verdrahtet und aktiv — aber
  ausschließlich für Composing-Refine (Completion-Vorschläge + §6-Kapitalisierungs-Proposal +
  Wortfamilien). **An den Next-Word-Chips beteiligt es sich NICHT**: der stärkste Hebel (leeres Composing =
  der Next-Word-Moment) ist LLM-frei. Die Wahrnehmung ist also fast korrekt — nur eben "fast".
- Diese Runde ist bewusst **Design-erst**: §2 klären, dann die Meilensteine bauen (realistisch 3–5 Sessions,
  je eigener Bump).
- Akkuschutz: neues Setting "LLM-Wortvorschläge" (Name im Call) + Batteriesparmodus-Pause; philosophischer
  Konflikt (LLM bleibt dauerhaft wichtig) wird bewusst angenommen und dokumentiert — der Nutzer hat den
  Trade-off selbst benannt.
- **Feature-Tip: ja (M1)** — armiert bei der ersten Annahme eines LLM-getriebenen Next-Word-Chips.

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

## 3. Meilensteine (nach den Calls)

- **M1 — Next-Word-Verdrahtung:** Anfrage am Wortende (leeres Composing, Kontext über den bestehenden
  Lookback), async; Outcome durch denselben `applyTier3Outcome`-Kanal mit Next-Word-Suggestions; Merge +
  Lern-Signal (angenommene Chips lernen Bigramme — genau der Selbstverstärkungs-Effekt, den der Nutzer
  will); FeatureTipId neu + 32-Locale-String via Scratchpad-Skript (D-559-Präzedenz).
- **M2 — Setting + Akku:** neuer Switch End-to-End (D-618-Präzedenz: SuggestionConfig/SettingsStore/
  SettingsMapper/XML/32-Locale-Strings/Export), Batteriesparmodus-Pause, Diagnose-Zeilen (Anfragen/
  Antworten/Latenz) im bestehenden Diagnose-Kanal.
- **M3 — Familien on the fly + Export:** Familienformen aus angenommenen Chips/Continuations im
  `Tier3FamilyApplier`-Stil lernen (ohne manuelle Links zu überschreiben); Lemma-Links in den Backup-Codec
  + Stock-TSV-Export im Gelernt-Editor.

## 4. Tests

- Orchestrator-/Merger-Tests (reine JVM): Next-Word-Outcome mergt korrekt, Gates (Setting AUS / Noop /
  DISABLED / Batteriespar) erzeugen null Anfragen; Backup-Codec-Tests für Lemma-Feld; Strings-Parität
  (`UiLocaleConsistencyTest`). Vollsuite je Variante als Runden-Gate je Meilenstein.

## 5. Docs, Nummern, Commits, Version

- Topics-Zeile D-641 im Einführungs-Commit gebucht; je Meilenstein History § + Progress.
- **`rules/version-bump.md` lesen und befolgen:** je Meilenstein ein eigener Abschluss-Bump als eigener
  Commit nach grünem Build (Zahlen aus `app/build.gradle.kts` ablesen).
- Plan nach Abschluss aller Meilensteine per `git mv` nach `done/`, Status-Header anpassen.
- Gerät: "Ich habe den" → Chip mit akkusativisch-maskuliner Fortsetzung; Annahme lernt das Bigramm; Tip
  erscheint einmal; im Batteriesparmodus keine LLM-Anfragen (Diagnose belegt es).
