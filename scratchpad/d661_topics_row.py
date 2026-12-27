# SPDX-License-Identifier: GPL-3.0-or-later
# Copyright (C) 2026 Froehlich Media
#
# D-661 docs: add the Topics row (UTF-8 file, clean read/write) and bump the
# next-free-number footer. Run from the repo root:
# python scratchpad/d661_topics_row.py

from pathlib import Path

PATH = Path("doc/books/AdaptKey-Topics.md")

ROW = (
    '| D-661 | Feature Overview Categories | the "Was AdaptKey alles kann" page becomes categorized and '
    'ordered by user value instead of feature age: six sections (The idea / Security & control / Correction '
    '& spelling / Typing & comfort / Languages / Clipboard & extras) with header lines rendered by '
    'FeatureOverviewActivity; the adaptive touch model leads ("Die App heißt AdaptKey"), the D-518 footer '
    'note joins as entry f49 ("One page for everything"), f16 moves in front of its own effects (f48 casus '
    'chips, f15 next-word prediction), f04\'s description names the D-348 undo setting (double OR single '
    'backspace, per the toggle), f20 becomes "Optional: emails and names from your contacts" '
    '(ContactNamesSource carries the names since D-191), f07 reframed around the hideable number row, f17 '
    'demoted to a modest "Automatic language switch" (any installed language since D-398 - the old title '
    'sounded like full auto-detection); merges: f34 into f13 (one case feature, two gestures), f31 into f14 '
    '(one clipboard feature), f43 into f28 (versions/quality as a closing sentence); removals: f05/f06 '
    '(standard long-press behaviour, taught by the feature tips in the moment of use) and f41/f42 (app '
    'behaviour, not features) - 48 entries become 42, all 32 string files updated | ← User request '
    '(2026-12-19) |\n\n'
)

FOOTER_OLD = "**Next free number: D-661.** (Highest assigned: D-660.)"
FOOTER_NEW = "**Next free number: D-662.** (Highest assigned: D-661.)"

text = PATH.read_text(encoding="utf-8")
if "| D-661 | Feature Overview Categories |" in text:
    print("row already present, skipping")
elif FOOTER_OLD not in text:
    print("footer anchor not found")
    raise SystemExit(1)
else:
    text = text.replace(FOOTER_OLD, ROW + FOOTER_NEW, 1)
    PATH.write_text(text, encoding="utf-8")
    print("inserted D-661 row, footer -> D-662")
