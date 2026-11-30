# -*- coding: utf-8 -*-
# D-586: generate the review list (scratchpad/d586_review_list.md) from the decisions.
# Read-only: computes raise targets = max(freq, ceil(worst_safe_freq/75)) per rare side
# from the actual scan, classifies, and writes the human-reviewable list.
import math
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from d586_decisions import REMOVE, EXEMPT, REASONS_RAISE, NAME_RAISE  # noqa: E402
sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "dictionaries"))
from confusables_scan import scan  # noqa: E402

AGGRESSIVE_BAR = 0.70
root = Path(__file__).resolve().parents[1]
dict_path = root / "dictionaries" / "de" / "dict.tsv"

rows = {}
for line in dict_path.read_text(encoding="utf-8").splitlines():
    parts = line.split("\t")
    if len(parts) >= 2:
        rows[parts[0]] = (int(parts[1]), parts[2] if len(parts) > 2 else "",
                          parts[3] if len(parts) > 3 else "")

# the deliberate D-583 register floors among the rare sides
REGISTER = {"uns", "eins", "eig", "ey", "et", "wa", "hab"}

silent = [f for f in scan(str(dict_path), "qwertz", 1) if f[0] >= AGGRESSIVE_BAR]
by_rare = {}
for score, risky, rf, safe, sf in silent:
    by_rare.setdefault(risky, []).append((score, safe, sf))

raises, removes, exempt = [], [], []
missing = []
for rare, partners in by_rare.items():
    if rare in EXEMPT:
        exempt.append((rare, partners))
        continue
    if rare in REMOVE:
        removes.append((rare, partners))
        continue
    if rare not in rows:
        missing.append(rare)
        continue
    worst = max(sf for _, _, sf in partners)
    target = max(rows[rare][0], math.ceil(worst / 75))
    if rare in NAME_RAISE:
        kind = "name"
    elif rare in REGISTER:
        kind = "register"
    elif rare[0].isupper():
        kind = "word"
    else:
        kind = "word"
    raises.append((rare, rows[rare][0], target, kind, partners))

raises.sort(key=lambda x: (x[3], -(x[2] - x[1])))
removes.sort(key=lambda x: x[0].lower())

lines = []
lines.append("# D-586 Review-Liste — DE-Konfusables-Audit (M6, EN-D-573-Präzedenz)\n")
lines.append(f"Stand: 2026-11-29, `dictionaries/de/dict.tsv` (Post-M5/D-584/D-583), QWERTZ-Scan.\n")
lines.append(f"Stille-Klasse (Score >= 0.70 = AGGRESSIVEs autoApplyThreshold): {len(silent)} Paare, "
             f"{len(by_rare)} verschiedene seltene Seiten.\n")
lines.append(f"Entscheidung je seltener Seite: **RAISE {len(raises)} · REMOVE {len(removes)} · "
             f"EXEMPT (Blacklist) {len(exempt)}**.\n")
lines.append("Raise-Formel: `newFreq = max(altFreq, ceil(sichereFreq/75))` gegen den "
             "höchstfrequenzten stillen Partner → Ratio <= 75 → Score <= 0.695 < 0.70 "
             "(unter CAUTIOUS/MEDIUM/AGGRESSIVE; Bump <= 1,33 % des Rivalen). "
             "Quelle der Schwellen: `AutocorrectAggressiveness.kt` (D-353-Kalibrierung).\n")
lines.append("Namen-Linie (DE behält Eigennamen als Klasse — Anna/Karl/Berlin-Präzedenz): "
             "echte/plausibel getippte Namen (Ort, Fluss, Person, fiktiv) werden angehoben, "
             "egal wie obskur; entfernt werden nur EN-Wörter, fremde *Wörter* (keine Namen), "
             "archaische Schreibungen, Fragmente und gemintete *falsche* Verbformen.\n")

lines.append("\n## RAISE (Anhebungen)\n")
lines.append("| Oberfläche | alt | neu | Klasse | schlimmste Partner (Score→Wort(Freq)) |")
lines.append("|---|---|---|---|---|")
for rare, old, target, kind, partners in raises:
    ps = "; ".join(f"{s:.2f}→{safe}({sf})" for s, safe, sf in partners)
    lines.append(f"| {rare} | {old} | {target} | {REASONS_RAISE[kind].split(' - ')[0]} | {ps} |")

lines.append("\n## REMOVE (Entfernungen)\n")
lines.append("| Oberfläche | Freq | Grund | stiller Partner |")
lines.append("|---|---|---|---|")
for rare, partners in removes:
    ps = "; ".join(f"{safe}({sf})" for _, safe, sf in partners)
    lines.append(f"| {rare} | {rows[rare][0] if rare in rows else '?'} | {REMOVE[rare]} | {ps} |")

lines.append("\n## EXEMPT (bestehende Blacklist, unverändert)\n")
for rare, partners in exempt:
    ps = "; ".join(f"{s:.2f}→{safe}({sf})" for s, safe, sf in partners)
    lines.append(f"- `{rare}` — auf `GermanRules.bundledConfusablesBlacklist()` "
                 f"(= due/sue/ddr/aks; sue/ddr/aks sind gar keine dict-Zeilen): {ps}")

lines.append("\n## Nebenbefunde (dieser Runde nicht zugeordnet, dokumentiert)\n")
lines.append("- `waer`→`war` (folded cost 0, keine Substitution) ist kein Konfusables-Paar im "
             "Scan-Sinn — bleibt das dokumentierte M5/M7-Kalibriermaterial (D-582-Fund).")
lines.append("- Die SAFE-Seiten `siebst`(1520)/`siebtest`(1520) sind gemintete FALSCHformen "
             "(korrekt: siehst) — keine stillen Risiken als seltene Seite, aber Junk-Zeilen "
             "für eine künftige Datenrunde.")
lines.append("- EN-Funktwort-Leakage im DE-Bestand als Klasse sichtbar (`on` 1085, `do` 437, "
             "`his` 128, `over` 181, `feet`, `well`, `bare` …): hier entfrachtet, `over` "
             "(„es ist over“) und `com` (TLD, M1-Keep-Klasse) bleiben als gehobene Wörter.")
lines.append("- Golden-Set-Fall `greeting/chip ger→gerne` ist Präfix-Completion; die "
             "Entfernung der Junk-Zeile `ger` berührt die Erwartung nicht (im Nachher geprüft).")

lines.append("\n## Nach der Freigabe angewendet\n")
lines.append("1. Raises/Removes in `dictionaries/de/dict.tsv` (ein Skript aus dieser "
             "Entscheidungsdatei, deterministisch).")
lines.append("2. Re-Scan: **0 Paare >= 0.70 außerhalb der Blacklist**; Gate grün (de "
             "`--capitalises-nouns`, en `--lang en`); `lemma_check` keine neuen Waisen; "
             "Neu-Gate-Check CONFUSABLES-Invariante.")
lines.append("3. Golden-Set: Kalibrierfälle (`aks`→`als`, `konnen`→`können`, `kannen` "
             "kein Eingriff, `dur`/`mut` bereits gepinnt) + Kopfpaare als `no_silent` "
             "(`werfen`, `hab`, `gebt`, `uns`, `wen`, `wem`, `liebt`, `küssen`, `heben`, "
             "`wessen`, `wich`, `ey`, `eig`, `eins`, `wa`, `et`) — Vorher/Nachher in die History.")
lines.append("4. Ledger Q10 de: `-` → `x` (de 34 → 37, Core → coreMissing aller anderen "
             "Einträge weit), version.txt 58 → 59, Pack bauen + byte-verifizieren, "
             "LanguagePackCatalog de 59/Q37 (+ coreMissing), `quality_score.py --check` + "
             "PackQualityLedgerTest.")
lines.append("5. Komplett-Suite grün, APK, Version-Bump 1.3.41 → 1.3.42 (641 → 642), "
             "History §600, Progress D-586, Plan-Statuskopf. Push durch dich (published "
             "zugleich de-Pack 59 aufs gehostete Archiv — D-580-Disziplin).")

out = Path(__file__).resolve().parent / "d586_review_list.md"
out.write_text("\n".join(lines) + "\n", encoding="utf-8")
print(f"raises={len(raises)} removes={len(removes)} exempt={len(exempt)} missing={missing}")
print(f"written: {out}")
top = raises[:12]
for r, o, t, k, _ in top:
    print(f"  top-raise {k}: {r} {o} -> {t}")
