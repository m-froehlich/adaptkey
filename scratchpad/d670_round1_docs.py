# -*- coding: utf-8 -*-
# D-670 round-1 fixup: append the Nachbesserung paragraphs to History §704 and the Progress entry,
# byte-level (the books carry legacy non-UTF-8 bytes; the edit tool refuses them).
import io

def read(p):
    return open(p, "rb").read()

def write(p, b):
    open(p, "wb").write(b)

def u(s):
    return s.encode("utf-8")

# --- History §704 addendum (the section was appended with LF endings) ---
hp = r"doc\books\AdaptKey-History.md"
h = read(hp)
anchor = u("1.5.55 (740) als eigener Commit vor dem Device-Build. Geräteläufe: Plan §8 (13 Punkte). Push fährt der\nNutzer.\n")
assert anchor in h, "history anchor missing"
add = (
    u("\n")
    + u("**Nachbesserung (Geräte-Runde 1, 2026-12-21):** die Geste feuerte nie — der Log-Befund: 183 ms zwischen den\n")
    + u("beiden Spaces (weit im Fenster), das zweite fiel als gewöhnliches Space durch (Caret 17→18, kein Punkt).\n")
    + u("Ursache: die Caret-Move-Bruchstelle saß in `onUpdateSelection`, wo das Echo des ERSTEN Space-Commits\n")
    + u("(composing leer, Caret bewegt) nicht von einer echten externen Bewegung zu unterscheiden ist — bei\n")
    + u("gewöhnlichem Tippen ist das D-123-Suppress-Flag gar nicht gesetzt (es trägt nur die Chip-Commits), das\n")
    + u("Fenster wurde also bei JEDEM Wort-Commit sofort wieder genullt. Fix: der Bruch wanderte in\n")
    + u("`reclaimWordAtCaret`s Genuine-Move-Zweig, unter die Ledger-Frühausstiegs-Prüfung (\"caret N is our own\n")
    + u("commit's, nothing to reclaim\"), die das Eigen-Echo bereits ausnimmt; `onUpdateSelection` bleibt bruchfrei\n")
    + u("(D-489s eigene Feinheit: \"caret taps into the text ... do not break the pair\"). Spec, Topics-Zeile,\n")
    + u("Policy-KDoc und der Status-Var-Kommentar angeschrieben; Plan um die Round-1-Notiz ergänzt. Kein zweiter\n")
    + u("Bump (derselbe unveröffentlichte 1.5.55-Slot); Suite 2.649 grün.\n")
)
idx = h.index(anchor) + len(anchor)
write(hp, h[:idx] + add + h[idx:])
print("history: addendum appended")

# --- Progress entry NACHBESSERUNG line (CRLF section) ---
pp = r"doc\books\AdaptKey-Progress.md"
p = read(pp)
anchor2 = u("C-28/C-29-Schalter, D-651-Sauberkeit). Push fährt der Nutzer.\r\n")
assert anchor2 in p, "progress anchor missing"
line = (
    u("  NACHBESSERUNG (Geräte-Runde 1, 2026-12-21): die Geste feuerte nie — der onUpdateSelection-Caret-Move-Bruch nullte das Fenster am eigenen Commit-Echo des ersten Spaces (das D-123-Flag trägt nur Chip-Commits, bei normalem Tippen war es aus); 183 ms Abstand im Log, das zweite Space fiel gewöhnlich durch. Fix: der Bruch liegt jetzt in reclaimWordAtCarets Genuine-Move-Zweig unter der Ledger-Eigen-Commit-Prüfung, onUpdateSelection bleibt bruchfrei (D-489: Caret-Taps brechen das Paar nicht); derselbe unveröffentlichte 1.5.55-Slot, kein zweiter Bump; Suite 2.649 grün.\r\n")
)
idx2 = p.index(anchor2) + len(anchor2)
write(pp, p[:idx2] + line + p[idx2:])
print("progress: nachbesserung appended")
