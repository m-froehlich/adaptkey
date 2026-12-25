# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-688 (Dictionary Word Forms): French and Italian words with an elided article, pronoun or preposition: "c'est", "l'eau", "dell'acqua".
#
#   python apostrophes.py <fr|it>     writes <code>/apostrophe_words.tsv and <code>/apostrophe_pairs.tsv
#
# To the keyboard the apostrophe is part of the word (WordExtent), but Wikipedia extraction and wordfreq cut most of these in two, so
# the dictionary had "est" and "eau" only. Counted in the everyday sentences of Tatoeba (CC BY 2.0 FR), for Italian also in
# wordfreq. Regular combinations of common words the sentences lack ("l'escalade") are added with a low frequency.
# language_round.py puts the words into dict.tsv, build_pack.py the pairs into the pack.

import bz2
import re
import sys
from collections import Counter, defaultdict

import calibrate
import second_sources
import word_forms

SENTENCES = {"fr": "fra", "it": "ita"}
TOKEN = re.compile(r"[^\W\d_]+(?:'[^\W\d_]+)*'?")
# What may stand before the apostrophe. "aujourd'hui" and the like come from wordfreq as they are.
ELIDED = {
    "fr": set("c d j l m n s t qu jusqu lorsqu puisqu quoiqu quelqu".split()),
    "it": set("l un d c n s m t v dell all dall nell sull coll quell quest cos com dov po di fa sta va da be mo quand anch bell buon sant nessun ciascun "
              "qualcun qualcos nient mezz senz tutt gliel ch dev quant trent vent quarant cinquant sessant settant ottant novant cent quattr".split()),
}
WHOLE = {"fr": set(), "it": {"po'", "di'", "fa'", "sta'", "va'", "da'", "be'", "mo'"}}
VOWEL = re.compile("^[aeiouyàâäéèêëîïôöùûüœæAEIOUYÀÂÉÈÊÎÔÛŒ]")
# Regular combinations: prefix, part of speech, functions one of which the word must have, share of the word's own frequency.
REGULAR = {
    "fr": [("l", "N", ("SG",), 0.2), ("d", "N", ("SG", "PL"), 0.1), ("l", "ADJ", ("SG",), 0.05), ("d", "V", ("NFIN",), 0.1), ("s", "V", ("NFIN",), 0.05)],
    "it": [("l", "N", ("SG",), 0.2), ("dell", "N", ("SG",), 0.1), ("all", "N", ("SG",), 0.06), ("nell", "N", ("SG",), 0.04), ("dall", "N", ("SG",), 0.03),
           ("sull", "N", ("SG",), 0.03), ("un", "N", ("SG",), 0.05), ("l", "ADJ", ("SG",), 0.04)],
}
MIN_COMMON = 40
MAX_REGULAR = 60
MIN_PAIR = 4


def sentences(code):
    with bz2.open(word_forms.BASE / "dumps" / "tatoeba" / f"{SENTENCES[code]}.tsv.bz2", "rt", encoding="utf-8") as rows:
        for row in rows:
            yield TOKEN.findall(row.rstrip("\n").split("\t")[2].replace("’", "'"))


def main(code):
    folder = word_forms.BASE / code
    rows = {}
    with open(folder / "dict.tsv", encoding="utf-8") as lines:
        for line in lines:
            row = line.rstrip("\n").split("\t")
            rows[row[0].lower()] = row
    # What an earlier run put there does not count as known.
    earlier = folder / "apostrophe_words.tsv"
    if earlier.exists():
        for line in earlier.read_text(encoding="utf-8").splitlines():
            rows.pop(line.split("\t")[0].lower(), None)
    listed = second_sources.wordfreq(calibrate.ARCHIVE, code)
    scale = calibrate.scale([row for row in rows.values() if "'" not in row[0]], listed)
    counts, spelling, single, total = Counter(), defaultdict(Counter), Counter(), 0
    pairs = Counter()
    for words in sentences(code):
        total += len(words)
        lowered = [w.lower() for w in words]
        for i, (word, low) in enumerate(zip(words, lowered)):
            single[low] += 1
            if "'" in low:
                counts[low] += 1
                if i:
                    spelling[low][word] += 1
        pairs.update((a, b) for a, b in zip(lowered, lowered[1:]) if "'" in a or "'" in b)

    def accepted(low):
        if low in WHOLE[code]:
            return True
        first, _, rest = low.partition("'")
        return first in ELIDED[code] and rest and "'" not in rest and rest in rows

    result = {}
    for low in {*counts, *(w for w in listed if "'" in w)}:
        if not accepted(low):
            continue
        rest = low.partition("'")[2]
        seen = counts[low] / total * 1e9 if counts[low] >= 2 else 0
        if rest:
            # The sentences are full of "Tom" and "Esperanto": no combination may be far more common than its second part.
            seen = min(seen, 2 * listed.get(rest, 0) + 1)
        frequency = round(max(seen, listed.get(low, 0)) * scale)
        if frequency < 2:
            continue
        kind = set(rows[rest][2].split(",")) if rest else set()
        word = low
        if kind == {"PROPER_NOUN"}:
            word = low[:len(low) - len(rest)] + rows[rest][0][0].upper() + rows[rest][0][1:]
        elif spelling[low]:
            most = spelling[low].most_common(1)[0][0]
            word = low[:len(low) - len(rest)] + most[len(low) - len(rest):] if rest and most[len(low) - len(rest):][1:].islower() and rows[rest][0][0].isupper() else low
        result[low] = [word, str(frequency), "NOUN,OTHER" if "NOUN" in kind else "VERB,OTHER" if "VERB" in kind else "OTHER"]
    known = len(result)
    forms = word_forms.read(folder / "forms.tsv")
    for low, row in rows.items():
        if not VOWEL.match(low) or int(row[1]) < MIN_COMMON or "PROPER_NOUN" in row[2] or "'" in low or len(low) < 3:
            continue
        parts = [(x, forms.cells(x).get(row[0], ())) for x in forms.lexemes_of(row[0]) if "*RARE" not in x[3].split(";")]
        for prefix, pos, functions, share in REGULAR[code]:
            fits = any(x[2] == pos and any(set(b.split(";")) & set(functions) and "*" not in b for b in bundles)
                       and not (prefix == "un" and "FEM" not in x[3].split(";")) for x, bundles in parts)
            word = f"{prefix}'{low}"
            if fits and word not in result and word not in rows:
                result[word] = [word, str(min(MAX_REGULAR, max(2, round(int(row[1]) * share * 0.3)))), {"N": "NOUN,OTHER", "V": "VERB,OTHER", "ADJ": "ADJECTIVE,OTHER"}[pos]]
    ordered = sorted(result.values(), key=lambda row: (-int(row[1]), row[0]))
    word_forms.save(folder / "apostrophe_words.tsv", "".join("\t".join(row) + "\n" for row in ordered))
    # The pairs are brought to the scale of bigram.tsv: how often its first word opens a pair there.
    opens = Counter()
    with open(folder / "bigram.tsv", encoding="utf-8") as lines:
        for line in lines:
            first, _, count = line.rstrip("\n").split("\t")[:3]
            opens[first.lower()] += int(count)
    known_words = {*rows, *result}
    text = []
    for (first, second), count in pairs.most_common():
        if count < MIN_PAIR:
            break
        if first in known_words and second in known_words:
            factor = min(20, max(1, opens[first] / single[first])) if "'" not in first else 1
            text.append(f"{first}\t{second}\t{round(count * factor)}\n")
    word_forms.save(folder / "apostrophe_pairs.tsv", "".join(text))
    print(f"{code}: {known} counted, {len(result) - known} regular ones, {len(text)} pairs; scale {scale:.4f}")
    print(" ".join(f"{row[0]}:{row[1]}" for row in ordered[:60]))


if __name__ == "__main__":
    if len(sys.argv) != 2 or sys.argv[1] not in SENTENCES:
        sys.exit("usage: python apostrophes.py <fr|it>")
    main(sys.argv[1])
