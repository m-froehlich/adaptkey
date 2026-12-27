# D-641 M1: dump the existing d621 tip translations in a few locales to mirror their script/style.
import re
import sys

sys.stdout.reconfigure(encoding='utf-8')

for loc in ['values-sr', 'values-ru', 'values-el', 'values-tr', 'values-fil', 'values-hr', 'values-bs']:
    p = f'app/src/main/res/{loc}/strings.xml'
    s = open(p, encoding='utf-8').read()
    m = re.search(r'<string name="d621_tip_nextword_chip">(.*?)</string>', s)
    print(loc, '=', repr(m.group(1)) if m else 'MISSING')
