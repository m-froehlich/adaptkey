# D-611 phase gate: extracts word evidence (name or noun) from the local source dumps into small cache files.
# Usage: d611_evidence.py wiktionary|posdict <output file>. Reads only, changes no dictionary.
import collections, gzip, json, sys

DUMPS = 'dictionaries/dumps/'


def wiktionary():
    evidence = collections.defaultdict(set)
    for line in gzip.open(DUMPS + 'de/de-extract.jsonl.gz', 'rt', encoding='utf-8'):
        # cheap pre-filter, as parsing every entry of all languages is slow
        if '"lang_code": "de"' not in line and '"lang_code":"de"' not in line:
            continue
        d = json.loads(line)
        if d.get('lang_code') != 'de':
            continue
        title = d.get('pos_title') or ''
        pos = d.get('pos')
        word = d['word']
        if title in ('Deklinierte Form', 'Konjugierte Form'):
            for s in d.get('senses', []):
                for base in s.get('form_of', []):
                    evidence[word].add('form:' + base.get('word', ''))
            evidence[word].add('inflected-' + str(pos))
        elif pos == 'name':
            evidence[word].add('name:' + title)
        else:
            evidence[word].add('pos:' + str(pos))
        if pos in ('noun', 'name') and title != 'Deklinierte Form':
            for f in d.get('forms', []):
                form = f.get('form', '')
                if form and form != word and ' ' not in form and form[0].isupper():
                    evidence[form].add(('nameform:' if pos == 'name' else 'nounform:') + word)
    return evidence


def posdict():
    evidence = collections.defaultdict(set)
    with open(DUMPS + 'german-pos-dict/entries.tsv', encoding='utf-8') as f:
        for line in f:
            p = line.rstrip('\n').split('\t')
            if len(p) < 3:
                continue
            tag = p[2].split(':')
            if tag[0] == 'EIG':
                evidence[p[0]].add('EIG:' + tag[-1])
            else:
                evidence[p[0]].add(tag[0])
    return evidence


result = wiktionary() if sys.argv[1] == 'wiktionary' else posdict()
with open(sys.argv[2], 'w', encoding='utf-8', newline='\n') as f:
    for word in sorted(result):
        f.write(word + '\t' + '|'.join(sorted(result[word])) + '\n')
print(sys.argv[1], len(result))
