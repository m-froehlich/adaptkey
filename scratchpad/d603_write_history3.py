import io

entry = """
## §596 - D-603 followup 2: the mature-device starvation - the learned-priority window cut gets a guaranteed bundled remainder (1.3.39/639)

The user's 1.3.38 re-test closed the duplicate half (no more Der/der, In/in, Das/das pairs) and
sharpened the finding: "die Der In auch Das bei geht sie" - not a single capitalised surface can
come from a bigram (both the bundled wie-rows and the learned bigram rows carry lowercase wkeys;
the capitals are the recently-typed casings `canonicalWordFor` resolves through the learned
unigram store), and "etwa" (bundled rank 8) missing while "geht" (rank 9, learned-boosted) shows
placed the list exactly on the store-cut shape, not the ranking shape. Diagnosis pinned: the
D-438 learned-priority cut in `nextWords` keeps EVERY learned continuation un-capped and shrinks
the bundled remainder to `take(limit - kept.size)` - on a mature device (>= 12 learned
continuations after "wie", months of history) the remainder is zero and the curated bundled rows
(the D-584 ladder, pack 58's wie->geht's at rank 3) can structurally never reach the window, on
that device only. The harness never sees it (InMemory carries no learned rows); the Boost scale
(~170-440) rules out learned score dominance - the door, not the ranking.

Fix: the cut keeps D-438's intent but gets a guaranteed bundled remainder -
`MIN_BUNDLED_NEXTWORD_SLOTS = 4` in both `SqliteDictionaryStore.nextWords` and the mirrored
`InMemoryDictionaryStore.nextWords`: `topRest = rest.take(max(limit - kept.size, 4))`. A habitual
personal continuation still holds its slot (kept up to the window size); only the long learned
tail yields, and the provider's own score (`rankingBigramFrequency`, both contributions in one
comparable space) does the final ordering - on the user's device wie->geht's (2400) now enters
through the guaranteed remainder and outranks the learned-boost shares (~64 per fresh unigram
count). Test extended: `a mature learned set cannot starve the bundled continuations out of the
window` - 15 learned wie-continuations against bundled wie->geht's: ohne Fix starved (rot), mit
Fix first-and-present. Full suite green. Version bump 1.3.38 -> 1.3.39 (638 -> 639); catalog de
58 / Q34 unchanged (no data change, no pack, no reseed).
"""

with io.open("doc/books/AdaptKey-History.md", "a", encoding="utf-8", newline="") as f:
    f.write(entry)
print("history §596 appended")
