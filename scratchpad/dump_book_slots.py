# Dump every D-xxx label slot (bracket or paren) in the three books, fully,
# with nesting-aware extraction, classified for review.
import re
import sys
from collections import Counter

sys.path.insert(0, "scratchpad")
from translate_topics_labels import M  # old German table label -> new English label

BOOKS = ["AdaptKey-Spec.md", "AdaptKey-Progress.md", "AdaptKey-History.md"]

table_en = {}
for ln in open("doc/books/AdaptKey-Topics.md", encoding="utf-8", newline=""):
    m = re.match(r"\|\s*(?:↳\s*)?D-(\d{1,3})([^\d]|$)", ln)
    if not m:
        continue
    table_en[int(m.group(1))] = ln.split("|")[2].strip()

UML = re.compile(r"[äöüßÄÖÜ]")
DE_WORDS = {
    "der", "die", "das", "und", "mit", "aus", "nach", "vor", "bei", "vom", "im", "am", "als",
    "wie", "noch", "nicht", "kein", "keine", "neuer", "neue", "neues", "kleiner", "weitere",
    "weiterer", "entfernt", "bestätigt", "geprüft", "gelabelt", "gelöst", "geschlossen",
    "offen", "paket", "pakete", "reihe", "zeile", "zeilen", "taste", "tasten", "wort",
    "wörter", "sprache", "sprachen", "korrektur", "vorschlag", "vorschläge", "gelernt",
    "gerät", "nutzer", "entscheid", "richtige", "geladene", "unterwegs", "gefegt",
    "bündellose", "zweiglücke", "reparatur", "lesart", "gehostete", "verwaiste",
    "erzwungen", "versäumnis", "flexionen", "stoppwörter", "geheilt", "großschreibung",
    "verzögert", "entschärft", "lernen", "fremdwörter", "meldung", "gehärtet",
    "persönliche", "frequenz", "gebündelter", "bleiben", "chips", "trennung", "runde",
    "runden", "seitennavigation", "komma", "leertaste", "vorschlagsleiste", "zeichen",
    "wörterbuch", "folgewort", "prominenz", "seite", "seiten", "zahl", "zahlen",
    "verzögerung", "untergrenze", "konfliktcheck", "schritte", "unverändert", "klammer",
    "gewicht", "gewichtsverhältnis", "zweck", "entschlüsselt", "einstieg", "neueste",
    "armiert", "lehrt", "kürzel", "heilt", "zieht", "trägt", "verdacht", "ausbluten",
    "seedbare", "geometrie", "unterreihe", "ziele", "zieh", "beschreibungen",
    "berichtigte", "einträge", "einträge", "vermerk", "kürzel", "folgemit", "schwellen",
}

def germanish(t):
    if UML.search(t):
        return True
    words = set(re.findall(r"[A-Za-zÄÖÜäöüß]+", t.lower()))
    return bool(words & DE_WORDS)

OPEN = re.compile(r"(?<![A-Za-z0-9])(D-\d{1,3}(?:-followup)?(?:/D-\d{1,3}(?:-followup)?)*)\s*([\[(])")
PAIR = {"[": "]", "(": ")"}

def extract(text):
    """Yield (group, open_idx, inner_start, inner_end) for every label slot."""
    out = []
    for m in OPEN.finditer(text):
        open_ch = m.group(2)
        close_ch = PAIR[open_ch]
        depth, j = 1, m.end()
        while j < len(text) and depth:
            if text[j] == open_ch:
                depth += 1
            elif text[j] == close_ch:
                depth -= 1
            j += 1
        if depth == 0:
            out.append((m.group(1), m.start(2), m.end(), j - 1))
    return out

for book in BOOKS:
    text = open("doc/books/" + book, encoding="utf-8", errors="surrogateescape", newline="").read()
    counts = Counter()
    print(f"===== {book}")
    for group, o, s, e in extract(text):
        inner = text[s:e]
        t = inner.strip()
        first = int(re.match(r"D-(\d{1,3})", group).group(1))
        en = table_en.get(first)
        if en is not None and t == en:
            counts["already-en"] += 1
            continue
        if t in M:
            counts["old-table-label"] += 1
            print(f"  OLD {group}: {inner!r}  ->  {M[t]!r}")
        elif germanish(t):
            counts["german-divergent"] += 1
            print(f"  DIV {group}: {inner!r}")
        else:
            counts["other"] += 1
            print(f"  OTH {group}: {inner!r}")
    print(f"  -- counts: {dict(counts)}")
