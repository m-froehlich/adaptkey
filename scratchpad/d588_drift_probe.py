# D-588 probe: three-plane version audit (catalog entry vs repo version.txt vs hosted zip).
# Scratchpad tool, stays uncommitted (round convention).
import io, os, re, zipfile

CATALOG = 'app/src/main/kotlin/de/froehlichmedia/adaptkey/dictionary/LanguagePackCatalog.kt'
LANG = 'app/src/main/kotlin/de/froehlichmedia/adaptkey/language/Language.kt'

src = io.open(CATALOG, encoding='utf-8').read()
entries = re.findall(
    r'Entry\(\s*(?:\n\s*)?Language\.([A-Z_]+),.*?version = (\d+),.*?quality = (\d+)',
    src, re.S)
print('catalog entries:', len(entries))

lang_src = io.open(LANG, encoding='utf-8').read()
name2code = dict(re.findall(r'([A-Z_]+)\s*\(\s*"([a-z]+)"', lang_src))

def repo_ver(code):
    p = 'dictionaries/%s/version.txt' % code
    if not os.path.exists(p):
        return 'NO-FILE'
    return io.open(p, encoding='utf-8').read().split()[0]

drift = 0
for name, ver, qual in entries:
    code = name2code.get(name, '?')
    rv = repo_ver(code)
    zp = 'language-packs/adaptkey-lang-%s.zip' % code
    zv = 'NO-ZIP'
    if os.path.exists(zp):
        with zipfile.ZipFile(zp) as z:
            zv = z.read('version.txt').decode('utf-8').split()[0]
    bad = (rv != ver) or (zv != ver)
    if bad:
        drift += 1
    print('%-14s %-4s catalog=%-3s repo=%-3s zip=%-3s%s' % (name, code, ver, rv, zv, '  <<< DRIFT' if bad else ''))

print('drift rows:', drift)

# The bundled-EN plane: BUNDLED_DICTIONARY_VERSION vs dictionaries/en/version.txt.
loader = io.open('app/src/main/kotlin/de/froehlichmedia/adaptkey/dictionary/DictionaryLoader.kt', encoding='utf-8').read()
bundled = re.search(r'BUNDLED_DICTIONARY_VERSION = (\d+)', loader).group(1)
en_stamp = io.open('dictionaries/en/version.txt', encoding='utf-8').read().split()[0]
print('BUNDLED_DICTIONARY_VERSION =', bundled, '| en/version.txt =', en_stamp,
      '| MATCH' if bundled == en_stamp else '  <<< DRIFT')
