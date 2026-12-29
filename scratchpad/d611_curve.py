# D-611, phase 2: compares references for the frequency curve of plain nouns by simulation on the German dictionary.
# Benefit: one-key slips in nouns (weighted by everyday frequency). Harm: real words the dictionary does not know that would be changed.
# Models one-key substitutions only, takes the most frequent candidate. Usage: d611_curve.py [seed]
import math, random, sys
sys.path.insert(0, 'dictionaries')
from pathlib import Path
import second_sources
KEYS = ['qwertzuiopü', 'asdfghjklöä', 'yxcvbnm']
pos = {c: (r, i + (0, 0.25, 0.75)[r]) for r, row in enumerate(KEYS) for i, c in enumerate(row)}
near = {a: [b for b in pos if b != a and abs(pos[a][0] - pos[b][0]) <= 1 and abs(pos[a][1] - pos[b][1]) <= 1] for a in pos}
sys.path.insert(0, 'scratchpad')
names = set()
entry = {}
import re
exec(open('scratchpad/d611_third.py', encoding='utf-8').read().split("D = 'dict")[0])
for l in open('dictionaries/de/dict.tsv', encoding='utf-8'):
    p = l.rstrip('\n').split('\t')
    t = p[2].split(',')
    kind = 'name' if 'PROPER_NOUN' in t or p[0] in PICK else 'noun' if 'NOUN' in t else 'word'
    entry[p[0].lower()] = (int(p[1]), kind, p[0])
wf = second_sources.wordfreq(Path('dictionaries/dumps/wordfreq/wordfreq-3.1.1.tar.gz'), 'de')
en = {l.split('\t')[0].lower() for l in open('app/src/main/assets/en/dict.tsv', encoding='utf-8')}


def best(w):
    hits = {w[:i] + b + w[i + 1:] for i, a in enumerate(w) for b in near.get(a, ())}
    hits = [(entry[h][0], h) for h in hits if h in entry]
    return max(hits)[1] if hits else None


def score(h, ref):
    f, kind, _ = entry[h]
    return min(1.0, math.log(max(f, 1)) / math.log({'name': 2000, 'noun': ref, 'word': 25}[kind]))


random.seed(int(sys.argv[1]) if len(sys.argv) > 1 else 1)
nouns = [w for w, (f, k, s) in entry.items() if k == 'noun' and s[0].isupper() and 5 <= len(w) <= 14 and w in wf and w.isalpha()]
picked = random.choices(nouns, [wf[w] ** 0.5 for w in nouns], k=20000)
slips = []
for w in picked:
    i = random.randrange(len(w))
    if near.get(w[i]):
        s = w[:i] + random.choice(near[w[i]]) + w[i + 1:]
        if s not in entry:
            slips.append((s, w, best(s)))
unknown = [w for w in wf if w.isalpha() and 4 <= len(w) <= 14 and w not in entry]
harm = [(w, best(w)) for w in unknown]
harm = [(w, b) for w, b in harm if b]
print(len(slips), 'slips in nouns;', len(unknown), 'unknown words of everyday language,', len(harm), 'with a neighbour, of these not English', sum(w not in en for w, _ in harm))
for bar, name in ((0.70, 'aggressive'), (0.75, 'medium'), (0.90, 'cautious')):
    for ref in (2000, 400, 100, 50, 25):
        ok = sum(b == w and score(b, ref) >= bar for s, w, b in slips)
        bad = sum(b is not None and b != w and score(b, ref) >= bar for s, w, b in slips)
        h = [(w, b) for w, b in harm if score(b, ref) >= bar]
        hh = [x for x in h if x[0] not in en]
        print(f'{name:10} R={ref:5} fixed {100*ok/len(slips):5.1f} %  wrong word {100*bad/len(slips):4.1f} %  | unknown words changed {len(h):6}, not English {len(hh):6}, weight per million {sum(wf[w] for w,_ in hh)/1000:7.1f}')
new = [(wf[w], w, entry[b][2]) for w, b in harm if w not in en and score(b, 25) >= .75 > score(b, 2000)]
mid = [(wf[w], w, entry[b][2]) for w, b in harm if w not in en and score(b, 100) >= .75 > score(b, 2000)]
print('newly changed at 25:', len(new), ' '.join(f'{w}>{b}' for _, w, b in sorted(new, reverse=True)[:70]))
print('newly changed at 100:', len(mid), ' '.join(f'{w}>{b}' for _, w, b in sorted(mid, reverse=True)[:50]))
