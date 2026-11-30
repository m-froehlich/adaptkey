import io

entry = """
## §593 - D-583 device round: the register round largely confirmed live on 1.3.36/636 + de pack 57; the wie->geht's window miss caught and fixed (pack 58)

User device round 2026-11-28 after the 1.3.36/636 install and the pack-57 import (the first import
attempt ran before the push and correctly reported "already current" against the still-hosted
pack 56; the second download served the browser-cached 56 zip - the hosted archive itself was
verified live-serving version 57 mid-session before the successful re-download). Verdict: the
round's checklist confirmed "größtenteils" - chips (tschüss/geht's-class, register surfaces),
contractions, the silent-repair class and the packs-screen labels all behave as measured. One
finding: after "wie " the keyboard does not offer geht's - the wie->geht's pair had landed at the
800 floor (rank 19 of 132 wie-continuations, the densest bigram window in the dict) and fell out
of the maxCandidates=12 window (Guide §7c rule 6, the exact D-584 lesson); the pair was an
M4-deferral and carried no golden-set case, so the harness could not see it. Fix rides pack 58:
wie->geht's lifted to 2400 (rank 3 behind only die/der - chat-realistic, "wie geht's" IS the
standard chat question), the golden-set case added (nextword_chat now 34 cases, @12 100%, the
existing wie->geht case keeps passing at its rank-10 slot), gates PASS both cuts. Version 57 ->
58, catalog de 58 / Q34 byte-verified, re-test on the device pending. The episode also marks the
deployment lesson twice over: the hosted-archive CDN/browser cache between push and download
(D-580's sibling), and "a pair without a golden-set case is an unmeasured pair" - the window rule
now applies to deferral follow-ups the same way it applies to the ladder itself.
"""

with io.open("doc/books/AdaptKey-History.md", "a", encoding="utf-8", newline="") as f:
    f.write(entry)
print("history §593 appended")
