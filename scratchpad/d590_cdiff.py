import io, re

def parse(p):
    d = {}
    for l in io.open(p, encoding='utf-8'):
        m = re.match(r"D590C\ttyped='(.*)'\twant='(.*)'\trank=(\d+)\ttop7=(.*)", l.strip())
        if m:
            d[m.group(1)] = (int(m.group(3)), m.group(4))
    return d

v = parse('scratchpad/d590_contraction_vorher.tsv')
n = parse('scratchpad/d590_contraction_nachher2.tsv')
for k in v:
    vr, vt = v[k]
    nr, nt = n[k]
    if vr != nr or vt != nt:
        print('=== %s (want %s): rank %d -> %d' % (k, k, vr, nr))
        print('  vorher : %s' % vt)
        print('  nachher: %s' % nt)
