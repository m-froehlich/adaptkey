import io

entry = """
## §595 - D-603 followup: the duplicate source was the display-layer expansion, not the window - next-word dual-casing chips removed (1.3.38/638)

The 1.3.37 re-test ("die Der der In in auch Das das", user: "chips completely unchanged") disproved
the window-only theory: if the D-603 dedup had been the whole story, the fold-identical In/in and
Das/das pairs must have merged. Found the actual source by matching the list's exact shape: the
next-word bar's last step (`showSuggestions`, empty composing branch) still ran
`expandAmbiguousCasingInPlace` - D-463/S-11's "always offer both" dual-casing expansion (D-440's
open question, answered by the user back then). Every §6-rule-5-ambiguous prediction is replaced by
its two casings at its own rank, capped at C-03's maxSuggestions=8: the device's learned der/in/das
entries carry a NOUN category from sentence-start usage, `isAmbiguousCasing(NOUN,OTHER)=true`, so
the bundled article rows doubled (Der/der, In/in, Das/das) while "die" (OTHER-only, mid-sentence
learning) stayed single - the empirical list matched the mechanism to the slot. The expansion
crowded geht's (window rank 3) behind the cap.

Fix (the user's D-603 rule extended to the display layer): the empty-composing branch of
`showSuggestions` no longer expands - each prediction keeps its own surface, the freed slots go to
the next ranked candidates, and `geht's` after "wie" surfaces at its rank. Commit outcome unchanged
by the function's own documentation: with an empty composing the NORMAL branch already capitalises
per §6 at tap time (D-440-followup), so "das" commits as "Das" at a sentence start exactly like the
removed dual chip did; the typing-time path keeps both surfaces (D-404-followup design, untouched).
`expandAmbiguousCasingInPlace` stays in the file as the documented reverted decision. Full suite
green. Version bump 1.3.37 -> 1.3.38 (637 -> 638) rides this round; catalog de 58 / Q34 unchanged.
"""

with io.open("doc/books/AdaptKey-History.md", "a", encoding="utf-8", newline="") as f:
    f.write(entry)
print("history §595 appended")
