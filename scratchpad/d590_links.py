import io

want = {'mache', 'machst', 'mach', 'macht', 'siehe', 'siehst', 'siehs', 'tutsi', 'tutsis', 'tutsin', 'tut', 'tute', "mach's", 'gents', 'betts', 'gut', 'gute'}
for line in io.open('dictionaries/de/dict.tsv', encoding='utf-8'):
    p = line.rstrip('\n').split('\t')
    if p and p[0].lower() in want:
        print(p[:4])
