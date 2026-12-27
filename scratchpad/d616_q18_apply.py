# -*- coding: utf-8 -*-
# D-616.1 (Q18/en) APPLY: re-tag the decided plain-NOUN class per the approved review list
# (scratchpad/d616_q18_review_list.md, user Go 2026-12-01). Consumes scratchpad/d616_q18_decisions.tsv:
#   decision == RETAG  -> insert PROPER_NOUN at the PartOfSpeech enum position
#                         (NOUN, VERB, ADJECTIVE, PREPOSITION, PROPER_NOUN, OTHER),
#                         word/frequency/other tags/lemma column byte-identical.
#   decision == KEEP   -> untouched (the curated real-word class stays plain NOUN).
# Zero drops (D-610 Grundsatz). Behavior-neutral by construction (nounLike treats NOUN and
# PROPER_NOUN identically) - the payoff is the clean-by-construction class and the later
# curve-split option. Ledger booking happens in the round commit, NOT here.
import io

DICT = "app/src/main/assets/en/dict.tsv"
DECISIONS = "scratchpad/d616_q18_decisions.tsv"
LOG = "scratchpad/d616_q18_apply_log.tsv"

ENUM = ["NOUN", "VERB", "ADJECTIVE", "PREPOSITION", "PROPER_NOUN", "OTHER"]


def main():
    retag = set()
    keep = 0
    with io.open(DECISIONS, encoding="utf-8") as f:
        f.readline()
        for line in f:
            p = line.rstrip("\n").split("\t")
            if p[4] == "RETAG":
                retag.add(p[0])
            else:
                keep += 1
    print("decisions: %d RETAG, %d KEEP" % (len(retag), keep))

    with io.open(DICT, encoding="utf-8", newline="") as f:
        lines = f.read().splitlines(True)

    changed = 0
    log = ["surface\tfreq\told\tnew"]
    for i, line in enumerate(lines):
        eol = "\r\n" if line.endswith("\r\n") else "\n" if line.endswith("\n") else ""
        parts = line.rstrip("\r\n").split("\t")
        if not parts or parts[0] not in retag:
            continue
        old = parts[2] if len(parts) > 2 else ""
        tags = [t for t in old.split(",") if t]
        if "PROPER_NOUN" in tags:
            continue
        tags.append("PROPER_NOUN")
        tags.sort(key=ENUM.index)
        parts[2] = ",".join(tags)
        lines[i] = "\t".join(parts) + eol
        changed += 1
        log.append("%s\t%s\t%s\t%s" % (parts[0], parts[1], old, parts[2]))

    assert changed == len(retag), "changed %d != decided %d" % (changed, len(retag))
    with io.open(DICT, "w", encoding="utf-8", newline="") as f:
        f.write("".join(lines))
    with io.open(LOG, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(log) + "\n")
    print("retagged %d rows; log scratchpad/d616_q18_apply_log.tsv" % changed)


if __name__ == "__main__":
    main()
