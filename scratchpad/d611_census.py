# D-611 phase gate: classifies every plain NOUN row of the current German dictionary by explicit lexicon evidence.
# Usage: d611_census.py <wiktionary cache> <posdict cache> <output tsv>. Report only.
import collections, sys

DICT = 'dictionaries/de/dict.tsv'
EN = 'app/src/main/assets/en/dict.tsv'
BANDS = ('<12', '12-49', '50-99', '100-299', '>=300')


def load(path):
    return {p[0]: set(p[1].split('|')) for p in (l.rstrip('\n').split('\t') for l in open(path, encoding='utf-8'))}


WIKT, POS = load(sys.argv[1]), load(sys.argv[2])


def direct_noun(w):
    return 'pos:noun' in WIKT.get(w, ()) or 'pos:abbrev' in WIKT.get(w, ()) or 'SUB' in POS.get(w, ())


def direct_name(w):
    return any(e.startswith('name:') for e in WIKT.get(w, ())) or any(e.startswith('EIG') for e in POS.get(w, ()))


def bases(w):
    return {e[5:].split(' (')[0] for e in WIKT.get(w, ()) if e.startswith('form:')}


def status(w):
    noun, name = direct_noun(w), direct_name(w)
    for b in bases(w):
        noun |= direct_noun(b) or bool({'pos:adj', 'pos:verb'} & WIKT.get(b, set()))
        name |= direct_name(b)
    if not noun and not name:
        ev = WIKT.get(w, ())
        noun = any(e.startswith('nounform:') for e in ev) or bool({'inflected-adj', 'inflected-verb', 'pos:adj', 'pos:verb'} & set(ev))
        name = not noun and any(e.startswith('nameform:') for e in ev)
    return noun, name


def band(f):
    return '<12' if f < 12 else '12-49' if f < 50 else '50-99' if f < 100 else '100-299' if f < 300 else '>=300'


# Words that may take part in a compound: proven nouns, adjectives and verbs, never names or unproven rows.
HEADS = {w.lower() for s in (WIKT, POS) for w in s if len(w) >= 3 and w[0].isupper() and direct_noun(w)}
HEADS |= {w.lower() for w, e in WIKT.items() if len(w) >= 4 and any(x.startswith('nounform:') or x == 'inflected-noun' for x in e)}
LEFTS = HEADS | {w for w, e in WIKT.items() if len(w) >= 3 and {'pos:adj', 'pos:verb', 'pos:adv', 'pos:prep', 'pos:prefix', 'pos:num'} & e}


def compound(w, depth=0):
    low = w.lower().replace('-', '')
    for i in range(len(low) - 4, 2, -1):
        if low[i:] not in HEADS:
            continue
        left = low[:i]
        for tail in ('', 's', 'es', 'n', 'en', 'er', 'e'):
            stem = left[:len(left) - len(tail)] if left.endswith(tail) else ''
            for add in ('', 'e', 'en'):
                if len(stem) >= 3 and stem + add in LEFTS:
                    return stem + add + '+' + low[i:]
        if depth < 2 and len(left) > 7:
            c = compound(left, depth + 1)
            if c:
                return c + '+' + low[i:]
    return None


def main():
    english = {l.split('\t', 1)[0].casefold() for l in open(EN, encoding='utf-8')}
    rows = [l.rstrip('\n').split('\t') for l in open(DICT, encoding='utf-8')]
    counts = collections.Counter()
    with open(sys.argv[3], 'w', encoding='utf-8', newline='\n') as out:
        for p in rows:
            tags = p[2].split(',')
            if 'NOUN' not in tags or 'PROPER_NOUN' in tags:
                continue
            w, f = p[0], int(p[1])
            lemma = p[3] if len(p) > 3 else ''
            noun, name = status(w)
            ev = ''
            if not noun and not name and lemma:
                noun, name = status(lemma)
                ev = 'lemma ' + lemma
            if w[0].islower():
                cls = 'LOWER'
            elif noun and name:
                cls = 'BOTH'
            elif noun:
                cls = 'NOUN'
            elif name:
                cls = 'NAME'
            else:
                ev = compound(w) or ''
                cls = 'COMPOUND' if ev else 'UNPROVEN'
            if not ev:
                ev = ' '.join(sorted(e for e in WIKT.get(w, set()) | POS.get(w, set()) if not e.startswith(('nounform', 'nameform'))))[:90]
            counts[cls, band(f)] += 1
            out.write('\t'.join((w, str(f), p[2], lemma, band(f), cls, 'en' if w.casefold() in english else '', ev)) + '\n')
    print('class'.ljust(10), *(b.rjust(8) for b in BANDS))
    for c in ('NOUN', 'COMPOUND', 'BOTH', 'NAME', 'UNPROVEN', 'LOWER'):
        print(c.ljust(10), *(str(counts[c, b]).rjust(8) for b in BANDS))


if __name__ == "__main__":
    main()
