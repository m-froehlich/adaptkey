# D-592 Buchungs-Audit (M12) — M1–M11 ↔ Qualitäts-Ledger

Stand: 2026-11-29 · Chip: Wörterbuch-Runden/D-592 · Basis: HEAD c0256a4e, Ledger-Stand `dictionaries/quality_ledger.tsv`, History §581–§605, Guide §7b–§7d.

## Teil 1: Buchungs-Audit M1–M11 — alles gebucht oder dokumentiert unbelegt

| Maßnahme | Klasse | de | en | Buchungs-Evidenz | Verdict |
|---|---|---|---|---|---|
| M1 (D-581) Markup-Sweep | Q09 | x | x | retrospektiv gebucht (Ledger landete erst D-597); Quellenzeile nennt D-581 | ✓ |
| M2 (D-582) Golden-Set | — | — | — | bewusst keine Buchung: reiner Prozess (§7c Regel 7, M12-Sektion, D-597-Stub) | ✓ dokumentiert |
| M3 (D-583) Register+Kontraktionen | Q08+Q12 | x | – | in-round (Pack 57: „Q08 + Q12 booked de 26 → 34“) | ✓ |
| M4 (D-584) Bigramm-Revision | Q11 | x | x | in-round (Pack 56, de 23→26, en 18→21) | ✓ |
| M5 (D-585) Register-Verfahren | — | — | — | „This section itself books nothing“ (§7d Regel 7) | ✓ dokumentiert |
| M6 (D-586) Konfusables-Audit | Q10 | x | – | in-round (Pack 59, 34→37) | ✓ |
| M7 (D-587) Veto-Schwelle | — | — | — | Code-Runde ohne Buchung (Commit: „no ledger booking, §7c rule 7“) | ✓ dokumentiert |
| M8 (D-588) Deployment-Pins | — | — | — | Test-/Stamp-Runde, bucht nichts | ✓ dokumentiert |
| M9 (D-589) Verb-Tail-Purge | Q17 | x | n | de in-round (Pack 60, 37→40); en `n` dokumentiert (Guide Q17 Regel 6: 654 freq-1-Rest, 649× ADJECTIVE — andere Klasse) | ✓ |
| M10 (D-590) Lemma-Erbe | — | — | — | Runtime-Code, gilt sprachgleich, keine Buchung (Regel 7) | ✓ dokumentiert |
| M11 (D-591) EN-Colloquial | Q12 | – | x | in-round (21→26, Reseed 6, Catalog-Kopie) | ✓ |

**Score-Gegenprobe:** de-Spalte = 40 ✓ (Pack 60 · Q40, History §603); en-Spalte = 26 ✓ (`BUNDLED_ENGLISH_QUALITY = 26`, v6 · Q26, §605); `quality_score.py --check` OK (17 Klassen, 32 Spalten, Zellen wohlgeformt). Beide Gate-Cuts PASS (de `--capitalises-nouns`: Denylist/Typability/lowercase-NOUN/Bigramm-Hygiene 78.254 Rows/Konfusables-Invariante 3.475 Paare; en `--lang en`: inkl. D-591-Colloquial-Floors).

## Teil 2: Funde

### F1 — Buchungslücke: Q13 en (Korrektur vorgeschlagen: `-` → `x`, retroaktiv)

D-513 Phase E (fc6006fc, 2026-11-05) hat die **gebündelte EN-Asset-hints.tsv selbst umgeschrieben**:
`b=*;c=÷;d=°;e=€;f=ƒ;h=#;m=-;n=+;p=π;q=@;v=/;x=×` → `a=;o=;u=;s=` (4 Removal-Marker; „the umlauts
never reach the English page“). Das ist exakt die Q13-Klasse („drop stale German-derived symbols“),
live konsumiert (EN ist QWERTY → `consumesLatinHintOverlay`), Datei steht heute noch so. Die
D-597-Archäologie leitete en's Startwerte aus den EN-Plan-Entry-Kommentaren ab — der gebündelte
Hint-Umzug hat keinen Catalog-Entry und wurde verpasst. **Echte Buchungslücke, nicht „nothing to
apply“** (anders als az, dessen Hints reform-konform geboren wurden).

Konsequenz: en-Spalte 26 → 27 → `BUNDLED_ENGLISH_QUALITY` 26 → 27 **im selben Commit**
(Pin: `PackQualityLedgerTest`); kein Pack/Reseed/App-Bump (Anzeige-/Pin-Konstante, fährt mit dem
nächsten Build). Nebenbei: die Core-Aufzählung im KDoc (LanguagePackCatalog.kt:84) nennt
„Q01/Q02/Q08/Q09/Q11/Q12/Q14“ und übersieht Q10 (D-573) — wird mitgezogen.

### F2 — Doku-Note: de Q05 bleibt `-` (Guide-Satz vorgeschlagen)

de ist Kapitalisierungssprache: ein bare NOUN ist die **gewollte** Tagging-Form (D-464) — die
Q05-Retrofit-Klasse trifft de per Konstruktion nicht. Hauskonvention der Klasse ist „book nothing“
(wie az bei Q13), also keine Zelländerung — aber die Q05-Guide-Sektion bekommt einen Satz, der de's
`-` erklärt, damit kein künftiger Spalten-Lese die Zelle für offenen Scope hält.

### F3 — Ledger-Kopf-Beispiel korrekt (Kommentar-Änderung)

Die Kopf-Regel Zeile 10–11 zitiert „az's reform-conform hints for Q13“ als `n`-Beispiel — die
Q13-az-Zelle steht aber auf `-` (die Q13-Sektion bucht solche Fälle bewusst nicht). Der einzige
tatsächliche `n`-Fall der Tabelle ist Q17/en. Vorschlag: Kopf-Beispiel → Q17/en
(nur Kommentar, keine Zell-Semantik).

### Beobachtungen (ohne Änderung, verzeichnet)

- **en Q03/Q04/Q06/Q07 `-` = offen, sichtbar gehalten:** en hat kein Lemma-FORMAT (3 Spalten) —
  Q03/Q06 fehlt das Substrat, Q04 die Paradigma-Quelle; Q07 en ist explizit anerkannt offen
  („Offen bleibt für en nur Q07“, §605). Künftige Rundenmaterial, bleibt im Spalten-Lese sichtbar.
- **Q13 az/el/ru/sr/uk `-`** konsistent mit Guide (az konform geboren; el/sr/ru/uk ohne hints.tsv).
- **Q13 ro/uz `-`**: in deren eigenen Rollout-Runden verifizieren (hints.tsv vorhanden? verfeinert?).
- Golden-Set/Gates: Vorher-Lauf dieser Runde (GermanChatEvaluationTest + beide Pin-Tests) —
  Nachweis Nachher=Nachher nach der Buchung.

## Teil 3: Rest der Runde (nach Freigabe)

Ledger + Konstante + Guide/Kopf korrigieren → `quality_score.py --check` + `PackQualityLedgerTest`
+ `DeploymentPinsTest` Nachher → Plan (M12/§5/Status DONE), `git mv` Plan → done/, History §606,
Progress D-592 → eigener Commit.
