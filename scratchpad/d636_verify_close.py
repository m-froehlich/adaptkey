import sys, os

sys.stdout.reconfigure(encoding="utf-8", errors="replace")

SEC = "## \u00a7".encode("utf-8")

h = open("doc/books/AdaptKey-History.md", "rb").read()
sections = h.split(SEC)
print("History:", len(h), "bytes, sections:", len(sections) - 1)
print("last section head:", sections[-1][:60].decode("utf-8"))
print("History ends with closure:", h.rstrip().endswith("the theme closes.".encode("utf-8")))

p = open("doc/books/AdaptKey-Progress.md", "rb").read().decode("utf-8")
anchors = [
    "D-636 [Alt-Hinweise",
    "RESOLVED, device-confirmed (2026-12-08",
    "Abschluss (2026-12-08, 1.4.34/670 mit den gek\u00fcrzten Titeln",
    "Thema geschlossen.",
    "- **D-632 [",
    "- **D-631 [",
]
print("Progress anchors:", {a[:30]: (a in p) for a in anchors})

m = open("doc/plan/done/alt-hints-visibility.md", "rb").read().decode("utf-8")
print("Plan in done/, ABGESCHLOSSEN header:", "ABGESCHLOSSEN" in m.split("\n")[2])
print("open-folder copy gone:", not os.path.exists("doc/plan/alt-hints-visibility.md"))
