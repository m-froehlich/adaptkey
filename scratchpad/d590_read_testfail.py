import glob, io, re

for f in glob.glob('app/build/test-results/test*/TEST-*DictionarySuggestionProviderTest.xml'):
    t = io.open(f, encoding='utf-8').read()
    for m in re.finditer(r'<testcase name="([^"]*?)" classname="[^"]*"[^>]*>(?:\s*<failure message="(.*?)" type="[^"]*">(.*?)</failure>)?', t, re.S):
        if m.group(2):
            print('FAILING:', m.group(1))
            print((m.group(2) + ' | ' + m.group(3))[:700])
            print('---')
