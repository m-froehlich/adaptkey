import io

ADDENDUM = (
    "Device-confirmed the same day (2026-11-29, the user's cycle on 1.3.47/647): confirmed - "
    "\u201eAlles best\u00e4tigt\u201c. The device-test surface read clean: the rank-1 completions "
    "where junk chips stood (fyi/omg/btw/asap/tbh-class), the realy -> really silent heal, thx "
    "ahead of the, y'all on the bar for typed yall, and the packs-screen row v6 \u00b7 Q26; the "
    "regression probes (dont -> don't, the de contraction class) untouched. No irritant reported, "
    "nothing re-opened - the documented yall/Hall residual stays booked as documented, not "
    "re-opened. D-591 is device-confirmed; next per \u00a75: M12 (D-592) only.\n"
)

b = io.open("doc/books/AdaptKey-History.md", "rb").read()
assert b.endswith("\n\n".encode("utf-8"))
io.open("doc/books/AdaptKey-History.md", "wb").write(b + ADDENDUM.encode("utf-8"))
print("History device addendum appended")
