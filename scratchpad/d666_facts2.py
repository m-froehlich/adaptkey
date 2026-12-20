import io, sys
sys.stdout.reconfigure(encoding='utf-8', errors='replace')
lines = io.open(r'app/src/main/assets/emoji_dataset.tsv', encoding='utf-8').read().splitlines()
TONES = {'\U0001F3FB', '\U0001F3FC', '\U0001F3FD', '\U0001F3FE', '\U0001F3FF'}

def strip_tone(e):
    return ''.join(c for c in e if c not in TONES)

# where does handshake live?
for l in lines:
    if l.split('\t')[1].startswith('\U0001F91D'):
        print('handshake line:', l.split('\t')[0], '|', l.split('\t')[2])
        break

# tone index completeness inside PEOPLE_BODY
from collections import defaultdict
by_base = defaultdict(list)
for l in lines:
    cat, emoji, sub = l.split('\t')
    if cat == 'PEOPLE_BODY':
        by_base[strip_tone(emoji)].append(emoji)

no_tones = [b for b, v in by_base.items() if len(v) == 1 and not any(c in TONES for c in v[0])]
partial = {b: v for b, v in by_base.items() if 1 < len(v) < 6}
full = sum(1 for b, v in by_base.items() if len(v) == 6)
print('PEOPLE_BODY distinct bases:', len(by_base), '| full base+5:', full, '| partial:', len(partial), '| tone-less only:', len(no_tones))
print('partial examples:', {k: v for k, v in list(partial.items())[:4]})
print('tone-less examples:', [v[0] for v in map(lambda b: by_base[b], no_tones[:6])])
