# D-641 M1: dump the existing tip strings' exact content and list the locale string files.
import re
import glob
import sys

sys.stdout.reconfigure(encoding='utf-8')

p = r'app/src/main/res/values/strings.xml'
s = open(p, encoding='utf-8').read()
for m in re.finditer(r'<string name="(d621_tip_nextword_chip|d624_tip_tier3_chip|d622_tip_language_chip)">(.*?)</string>', s):
    print(m.group(1), '=', repr(m.group(2)))

files = sorted(glob.glob('app/src/main/res/values*/strings.xml'))
print('string files:', len(files))
print('night has strings:', any('values-night' in f for f in files))
