import glob, io, re

total = 0
fail = 0
for f in glob.glob('app/build/test-results/testDebugUnitTest/TEST-*.xml') + glob.glob('app/build/test-results/testReleaseUnitTest/TEST-*.xml'):
    t = io.open(f, encoding='utf-8').read()
    m = re.search(r'tests="(\d+)" skipped="(\d+)" failures="(\d+)" errors="(\d+)"', t)
    if m:
        total += int(m.group(1))
        fail += int(m.group(3)) + int(m.group(4))

print('total tests:', total, 'failures+errors:', fail)

f = glob.glob('app/build/test-results/testDebugUnitTest/TEST-*GermanChat*.xml')[0]
t = io.open(f, encoding='utf-8').read()
m = re.search(r'<system-out><!\[CDATA\[(.*?)\]\]></system-out>', t, re.S)
for l in m.group(1).splitlines():
    if l.startswith('D-582 chip ') or l.startswith('D-582 silent ') or l.startswith('D-582 nextword '):
        print(l[:200])
