import io

entry = """
## §597 - D-603 close-out: next-word surfaces resolve to the bundled casing (1.3.40/640)

The user's final re-test ("die Der geht's auch Das bei etwa geht" - "halbwegs zufrieden") closed the
duplicate and starvation halves and left one oddity: capitalised surfaces in a next-word window
that no bigram produces. Explained and closed: the capitals are not a bigram feature - both the
bundled wie-rows and the learned bigram rows carry lowercase wkeys; the capitals are the
recently-typed casings `canonicalWordFor` resolves through the learned unigram store (D-264's
design: a fresh learned entry uses the casing actually typed - the user's sentence-start "Der",
"In", "Das"). Fix: `orderedContinuations` resolves each window surface through
`store.bundledCasingOf(word.lowercase()) ?: word` - the bundled dictionary's own stored spelling is
the neutral form, §6 capitalises at the commit when the context says so (D-196: show = commit); a
learned word without a bundled reading (D-264's all-caps acronym case) keeps its typed surface
(bundledCasingOf returns null). Test: `next-word surfaces resolve to the bundled casing, not the
typed learned casing` (bundled "der" + learned "Der" -> the bar reads "der"). Full suite green.
Version bump 1.3.39 -> 1.3.40 (639 -> 640); catalog de 58 / Q34 unchanged (no data change, no
pack, no reseed). This closes the D-583/D-603 chain pending the 1.3.40 device glance.
"""

with io.open("doc/books/AdaptKey-History.md", "a", encoding="utf-8", newline="") as f:
    f.write(entry)
print("history §597 appended")
