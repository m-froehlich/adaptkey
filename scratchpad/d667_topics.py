# D-667 docs: append the Topics row + update the footer, byte-level (the Topics file tail is UTF-8).
from pathlib import Path

PATH = Path("doc/books/AdaptKey-Topics.md")

ROW = (
    "| D-667 | Feature Overview: Emoji Entry | the \u201cEmoji Panel durchsuchen\u201d entry (f35, "
    "Zwischenablage & Extras) becomes the emoji panel's own entry with the real count: the title "
    "carries \u201cNearly 4,000 searchable emoji\u201d (the full RGI dataset, 3,963 entries, covered by the "
    "keyword asset - the search claim is exact), and the description details the panel's core features: "
    "the complete official set in nine categories, searchable in German AND English by typing a word "
    "into the panel; favorites building themselves from use (often-used rise to the front, rarely used "
    "fall behind, the top six never expire, a long-press removes after confirmation); the waving-hand "
    "tab's skin-tone switcher colouring the whole grid with a remembered choice (the \U0001F44B glyph "
    "cited directly - the panel has no category-name strings to quote); one capability, one entry - a "
    "D-661-bar wording refresh in place (still 42 entries), the bottom-row emoji key f44 stays its own "
    "| User request (2026-12-20), \u201cder Eintrag wird verallgemeinert und beschreibt die Kern-Features "
    "des Emoji-Panels\u201d |\n"
)

raw = PATH.read_bytes()
assert "D-667 |".encode("utf-8") not in raw, "row already present"
old_footer = "**Next free number: D-667.** (Highest assigned: D-666.)".encode("utf-8")
new_footer = "**Next free number: D-668.** (Highest assigned: D-667.)".encode("utf-8")
idx = raw.find(old_footer)
assert idx > 0, "footer not found"
raw = raw[:idx] + ROW.encode("utf-8") + b"\n" + new_footer + raw[idx + len(old_footer):]
PATH.write_bytes(raw)
print("row inserted, footer updated")
