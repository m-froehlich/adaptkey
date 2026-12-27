# D-666 §8 docs: insert the rework addendum paragraph into the D-666 Progress entry (before the
# "Tests:" paragraph), byte-level; the entry region is UTF-8 (verified).
from pathlib import Path

PATH = Path("doc/books/AdaptKey-Progress.md")
ANCHOR = "  Tests: `FavoriteEmojisTest` V2".encode("utf-8")

entry = (
    "  NACHBESSERUNG (§8, 2026-12-20, Geräte-Feedback zur Umsetzung; derselbe unveröffentlichte "
    "1.5.53-Slot, kein neuer Bump): (1) die Unterkategorien-Schalter fliegen komplett - der "
    "D-664-Chip-Mechanismus hatte als Kategorie-Gruppierung überlebt; jetzt zeigt jede "
    "Kategorie-Tab ausschließlich ihre volle Liste, der Panel-Konsum von subgroupBlocks ist weg "
    "(das Modell behält die Blöcke), und die einzige zweite Zeile überall ist die People-Ton-Zeile "
    "(Anzeigefarbe, nie Liste). (2) Die Ton-Zeile liest sich als Steuerleiste (Variante A, "
    "Question-Tool): solid modifierKeyBackground-Feld, inaktive Glyphen im keyHint-Grau gedimmt, "
    "der gewählte Ton hell hinter seinem Rahmen; das Feld fährt im Skin mit. (3) Favoriten-Tint nur "
    "außerhalb der Favoriten-Seite (dort ist jede Zelle per Definition Favorit - Rauschen); der "
    "Tint bleibt das Signal der Kategorie-Grids. (4) Die Suche ist ein schlichter Tab - der "
    "D-318-Rahmen bewusst rückgenommen (D-451-Präzedenz, im History-Anhang dokumentiert); der "
    "Ausgewählt-Rahmen ist das einzige Auszeichnungssignal, der Such-Fluss unangetastet. (5) "
    "SYMBOLS-Icon ⭐ -> ✅ (Question-Tool): 🌟 und ⭐ kollidierten fast identisch und 🌟 liegt "
    "sogar in der Smileys-Gruppe; ✅ ist ein Symbol-Gruppen-Emoji und nichts sonst trägt es. Tests: "
    "die Chip-Pins auf 'keine Unterkategorien-Zeile außer People-Ton', Variant-A-Pins (Feld, "
    "Dimm-Split, Skin-Nachzug), Favoriten-Seite ohne Tints, Tab-Leiste ohne Such-Rahmen, Icon-Pins "
    "👋/✅. Volle Suite 2.620 grün (0 Fehler), assembleRelease grün. Commits: (a) Code + Tests, "
    "(b) Docs; die §7-Geräteläufe umfassen die fünf Punkte.\n"
)
entry_b = entry.encode("utf-8")

raw = PATH.read_bytes()
idx = raw.find(ANCHOR)
assert idx > 0, "Tests anchor not found"
assert "NACHBESSERUNG (§8".encode("utf-8") not in raw, "already inserted"
PATH.write_bytes(raw[:idx] + entry_b + raw[idx:])
print("inserted before offset", idx)
