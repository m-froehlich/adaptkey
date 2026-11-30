import glob, io, re

f = glob.glob('app/build/test-results/testDebugUnitTest/TEST-*GermanChat*.xml')[0]
t = io.open(f, encoding='utf-8').read()
m = re.search(r'<system-out><!\[CDATA\[(.*?)\]\]></system-out>', t, re.S)
for l in m.group(1).splitlines():
    if ('chip ' in l and 'lemma' in l) or 'MISS' in l:
        print(l[:250])
fm = re.search(r'<failure message="(.*?)"', t, re.S)
print('FAILURE:', fm.group(1)[:300] if fm else None)
