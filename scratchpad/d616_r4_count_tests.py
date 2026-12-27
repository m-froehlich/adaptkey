# throwaway: count junit results
import glob, re
total = failures = skipped = 0
for f in glob.glob('app/build/test-results/*/TEST-*.xml'):
    t = open(f, encoding='utf-8', errors='replace').read()
    m = re.search(r'tests="(\d+)" skipped="(\d+)" failures="(\d+)" errors="(\d+)"', t)
    if m:
        total += int(m.group(1)); skipped += int(m.group(2)); failures += int(m.group(3)) + int(m.group(4))
print('total tests:', total, '| failures+errors:', failures, '| skipped:', skipped)
