import glob, io, re, os
total = 0
fails = []
for p in glob.glob('app/build/test-results/*/TEST-*.xml'):
    t = io.open(p, encoding='utf-8').read()
    m = re.search(r'tests="(\d+)"[^>]*failures="(\d+)"[^>]*errors="(\d+)"', t)
    if m:
        n, f, e = map(int, m.groups())
        total += n
        if f or e:
            fails.append((os.path.basename(p), f, e))
print('total tests:', total, '| failing classes:', fails)
