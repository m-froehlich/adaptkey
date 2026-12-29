# D-611: lists the nouns whose Wiktionary senses describe a name (place, god, person, brand), or that no second source knows.
# Usage: d611_gloss.py <posdict cache> <output tsv>. Report only.
import gzip, json, re, sys
NAME = re.compile(r'\b(Stadt|Gemeinde|Ort|Ortschaft|Dorf|Fluss|Insel|Gebirge|Landschaft|Region|Provinz|Bundesland|Bundesstaat|Staat|Land|Ortsteil|Stadtteil|Gott|Göttin|Gottheit|Gestalt|Figur|Vorname|Familienname|Nachname|Name|Unternehmen|Marke|Firma|Sternbild|Planet|Mond|Titan|Held|Sagengestalt|Volk|Eigenname)\b')
nouns = {}
for l in open('dictionaries/de/dict.tsv', encoding='utf-8'):
    p = l.rstrip('\n').split('\t')
    t = p[2].split(',')
    if 'NOUN' in t and 'PROPER_NOUN' not in t and p[0][0].isupper() and int(p[1]) >= 50:
        nouns[p[0]] = (int(p[1]), p[2])
sub = {l.split('\t')[0] for l in open(sys.argv[1], encoding='utf-8') if 'SUB' in l.split('\t')[1]}
senses = {}
for l in gzip.open('dictionaries/dumps/de/de-extract.jsonl.gz', 'rt', encoding='utf-8'):
    if '"lang_code": "de"' not in l:
        continue
    d = json.loads(l)
    if d.get('lang_code') == 'de' and d.get('word') in nouns and d.get('pos') != 'name':
        senses.setdefault(d['word'], []).extend((s.get('glosses') or [''])[0] for s in d.get('senses', []))
with open(sys.argv[2], 'w', encoding='utf-8', newline='\n') as f:
    for w, (n, t) in nouns.items():
        g = [x for x in senses.get(w, []) if x]
        why = 'name-gloss' if g and all(NAME.search(x[:60]) for x in g) else 'no-second' if w not in sub else ''
        if why:
            f.write(f'{w}\t{n}\t{t}\t{why}\t{" / ".join(x[:70] for x in g[:3])}\n')
