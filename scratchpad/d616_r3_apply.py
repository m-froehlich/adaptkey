# -*- coding: utf-8 -*-
# D-616.3 (Q03/en) APPLY: repair the lemma links per the approved review list
# (scratchpad/d616_r3_review_list.md, user Go 2026-12-03; RUNS ONLY AFTER round 2 of the
# plan is committed - the plan's dependency rule). Consumes scratchpad/d616_r3_decisions.tsv:
#   fate == R -> rewrite column 4 to the owning paradigm's root (new_link); the target must
#               be an existing, (by apply time) unlinked root row - never self-linking.
#   fate == U -> remove column 4 entirely (the documented "unlinkiert = eigenes Lemma"
#               convention); the row itself stays, word/freq/POS byte-identical, zero drops.
#   fate == K -> untouched.
# Includes the one prefix-OK-band row "feed" (source=extra) required as the root of the
# fed/feds repairs. 57 changed lines, 88,744 rows total - the row count never changes.
# Ledger booking (Q03/en x) and the LanguagePackCatalog pins ride the round commit, NOT here.
import hashlib
import io
import sys

sys.stdout.reconfigure(encoding="utf-8", errors="replace")

DICT = "app/src/main/assets/en/dict.tsv"
DECISIONS = "scratchpad/d616_r3_decisions.tsv"
LOG = "scratchpad/d616_r3_apply_log.tsv"


def sha256(path):
    h = hashlib.sha256()
    with io.open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    return h.hexdigest()


def main():
    plan = []  # (word, freq, pos, old_link, fate, new_link)
    with io.open(DECISIONS, encoding="utf-8") as f:
        header = f.readline().rstrip("\n").split("\t")
        assert header[:5] == ["word", "freq", "pos", "old_link", "fate"], header
        for line in f:
            p = line.rstrip("\n").split("\t")
            word, freq, pos, old_link, fate, new_link = p[0], p[1], p[2], p[3], p[4], p[5]
            if fate == "K":
                continue
            assert fate in ("R", "U"), (word, fate)
            plan.append((word, freq, pos, old_link, fate, new_link))
    print("decisions: %d R, %d U (rows to change)" % (
        sum(1 for x in plan if x[4] == "R"), sum(1 for x in plan if x[4] == "U")))
    by_word = {x[0]: x for x in plan}
    assert len(by_word) == len(plan), "duplicate decision words"

    with io.open(DICT, encoding="utf-8", newline="") as f:
        lines = f.read().splitlines(True)
    n_before = len(lines)

    log = ["word\tfreq\tfate\told_link\tnew_link"]
    seen = set()
    for i, line in enumerate(lines):
        eol = "\r\n" if line.endswith("\r\n") else "\n" if line.endswith("\n") else ""
        parts = line.rstrip("\r\n").split("\t")
        word = parts[0]
        if word not in by_word:
            continue
        assert word not in seen, "duplicate dict row: %s" % word
        seen.add(word)
        _, freq, pos, old_link, fate, new_link = by_word[word]
        # byte-identity guards: the row must still be exactly what the census decided on
        assert parts[1] == freq, "freq drifted for %s: %r != %r" % (word, parts[1], freq)
        cur_pos = parts[2] if len(parts) > 2 else ""
        assert cur_pos == pos, "pos drifted for %s: %r != %r" % (word, cur_pos, pos)
        cur_link = parts[3] if len(parts) > 3 and parts[3] else ""
        assert cur_link == old_link, \
            "link drifted for %s: %r != decided %r" % (word, cur_link, old_link)
        if fate == "R":
            parts = parts[:3] + [new_link] + parts[4:]
        else:  # U -> the line becomes 3-column
            assert len(parts) == 4, "unexpected extra columns on %s" % word
            parts = parts[:3]
        lines[i] = "\t".join(parts) + eol
        log.append("%s\t%s\t%s\t%s\t%s" % (word, freq, fate, old_link, new_link))

    assert len(seen) == len(plan), "applied %d of %d decided rows" % (len(seen), len(plan))
    assert len(lines) == n_before, "row count changed: %d -> %d" % (n_before, len(lines))

    # post invariants over the new state
    words = set()
    lemma = {}
    for line in lines:
        p = line.rstrip("\r\n").split("\t")
        words.add(p[0])
        if len(p) > 3 and p[3]:
            lemma[p[0]] = p[3]
    dangling = [w for w, t in lemma.items() if t not in words]
    selfs = [w for w, t in lemma.items() if w == t]
    chains = [w for w, t in lemma.items() if lemma.get(t)]
    assert not dangling, "dangling links after apply: %s" % dangling[:10]
    assert not selfs, "self links after apply: %s" % selfs[:10]
    assert not chains, "chains after apply: %s" % chains[:10]
    for x in plan:
        if x[4] == "R":
            assert x[5] in words and x[5] not in lemma, \
                "R target not an unlinked root: %s -> %s" % (x[0], x[5])

    with io.open(DICT, "w", encoding="utf-8", newline="") as f:
        f.write("".join(lines))
    with io.open(LOG, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(log) + "\n")
    print("applied %d rows (%d R, %d U); rows %d -> %d; dangling 0, self 0, chains 0"
          % (len(plan), sum(1 for x in plan if x[4] == "R"),
             sum(1 for x in plan if x[4] == "U"), n_before, len(lines)))
    print("log: %s" % LOG)
    print("en/dict.tsv sha256: %s" % sha256(DICT))


if __name__ == "__main__":
    main()
