# Census: find every D-xxx citation with a (label) / [label] suffix in the three books,
# classify each captured text (old German table label / divergent German / other),
# so the replacement pass only touches genuine German label citations.
import re
import sys
from collections import Counter

sys.path.insert(0, "scratchpad")
from translate_topics_labels import M  # old German table label -> new English label

BOOKS = ["AdaptKey-Spec.md", "AdaptKey-Progress.md", "AdaptKey-History.md"]

# current table: D-number -> English label (base rows + followup rows)
table_en = {}
for ln in open("doc/books/AdaptKey-Topics.md", encoding="utf-8", newline=""):
    m = re.match(r"\|\s*(?:↳\s*)?D-(\d{1,3})([^\d]|$)", ln)
    if not m:
        continue
    cells = ln.split("|")
    table_en[int(m.group(1))] = cells[2].strip()

old_to_new = M  # keys: old German labels

def germanish(t):
    if re.search(r"[äöüßÄÖÜ]", t):
        return True
    words = set(re.findall(r"[A-Za-zÄÖÜäöüß]+", t.lower()))
    hits = words & {
        "der", "die", "das", "und", "mit", "aus", "nach", "vor", "bei", "vom", "im", "am",
        "als", "wie", "noch", "nicht", "kein", "keine", "neuer", "neue", "neues", "kleiner",
        "weitere", "weiterer", "entfernt", "bestätigt", "geprüft", "gelabelt", "gelöst",
        "geschlossen", "offen", "paket", "pakete", "reihe", "zeile", "zeilen", "taste",
        "tasten", "wort", "wörter", "sprache", "sprachen", "korrektur", "vorschlag",
        "vorschläge", "gelernt", "gerät", "nutzer", "entscheid", "richtige", "geladene",
        "unterwegs", "gefegt", "bündellose", "zweiglücke", "reparatur", "lesart",
        "gehostete", "verwaiste", "erzwungen", "versäumnis", "flexionen", "stoppwörter",
        "überschneidungs", "kontraktionen", "geheilt", "großschreibung", "verzögert",
        "entschärft", "lernen", "fremdwörter", "meldung", "manualer", "ge härtet",
        "gehärtet", "persönliche", "frequenz", "gebündelter", "bleiben", "chips",
    }
    return bool(hits)

BRACKET = re.compile(r"(?<![A-Za-z0-9])(D-\d{1,3}(?:/D-\d{1,3})*)\s*\[([^\[\]]+)\]")
PAREN = re.compile(r"(?<![A-Za-z0-9])(D-\d{1,3}(?:/D-\d{1,3})*)\s*\(([^()]+)\)")

for book in BOOKS:
    raw = open("doc/books/" + book, "rb").read()
    text = raw.decode("utf-8", errors="surrogateescape")
    counts = Counter()
    review = []
    for rx in (BRACKET, PAREN):
        for m in rx.finditer(text):
            group, captured = m.group(1), m.group(2)
            first = int(re.match(r"D-(\d{1,3})", group).group(1))
            t = captured.strip()
            en = table_en.get(first)
            if en is not None and t == en:
                counts["already-en"] += 1
            elif t in old_to_new:
                counts["old-table-label"] += 1
                review.append(("OLD", group, t, old_to_new[t]))
            elif germanish(t):
                counts["german-divergent"] += 1
                review.append(("DIV", group, t, en))
            else:
                counts["other"] += 1
                review.append(("OTH", group, t, en))
    print(f"===== {book}: {dict(counts)}")
    for kind, group, t, en in review:
        print(f"  {kind} {group}: {t!r}" + (f"  ->  {en!r}" if kind != "OLD" else f"  ->  {old_to_new[t]!r}"))
    if book == "AdaptKey-History.md":
        print(f"  [note] non-utf8 0xa7 bytes in file: {raw.count(b'\xa7')} (pre-existing mojibake, left untouched)")
