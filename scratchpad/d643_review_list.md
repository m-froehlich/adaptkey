# D-643 — Review-Liste: de-Stock-Continuation-Casing (Entscheidungsdokument)

Census vom 2026-12-07 (`scratchpad/d643_stock_casing_census.py`, read-only; Rohdaten
`d643_census_class_a.tsv` / `d643_census_class_b.tsv` / `d643_census_class_c.tsv`).

## Census-Zahlen

- dict.tsv-Zeilen: 480k+ (de), Fold-Keys ~470k; bigram.tsv ~5,2 Mio. Zeilen
- **Klasse A (kleingeschriebene NOUN-only-Surface): 0 Treffer** — die Stock-Nomen sind korrekt
  großgeschrieben; nichts zu reparieren.
- **Klasse C (Fortsetzungen ohne jeden dict-Eintrag, floor 20): 0 Treffer** — die MSCI-Klasse
  (roher Klein-Wkey mangels Eintrag) existiert im Stock nicht; die Korpusqualität reicht aus.
- **Klasse B (kleine Nicht-Noun-Surface mit Determiner-Slot-Evidenz ≥ 20): 2.030 Treffer**, aber die
  Sichtung (Top nach det_total inkl. Mittelklasse 100–600) zeigt ausnahmslos korrekt kleine
  Adjektiv-/Ordinal-/Numerale-Inflektionen („zweiten", „meisten", „großen", „neuen", „französischen")
  und Partikeln („wohl", „inzwischen", „eher", „sowohl", „wegen"). Kein einziger weiterer
  Homograph-Kandidat aus der gezielten Liste (leid, wert, schuld, angst, macht, frieden, folge, teil,
  zeit, leben, …) trägt eine fehlende Nomellesung — alle tragen NOUN-Anteile oder sind korrekt.

## Entscheidungsvorlage: genau eine Reparatur

| wkey | Stock heute | Befund | Vorschlag |
|---|---|---|---|
| `dank` | `dank 945 OTHER` | Konposition belegt den Fold-Slot; das Substantiv „Dank" fehlt komplett. Evidenz: `vielen→dank` 600 (der gemeldete Fall), „zum dank"/„als dank"-Kontexte, Determiner-Slot-Evidenz 600. | Surface „**Dank**", Tags `NOUN,OTHER` (Nomellesung gewinnt den Fold-Slot; die Konposition bleibt als eigener Key-As-typed-Commit und über §6-Regel 4 unangetastet) |

- Begründung NOUN,OTHER statt NOUN-only: die Konposition ist eine echte zweite Lesart; ein rein
  noun-only Eintrag würde §6-Regel 3 (force-capitalisation) auf JEDE Tippung von „dank" anwenden —
  auch auf die Konposition. NOUN,OTHER = §6-Regel 4 (mehrdeutig: keine Auto-Kapitalisierung),
  die Chip-Surface ist aber die korrekte „Dank".
- Folgewirkung: „Vielen " → Chip „Dank" für jeden Nutzer ohne persönliche Evidenz (der Stock-only-
  Test pinnt genau das). Die gelernten „Dank"-Overrides bestehender Geräte werden nach dem
  Pack-Update von D-639 (Chip 8) als stockgleich aufgeräumt — geplant, gewollt.
- Keine anderen Reparaturen vorgeschlagen: Klasse A/C leer, Klasse B nur Rauschen.

## Auslieferung nach deiner Entscheidung

`dictionaries/de/dict.tsv` Zeile 2298 `dank	945	OTHER` → `Dank	945	NOUN,OTHER`
+ `dictionaries/de/version.txt` 64 → 65 (D-334-Reseed beim Pack-Update), Catalog-Notiz,
Data-Commit getrennt vom Code.

**Keine dict.tsv-Änderung geschieht vor deiner expliziten Zustimmung.**
