# -*- coding: utf-8 -*-
# D-610 apply: transform dictionaries/de/dict.tsv per census + human-reviewed decisions.
# Report mode (default) prints and logs every decision; --apply rewrites dict.tsv in place
# (UTF-8, LF, row order preserved).
#
# Row fates:
#   DROP    : row removed (only evidence-backed junk: fragments, EN corpus noise >= 50,
#             true roman numerals, truncation residues, lowercase leakage/artifacts)
#   RETAG   : PROPER_NOUN added (PartOfSpeech enum order), surface/freq/lemma untouched
#   FIX-TAGS: tags replaced (lowercase morphology: ADJECTIVE / VERB / OTHER)
#   RENAME  : surface replaced by the Wiktionary nomen lemma casing, row stays NOUN
#   KEEP    : untouched (shield classes + explicit KEEP lists)
import io, re, sys, collections
sys.path.insert(0, 'dictionaries')
sys.path.insert(0, 'scratchpad')
from clean_dict import parse_row
from d610_decisions import (KEEP, DROP_EN, KEEP_EN, DROP_FRAGMENT, DROP_ROMAN,
                            DROP_EN_PLURAL, DROP_EN_GERUND, KEEP_EN_GERUND,
                            DROP_EN_ATTACH, TRUNCATED_DROP, TRUNCATED_KEEP,
                            KEEP_DEMONYM, LOWER_KEEP_OTHER, LOWER_DROP)

DICT = 'dictionaries/de/dict.tsv'
EN = 'app/src/main/assets/en/dict.tsv'
NOMEN = 'dictionaries/de/wiktionary_nomen.tsv'
CENSUS = 'scratchpad/d610_census.tsv'
LOG = 'scratchpad/d610_apply_log.tsv'
TAG_ORDER = ['NOUN', 'VERB', 'ADJECTIVE', 'PREPOSITION', 'PROPER_NOUN', 'OTHER']
ADJ_SUFFIXES = ('e', 'en', 'es', 'er', 'em', 'n', 's', 't', 'r', 'ste', 'sten',
                'te', 'ten', 'nde', 'nden', 'erer', 'eren', 'ere', 'eres')

def retagged(tags):
    t = [x for x in tags.split(',') if x]
    if 'PROPER_NOUN' in t:
        return tags
    t.append('PROPER_NOUN')
    t = sorted(set(t), key=TAG_ORDER.index)
    return ','.join(t)

def main():
    apply = '--apply' in sys.argv
    shield_forms = {}
    for i, l in enumerate(io.open(NOMEN, encoding='utf-8')):
        if i == 0 or not l.strip():
            continue
        cols = l.rstrip('\n').split('\t')
        shield_forms.setdefault(cols[0].casefold(), cols[0])
    en_fold = set()
    for line in io.open(EN, encoding='utf-8'):
        r = parse_row(line)
        if r:
            en_fold.add(r[0].casefold())

    census = {}
    for l in io.open(CENSUS, encoding='utf-8').read().splitlines()[1:]:
        p = l.split('\t')
        if len(p) >= 6:
            census[p[0].casefold()] = (p[4], p[5])   # band, class

    # fold -> tags/freq for the CURRENT dict (for morphology stems), excluding the row itself
    lines = io.open(DICT, encoding='utf-8').read().split('\n')
    all_rows = [(line, parse_row(line)) for line in lines]
    fold_tags = {}
    fold_freq = {}
    for _, r in all_rows:
        if r:
            fold_tags.setdefault(r[0].casefold(), r[2])
            fold_freq.setdefault(r[0].casefold(), int(r[1]) if r[1].isdigit() else 0)

    # consistency of the decision tables
    overlap = (KEEP & DROP_EN) | (KEEP & DROP_FRAGMENT) | (KEEP_EN & DROP_EN)
    assert not overlap, f'KEEP/DROP overlap: {sorted(overlap)[:10]}'

    out_lines = []
    log = []
    counts = collections.Counter()
    for line, r in all_rows:
        if r is None:
            out_lines.append(line)
            continue
        word, freq_s, tags, parts = r
        try:
            freq = int(freq_s)
        except ValueError:
            out_lines.append(line)
            continue
        if 'NOUN' not in tags.split(',') or 'PROPER_NOUN' in tags.split(','):
            out_lines.append(line)
            continue
        cf = word.casefold()
        info = census.get(cf)
        band, cls = info if info else ('?', 'RETAG-cand')
        t = [x for x in tags.split(',') if x]
        fate, ev = None, ''

        if word in KEEP:
            fate = 'KEEP'
        elif cls.startswith('KEEP') and cls != 'KEEP-multitag':
            fate = 'KEEP'
        elif cls == 'KEEP-multitag' and cf not in en_fold:
            fate = 'KEEP'
        elif word in DROP_FRAGMENT or word in DROP_EN or word in DROP_ROMAN \
                or word in DROP_EN_PLURAL or word in DROP_EN_GERUND \
                or word in DROP_EN_ATTACH or word in TRUNCATED_DROP or word in LOWER_DROP:
            fate = 'DROP'
        elif word in TRUNCATED_KEEP or word in KEEP_EN_GERUND:
            fate = 'KEEP'
        elif cls == 'DEMONYM-cand':
            if word in KEEP_DEMONYM:
                fate = 'KEEP'
            else:
                fate = 'RETAG'
        elif cls.startswith('ART') or cls.startswith('SUSPECT') or cls.startswith('RETAG'):
            # EN band: explicit keeps/drops handled above; everything else defaults to
            # PROPER_NOUN (brands, names, orgs, foreign terms) - never a silent target again
            if word in KEEP_EN:
                fate = 'KEEP'
            else:
                fate = 'RETAG'
        elif cls.startswith('LOWER'):
            fate, ev = lower_fate(word, tags, parts, shield_forms, en_fold, fold_tags)
        else:
            fate = 'RETAG'

        if fate == 'KEEP':
            out_lines.append(line)
            counts['keep'] += 1
            log.append(f"KEEP\t{word}\t{freq}\t{tags}\t{ev}")
        elif fate == 'DROP':
            counts['drop'] += 1
            log.append(f"DROP\t{word}\t{freq}\t{tags}\t{cls}")
        elif fate == 'RETAG':
            new_tags = retagged(tags)
            out_lines.append('\t'.join(parts[:2] + [new_tags] + parts[3:]))
            counts['retag'] += 1
            log.append(f"RETAG\t{word}\t{freq}\t{tags} -> {new_tags}\t{cls}")
        elif fate.startswith('FIX-TAGS:'):
            new_tags = fate.split(':', 1)[1]
            out_lines.append('\t'.join(parts[:2] + [new_tags] + parts[3:]))
            counts['fix-tags'] += 1
            log.append(f"FIX-TAGS\t{word}\t{freq}\t{tags} -> {new_tags}\t{cls}")
        elif fate.startswith('RENAME:'):
            new_surface = fate.split(':', 1)[1]
            out_lines.append('\t'.join([new_surface] + parts[1:]))
            counts['rename'] += 1
            log.append(f"RENAME\t{word} -> {new_surface}\t{freq}\t{tags}\t{cls}")

    print('decisions:', dict(counts),
          'total rows out:', sum(1 for l in out_lines if l.strip()))
    with io.open(LOG, 'w', encoding='utf-8', newline='') as f:
        f.write('decision\tword\tfreq\ttags\tevidence\n')
        f.write('\n'.join(log) + '\n')
    if apply:
        with io.open(DICT, 'w', encoding='utf-8', newline='') as f:
            f.write('\n'.join(out_lines))
        print(f'APPLIED -> {DICT} ({counts["drop"]} dropped, {counts["retag"]} retagged,'
              f' {counts["fix-tags"]} tag-fixed, {counts["rename"]} renamed)')
    else:
        print('report only; rerun with --apply to rewrite dict.tsv')

def lower_fate(word, tags, parts, shield_forms, en_fold, fold_tags):
    """Morphology for lowercase NOUN-tagged rows. Returns fate string.
    Order matters: keep-lists (casefolded!) before the EN drop (German 'ah'/'eh'/'rot'
    are EN-fold hits too), and the self-tag strip before it as well ('bitten'/'sag'
    are German verbs that happen to be EN words)."""
    cf = word.casefold()
    keep_other = {s.casefold() for s in LOWER_KEEP_OTHER}
    if cf in LOWER_DROP:
        return 'DROP', 'curated'
    if cf in keep_other:
        return 'FIX-TAGS:OTHER', 'particle/interjection/unit'
    # multi-tag rows: just strip the wrong NOUN (bitten NOUN,VERB -> VERB); only
    # when a real grammar tag survives, otherwise the EN-leak check decides
    stripped = fix_strip_noun(tags, None)
    if any(x in stripped for x in ('VERB', 'ADJECTIVE', 'PREPOSITION')):
        return 'FIX-TAGS:' + stripped, 'self-strip'
    if cf in shield_forms:
        surf = shield_forms[cf]
        if surf != word:
            return f'RENAME:{surf}', ''
    # adjective fix: strip a declension suffix, stem must be an ADJECTIVE row
    # (before the EN-leak drop: 'internationale' stems into the German ADJECTIVE row)
    for sfx in ADJ_SUFFIXES:
        if word.endswith(sfx) and len(word) - len(sfx) >= 4:
            stags = fold_tags.get(word[:-len(sfx)].casefold())
            if stags and 'ADJECTIVE' in stags:
                return 'FIX-TAGS:' + fix_strip_noun(tags, 'ADJECTIVE'), word[:-len(sfx)]
    # verb fix: infinitive/participle shape over a VERB family
    cands = []
    if word.endswith('en'):
        st = word[:-2]
        cands = [st, st + 'e', st + 'st', st + 't', st + 'n', word]
    elif word.endswith('e') or word.endswith('t'):
        cands = [word[:-1] + 'en', word + 'n']
    for cand in cands:
        stags = fold_tags.get(cand.casefold())
        if stags and 'VERB' in stags:
            return 'FIX-TAGS:' + fix_strip_noun(tags, 'VERB'), cand
    if cf in en_fold:
        return 'DROP', 'en-leak'
    return 'FIX-TAGS:OTHER', ''

def fix_strip_noun(tags, target):
    """Remove NOUN from the tag set, optionally add target; enum order, no empty set."""
    t = [x for x in tags.split(',') if x and x != 'NOUN']
    if target:
        t.append(target)
    t = sorted(set(t), key=TAG_ORDER.index)
    return ','.join(t) if t else 'OTHER'

if __name__ == '__main__':
    main()
