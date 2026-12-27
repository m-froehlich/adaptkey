# -*- coding: utf-8 -*-
# D-675 closure: mark the Progress entry device-confirmed (byte-safe, CRLF file).
PATH = r"D:\workspace-ai\adapt-key\doc\books\AdaptKey-Progress.md"

OLD = "- RESOLVED (2026-12-22, History §706): Nutzer-Anfrage zur F-Droid-Reviewer-Festigkeit von D-669s F3-Call."
NEW = ("- RESOLVED, GERÄTE-BESTÄTIGT (2026-12-22, History §706 + Nachbesserungs-Addendum; der Nutzer: "
       "\"Perfekt, funktioniert. Bitte abschließen.\"): Nutzer-Anfrage zur F-Droid-Reviewer-Festigkeit "
       "von D-669s F3-Call.")

with open(PATH, "rb") as f:
    data = f.read()
old_b = OLD.encode("utf-8")
if "GERÄTE-BESTÄTIGT (2026-12-22, History §706".encode("utf-8") in data:
    print("ALREADY MARKED")
elif data.count(old_b) != 1:
    raise SystemExit("anchor occurrences: %d" % data.count(old_b))
else:
    data = data.replace(old_b, NEW.encode("utf-8"))
    with open(PATH, "wb") as f:
        f.write(data)
    print("marked GERÄTE-BESTÄTIGT")
