# D-611: finds deleted rows that are English words one slip away from a common German word ("wine" - "eine").
# They have to stay known to German, otherwise D-687 (Foreign Near-Miss Words) may correct them. Usage: <old dict.tsv> [--write <old bigram.tsv>]
import sys
KEYS = ['1234567890ß', 'qwertzuiopü', 'asdfghjklöä', 'yxcvbnm']
pos = {c: (r, i + (0, 0.5, 0.75, 1.25)[r]) for r, row in enumerate(KEYS) for i, c in enumerate(row)}
near = {a: {b for b in pos if b != a and abs(pos[a][0] - pos[b][0]) <= 1 and abs(pos[a][1] - pos[b][1]) <= 1} for a in pos}
rows = [l.rstrip('\n').split('\t') for l in open('dictionaries/de/dict.tsv', encoding='utf-8')]
old = [l.rstrip('\n').split('\t') for l in open(sys.argv[1], encoding='utf-8')]
now = {p[0].lower(): int(p[1]) for p in rows}
common = {w for w, n in now.items() if n >= 300}
english = {l.split('\t')[0].lower() for l in open('app/src/main/assets/en/dict.tsv', encoding='utf-8')}
back = []
for p in old:
    w = p[0].lower()
    if w in now or w not in english:
        continue
    hits = {w[:i] + b + w[i + 1:] for i, a in enumerate(w) for b in near.get(a, ())} | {w[:i] + a + w[i:] for i, a in enumerate(w) if a not in 'aeiouäöü'}
    hits &= common
    if hits:
        back.append((p, sorted(hits)))
print(len(back), ' '.join(f'{p[0]}>{"/".join(h)}' for p, h in back))
if '--write' in sys.argv:
    want = {p[0] for p, _ in back}
    left = {p[0] for p in rows}
    links = {p[0]: p for p in rows}
    out = [links.get(p[0], p) for p in old if p[0] in left or p[0] in want]
    known = left | want
    for p in out:
        if len(p) > 3 and p[3] not in known:
            del p[3]
    assert left <= {p[0] for p in out}
    open('dictionaries/de/dict.tsv', 'w', encoding='utf-8', newline='').write('\n'.join('\t'.join(p) for p in out) + '\n')
    words = {p[0].lower() for p in out}
    pairs = open(sys.argv[sys.argv.index('--write') + 1], encoding='utf-8', newline='').read().split('\n')
    open('dictionaries/de/bigram.tsv', 'w', encoding='utf-8', newline='').write('\n'.join(l for l in pairs if not l or l.split('\t')[0] in words and l.split('\t')[1] in words))
    print('rows', len(out))
