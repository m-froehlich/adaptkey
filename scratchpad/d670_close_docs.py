# -*- coding: utf-8 -*-
# D-670 close-out: Progress entry -> RESOLVED, GERÄTE-BESTÄTIGT; History §704 Gerätebestätigung.
# Byte-level, the books carry legacy non-UTF-8 bytes.

def read(p):
    return open(p, "rb").read()

def write(p, b):
    open(p, "wb").write(b)

def u(s):
    return s.encode("utf-8")

# --- Progress: the entry header flips to RESOLVED ---
pp = r"doc\books\AdaptKey-Progress.md"
p = read(pp)
old_head = u("] - IMPLEMENTIERT (2026-12-21, History §704) - NOT yet device-confirmed:**")
new_head = u("] - RESOLVED, GERÄTE-BESTÄTIGT (2026-12-21, History §704; der Nutzer: \"Funktioniert perfekt. Bitte abschließen und den Plan nach done verschieben.\") - die §8-Checkliste bestätigt inklusive der Round-1-Nachbesserung:**")
assert p.count(old_head) == 1, "progress head not unique/found: %d" % p.count(old_head)
p = p.replace(old_head, new_head)
write(pp, p)
print("progress: header flipped")

# --- History: the §704 Gerätebestätigung paragraph at the end of §704 (end of file) ---
hp = r"doc\books\AdaptKey-History.md"
h = read(hp)
tail_anchor = u("Bump (derselbe unveröffentlichte 1.5.55-Slot); Suite 2.649 grün.\n")
assert tail_anchor in h, "history tail anchor missing"
add = (
    u("\n")
    + u("**§704-Gerätebestätigung (2026-12-21) - GERÄTE-BESTÄTIGT, Thema geschlossen.** Der Nutzer:\n")
    + u("\"Funktioniert perfekt. Bitte abschließen und den Plan nach done verschieben.\" — die §8-Checkliste\n")
    + u("bestätigt (schnelles Doppel-Space macht den Punkt mit leuchtendem Pending-Indikator und dem\n")
    + u("Capital-Arm; langsam bleibt Doppelspace; \"Wort.\" + Space + Space nie \"..\"; Ziffern/\"1. \"-Idiom;\n")
    + u("Feld-Gates; Ein-Backspace-Cleanup; Chip-Trigger; Tip einmalig; C-28/C-29-Schalter; D-651-Sauberkeit),\n")
    + u("inklusive der Round-1-Nachbesserung (der Bruch sitzt in reclaimWordAtCarets Genuine-Move-Zweig,\n")
    + u("nicht in onUpdateSelection). Der Plan `double-space-period.md` ist mit dem ABGESCHLOSSEN-Header nach\n")
    + u("`doc/plan/done/` verschoben; Progress, Spec und Topics tragen denselben Stand. Push fährt der Nutzer.\n")
)
idx = h.index(tail_anchor) + len(tail_anchor)
write(hp, h[:idx] + add + h[idx:])
print("history: gerätebestätigung appended")
