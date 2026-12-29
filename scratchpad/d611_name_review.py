# D-611: sorts the rare PROPER_NOUN rows without lexicon evidence into keep and delete.
# Usage: d611_name_review.py <wiktionary cache> <posdict cache> <large_de.msgpack.gz> <output tsv>
import collections, gzip, struct, sys
import d611_census as C


def unpack(b, i=0):
    t = b[i]
    if t < 0x80:
        return t, i + 1
    if 0x80 <= t < 0x90 or t in (0xde, 0xdf):
        n, i = (t & 15, i + 1) if t < 0x90 else (int.from_bytes(b[i + 1:i + (3 if t == 0xde else 5)], 'big'), i + (3 if t == 0xde else 5))
        d = {}
        for _ in range(n):
            k, i = unpack(b, i)
            d[k], i = unpack(b, i)
        return d, i
    if 0x90 <= t < 0xa0 or t in (0xdc, 0xdd):
        n, i = (t & 15, i + 1) if t < 0xa0 else (int.from_bytes(b[i + 1:i + (3 if t == 0xdc else 5)], 'big'), i + (3 if t == 0xdc else 5))
        r = []
        for _ in range(n):
            v, i = unpack(b, i)
            r.append(v)
        return r, i
    if 0xa0 <= t < 0xc0 or t in (0xd9, 0xda, 0xdb):
        w = {0xd9: 1, 0xda: 2, 0xdb: 4}.get(t, 0)
        n = t & 31 if not w else int.from_bytes(b[i + 1:i + 1 + w], 'big')
        i += 1 + w
        return b[i:i + n].decode('utf-8'), i + n
    if t in (0xcc, 0xcd, 0xce, 0xcf):
        w = 1 << (t - 0xcc)
        return int.from_bytes(b[i + 1:i + 1 + w], 'big'), i + 1 + w
    raise ValueError(hex(t))


def main():
    data, _ = unpack(gzip.open(sys.argv[3]).read())
    zipf = {}
    for cb, words in enumerate(data[1:]):
        for w in words:
            zipf[w] = 9 - cb / 100
    n = collections.Counter()
    with open(sys.argv[4], 'w', encoding='utf-8', newline='\n') as f:
        for l in open('scratchpad/d611_unknown_names.tsv', encoding='utf-8'):
            w, c, tags = l.rstrip('\n').split('\t')
            if int(c) >= 50:
                continue
            z = zipf.get(w.lower(), 0)
            why = 'word' if C.compound(w) or w.lower() in C.HEADS or C.WIKT.get(w) and any(not e.startswith('nameform') for e in C.WIKT[w]) else 'nameform' if C.WIKT.get(w) else ''
            f.write(f'{w}\t{c}\t{tags}\t{z:.2f}\t{why}\n')
            n[why or 'none', '0' if not z else '<2' if z < 2 else '2-2.5' if z < 2.5 else '2.5-3' if z < 3 else '>=3'] += 1
    for k, v in sorted(n.items()):
        print(k, v)


if __name__ == "__main__":
    main()
