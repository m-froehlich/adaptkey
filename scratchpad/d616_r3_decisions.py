# -*- coding: utf-8 -*-
# D-616.3 (Q03/en) decisions: curated fate for every row of the mismatch population
# (scratchpad/d616_r3_census.tsv, 560 rows). REPORT-ONLY - no dict.tsv change; the apply
# follows only after the review list (scratchpad/d616_r3_review_list.md) is chip-approved
# AND round 2 of the plan is committed.
#
# The Q03/en repair standard (de-Präzedenz D-467/D-468: the family key is the deepest root;
# the app resolves exactly one hop, DictionarySuggestionProvider.lemmaFamilyRanking):
#   R  REPAIR - rewrite column 4 to the root row of the paradigm that owns the form,
#              verified against the raw extraction (wiktionary_{verbs,nouns,adjectives}.tsv).
#              Homograph collisions resolve to the REAL English paradigm, never to the
#              kaikki junk entry the merge-era "first hit wins" picked (did->de came from the
#              junk verb entry "de" claiming did/dein/diz/dyun; the real "do" entry claims did).
#   U  UNLINK - remove column 4; the row becomes its own lemma (the documented format
#              convention "unlinkiert = eigenes Lemma"). Two shapes:
#                U-head - a real headword row (itself a nouns/verb/adjective lemma) that
#                         carries a foreign link into another family (feed->fee, come->cum,
#                         yes->ye, felting->feel, teething->tooth, dubious->automatic);
#                U-mint - a non-word regularization mint whose only claimant is a junk
#                         lemma-form entry (grew/spoke/lit/sang/felt/teeth/got verb entries)
#                         and whose chain pollutes a REAL family. Never a drop: word/freq/POS
#                         stay byte-identical, the row just loses the wrong pointer.
#   K  KEEP   - raw-confirmed paradigms (irregulars is->be, wrote->write, feet->foot ...),
#               acronym plurals (MPs->MP), root-consistent intermediate-vs-root links
#               (founded->find via found->find), junk-internal families (diz->de: the de
#               family is itself junk, no real family polluted), and documented quirk keeps
#               (able->can via the "can" entry's own forms table, utmost->utter, cc:d->cc).
#
# Every R/U row below carries its raw evidence in the justification. Population cross-check:
# the fate map must cover EXACTLY the census mismatch words, and only those.
import io
import sys

sys.stdout.reconfigure(encoding="utf-8", errors="replace")

DICT = "app/src/main/assets/en/dict.tsv"
CENSUS = "scratchpad/d616_r3_census.tsv"
OUT = "scratchpad/d616_r3_decisions.tsv"

# Extra apply row OUTSIDE the 560-row mismatch population (prefix-OK band): the real
# headword feed carries the junk 'fee' entry's claim. Its unlink is required by the
# fed/feds repairs (their target root must itself be unlinked). Same defect class,
# documented in the review list alongside the population.
EXTRA_APPLY = {
    "feed": ("U", "", "real headword row (nouns/verb lemma feed) linked away by the junk 'fee' verb entry (forms fees/feeing/feed/feed) - prefix-OK band, required as the root of the fed/feds repairs"),
}

# Real headword rows whose wrong foreign pointer is removed (U-head). The R rows of this
# round are their legitimate new pointers (came->come, yeses->yes, fed->feed ...).
U_HEADS = {"come", "yes", "feed", "felting", "teething", "dubious"}

# word -> (fate, new_link or "", justification)
FATES = {
    # --- the plan-named broken class (junk-claimant repairs, Guide/plan §3.1) ---
    "did":  ("R", "do",   "junk verb entry 'de' claimed did/dein/diz/dyun; real 'do' entry claims did (do row unlinked root)"),
    "has":  ("R", "have", "noun entry 'ha' claimed has as plural; real 'have' entry claims has (have row unlinked root)"),
    "had":  ("R", "have", "junk verb entry 'got' claimed had; real 'have' entry claims had"),
    "his":  ("R", "he",   "noun entry 'hi' claimed his as plural (junk reading); plan-named repair to the possessive headword he (pronouns are outside the extraction's buckets, raw-silent)"),
    # --- the fee/feed family: same junk-entry defect ('fee' verb entry claims feed) ---
    "fed":  ("R", "feed", "real 'feed' entry claims fed; current fee is the junk claimant's lemma"),
    "feds": ("R", "feed", "claimed by 'fed' (real noun plural, FBI agents); root of fed after this round's repair is feed - link at root, pipeline convention"),
    # --- the come/cum family: junk 'cum' claim vs the real 'come' paradigm ---
    "come":   ("U", "",     "real headword row (verb lemma come) carrying the junk 'cum' entry's claim"),
    "came":   ("R", "come", "real 'come' entry claims came (came/comes/coming/comings); cum is the junk claimant"),
    "comes":  ("R", "come", "real 'come' entry claims comes"),
    "coming": ("R", "come", "real 'come' entry claims coming"),
    "comings": ("R", "come", "nouns entry coming->comings; root of coming after this round's repair is come"),
    # --- the yes/ye family: real 'yes' entries (verb+plural) vs the 'ye' claim ---
    "yes":    ("U", "",     "real headword row (verb yes, yessed/yessing/yeses) carrying the 'ye' claim"),
    "yeses":  ("R", "yes",  "real 'yes' entries (verb + noun plural) claim yeses"),
    "yessed": ("R", "yes",  "real 'yes' verb entry claims yessed"),
    "yessing": ("R", "yes", "real 'yes' verb entry claims yessing"),
    # --- the teethe family: real verb entry teethe has NO dict row; junk verb 'teeth' ---
    "teething":  ("U", "",     "real word (dentistry; nouns lemma teething) linked into the tooth family by the junk verb entry 'teeth'; the real owner teethe has no dict row"),
    "teethings": ("R", "teething", "nouns entry teething->teethings; root of teething after this round's unlink"),
    "teeths":    ("U", "", "non-word mint of the junk verb entry 'teeth'; teethe has no dict row - removed from the tooth family"),
    "teethed":   ("U", "", "non-word mint (junk 'teeth' verb + rowless teethe); removed from the tooth family"),
    # --- the felting family: real textile word vs junk verb 'felt' ---
    "felting":  ("U", "",        "real word (textile; nouns lemma felting) linked into the feel family by the junk verb entry 'felt' (forms felts/felting/felted)"),
    "feltings": ("R", "felting", "nouns entry felting->feltings; root of felting after this round's unlink"),
    "felts":    ("K", "", "raw-confirmed: nouns entry felt->felts (plural of the fabric, real word); root-consistent via felt->feel"),
    "felted":   ("U", "", "non-word mint of the junk verb entry 'felt'; removed from the feel family"),
    # --- headword with foreign link, single odd claimant ---
    "dubious": ("U", "", "real adjective headword linked by an odd 'automatic' entry form slot; no paradigm owns dubious"),
    # --- regularization mints polluting REAL families: U-mint ---
    "grewed":   ("U", "", "non-word mint of the junk verb entry 'grew' (grews/grewing/grewed); pollutes the real grow family"),
    "grewing":  ("U", "", "non-word mint of the junk verb entry 'grew'"),
    "grews":    ("U", "", "non-word mint of the junk verb entry 'grew'"),
    "litted":   ("U", "", "non-word mint of the junk verb entry 'lit' (lits/litting/litted); pollutes the real light family"),
    "litting":  ("U", "", "non-word mint of the junk verb entry 'lit'"),
    "lits":     ("U", "", "non-word mint of the junk verb entry 'lit' (lit is not a nouns lemma)"),
    "sanged":   ("U", "", "non-word mint of the junk verb entry 'sang' (sangs/sanging/sanged); pollutes the real sing family"),
    "sanging":  ("U", "", "non-word mint of the junk verb entry 'sang'"),
    "sangs":    ("U", "", "non-word mint of the junk verb entry 'sang' (sang is not a nouns lemma)"),
    "shooked":  ("U", "", "non-word mint of the junk verb reading of 'shook'; pollutes the real shake family (shooks itself is a real plural - kept)"),
    "shooking": ("U", "", "non-word mint of the junk verb reading of 'shook'"),
    "spoked":   ("U", "", "non-word mint of the junk verb entry 'spoke' (spokes/spoking/spoked); pollutes the real speak family"),
    "spoking":  ("U", "", "non-word mint of the junk verb entry 'spoke'"),
    "blews":    ("U", "", "non-word; removed from the real blow family"),
    "mices":    ("U", "", "non-word mint; mice (mouse->mice, real) is not a nouns lemma itself, the claimant is the junk verb entry; removed from the real mouse family"),
    "dranks":   ("U", "", "non-word mint; removed from the real drink family"),
    "wokes":    ("U", "", "non-word mint; removed from the real wake family"),
    "woker":    ("U", "", "non-word comparative mint of the slang-adjective 'woke'; removed from the real wake family"),
    "wokest":   ("U", "", "non-word superlative mint; removed from the real wake family"),
    "wokens":   ("U", "", "non-word mint of the junk verb entry 'woken'; pollutes the real wake family"),
    "wokening": ("U", "", "non-word mint of the junk verb entry 'woken'"),
    "wokened":  ("U", "", "non-word mint of the junk verb entry 'woken'"),
    "fliered":  ("U", "", "non-word mint of the junk verb entry 'flier'; pollutes the real fly family"),
    "fliering": ("U", "", "non-word mint of the junk verb entry 'flier'"),
    "droved":   ("U", "", "non-word mint of the junk verb entry 'drove'; pollutes the real drive family (droves itself is a real plural - kept)"),
    "droving":  ("U", "", "non-word mint of the junk verb entry 'drove'"),
    "slewed":   ("U", "", "non-word mint of the junk verb entry 'slew'; pollutes the real slay family (slews itself is a real plural - kept)"),
    "slewing":  ("U", "", "non-word mint of the junk verb entry 'slew'"),
    "boughts":  ("U", "", "non-word mint of the junk verb reading of 'bought'; pollutes the real buy family"),
    "trodded":  ("U", "", "non-word mint of the junk verb entry 'trod'; pollutes the real tread family (trods itself is a real plural - kept)"),
    "trodding": ("U", "", "non-word mint of the junk verb entry 'trod'"),
    "usings":   ("U", "", "non-word mint; removed from the real use family"),
    # --- SS: abbrev-claim rejected by linguistic review ---
    "SS": ("U", "", "nouns entry 'St' claims SS (abbrev plural path) - linguistically rejected (plural of St is Sts); SS is its own PROPER_NOUN surface (Schutzstaffel/SS)"),
}


def main():
    words = {}
    with io.open(DICT, encoding="utf-8", newline="") as f:
        for line in f:
            p = line.rstrip("\n").split("\t")
            if p and p[0]:
                words[p[0]] = p

    pop = []
    census_row = {}
    with io.open(CENSUS, encoding="utf-8") as f:
        f.readline()
        for line in f:
            p = line.rstrip("\n").split("\t")
            pop.append(p[0])
            census_row[p[0]] = {"claimants": p[8], "targetroot": p[9], "klass": p[6]}

    # derived K for every population row without an explicit curated fate
    for w in pop:
        if w in FATES:
            continue
        claim = census_row[w]["claimants"]
        troot = census_row[w]["targetroot"]
        target = words[w][3] if len(words[w]) > 3 else ""
        if claim and "," not in claim and claim == target:
            FATES[w] = ("K", "", "raw-confirmed paradigm (claimant '%s' == current target)" % claim)
        elif claim and troot == target:
            FATES[w] = ("K", "", "root-consistent: claimant(s) '%s' chain to the current target '%s' (deepest-root convention)" % (claim, target))
        elif claim:
            FATES[w] = ("K", "", "homograph/quirk keep: claimants '%s'; current target '%s' is a real reading, root-consistent state documented" % (claim, target))
        else:
            raise SystemExit("FATAL: census row without claimants and without curated fate: %s" % w)

    missing = [w for w in pop if w not in FATES]
    extra = [w for w in FATES if w not in pop]
    if missing or extra:
        print("FATAL: fate map does not cover the census population exactly")
        print("  missing fates for %d rows: %s" % (len(missing), missing[:20]))
        print("  fates for non-population rows: %s" % extra[:20])
        return 1
    if set(EXTRA_APPLY) & set(pop):
        print("FATAL: EXTRA_APPLY overlaps the mismatch population")
        return 1

    counts = {"R": 0, "U": 0, "K": 0}
    u_head = u_mint = 0
    out = ["word\tfreq\tpos\told_link\tfate\tnew_link\tsource\tjustification"]
    all_fates = dict(FATES)
    all_fates.update(EXTRA_APPLY)
    rows_out = [(w, "mismatch") for w in pop] + [(w, "extra") for w in EXTRA_APPLY]
    for w, src in rows_out:
        p = words[w]
        old = p[3] if len(p) > 3 else ""
        fate, new, why = all_fates[w]
        counts[fate] += 1
        if fate == "U":
            if w in U_HEADS:
                u_head += 1
            else:
                u_mint += 1
        out.append("%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s" % (w, p[1], p[2], old, fate, new, src, why))

    # validations
    errs = []
    # root computation under the PLANNED state (R/U applied)
    planned = dict(words)
    for w, (fate, new, _why) in all_fates.items():
        p = planned[w]
        if fate == "R":
            planned[w] = [p[0], p[1], p[2], new] + p[4:]
        elif fate == "U":
            planned[w] = p[:3] + ([""] if len(p) > 3 else [])
    lem2 = {p[0]: (p[3] if len(p) > 3 and p[3] else None) for p in planned.values()}

    def root(w, seen=None):
        seen = seen or set()
        while lem2.get(w) and w not in seen:
            seen.add(w)
            w = lem2[w]
        return w

    for w, (fate, new, _why) in all_fates.items():
        if fate == "R":
            if new not in words:
                errs.append("R target row missing: %s -> %s" % (w, new))
            elif lem2.get(new):
                errs.append("R target %s is not a root (itself linked): %s -> %s" % (new, w, new))
            elif new == w:
                errs.append("R would self-link: %s" % w)
        if fate == "U" and lem2.get(w):
            errs.append("U left a link behind: %s" % w)
    if len(words) != 88744:
        errs.append("row count changed: %d" % len(words))
    # every row pointing at an unlinked row must be exactly the R repair that owns it
    for w, (fate, _new, _why) in all_fates.items():
        if fate != "U":
            continue
        pointers = [p[0] for p in planned.values() if len(p) > 3 and p[3] == w]
        allowed = sorted(k for k, (f0, n0, _w0) in all_fates.items() if f0 == "R" and n0 == w)
        if sorted(pointers) != allowed:
            errs.append("pointers at unlinked %s: %s (expected %s)" % (w, pointers, allowed))

    with io.open(OUT, "w", encoding="utf-8", newline="\n") as f:
        f.write("\n".join(out) + "\n")

    print("population: %d rows" % len(pop))
    print("fates: R=%d (link rewritten to the owning paradigm's root)  "
          "U=%d (wrong pointer removed: %d headwords + %d mints)  K=%d (kept, documented)"
          % (counts["R"], counts["U"], u_head, u_mint, counts["K"]))
    print("validations: %s" % ("PASS" if not errs else "FAIL"))
    for e in errs:
        print("  " + e)
    print("")
    print("REPAIRS (R):")
    for w, _src in rows_out:
        fate, new, _ = all_fates[w]
        if fate == "R":
            old = words[w][3] if len(words[w]) > 3 else ""
            print("  %-12s %-6s -> %-10s (%s)" % (w, old, new, words[w][1]))
    print("")
    print("UNLINKS (U):")
    for w, _src in rows_out:
        fate, new, _ = all_fates[w]
        if fate == "U":
            old = words[w][3] if len(words[w]) > 3 else ""
            print("  %-12s (was -> %s)  (%s)" % (w, old, words[w][1]))
    print("")
    print("decisions file: %s" % OUT)
    return 0 if not errs else 1


if __name__ == "__main__":
    sys.exit(main())
