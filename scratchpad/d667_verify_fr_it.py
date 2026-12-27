import io, re, sys
sys.stdout.reconfigure(encoding='utf-8', errors='replace')
bslash = chr(92)
for loc in ['fr', 'it']:
    raw = io.open('app/src/main/res/values-' + loc + '/strings.xml', encoding='utf-8', newline='').read()
    d = re.search(r'<string name="d89_f35_desc">([^<]+)</string>', raw).group(1)
    assert d.count(bslash + "'") >= 2, loc + ': escapes missing'
    assert d.count(bslash + bslash) == 0, loc + ': double escape!'
    print(loc, 'ok:', d[:95])
