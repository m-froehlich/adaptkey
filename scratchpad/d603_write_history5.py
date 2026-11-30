import io

entry = """
## §598 - D-583 + D-603 device-closed: the register round, the contractions and the next-word window chain confirmed live on 1.3.40/640

User verdict 2026-11-29 on the 1.3.40/640 build + de pack 58 (installed 58): "Jetzt sieht es
wirklich gut aus." The full chain reads clean on the device - the register and contraction chips
(pack 57's surfaces, pack 58's wie->geht's through the guaranteed bundled remainder), the silent
chat-typo repairs (recall 0.44 -> 0.68 at precision 1.00, measured), no duplicate casings in the
next-word bar (the D-463/S-11 expansion removed), and the bundled-casing surface resolution
reading "die Der geht's auch Das bei etwa geht" style - lowercase, rank-ordered, personal signal
on top where it earned it. D-583 and D-603 resolved as device-confirmed. Open blueprint remainder
(plan §5 order): M5 register procedure, M6 confusables audit, M7 veto threshold, M9/M10 verb tail
+ lemma inheritance, M11 EN colloquial round, M12 rollout; the 1.3.18 test user gets 1.3.40 +
pack 58 as their next update path.
"""

with io.open("doc/books/AdaptKey-History.md", "a", encoding="utf-8", newline="") as f:
    f.write(entry)
print("history §598 appended")
