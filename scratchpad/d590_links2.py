import io

want = {'machs', 'mache', 'macht', 'siebs', 'siehst', 'sieh', 'siebe'}
for line in io.open('dictionaries/de/dict.tsv', encoding='utf-8'):
    p = line.rstrip('\n').split('\t')
    if p and p[0].lower() in want:
        print(p[:4])
