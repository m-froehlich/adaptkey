# D-584 Review-Liste 3/3 — EN-Bigramm-Refresh (Hygiene-Refresh, Aufwand klein per Plan)

EN-Bigramm: `app/src/main/assets/en/bigram.tsv`, 79.839 Rows, seit dem ersten Build nie refreshet. Full-Corpus-Rebuild bleibt dokumentierte Option (neuer Dump durch den Builder); diese Runde fährt die Hygiene + ein ADD.

## Ist-Befund

- Verwaiste Rows (runtime-gefoldet): **3.135** — 1.613 verschiedene verwaiste Wörter; darin 80 non-alpha-Rows (`köppen`, `são`, `bahá'í`, `encyclopædia` …) und die `gt`-Artefakt-Kontexte (39 Rows, `&gt;`-Rest).
- Junk-Chips live: `the → bahá'í`, `climate → köppen`, `sinn → féin`, `united → states` (Name-Kontexte) etc.

## ADD (1 Wort)

| Surface | freq | Begründung |
|---|---|---|
| Greece | 1722 | D-570-Casualty mit realer Bigramm-Masse; EN-dict führt Länder als PROPER_NOUN (France 6416, Brazil 1559) — Griechenland ist Chat-real („vacation in Greece“). |

## Bewusst NICHT re-added (D-570/D-575-Entscheidung steht)

`United` 33.718, `Gulf`, `Bureau`, `Testament`, `Isle`, `John`, `York`, `Los`, `Angeles` — alle in der Gate-Denylist („force-cap-only class … must stay gone“). Deren Bigramm-Rows (überwiegend Name-Kontexte wie `united→states`) sterben mit dem Hygiene-Drop; die Wörter bleiben weg. (Wenn du das anders entscheidest, ist `united` ADJECTIVE-Re-Add + Denylist-Entfernung ein eigener, kleiner Nachtrag.)

## DROP (3.135 − Greece-rows Rows)

- **Name-Splitter/Personen:** `york` 9572, `john` 7449, `san` 3645, `los` 3143, `william`, `james`, `charles`, `henry`, `george`, `david`, `angeles`, `paul`, `hong`, `kong`, `louis`, `alexander`, `thomas`, `robert`, `richard`, `francisco`, `jean`, `mary`, `martin`, `edward`, `peter`, `joseph`, `elizabeth`, `hitler`, `michael`, `albert`, `francis`, `arthur`, `cambridge`, `shah`, `khan`, `ibn`, `sox`, `billboard`, `ohio` …
- **LaTeX-/Markup-Reste:** `mathbf` 775, `gt`-Kontexte 39.
- **Non-alpha (80 Rows):** `bahá'í`-Zerlegungen, `köppen`, `tène`, `fáil`, `encyclopædia`, `kraków`, `josé`, `françois`, `bahá'u` …
- **Fremdsprachen-Splitter:** `são`, `tène`, `le` 1054 (frz. Artikel), `costa` 640 (Costa-Rica-Fragment), `myanmar` 43 …

Ergebnis: EN-Orphans = 0; `BUNDLED_DICTIONARY_VERSION` 4 → 5 (EN-Asset-Änderung, M8-Pin); kein EN-Pack-Push (English ist gebündelt, nie katalogisiert).
