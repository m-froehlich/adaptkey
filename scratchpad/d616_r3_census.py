# -*- coding: utf-8 -*-
# D-616.3 (Q03/en) census: classify every lemma link of the bundled EN dictionary by evidence.
# REPORT-ONLY - no dict.tsv change, no apply. Precedent: scratchpad/d616_q18_census.py (the
# Q18 round of this plan).
#
# Population: app/src/main/assets/en/dict.tsv rows with a non-empty 4th column (lemma link).
# Measurement (2026-12-01/03): 88,744 rows total; 45,307 3-col (unlinkiert = eigenes Lemma,
# de-Präzedenz D-467/D-468 - the documented format decision, NOT reformatted); 43,437 4-col
# links, of which 42,877 share their lemma's first-3 characters and 560 do not.
#
# Raw evidence: dictionaries/en/wiktionary_{verbs,nouns,adjectives}.tsv - the committed
# extraction that merge_wiktionary.py linked from (Guide Q03: every adoption is verified
# against real raw entries, never assumed to transfer). claimants(word) = every raw lemma
# whose forms table lists the word, exact case first, fold case as diagnosis. Known finding
# from the raw probes: the extraction carries real kaikki junk entries (lemma "de" claiming
# did/dein/diz/dyun, "got" claiming had, "fee" claiming feed, regularization entries whose
# lemma is itself a past form - grew/spoke/lit/fed/teeth) whose first-hit-wins selection in
# the merge-era run produced the visibly broken links (did->de, has->ha, his->hi, had->get).
#
# Mismatch classes (first hit wins; every row lands in scratchpad/d616_r3_census.tsv):
#   ACRO-PLURAL     all-caps surface inflecting an all-caps target (MPs->MP, OSes->OS shape)
#   RAW-CONFIRMED   the CURRENT target claims the word in the raw files (legit irregularia:
#                   is->be, wrote->write, feet->foot ...; junk-entry keeps and reading-choice
#                   heads carry a flag for the curation pass)
#   RAW-CONTRADICTS other raw entries claim the word - the repair class; curated target per
#                   row (did->do, has->have, had->have, fed->feed, founded->found ...), with
#                   JUNK-ONLY subflag when every claimant is itself a non-headword form row
#                   (grewed/grewing/grews->grow: only the junk "grew" entry claims them)
#   ORIGIN-UNKNOWN  no raw entry claims the word - link is a fossil of older merge-era runs;
#                   per-row fate (REPAIR to the form's own headword where that row exists and
#                   the form is a real English form - his->he is plan-named; else UNLINK =
#                   remove the wrong link, the row becomes its own lemma)
# Every row also carries: CHAIN flag (the target row itself has a lemma - Runde 4/Q06 input,
# left by design), POS-VETO flag (word tags vs target tags disjoint).
#
# Whole-population verification (the Guide Q03 shape/collision checks, against real data):
#   dangling (exact-case), fold-only targets, self-links, shapes (whitespace/slash/colon/
#   apostrophe/hyphen in word or lemma - D-447/D-448 verification), chains, cycles, POS-veto
#   count, and the big-band raw-confirmation rate (how many of the 42,877 prefix-OK links the
#   raw files confirm) with the contradicting rows written out as BIG-BAND-CONTRADICT.
import io
import random
import sys
from collections import defaultdict

sys.stdout.reconfigure(encoding="utf-8", errors="replace")

DICT = "app/src/main/assets/en/dict.tsv"
RAW = [
    "dictionaries/en/wiktionary_verbs.tsv",
    "dictionaries/en/wiktionary_nouns.tsv",
    "dictionaries/en/wiktionary_adjectives.tsv",
]
OUT = "scratchpad/d616_r3_census.tsv"

BANDS = [(0, 12, "<12"), (12, 50, "12-49"), (50, 100, "50-99"),
         (100, 300, "100-299"), (300, 500, "300-499"), (500, 10 ** 9, ">=500")]


def band(freq):
    for lo, hi, name in BANDS:
        if lo <= freq < hi:
            return name
    return "??"


def load_claimants():
    claims = defaultdict(set)   # exact-case form -> {lemma, ...}
    claims_fold = defaultdict(set)
    for path in RAW:
        with io.open(path, encoding="utf-8") as f:
            f.readline()
            for line in f:
                parts = line.rstrip("\n").split("\t")
                if len(parts) < 2 or not parts[0]:
                    continue
                lemma = parts[0]
                for form in parts[1:]:
                    if not form:
                        continue
                    claims[form].add(lemma)
                    claims_fold[form.lower()].add(lemma.lower())
    return claims, claims_fold


def main():
    claims, claims_fold = load_claimants()

    rows = []       # dict.tsv rows, order preserved
    with io.open(DICT, encoding="utf-8", newline="") as f:
        for line in f:
            line = line.rstrip("\n")
            if not line:
                continue
            p = line.split("\t")
            rows.append(p)

    words = {p[0] for p in rows}
    idx = {p[0]: i for i, p in enumerate(rows)}
    freq = {p[0]: int(p[1]) for p in rows}
    pos = {p[0]: (p[2] if len(p) > 2 else "") for p in rows}
    lemma_of = {p[0]: (p[3] if len(p) > 3 and p[3] else None) for p in rows}

    def root(w):
        # de-Präzedenz (D-467/D-468): the family key is the deepest root; the app resolves
        # exactly one hop (DictionarySuggestionProvider.lemmaFamilyRanking).
        seen = set()
        while lemma_of.get(w) and w not in seen:
            seen.add(w)
            w = lemma_of[w]
        return w


    links = [p for p in rows if lemma_of[p[0]]]
    n3 = len(rows) - len(links)

    # ---- Part A: whole-population link integrity -------------------------------
    dangling = [l for l in links if lemma_of[l[0]] not in words]
    fold_only = [l for l in links if lemma_of[l[0]] not in words
                 and lemma_of[l[0]].lower() in {w.lower() for w in words}]
    self_links = [l for l in links if l[0] == lemma_of[l[0]]]
    shapes = defaultdict(list)
    for l in links:
        w, t = l[0], lemma_of[l[0]]
        for ch, name in ((" ", "space"), ("/", "slash"), (":", "colon"),
                         ("'", "apostrophe"), ("-", "hyphen")):
            if ch in w:
                shapes["word-" + name].append(w)
            if ch in t:
                shapes["lemma-" + name].append(t)
    chains = [l for l in links if lemma_of.get(lemma_of[l[0]])]
    cycles = [l for l in links if lemma_of.get(lemma_of[l[0]]) == l[0]]
    pos_veto = []
    for l in links:
        wt = set(pos[l[0]].split(",")) - {""}
        tt = set(pos[lemma_of[l[0]]].split(",")) - {""}
        if wt and tt and not (wt & tt):
            pos_veto.append(l)

    raw_ok = raw_bad = 0
    big_band_contra = []
    for l in links:
        w, t = l[0], lemma_of[l[0]]
        if w[:3].lower() == t[:3].lower():
            if w in claims and t in claims[w]:
                raw_ok += 1
            else:
                raw_bad += 1
                big_band_contra.append((w, int(l[1]), pos[w], t))

    mism = [l for l in links if l[0][:3].lower() != lemma_of[l[0]][:3].lower()]

    # ---- Part B: the 560 mismatch rows ----------------------------------------
    out_lines = ["word\tfreq\tpos\tlink\tlinkfreq\tlinkpos\tclass\tflag\tclaimants\ttargetroot"]
    counts = defaultdict(lambda: defaultdict(int))
    for p in mism:
        w, t = p[0], lemma_of[p[0]]
        claim = sorted(claims.get(w, ()))
        claim_fold = sorted(claims_fold.get(w.lower(), ()))
        ch = bool(lemma_of.get(t))
        wt = set(pos[w].split(",")) - {""}
        tt = set(pos[t].split(",")) - {""}
        veto = bool(wt and tt and not (wt & tt))
        if w.isupper() and len(w) <= 6 and (w.endswith("s") or w.endswith("es")) \
                and w.rstrip("s") == t or (w.isupper() and w.endswith("es")
                                           and w[:-2] == t):
            klass, flag = "ACRO-PLURAL", ""
        elif claim and t in claim:
            klass = "RAW-CONFIRMED"
            flag = "junk-entry-keep" if ch and claim == [t] and lemma_of[t] else ""
        elif claim:
            klass = "RAW-CONTRADICTS"
            flag = "junk-claimant-only" if all(lemma_of.get(c) for c in claim) else ""
        else:
            klass = "ORIGIN-UNKNOWN"
            flag = "fold-claimant:%s" % ",".join(claim_fold[:4]) if claim_fold else ""
        if veto:
            flag = (flag + "+" if flag else "") + "pos-veto"
        counts[klass][band(int(p[1]))] += 1
        out_lines.append("%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s" % (
            w, p[1], pos[w], t, freq.get(t, -1), pos.get(t, "?"),
            klass, flag, ",".join(claim), root(t)))


    with io.open(OUT, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(out_lines) + "\n")

    # ---- report ----------------------------------------------------------------
    print("format: %d rows; %d x 3-col (unlinkiert = eigenes Lemma); %d x 4-col links"
          % (len(rows), n3, len(links)))
    print("integrity: dangling %d (fold-only %d), self-links %d, cycles %d"
          % (len(dangling), len(fold_only), len(self_links), len(cycles)))
    print("chains (target itself linked, Q06 input): %d" % len(chains))
    print("POS-veto (disjoint tag sets word/target): %d" % len(pos_veto))
    if pos_veto:
        print("   " + ", ".join("%s->%s" % (l[0], lemma_of[l[0]]) for l in pos_veto[:12]))
    print("shapes (D-447/D-448 against real data):")
    for k in sorted(shapes):
        print("   %-14s %4d  %s" % (k, len(shapes[k]),
                                    ", ".join(sorted(shapes[k])[:8])))
    print("big band (prefix-OK): raw-confirmed %d, NOT raw-confirmed %d (%.1f%%)"
          % (raw_ok, raw_bad, 100.0 * raw_bad / max(1, raw_ok + raw_bad)))
    if big_band_contra:
        print("   biggest NOT-raw-confirmed (top 12 by freq):")
        for w, fq, pw, t in sorted(big_band_contra, key=lambda x: -x[1])[:12]:
            print("   %s (%d, %s) -> %s   claimants: %s"
                  % (w, fq, pw, t, ",".join(sorted(claims.get(w, set()))[:6]) or "-"))
    print("")
    print("probe: teethe row %r, come row %r, he row %r, feed row %r, do row %r, have row %r"
          % (("teethe" in words), ("come" in words), ("he" in words),
             ("feed" in words), ("do" in words), ("have" in words)))
    print("")
    print("mismatch population: %d rows" % len(mism))
    header = "class".ljust(16) + "".join(b.rjust(9) for b in [x[2] for x in BANDS]) + "  total"
    print(header)
    klass_names = sorted(counts, key=lambda k: -sum(counts[k].values()))
    for k in klass_names:
        cells = "".join(str(counts[k].get(b[2], 0)).rjust(9) for b in BANDS)
        print(k.ljust(16) + cells + "  " + str(sum(counts[k].values())))
    print("")
    rng = random.Random(616)
    print("samples per class (seed 616):")
    by_klass = defaultdict(list)
    for line in out_lines[1:]:
        by_klass[line.split("\t")[6]].append(line)
    for k in klass_names:
        picks = rng.sample(by_klass[k], min(10, len(by_klass[k])))
        print("  %s (%d):" % (k, len(by_klass[k])))
        for pl in picks:
            cells = pl.split("\t")
            print("     %s(%s) -> %s  [%s] claimants: %s"
                  % (cells[0], cells[1], cells[3], cells[7] or "-",
                     cells[8] or "-"))
    print("")
    print("full census: %s" % OUT)


if __name__ == "__main__":
    main()
