# D-641 M3: which locales carry the learned_words_* strings, and their exact base shape.
import glob
import re
import sys

sys.stdout.reconfigure(encoding='utf-8')

files = sorted(glob.glob('app/src/main/res/values*/strings.xml'))
carriers = []
for p in files:
    s = open(p, encoding='utf-8').read()
    if 'learned_words_empty' in s:
        carriers.append(p.replace('app/src/main/res/', '').replace('/strings.xml', '').replace('\\', '/'))
print('learned_words carriers:', len(carriers))
print(carriers)

base = open('app/src/main/res/values/strings.xml', encoding='utf-8').read()
for m in re.finditer(r'<string name="(learned_words_empty|learned_words_sort_recent|learned_words_title)">(.*?)</string>', base):
    print('en', m.group(1), '=', repr(m.group(2)))
