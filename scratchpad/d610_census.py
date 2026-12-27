# D-610 census v3: classify every plain-NOUN row of the German dictionary by evidence.
# Report-only (no dict.tsv change). Population: rows tagged NOUN without PROPER_NOUN.
# Classification chain (capitalized rows), per plan plain-noun-noise-purge.md section 3.2:
#   KEEP-shield     : surface is a Wiktionary nomen lemma / genitive / plural / plural+n
#   KEEP-lemmalink  : the row's lemma column resolves into the nomen shield
#   KEEP-adj        : surface is a Wiktionary adjective declension form (adjectival nouns)
#   KEEP-multitag   : NOUN carries further POS tags (nominalisations, POS-foundation rows);
#                     EN-fold hits among them go to SUSPECT-en (review)
#   ART-roman       : pure roman-numeral surfaces (II/IV/MMVI-class corpus residue)
#   ART-en-*        : EN-fold stem relation without a German stem row (Boards/Onlinen/Roberte/Printing)
#   KEEP-nomina     : German derivation suffix (-ung/-keit/-heit/-schaft/-ling/-tum/-nis/-ität/-ation);
#                     the Wiktionary shield has a systematic gap there (Umkehrung/Einbindung class)
#   DEMONYM-cand    : -er form over a PROPER_NOUN stem row (Flensburger) - kept only via curation
#   KEEP-genitive   : -s/-es over a plain NOUN stem row with freq >= 150 (Stromes -> Strom)
#   RETAG-of-name   : -s/-es over a PROPER_NOUN stem row (Spaniens -> Spanien) - retag keeps
#                     the surface consistent with its own base row
#   ART-truncated   : word+e/+en/+n is a more frequent dictionary NOUN row (Kontroll -> Kontrolle)
#   KEEP-compound   : Fugen-aware compound split into known words (Atmungs-kette, Hoch-waesser)
#   SUSPECT-en      : EN-fold hit without any of the above (brands + EN corpus noise, review)
#   SUSPECT-nonalpha: characters outside the German letter/hyphen set
#   ART-latinized   : ae/oe/ue transliteration without umlauts (Gemeindeveraenderungen class)
#   RETAG-cand      : unshielded (default fate: PROPER_NOUN retag, user-confirmed 2026-11-30)
# Lowercase NOUN rows (extraction artifacts): LOWER-dupfold / LOWER-allcaps / LOWER-review.
import io, re, sys, random, collections
sys.path.insert(0, 'dictionaries')
from clean_dict import compound_parts, parse_row

DICT = 'dictionaries/de/dict.tsv'
EN = 'app/src/main/assets/en/dict.tsv'
NOMEN = 'dictionaries/de/wiktionary_nomen.tsv'
ADJ = 'dictionaries/de/wiktionary_adjektive.tsv'

GERMAN_CHARS = re.compile(r"^[A-Za-zÄÖÜäöüß][A-Za-zÄÖÜäöüß\-]*$")
NOMINA_SUFFIXES = ('ungen', 'ung', 'keiten', 'keit', 'heiten', 'heit', 'lichkeiten',
                   'lichkeit', 'samkeiten', 'samkeit', 'schaften', 'schaft', 'linge', 'ling',
                   'tums', 'tümer', 'tum', 'nisse', 'nis', 'itäten', 'ität',
                   'ationen', 'ation', 'isierungen', 'isierung')

def band(freq):
    if freq < 12: return '<12'
    if freq < 50: return '12-49'
    if freq < 100: return '50-99'
    if freq < 300: return '100-299'
    if freq < 500: return '300-499'
    return '>=500'

def unfold(s):
    return s.replace('ä', 'a').replace('ö', 'o').replace('ü', 'u').replace('ß', 'ss')

def compound_v2(word, vocab):
    """D-504's plain split first (multi-part), then a Fugen-aware 2-part split.
    v3: parts >= 4 chars, umlaut unfolding on each part (Hochwaesser -> Hochwasser)."""
    cp = compound_parts(word, vocab)
    if cp:
        return cp
    low = word.lower()
    n = len(low)
    for i in range(4, n - 3):
        left = low[:i]
        right = low[i:]
        l_ok = (left in vocab or unfold(left) in vocab
                or (left + 'e') in vocab or unfold(left + 'e') in vocab
                or (left + 's') in vocab or unfold(left + 's') in vocab
                or (left + 'en') in vocab)
        if not l_ok:
            continue
        if right in vocab or unfold(right) in vocab:
            return [left, right]
        if right[0] in 'sn' and len(right) >= 5 and (right[1:] in vocab or unfold(right[1:]) in vocab):
            return [left, right[0] + '|' + right[1:]]
    return None

def main():
    shield_forms = {}
    shield_lemmas = set()
    for i, l in enumerate(io.open(NOMEN, encoding='utf-8')):
        if i == 0 or not l.strip():
            continue
        cols = l.rstrip('\n').split('\t')
        lemma = cols[0]
        shield_lemmas.add(lemma.casefold())
        forms = [lemma]
        if len(cols) > 2 and cols[2]:
            forms.append(cols[2])
        if len(cols) > 3 and cols[3]:
            forms.append(cols[3])
            forms.append(cols[3] + 'n')
        for f in forms:
            shield_forms.setdefault(f.casefold(), lemma)
    adj_forms = set()
    with io.open(ADJ, encoding='utf-8') as f:
        f.readline()
        for l in f:
            if l.strip():
                adj_forms.add(l.split('\t')[0].casefold())
    print(f"nomen shield: {len(shield_lemmas)} lemmas, {len(shield_forms)} forms; "
          f"adjective forms: {len(adj_forms)}")

    rows = []
    for line in io.open(DICT, encoding='utf-8'):
        rows.append((line.rstrip('\n'), parse_row(line)))
    vocabulary = {r[0].lower() for _, r in rows
                  if r and len(r[0]) >= 4 and r[0].isalpha()}
    fold_tags = {}
    fold_freq = {}
    for _, r in rows:
        if r:
            fold_tags.setdefault(r[0].casefold(), r[2])
            fold_freq.setdefault(r[0].casefold(), int(r[1]) if r[1].isdigit() else 0)
    en_fold = set()
    for line in io.open(EN, encoding='utf-8'):
        r = parse_row(line)
        if r:
            en_fold.add(r[0].casefold())
    fold_index = collections.defaultdict(list)
    for line, r in rows:
        if r:
            fold_index[r[0].casefold()].append(r[0])

    out = []
    counts = collections.Counter()
    pop = 0
    for line, r in rows:
        if r is None:
            continue
        word, freq_s, tags, parts = r
        try:
            freq = int(freq_s)
        except ValueError:
            continue
        t = [x for x in tags.split(',') if x]
        if 'NOUN' not in t or 'PROPER_NOUN' in t:
            continue
        pop += 1
        lemma_col = parts[3] if len(parts) > 3 else ''
        b = band(freq)
        cf = word.casefold()
        if word[:1].islower():
            cls = 'LOWER-review'
            ev = ''
            if len(fold_index[cf]) > 1:
                cls = 'LOWER-dupfold'
                ev = 'dup-of:' + ','.join(w for w in fold_index[cf] if w != word)
            elif word.isupper():
                cls = 'LOWER-allcaps'
        elif cf in shield_forms:
            cls, ev = 'KEEP-shield', shield_forms[cf]
        elif lemma_col and lemma_col.casefold() in shield_lemmas:
            cls, ev = 'KEEP-lemmalink', lemma_col
        elif cf in adj_forms:
            cls, ev = 'KEEP-adj', ''
        elif len(t) > 1:
            if cf in en_fold:
                cls, ev = 'SUSPECT-en', 'multitag:' + ','.join(t)
            else:
                cls, ev = 'KEEP-multitag', ','.join(t)
        elif re.fullmatch(r'[IVXLCDM]{2,7}', word):
            cls, ev = 'ART-roman', ''
        else:
            cls = ev = None
            if cf in en_fold:
                # mechanical artefact sub-classes: the stem relation must exist in EN
                # AND the stem must not be a German dictionary row (protects "Mains" -> Main)
                for tail, name in (('s', 'ART-en-plural'), ('ing', 'ART-en-gerund'),
                                   ('en', 'ART-en-attach'), ('e', 'ART-en-attach')):
                    stem_cf = word[:-len(tail)].casefold() if word.endswith(tail) else ''
                    if stem_cf and len(word) - len(tail) >= 3 \
                            and stem_cf in en_fold and stem_cf not in fold_tags:
                        cls, ev = name, word[:-len(tail)]
                        break
            if cls is None and word.endswith(NOMINA_SUFFIXES) and len(word) > 6 \
                    and cf not in en_fold:
                cls, ev = 'KEEP-nomina', ''
            if cls is None:
                for tail in ('', 's', 'n', 'e', 'en'):
                    base = word[:len(word) - len(tail)] if tail else word
                    if base.endswith('er') and len(base) >= 5:
                        stem = base[:-2]
                        stags = fold_tags.get(stem.casefold())
                        if stags and 'PROPER_NOUN' in stags:
                            cls, ev = 'DEMONYM-cand', stem + ('+' + tail if tail else '')
                            break
            if cls is None:
                for tail in ('es', 's'):
                    if word.endswith(tail) and len(word) - len(tail) >= 3:
                        stem = word[:len(word) - len(tail)]
                        stags = fold_tags.get(stem.casefold())
                        if stags and 'NOUN' in stags and fold_freq.get(stem.casefold(), 0) >= 150:
                            if 'PROPER_NOUN' in stags:
                                cls, ev = 'RETAG-of-name', stem
                            else:
                                cls, ev = 'KEEP-genitive', stem
                            break
            if cls is None and len(word) >= 4 and len(word) <= 10:
                for ext in ('e', 'en', 'n'):
                    long_cf = (word + ext).casefold()
                    if long_cf in shield_lemmas \
                            and fold_freq.get(long_cf, 0) > fold_freq.get(cf, 0):
                        cls, ev = 'ART-truncated', word + ext
                        break
            if cls is None:
                cp = compound_v2(word, vocabulary)
                if cp:
                    cls, ev = 'KEEP-compound', '+'.join(cp)
            if cls is None and cf in en_fold:
                cls, ev = 'SUSPECT-en', ''
            if cls is None and not GERMAN_CHARS.match(word):
                cls, ev = 'SUSPECT-nonalpha', ''
            if cls is None:
                cls, ev = 'RETAG-cand', ''
        counts[(b, cls)] += 1
        out.append((line, word, freq, ','.join(t), lemma_col, b, cls, ev))

    classes = ['KEEP-shield', 'KEEP-adj', 'KEEP-lemmalink', 'KEEP-multitag', 'KEEP-nomina',
               'KEEP-genitive', 'KEEP-compound', 'DEMONYM-cand',
               'RETAG-cand', 'RETAG-of-name', 'SUSPECT-en', 'SUSPECT-nonalpha',
               'ART-roman', 'ART-en-plural', 'ART-en-gerund', 'ART-en-attach',
               'ART-truncated',
               'LOWER-review', 'LOWER-dupfold', 'LOWER-allcaps']
    bands = ['<12', '12-49', '50-99', '100-299', '300-499', '>=500']
    print(f"\npopulation (NOUN without PROPER_NOUN): {pop} rows")
    print('class'.ljust(17) + ''.join(b.rjust(9) for b in bands) + 'total'.rjust(10))
    for c in classes:
        print(c.ljust(17) + ''.join(str(counts[(b, c)]).rjust(9) for b in bands)
              + str(sum(counts[(b, c)] for b in bands)).rjust(10))
    print('TOTAL'.ljust(17) + ''.join(str(sum(counts[(b, c)] for c in classes)).rjust(9) for b in bands)
          + str(pop).rjust(10))

    with io.open('scratchpad/d610_census.tsv', 'w', encoding='utf-8', newline='') as f:
        f.write('word\tfreq\ttags\tlemma\tband\tclass\tevidence\n')
        for (_, w, fr, tg, lm, b, c, ev) in out:
            f.write(f"{w}\t{fr}\t{tg}\t{lm}\t{b}\t{c}\t{ev}\n")

    rng = random.Random(610)
    with io.open('scratchpad/d610_samples.tsv', 'w', encoding='utf-8', newline='') as f:
        f.write('class\tband\tword\tfreq\ttags\n')
        for cls in ('RETAG-cand', 'SUSPECT-en'):
            for b in bands:
                pool = [x for x in out if x[5] == b and x[6] == cls]
                for x in rng.sample(pool, min(100, len(pool))):
                    f.write(f"{cls}\t{b}\t{x[1]}\t{x[2]}\t{x[3]}\n")
        for cls in ('KEEP-nomina', 'KEEP-genitive', 'KEEP-compound', 'KEEP-multitag'):
            pool = [x for x in out if x[6] == cls]
            for x in rng.sample(pool, min(40, len(pool))):
                f.write(f"{cls}\t{x[5]}\t{x[1]}\t{x[2]}\t{x[3]}\n")
        for cls in ('ART-roman', 'ART-en-plural', 'ART-en-gerund', 'ART-en-attach',
                    'ART-truncated', 'DEMONYM-cand'):
            pool = [x for x in out if x[6] == cls]
            for x in rng.sample(pool, min(60, len(pool))):
                f.write(f"{cls}\t{x[5]}\t{x[1]}\t{x[2]}\t{x[3]}\n")
        lowpool = [x for x in out if x[6].startswith('LOWER')]
        for x in rng.sample(lowpool, min(150, len(lowpool))):
            f.write(f"{x[6]}\t{x[5]}\t{x[1]}\t{x[2]}\t{x[3]}\n")
    print("\nwrote scratchpad/d610_census.tsv and scratchpad/d610_samples.tsv (seed 610)")

if __name__ == '__main__':
    main()
