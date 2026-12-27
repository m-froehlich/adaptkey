def read_bytes(p):
    with open(p, "rb") as f:
        return f.read()

def write_bytes(p, b):
    with open(p, "wb") as f:
        f.write(b)

hist = r"doc/books/AdaptKey-History.md"
hb = read_bytes(hist)
sep = b"\n"  # the History book is LF-only
addendum = (
"**Device round (2026-12-10, user on-device, 1.4.39/675, the scratchpad/perf_round_device_checklist.md blocks "
"A/B/C) - the round closes: \u201cSieht alles gut aus. K\u00f6nnen wir abhaken.\u201d** PR 29's block A confirmed: reclaim on "
"fast typing and mid-word edits, the A-07 undo, fast cursor-handle drags without jitter, and taps onto the "
"caret's own position (the ledger's accepted narrow corner) behaving calmly. PR 30's block B confirmed: window "
"open/close in several apps without flicker or dead space, the extra-row's one-shot host jump (the deliberate "
"stable-window trade-off) reading as natural, page and emoji-panel switching - including the fast-tap-while-"
"building corner - never sending a wrong emoji, the skin walkthrough with correct suggestion-chip colours per "
"skin and matching navigation-bar contrast, clipboard chips. PR 33's block C confirmed: autocorrect exactness "
"across fast multi-paragraph typing, the A-07 undo, contact names never learned, the Trogata-Team hyphen "
"compound, blacklist escalation, the stale-bar chip-tap guard accepted by feel, backspace hold and the D-631 "
"word-delete swipe unchanged. The cycle thereby also covers PR 28's owed device confirmation from \u00a7635 (its "
"dictionary/correction path ships inside 1.4.39). The round is closed; push rides the user's explicit "
"instruction - GitHub auto-marks PRs 29/30/33 merged with our merge commits c6cb8bdb, 5534616e and b187c51f."
)
add_bytes = addendum.encode("utf-8")
assert add_bytes not in hb, "addendum already present"
if not hb.endswith(b"\n"):
    hb += b"\n"
hb += sep + add_bytes + b"\n"
write_bytes(hist, hb)
print("history addendum appended, LF preserved")
