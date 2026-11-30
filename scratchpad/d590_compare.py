import io, re

def ranks(p):
    d = {}
    for l in io.open(p, encoding='utf-8'):
        m = re.match(r"D590\ttyped='(.*)'\twant='(.*)'\trownk=(\d+)\ttop3=(.*)", l.strip())
        if m:
            d[(m.group(1), m.group(2))] = (int(m.group(3)), m.group(4))
    return d

v = ranks('scratchpad/d590_vorher_ranks.tsv')
n = ranks('scratchpad/d590_nachher_ranks.tsv')
moved = 0
for k in v:
    if k not in n:
        print('MISSING', k)
        continue
    vr, vt = v[k]
    nr, nt = n[k]
    if nr != vr:
        moved += 1
        print('%s -> %s: %d -> %d' % (k[0], k[1], vr, nr))
        print('   nachher top3: %s' % nt)
print('moved: %d of %d' % (moved, len(v)))
