import sys

sys.stdout.reconfigure(encoding="utf-8", errors="replace")

p = "doc/books/AdaptKey-Progress.md"
t = open(p, "rb").read().decode("utf-8")

FOLLOW_END = "Das Thema bleibt offen bis zur Bestätigung des Nachfolge-Builds.\n"
assert t.count(FOLLOW_END) == 2, "expected the duplicated follow-up paragraph"

# Deduplicate: drop the second copy together with the blank-line separator before it.
first = t.find(FOLLOW_END)
second = t.find(FOLLOW_END, first + 1)
start = t.rfind("\n\n\n", 0, second)
assert first < start < second
# t[:start] ends with follow1's final "." (no newline); follow2's own "\n" completes that line.
t = t[:start] + "\n" + t[second + len(FOLLOW_END):]
assert t.count(FOLLOW_END) == 1, "dedup failed"

# Append the closure paragraph inside the entry, right after the follow-up paragraph.
CLOSURE = ('  Abschluss (2026-12-08, 1.4.34/670 mit den gekürzten Titeln, §633): "Perfekt. Bitte abschließen." - '
           "der Nachfolge-Build (gleiche Version, neuer sha256 3e9358e1…) trägt die 32-Locale-Titel-Kürzung (d53e5a36); "
           "damit sind alle Checks der Plan-§6-Liste auf dem Gerät bestätigt (AUS → keine Ecksymbole, Popups/Long-Press/"
           "Hysterese/Wisch unverändert; AN → wie heute; Backup exportiert/importiert den Schalter). Der Push von main "
           '(zur Nutzer-Anfrage "PR als gemergt markieren und schließen") ließ GitHub den Nutzer-PR 25 automatisch als '
           "gemergt markieren (merge_commit = unser Merge-Commit e76d90c2, die gemeldeten Konflikte gegenstandslos). "
           "Plan `alt-hints-visibility.md` nach done/ verschoben (ABGESCHLOSSEN-Header, ein-Datei-git-mv), History §633 + "
           "Bestätigungs-Absatz. Thema geschlossen.\n")
i = t.find(FOLLOW_END)
assert i > 0
t = t[: i + len(FOLLOW_END)] + CLOSURE + t[i + len(FOLLOW_END):]

open(p, "w", encoding="utf-8", newline="\n").write(t)

# Verify final structure: one follow paragraph, one closure paragraph, still one D-636 entry, D-632 intact.
t2 = open(p, "rb").read().decode("utf-8")
assert t2.count(FOLLOW_END) == 1
assert t2.count("Abschluss (2026-12-08, 1.4.34/670 mit den gekürzten Titeln") == 1
assert t2.count("- **D-636 [") == 1
assert t2.count("- **D-632 [") == 1
print("progress dedup + closure ok")
