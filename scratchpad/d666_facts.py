import io, sys
sys.stdout.reconfigure(encoding='utf-8', errors='replace')
lines = io.open(r'app/src/main/assets/emoji_dataset.tsv', encoding='utf-8').read().splitlines()

TONES = {'\U0001F3FB', '\U0001F3FC', '\U0001F3FD', '\U0001F3FE', '\U0001F3FF'}

def strip_tone(e):
    return ''.join(c for c in e if c not in TONES)

per_cat = {}
first_people = []
blocks = {}
cur_sub = None
cur_block = None
for l in lines:
    cat, emoji, sub = l.split('\t')
    per_cat.setdefault(cat, []).append(emoji)
    if cat == 'PEOPLE_BODY':
        first_people.append((emoji, sub))
        if sub != cur_sub:
            cur_sub = sub
            cur_block = []
            blocks[sub] = cur_block
        cur_block.append(emoji)

print('PEOPLE_BODY total:', len(first_people))
print('PEOPLE_BODY first 8 entries:', [e for e, _ in first_people[:8]])
print()
print('PEOPLE_BODY block representatives (first emoji of each subgroup):')
for sub, ems in blocks.items():
    print(f'  {sub}: {ems[0]!r}  ({len(ems)} entries)')
print()
# deduplicated (no skin-tone variants): how many distinct base emoji?
bases = {}
for e in per_cat['PEOPLE_BODY']:
    bases.setdefault(strip_tone(e), []).append(e)
print('PEOPLE_BODY deduplicated (base forms only):', len(bases))
print()
# which OTHER categories carry skin-tone variants?
for cat, ems in per_cat.items():
    if cat == 'PEOPLE_BODY':
        continue
    toned = [e for e in ems if any(c in TONES for c in e)]
    if toned:
        bases2 = {}
        for e in ems:
            bases2.setdefault(strip_tone(e), []).append(e)
        print(f'{cat}: {len(toned)} toned variants, {len(bases2)} deduplicated - e.g. {toned[:6]}')
