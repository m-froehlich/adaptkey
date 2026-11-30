# -*- coding: utf-8 -*-
"""D-584 probes: DE dict policy (geography/persons), chat-pair word availability,
pinned-stopword interplay, EN orphan word classes."""
import io, os, re, sys, collections
sys.stdout.reconfigure(encoding="utf-8", errors="backslashreplace")
ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

def load_dict(path):
    folded, surf = {}, {}
    with io.open(path, encoding="utf-8") as f:
        for line in f:
            parts = line.rstrip("\n").split("\t")
            if parts and parts[0]:
                w = parts[0]
                freq = int(parts[1]) if len(parts) > 1 and parts[1].isdigit() else 0
                pos = parts[2] if len(parts) > 2 else ""
                surf[w] = (freq, pos)
                k = w.lower()
                if k not in folded or folded[k][0] < freq:
                    folded[k] = (freq, pos, w)
    return folded, surf

de_fold, de_surf = load_dict(os.path.join(ROOT, "dictionaries", "de", "dict.tsv"))
en_fold, en_surf = load_dict(os.path.join(ROOT, "app", "src", "main", "assets", "en", "dict.tsv"))

print("== DE dict policy probes ==")
geo = ["deutschland", "berlin", "münchen", "hamburg", "europa", "madrid", "wien", "zürich",
       "bosnien", "arabien", "atlantik", "montag", "januar", "montag", "sonntag"]
persons = ["sebastian", "anna", "mueller", "müller", "schmidt", "planck", "goethe", "schiller"]
commons = ["montag", "dienstag", "januar", "montag"]
for w in ["deutschland", "berlin", "münchen", "hamburg", "europa", "madrid", "wien",
          "bosnien", "arabien", "atlantik", "osteuropa", "elsass", "neiße",
          "sebastian", "anna", "müller", "planck", "goethe",
          "januar", "montag", "sonntag", "nacht", "morgen", "abend"]:
    hit = de_fold.get(w)
    print("  %-12s %s" % (w, ("de: y %s freq=%d pos=%s" % (hit[2], hit[0], hit[1])) if hit else "de: -"))

print("\n== chat-pair second words in de dict ==")
for w in ["nacht", "bald", "später", "klar", "grüße", "sinn", "dich", "mich", "dir", "uns",
          "gerne", "wieder", "gut", "schön", "danke", "bitte", "heute", "morgen", "gleich",
          "spaeter", "nachricht", "bescheid", "zeit", "lust", "durfte", "komm", "kommen",
          "geht", "gehts", "bin", "habe", "hast", "bist", "hat", "ist", "war", "gibt"]:
    hit = de_fold.get(w)
    print("  %-10s %s" % (w, ("y %s freq=%d" % (hit[2], hit[0])) if hit else "-"))

print("\n== DE orphan word classes (from analyze2 output files) ==")
owords = []
with io.open(os.path.join(ROOT, "scratchpad", "d584_de_orphan_words.tsv"), encoding="utf-8") as f:
    for line in f:
        if line.startswith("#"): continue
        w, c, inen, enfreq, _hint = line.rstrip("\n").split("\t")
        owords.append((w, int(c), inen == "y", enfreq))
print("  total orphan words: %d" % len(owords))
en_known = [(w, c) for w, c, inen, _ in owords if inen]
print("  EN-known (leakage candidates): %d words, mass %d" % (len(en_known), sum(c for _, c in en_known)))
alpha = re.compile(r"^[a-zäöüß]+$")
print("  non-alpha words: %d" % sum(1 for w, c, i, e in owords if not alpha.match(w)))
german_cand = [(w, c) for w, c, i, e in owords if not i and alpha.match(w)]
print("  not-EN-known alpha words (dict-add candidates): %d, mass %d" % (len(german_cand), sum(c for _, c in german_cand)))
print("  top 60 dict-add candidates:")
for w, c in sorted(german_cand, key=lambda x: -x[1])[:60]:
    print("    %-20s %d" % (w, c))

print("\n== EN orphan top words ==")
enw = []
with io.open(os.path.join(ROOT, "scratchpad", "d584_en_orphan_words.tsv"), encoding="utf-8") as f:
    for line in f:
        if line.startswith("#"): continue
        w, c = line.rstrip("\n").split("\t")
        enw.append((w, int(c)))
print("  total %d; top 50:" % len(enw))
for w, c in enw[:50]:
    print("    %-20s %d" % (w, c))
