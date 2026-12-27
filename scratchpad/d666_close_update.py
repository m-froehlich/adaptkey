# D-666 closure: update the Progress entry header + tail (History was already appended).
from pathlib import Path

PPATH = Path("doc/books/AdaptKey-Progress.md")
praw = PPATH.read_bytes()

old_head = (
    "- **D-666 [Emoji Panel Reorg] - IMPLEMENTIERT (2026-12-20, Commits (a)-(c)) - NOT yet "
    "device-confirmed: eine persönliche Liste"
)
new_head = (
    "- **D-666 [Emoji Panel Reorg] - RESOLVED, GERÄTE-BESTÄTIGT (2026-12-20, History §701 + "
    "Abschluss-Addendum; der Nutzer: \"Der Rest des Planes ist mit den Nachbesserungen jetzt "
    "perfekt.\"): eine persönliche Liste"
)
assert old_head.encode("utf-8") in praw, "entry header not found"
assert new_head.encode("utf-8") not in praw, "header already updated"

old_tail = (
    "Geräteläufe: Plan §7 (öffnet auf Favoriten mit den sechs Vorbelegungen, Einmal-Exot kommt "
    "nicht nach vorn, Floor hält bei 6, Long-Press-Chip + Tap löscht auch darunter, People 402 "
    "Einträge mit Ton-Zeile ohne Scroll-Sprung, Ton überlebt den Neustart, Suche unverändert, "
    "keine Uhr mehr). Push fährt der Nutzer."
)
new_tail = (
    "Geräteläufe: Plan §7 (öffnet auf Favoriten mit den sechs Vorbelegungen, Einmal-Exot kommt "
    "nicht nach vorn, Floor hält bei 6, Long-Press-Chip + Tap löscht auch darunter, People 402 "
    "Einträge mit Ton-Zeile ohne Scroll-Sprung, Ton überlebt den Neustart, Suche unverändert, "
    "keine Uhr mehr) - ALLE bestätigt, inklusive der fünf §8-Punkte. Der Plan ist mit dem "
    "ABGESCHLOSSEN-Header nach done/ verschoben (History §701 + Abschluss-Addendum). Push fährt "
    "der Nutzer."
)
assert old_tail.encode("utf-8") in praw, "entry tail not found"

p = praw.decode("utf-8", errors="surrogateescape")
p = p.replace(old_head, new_head, 1)
p = p.replace(old_tail, new_tail, 1)
PPATH.write_bytes(p.encode("utf-8", errors="surrogateescape"))
print("progress entry updated")
