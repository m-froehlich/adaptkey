# D-667 docs: insert the Progress entry above the D-666 entry (newest on top), byte-level (UTF-8 region).
from pathlib import Path

PATH = Path("doc/books/AdaptKey-Progress.md")
ANCHOR = "- **D-666 [Emoji Panel Reorg]".encode("utf-8")

entry = (
    "- **D-667 [Feature Overview: Emoji Entry] - IMPLEMENTIERT (2026-12-20, History \u00a7702) - NOT yet "
    "device-confirmed: der Katalog-Eintrag \"Emoji Panel durchsuchen\" (f35) wird zum "
    "Emoji-Panel-Eintrag verallgemeinert - der Titel tr\u00e4gt die reale Zahl (\"Fast 4.000 "
    "durchsuchbare Emojis\"; der Datensatz ist das exakte RGI-Set mit 3.963 Eintr\u00e4gen, das "
    "Keyword-Asset deckt 3.963/3.963 ab), und die Beschreibung geht ins Detail: komplettes "
    "offizielles Set in neun Kategorien, durchsuchbar auf Deutsch UND Englisch durch Eintippen "
    "eines Worts im Panel; Favoriten, die sich aus der Benutzung bauen (aufsteigen/fallen, Top 6 "
    "verfallen nie, L\u00f6schen per Langdruck nach Best\u00e4tigung); und der \U0001F44B-Tab mit dem "
    "gemerkten Ton-Umschalter. Text-Refresh in place nach der D-661-Schranke (weiterhin 42 "
    "Eintr\u00e4ge, gleicher Sektions-Slot), f44 (Emoji-Taste) bleibt eigenst\u00e4ndig. Base-EN + DE von "
    "Hand, 30 Entwurfs-\u00dcbersetzungen per CRLF-erhaltendem Skript (fr/it-Apostrophe als einzige "
    "Escape-F\u00e4lle - der erste Lauf doppelt-escapte sie, der Ressourcen-Compiler fing es). Kein "
    "Test pinnt die Werte; UiLocaleConsistencyTest gr\u00fcn, volle Suite 2.620 gr\u00fcn (0 Fehler), "
    "assembleRelease gr\u00fcn. Derselbe unver\u00f6ffentlichte 1.5.53-Slot, kein Bump. Commits: (a) "
    "Strings, (b) Docs. Push f\u00e4hrt der Nutzer.\n"
)
entry_b = entry.encode("utf-8")

raw = PATH.read_bytes()
idx = raw.find(ANCHOR)
assert idx > 0, "anchor not found"
assert "D-667 [Feature Overview: Emoji Entry]".encode("utf-8") not in raw, "already present"
PATH.write_bytes(raw[:idx] + entry_b + raw[idx:])
print("inserted before offset", idx)
