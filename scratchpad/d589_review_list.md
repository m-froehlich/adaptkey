# D-589 (Verb Tail Decision) — Review-Liste vor dem Datensweep

**Runde:** M9/D-589 — Purge der nie attestierten freq-1-Verbformen (`dictionary-quality-next-level.md`, §3-M9, Entscheidung §4-2: Purge + M10-Erbe).
**Grundlage:** D-462-Rest (B1/B2-Analyse, gemintete nie attestierte Formen), Plan §1.9. Stand heute (2026-11-29), **vor** dem Sweep gemessen.

## Befund (vermessen auf `dictionaries/de/dict.tsv`)

| Messgröße | Wert |
|---|---|
| dict-Zeilen gesamt | 189.586 |
| Zeilen mit Frequenz ≤ 1 | **5.372** — davon **100 % VERB** (Planmaß 2026-11-26: 5.591; D-586 hat inzwischen gemintete Falschformen entfernt und echte Formen angehoben — die Klasse ist die gleiche, die Zahl geschrumpft) |
| davon mit Lemma-Spalte | 4.131 (ohne: 1.241) |
| Bigramm-Rows, die Tail-Wörter berühren | **9** — exakt die D-584-Chat-Leiter `du → arbeite/bleib/geh/kenn/lern/ruf/trink/wart/zahlst` (Masse 100–260) |
| Zeilen außerhalb des Tails mit Lemma-Ziel im Tail | **0** (der Purge erzeugt keine verwaisten Lemma-Links) |
| Golden-Set-Fälle, die Tail-Wörter berühren | **0** (Schnitt der 239 Fälle mit dem Tail: leer) |

## Beschlossene Aktionen (Freigabe im Chip)

1. **Purge: 5.363 Zeilen** fliegen (5.372 − 9 Ausnahmen). Klassen-Entscheidung §4-2, keine
   zeilenweise Sprach-Review — echte seltene Formen (`kämen` 52, `gegangen`-Klasse) bleiben
   ohnehin über Frequenz 1 hinaus im dict und bekommen ihr Chip-Erbe in M10/D-590.
2. **9 Ausnahmen: behalten + anheben** — die D-584-Chat-Leiter attestiert diese Formen mit
   kuratierten `du →`-Bigrammen; Purge würde die Paare verwaisten (Gate-Fail) und D-584s
   Next-Word-Arbeit rückabwickeln. Anhebung nach der D-584-Add-Regel `freq = max(Bigramm-Masse, 200)`:
   `kennst` 260; `arbeitest`, `bleibst`, `gehst`, `lernst`, `rufst`, `trinkst`, `wartest`, `zahlst` → 200.
   Oberflächen-/Lemma-Form bleibt byte-gleich (keine neuen Lemma-Links — das ist Q03/Q06-Territorium).
3. **Bigramm-Erhalt:** die 9 `du →`-Rows bleiben gültig (Ziele bleiben bekannt); keine weitere
   Bigramm-Änderung, Orphans bleiben 0 (Gate prüft).
4. **Ledger (Regel-6-Reihenfolge):** neue Klasse **Q17 „verb-tail purge“** (Gewicht 3, core y;
   de `x`; en `n` — das gebündelte EN hat keinen geminteten Verb-Schwanz: 654 freq≤1-Reste,
   649 davon ADJECTIVE, D-568..D-576 haben die Klasse geprunt; übrige Sprachen `-`) → de Q 37 → **40**,
   `DEFAULT_CORE_MISSING` +Q17, el-Kernfehlerliste +Q17, en bleibt Q21/{Q07,Q12}.

## Folgen im Zahlengerüst

- dict 189.586 → **184.223** Zeilen; bigram.tsv unverändert 78.254 Rows.
- version.txt de 59 → **60**; Catalog de 60/Q40; Pack-Rebuild (`build_zip.py`) + Byte-Verify;
  gehosteter Push = der eigene git-Push (language-packs/, D-580/M8-Pin).
- Golden-Set Vorher (heute gemessen, = D-588-Stand): greeting 96 @1, particle 100, gap_lexicon 100,
  compound 75/91/100, contraction 20/70/90, chip_pin 100, silent typo_chat 1,00/0,68,
  typo_common 0,78/0,70, silent_pinned 2/2, safe_known 46/46, veto_en 8/8, blacklist_waiver 2/2,
  umlaut 10/10, nextword_chat @12 100. **Nachher muss alle Floors halten** (die Runde wirkt am
  langen Ende — Junk-Chips weg, kein Harness-Fall berührt).

## Stichproben aus der Purge-Menge (alphabetisch gestreut)

`abenteuere`/`abenteuerst`/`abenteuert` (Plan-Beispiele) · `abendgegessen`→`abendessen` ·
`abgeflaut`→`abflauen` · `abgeflossen`→`abfließen` · `abgegangen`→`abgehen` · `abgeglitten`→`abgleiten` ·
`durchrost` · `hinaufgetragen` · `zurückbezahlt` — charakteristisch: Partikel-/Präfix-Paradigma-Formen
mit Frequenz 1, teils ohne Lemma-Link, nie attestiert (D-462-Minting).

**Nicht betroffen:** der Archaik-Rest `aßt`/`buk`/`wob`/`gor` ist seit M1 entfernt und in der
Gate-Denylist verankert (D-206-Politik, verifiziert: nicht mehr im dict, nicht im Purge-Satz).

## Offene Punkte für die Chip-Freigabe

- **Aktion 1+2+3+4 wie beschrieben freigeben?** (Abweichung zur Planzahl 5.591→5.372 dokumentiert:
  gleiche Klasse, D-586-Vorarbeit.)
- Die 9 Keeper-Anhebungen sind die einzige inhaltliche Abweichung zur Plan-Formulierung
  („alle fliegen“) — begründet mit D-584s kuratierten Bigrammen; Alternative wäre Purge inkl.
  der 9 Rows samt Bigramm-Weglöschen (rückt D-584s nextword-Arbeit an einer Stelle zurück).
