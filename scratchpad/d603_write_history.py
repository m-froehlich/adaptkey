import io

entry = """
## §594 - D-603: the next-word window dedups fold-variant duplicates to one slot - the device reading's follow-up fix (1.3.37/637)

The user's call on §593's device reading: soften the both-surfaces rule for the next-word window
only - once an n-gram exists for one surface, only that surface is offered. The learned overlay and
the bundled rows are the same candidate at different surfaces (a learned "Der" over the bundled
"der" row, trigram path vs. bigram path), and on a real device with months of history those
duplicates flood the window with die/Der + in/In + das/Das-style pairs while the genuinely
next-ranked bundled candidate falls out - exactly why pack 58's wie->geht's did not surface on the
user's device although the harness held @12 100%. Fix in `orderedContinuations`
(`DictionarySuggestionProvider`): before the window cut, candidates dedup by folded lowercase key
(`Umlaut.fold`, the same fold the pinning path already applies); the higher-scoring surface wins
the slot and keeps its word as display/commit form, the freed slots go to the next ranked
candidates. Chip typing keeps its own surface rules (S-02/D-196 untouched) - the dedup is the
next-word window only (`pinnedContinuations` rides the same ordering, so typing a prefix after a
context sees the deduped list too). Test: `NextwordWindowDedupTest` - the fold-variant pair
("Gäste" vs. "Gaste": distinct wkeys, identical after the fold) is the deterministic in-store
stand-in for the device's learned-vs-bundled case duplicates, same code path; the winner's surface
holds and the freed slot goes to the next candidate. Full suite green (2,042 + 2). Version bump
1.3.36 -> 1.3.37 (636 -> 637) rides this round; catalog de 58 / Q34 unchanged (no data change).
"""

with io.open("doc/books/AdaptKey-History.md", "a", encoding="utf-8", newline="") as f:
    f.write(entry)
print("history §594 appended")
