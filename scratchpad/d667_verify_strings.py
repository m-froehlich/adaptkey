import io, re, sys
sys.stdout.reconfigure(encoding='utf-8', errors='replace')
bad = 0
for loc in ['fr', 'it', 'uk', 'ru', 'de']:
    raw = io.open('app/src/main/res/values-' + loc + '/strings.xml', encoding='utf-8', newline='').read()
    m = re.search(r'<string name="d89_f35_title">([^<]+)</string>', raw)
    d = re.search(r'<string name="d89_f35_desc">([^<]+)</string>', raw)
    assert m and d, loc
    title, desc = m.group(1), d.group(1)
    bare = title.replace("\\'", '') + desc.replace("\\'", '')
    ok = "'" not in bare
    print(loc, '|', title[:44], '|', desc[:60].replace('\n', ' '), '| apostrophe-ok:', ok)
    if not ok:
        bad += 1
print('bad:', bad)
