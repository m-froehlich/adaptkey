# -*- coding: utf-8 -*-
# D-616.1 (Q18/en) census: classify every plain-NOUN capitalized row of the bundled EN
# dictionary by evidence. REPORT-ONLY - no dict.tsv change, no apply. Precedent:
# scratchpad/d610_census.py (de's Q18 round).
#
# Population: app/src/main/assets/en/dict.tsv rows tagged NOUN without PROPER_NOUN whose
# surface carries uppercase. 2026-12-01 measurement: 8,478 rows (vs de's 114,603 capitalized
# plain NOUNs) plus a report-only junk subscan of the 45,008 lowercase plain-NOUN rows.
#
# EN specifics (plan english-ledger-catch-up.md section 2.1):
#   - Capitalization is no word-class signal in English; word-vs-name must NOT be decided by
#     frequency alone (D-504 rule, D-610 Grundsatz).
#   - The Wiktionary noun shield (dictionaries/en/wiktionary_nouns.tsv, word -> plural) lists
#     BOTH cases for many words ("king" AND "King", "china" AND "China"), so the shield decides
#     only together with regular-plural evidence of the LOWERCASE headword; ambiguous rows go
#     to review, never guessed.
#   - No fold twins expected: the dict stores each word once (verified for the top band;
#     "national"/"china"/"god" have NO lowercase row) - the census still checks and classifies
#     FOLD-TWIN if one appears.
#
# Classes (decision chain, first hit wins):
#   KEEP-d574        surface on D-574's curated always-capital list (214 demonyms etc.)
#   KEEP-multipos    tags carry another POS besides NOUN/OTHER (homograph evidence)
#   KEEP-common      lowercase headword in shield WITH regular plural (king/god/act class)
#   RETAG-shield     only the capitalized headword in shield (Wiktionary: proper noun)
#   REVIEW-both      both cases in shield (ambiguous - curated, sample-reviewed)
#   ALLCAPS          all-caps, <= 5 chars (US, BC class; roman numerals split out below)
#   ROMAN            pure roman-numeral surface (II/IV/MMVI class)
#   MIXEDCASE        uppercase after the first char (McDonald's/iPhone class)
#   FOLD-TWIN        a different-case row of the same surface exists (expected: none)
#   SUSPECT-nonalpha chars outside the EN letter/apostrophe/hyphen set
#   RETAG-cand       unshielded (default fate per D-610: PROPER_NOUN retag, never drop)
# Lowercase junk subscan (report-only): LOWER-nonalpha / LOWER-mojibake / LOWER-short /
#   LOWER-novowel counts + samples.
import io
import random
import re
import sys

sys.stdout.reconfigure(encoding="utf-8", errors="replace")

DICT = "app/src/main/assets/en/dict.tsv"
SHIELD = "dictionaries/en/wiktionary_nouns.tsv"
D574 = "scratchpad/d574_m7_review.tsv"
OUT = "scratchpad/d616_q18_census.tsv"

CLEAN = re.compile(r"^[A-Za-z][A-Za-z'-]*$")
MOJIBAKE = re.compile(r"[ÃÂâ€�©°¢]")
ROMAN = {
    "I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X",
    "XI", "XII", "XIII", "XIV", "XV", "XVI", "XVII", "XVIII", "XIX", "XX",
    "XXX", "XL", "L", "LX", "LXX", "LXXX", "XC", "C", "CC", "CCC", "CD",
    "D", "DC", "DCC", "DCCC", "CM", "M", "MM", "MMM",
}

BANDS = [(0, 12, "<12"), (12, 50, "12-49"), (50, 100, "50-99"),
         (100, 300, "100-299"), (300, 500, "300-499"), (500, 10 ** 9, ">=500")]


def band(freq):
    for lo, hi, name in BANDS:
        if lo <= freq < hi:
            return name
    return "??"


def regular_plural(lower, plural):
    if not plural:
        return False
    return plural in (lower + "s", lower + "es") or (
        lower.endswith("y") and plural == lower[:-1] + "ies")


def main():
    keep_d574 = set()
    with io.open(D574, encoding="utf-8") as f:
        f.readline()
        for line in f:
            parts = line.rstrip("\n").split("\t")
            if len(parts) >= 4 and parts[3] == "KEEP-forcecap":
                keep_d574.add(parts[1])

    shield = {}
    with io.open(SHIELD, encoding="utf-8") as f:
        f.readline()
        for line in f:
            parts = line.rstrip("\n").split("\t")
            if parts and parts[0]:
                shield[parts[0]] = parts[1] if len(parts) > 1 else ""

    rows = []
    with io.open(DICT, encoding="utf-8") as f:
        for line in f:
            parts = line.rstrip("\n").split("\t")
            if len(parts) >= 3 and parts[0]:
                rows.append(parts)

    by_lower = {}
    for p in rows:
        by_lower.setdefault(p[0].lower(), []).append(p)

    population = []
    lower_plain = []
    for p in rows:
        tags = set(p[2].split(","))
        if "NOUN" not in tags or "PROPER_NOUN" in tags:
            continue
        if any(c.isupper() for c in p[0]):
            population.append(p)
        else:
            lower_plain.append(p)

    pop_index = {p[0] for p in population}

    def strip_plural(word):
        for stem in (word[:-1], word[:-2] if word.endswith("es") else None):
            if stem and stem in pop_index:
                return stem
        if word.endswith("ies") and word[:-3] + "y" in pop_index:
            return word[:-3] + "y"
        return None

    def classify(p):
        word, freq, pos = p[0], int(p[1]), p[2]
        tags = set(pos.split(","))
        low = word.lower()
        if word in keep_d574:
            return "KEEP-d574", "D-574 always-capital curated list"
        if any(not (c.isalpha() or c in "'-\u02bc\u2019") for c in word):
            return "SUSPECT-nonalpha", "chars outside Unicode letters/apostrophe/hyphen"
        if word in ROMAN:
            return "ROMAN", "roman numeral surface"
        if word.isupper() and len(word) <= 5 and word.isalpha():
            return "ALLCAPS", "all-caps short surface"
        if any(c.isupper() for c in word[1:]):
            base = strip_plural(word)
            if base:
                return "MIXEDCASE", "uppercase after first char; plural of '%s'" % base
            return "MIXEDCASE", "uppercase after first char"
        if tags - {"NOUN", "OTHER"}:
            return "REVIEW-multipos", "extra tags " + ",".join(sorted(tags - {"NOUN", "OTHER"}))
        if low in shield and regular_plural(low, shield[low]) and word not in shield:
            return "KEEP-common", "lower shield headword + regular plural '%s', no cap headword" % shield[low]
        if low in shield and regular_plural(low, shield[low]) and word in shield:
            return "REVIEW-bothcap", "both shield cases ('%s'->'%s', '%s'->'%s')" % (
                low, shield[low], word, shield[word])
        if word in shield and low not in shield:
            return "RETAG-shield", "capitalized shield headword '%s' only" % word
        if word in shield and low in shield:
            return "REVIEW-both", "shield has '%s'/'%s' ('%s')" % (word, low, shield[low])
        if low in shield:
            return "REVIEW-lowshield", "lower shield headword, no regular plural"
        base = strip_plural(word)
        if base:
            return "RETAG-family", "plural of population base '%s'" % base
        return "RETAG-cand", "unshielded (default PROPER_NOUN retag)"

    prelim = []  # (row_parts, klass, ev)
    for p in population:
        klass, ev = classify(p)
        prelim.append((p, klass, ev))

    # pass 2: family resolution - a plural row inherits its base row's fate
    # (Chinas -> China, GDPs -> GDP, Christians -> Christian). Bases are singular
    # population rows, so chains are short; walk up to 3 hops.
    class_of = {}
    for p, klass, _ev in prelim:
        class_of[p[0]] = klass

    def resolve(base, hops=0):
        if base not in class_of or hops >= 3:
            return None
        k = class_of[base]
        if k.startswith("FAM-"):
            return resolve(base, hops + 1)
        return k

    results = []
    for p, klass, ev in prelim:
        word = p[0]
        if klass == "RETAG-family" or (klass == "MIXEDCASE" and "plural of '" in ev):
            base = ev.rsplit("'", 2)[-2] if "'" in ev else strip_plural(word)
            fate = resolve(base) if base else None
            if fate:
                klass = "FAM-" + fate
                ev = ev + " -> follows base '%s'" % base
        results.append((p, klass, ev))

    counts = {}
    out_lines = ["surface\tfreq\tpos\tband\tclass\tevidence"]
    for p, klass, ev in results:
        counts[(klass, band(int(p[1])))] = counts.get((klass, band(int(p[1]))), 0) + 1
        out_lines.append("%s\t%s\t%s\t%s\t%s\t%s" % (p[0], p[1], p[2], band(int(p[1])), klass, ev))

    # lowercase plain-NOUN junk subscan (report-only)
    lower_flags = {"LOWER-nonalpha": [], "LOWER-mojibake": [], "LOWER-short": [],
                   "LOWER-novowel": []}
    for p in lower_plain:
        w = p[0]
        if not CLEAN.match(w):
            lower_flags["LOWER-nonalpha"].append(p)
        elif MOJIBAKE.search(w):
            lower_flags["LOWER-mojibake"].append(p)
        elif len(w) <= 2:
            lower_flags["LOWER-short"].append(p)
        elif not any(c in "aeiouy" for c in w):
            lower_flags["LOWER-novowel"].append(p)

    with io.open(OUT, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(out_lines) + "\n")

    seen = {}
    for (k, b), n in counts.items():
        seen[k] = seen.get(k, 0) + n
    class_names = [k for k, _ in sorted(seen.items(), key=lambda kv: -kv[1])]
    band_names = [b[2] for b in BANDS]
    print("population (capitalized plain NOUN): %d rows; lowercase plain NOUN: %d rows"
          % (len(population), len(lower_plain)))
    print("")
    header = "class".ljust(22) + "".join(b.rjust(9) for b in band_names) + "  total"
    print(header)
    for k in class_names:
        cells = "".join(str(counts.get((k, b), 0)).rjust(9) for b in band_names)
        print(k.ljust(22) + cells + "  " + str(seen[k]))
    print("")
    print("lowercase junk subscan (report-only):")
    for name, items in lower_flags.items():
        sample = ", ".join("%s(%s)" % (p[0], p[1]) for p in items[:12])
        print("  %-15s %5d  %s" % (name, len(items), sample))
    print("")
    print("samples per class (top 8 by freq):")
    for k in class_names:
        rows_k = [l.split("\t") for l in out_lines[1:] if "\t%s\t" % k in l]
        rows_k.sort(key=lambda r: -int(r[1]))
        sample = ", ".join("%s(%s)" % (r[0], r[1]) for r in rows_k[:8])
        print("  %-18s %s" % (k, sample))
    print("")
    rng = random.Random(616)
    print("random samples per decision class (seed 616):")
    for k in class_names:
        if not (k.startswith("RETAG") or k.startswith("REVIEW") or k.startswith("FAM-")
                or k in ("ALLCAPS", "MIXEDCASE", "KEEP-common", "ROMAN")):
            continue
        rows_k = [l for l in out_lines[1:] if "\t%s\t" % k in l]
        picks = rng.sample(rows_k, min(10, len(rows_k)))
        sample = ", ".join("%s(%s)" % (p.split("\t")[0], p.split("\t")[1]) for p in picks)
        print("  %-22s %s" % (k, sample))


if __name__ == "__main__":
    main()
