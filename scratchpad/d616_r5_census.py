# -*- coding: utf-8 -*-
# D-616.5 (Runde 5, Q04/en) - Quellen-Census, REPORT-ONLY (schreibt nichts).
#
# Frage des Plans (english-ledger-catch-up.md §3.3): was deckt der D-422-Mint
# (merge_wiktionary.py, §322-Konvention) für die verlinkte Hälfte bereits ab, wo steht
# der Rest? Dazu Ratio-Sanity-Checks je Guide Q03/Q04: ein unmögliches Ratio ist ein
# gefundener Bug, keine Zahl zum Ausliefern.
#
# Methode: die Matching-Logik von merge_wiktionary.py wird ZEILENGENAU wiederspielt
# (D-CASE-GUARD: exakter Case-Match, nie "smart"; Kollisionsregel: Form existiert bereits
# -> nie minten; Case-Kollision -> nie minten; Invarianten form==lemma -> nie minten).
# Die committeten wiktionary_*.tsv-Extrakte sind die Review-Ground-Truth (D-616.3-Präzedenz).
# Deterministisch, seed-frei. Kein Schreibzugriff auf Repo-Dateien.
import collections
import statistics
import sys

DICT = "app/src/main/assets/en/dict.tsv"
EN = "dictionaries/en"

# D-422-Original-Ratios (History §368) - Referenz für die Sanity-Checks.
D422 = {"noun": 0.407, "verb": 0.484, "adjective": 0.066}
DE_S322 = {"noun": 0.355, "verb": 0.417}  # deutscher cross-language sanity check (§322)


def load_dict(path):
    rows = []
    by_exact = {}
    by_lower = {}
    dup_lower = 0
    for line in open(path, "r", encoding="utf-8"):
        line = line.rstrip("\n")
        if not line:
            continue
        parts = line.split("\t")
        assert len(parts) in (3, 4), f"unexpected column count: {parts!r}"
        word, freq, pos = parts[0], int(parts[1]), parts[2]
        lemma = parts[3] if len(parts) == 4 else ""
        row = {"word": word, "freq": freq, "pos": pos, "lemma": lemma}
        rows.append(row)
        if word.lower() in by_lower:
            dup_lower += 1
        else:
            by_lower[word.lower()] = row
        by_exact[word] = row
    return rows, by_exact, by_lower, dup_lower


def read_nouns(path):
    entries = []
    for i, line in enumerate(open(path, encoding="utf-8")):
        if i == 0:
            assert line.rstrip("\n") == "word\tplural", "unexpected nouns header"
            continue
        parts = line.rstrip("\n").split("\t")
        if len(parts) < 2:
            continue
        entries.append((parts[0], [parts[1]]))
    return entries


def read_verbs(path):
    entries = []
    for i, line in enumerate(open(path, encoding="utf-8")):
        if i == 0:
            assert line.rstrip("\n") == "word\ts_form\ting_form\tpast\tparticiple", "unexpected verbs header"
            continue
        parts = line.rstrip("\n").split("\t")
        if len(parts) < 5:
            continue
        entries.append((parts[0], [parts[1], parts[2], parts[3], parts[4]]))
    return entries


def read_adjectives(path):
    entries = []
    for i, line in enumerate(open(path, encoding="utf-8")):
        if i == 0:
            assert line.rstrip("\n") == "word\tcomparative\tsuperlative", "unexpected adjectives header"
            continue
        parts = line.rstrip("\n").split("\t")
        if len(parts) < 3:
            continue
        entries.append((parts[0], [parts[1], parts[2]]))
    return entries


def read_prepositions(path):
    words = []
    for i, line in enumerate(open(path, encoding="utf-8")):
        if i == 0:
            continue
        w = line.rstrip("\n")
        if w:
            words.append(w)
    return words


def pct(values, q):
    if not values:
        return float("nan")
    s = sorted(values)
    idx = min(len(s) - 1, max(0, int(round(q * (len(s) - 1)))))
    return s[idx]


def main():
    rows, by_exact, by_lower, dup_lower = load_dict(DICT)
    n3 = sum(1 for r in rows if not r["lemma"])
    n4 = sum(1 for r in rows if r["lemma"])
    print(f"== Struktur ==")
    print(f"rows={len(rows)}  3-col={n3}  4-col={n4}")
    assert len(rows) == 88744, f"row count moved: {len(rows)}"
    assert n4 == 43395, f"linked count moved: {n4}"
    assert dup_lower == 0, f"case-insensitive uniqueness violated: {dup_lower} dups"

    nouns = read_nouns(f"{EN}/wiktionary_nouns.tsv")
    verbs = read_verbs(f"{EN}/wiktionary_verbs.tsv")
    adjectives = read_adjectives(f"{EN}/wiktionary_adjectives.tsv")
    preps = read_prepositions(f"{EN}/wiktionary_prepositions.tsv")
    print(f"Quelle: nouns={len(nouns)} verbs={len(verbs)} adjectives={len(adjectives)} preps={len(preps)}")

    # ---- Pass 1: Ratio-Kalibrierung auf HEUTIGEN Daten (nur exakte Matches, Invarianten raus) ----
    ratios = {}
    for kind, entries in (("noun", nouns), ("verb", verbs), ("adjective", adjectives)):
        vals = []
        for lemma, forms in entries:
            lr = by_exact.get(lemma)
            if lr is None or lr["freq"] <= 0:
                continue
            for form in forms:
                if not form or form.lower() == lemma.lower():
                    continue
                fr = by_exact.get(form)
                if fr is not None and fr["freq"] > 0:
                    vals.append(fr["freq"] / lr["freq"])
        med = statistics.median(vals) if vals else 0.0
        ratios[kind] = (med, len(vals), vals)
        flag = ""
        if med <= 0 or med != med or med >= 1.5:
            flag = "  <<< SUSPECT (impossible ratio - investigate as a bug, do not ship)"
        d = D422[kind]
        print(f"ratio[{kind}]: median={med:.4f} (n={len(vals)})  [D-422: {d} n-ref]  "
              f"p25={pct(vals, .25):.4f} p75={pct(vals, .75):.4f} p90={pct(vals, .90):.4f} "
              f"max={max(vals) if vals else float('nan'):.3f}{flag}")

    # ---- Pass 2: Mint-Abdeckung + Kandidaten (Merge-Logik, Reihenfolge nouns->verbs->adjectives) ----
    claimed = {}  # form.lower() -> (lemma, form, kind) - Merge-Präzedenz: erste Kategorie mintet
    stats = collections.Counter()
    cand_rows = []          # (kind, lemma, form, lemma_freq, minted_freq, lemma_pos, lemma_cols)
    excl_invariant = collections.Counter()
    excl_casecoll = collections.Counter()
    lemma_side = collections.Counter()
    lemmas_by_kind = collections.Counter()
    for kind, entries in (("noun", nouns), ("verb", verbs), ("adjective", adjectives)):
        med = ratios[kind][0]
        for lemma, forms in entries:
            lr = by_exact.get(lemma)
            if lr is None:
                if lemma.lower() in by_lower:
                    lemma_side[f"{kind}_lemma_casecoll"] += 1
                else:
                    lemma_side[f"{kind}_lemma_absent"] += 1
                continue
            lemmas_by_kind[kind] += 1
            stats[f"{kind}_matched_lemmas"] += 1
            for form in forms:
                if not form or form.lower() == lemma.lower():
                    excl_invariant[kind] += 1
                    continue
                fr = by_exact.get(form)
                if fr is not None:
                    stats[f"{kind}_form_present"] += 1
                    continue
                if form.lower() in by_lower or form.lower() in claimed:
                    excl_casecoll[kind] += 1
                    continue
                claimed[form.lower()] = (lemma, form, kind)
                minted = max(1, round(lr["freq"] * med))
                cols = "4" if lr["lemma"] else "3"
                cand_rows.append((kind, lemma, form, lr["freq"], minted, lr["pos"], cols))
                stats[f"{kind}_form_absent_cand"] += 1

    print(f"\n== Mint-Abdeckung (Lemmata exakt in dict.tsv) ==")
    for kind in ("noun", "verb", "adjective"):
        matched = stats[f"{kind}_matched_lemmas"]
        present = stats[f"{kind}_form_present"]
        cand = stats[f"{kind}_form_absent_cand"]
        inv = excl_invariant[kind]
        cc = excl_casecoll[kind]
        absent_side = lemma_side[f"{kind}_lemma_absent"]
        coll_side = lemma_side[f"{kind}_lemma_casecoll"]
        print(f"{kind:9s} lemmas matched={matched} (absent={absent_side}, case-coll={coll_side})  "
              f"forms: present={present} invariant-skipped={inv} case-coll-skipped={cc} ABSENT->cand={cand}")

    total_cand = len(cand_rows)
    print(f"TOTAL mintable candidates: {total_cand}")
    by_kind = collections.Counter(c[0] for c in cand_rows)
    print("candidates by kind:", dict(by_kind))
    by_cols = collections.Counter(c[6] for c in cand_rows)
    print("candidates by lemma's own column count (3-col vs 4-col):", dict(by_cols))

    # POS-Band der Kandidaten-Lemmata (Q18-Retag-Klasse sichtbar machen)
    pos_band = collections.Counter()
    for c in cand_rows:
        pos_band[c[5]] += 1
    print("candidate-lemma POS bands (top 12):", pos_band.most_common(12))

    freqs = sorted(c[4] for c in cand_rows)
    print(f"minted freq distribution: min={freqs[0]} p50={pct(freqs, .5):.0f} "
          f"p90={pct(freqs, .90):.0f} p99={pct(freqs, .99):.0f} max={freqs[-1]}")

    # Proben je Klasse (die 12 frequenzstärksten je Wortart, für die Review-Liste)
    print("\n== Proben (top je Klasse, nach minted freq) ==")
    for kind in ("noun", "verb", "adjective"):
        sub = sorted([c for c in cand_rows if c[0] == kind], key=lambda c: -c[4])[:12]
        print(f"-- {kind} --")
        for k, lemma, form, lfq, mfq, pos, cols in sub:
            print(f"  {lemma} (freq {lfq}, {pos}, {cols}-col) -> mint '{form}' @ {mfq}")

    # 3-Spalten-Hälfte: wo steht der Rest?
    touched_words = set(by_exact.keys())
    # Wörter, die als Quelle (Lemma oder Form) in den Tabellen auftauchen (exakt verglichen)
    src_words = set()
    for entries in (nouns, verbs, adjectives):
        for lemma, forms in entries:
            src_words.add(lemma)
            src_words.update(f for f in forms if f)
    src_words.update(preps)
    three = [r for r in rows if not r["lemma"]]
    in_src = sum(1 for r in three if r["word"] in src_words)
    print(f"\n== Die 3-Spalten-Hälfte ({len(three)} rows) ==")
    print(f"davon case-exakt in den Wiktionary-Tabellen (Lemma/Form/Prep): {in_src}")
    print(f"davon außerhalb der Tabellen (Wikipedia-Korpus-Bestand):        {len(three) - in_src}")

    # Ratio-Vergleichstabelle für den Report
    print("\n== Ratio-Sanity vs. Präzedenz ==")
    for kind in ("noun", "verb", "adjective"):
        med = ratios[kind][0]
        ref = D422[kind]
        dev = (med - ref) / ref if ref else float("nan")
        print(f"{kind:9s} heute={med:.4f}  D-422={ref:.3f}  Abweichung={dev * 100:+.1f}%")

    # Kandidatenliste schreiben (scratchpad, untracked)
    out = "scratchpad/d616_r5_census.tsv"
    with open(out, "w", encoding="utf-8", newline="\n") as f:
        f.write("kind\tlemma\tform\tlemma_freq\tminted_freq\tlemma_pos\tlemma_cols\n")
        for kind, lemma, form, lfq, mfq, pos, cols in cand_rows:
            f.write(f"{kind}\t{lemma}\t{form}\t{lfq}\t{mfq}\t{pos}\t{cols}\n")
    print(f"\ncandidates -> {out} ({total_cand} rows)")
    print("REPORT-ONLY: nichts im Asset geschrieben.")


if __name__ == "__main__":
    main()
