import glob, io, os, re

for f in sorted(glob.glob('app/build/test-results/test*/TEST-*DictionarySuggestionProviderTest.xml')):
    t = io.open(f, encoding='utf-8').read()
    m = re.search(r'tests="(\d+)" skipped="(\d+)" failures="(\d+)" errors="(\d+)"', t)
    print(f)
    print('  mtime:', os.path.getmtime(f), ' tests/fails:', m.groups() if m else 'n/a')
    # D-590 test cases present?
    d590 = re.findall(r'<testcase name="(D-590[^"]*)"', t)
    print('  d590 cases:', d590)
