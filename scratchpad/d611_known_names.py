# D-611 phase gate: lists the rows already tagged PROPER_NOUN that no lexicon knows as a name.
# Usage: d611_known_names.py <wiktionary cache> <posdict cache> <output tsv>. Report only.
import collections, sys
known = set()
for path in sys.argv[1:3]:
    for l in open(path, encoding='utf-8'):
        w, e = l.rstrip('\n').split('\t')
        if 'name:' in e or 'EIG' in e or 'pos:noun' in e or 'SUB' in e:
            known.add(w)
n = collections.Counter()
with open(sys.argv[3], 'w', encoding='utf-8', newline='\n') as f:
    for l in open('dictionaries/de/dict.tsv', encoding='utf-8'):
        p = l.rstrip('\n').split('\t')
        if 'PROPER_NOUN' not in p[2].split(','):
            continue
        if p[0] in known or len(p) > 3 and p[3] in known:
            n['known'] += 1
            continue
        c = int(p[1])
        n['<12' if c < 12 else '12-49' if c < 50 else '50-99' if c < 100 else '>=100'] += 1
        f.write('\t'.join(p[:3]) + '\n')
print(dict(n))
