# D-641 M2: inspect the keyword files' locale coverage and the d618 string shape.
import glob
import re
import sys

sys.stdout.reconfigure(encoding='utf-8')

kw = sorted(glob.glob('app/src/main/res/values*/settings_search_keywords.xml'))
print('keyword files:', len(kw))
for k in kw:
    print(' ', k.replace('\\', '/'))

for p in ['app/src/main/res/values/strings.xml', 'app/src/main/res/values-de/strings.xml']:
    s = open(p, encoding='utf-8').read()
    for m in re.finditer(r'<string name="(d618_verbatim_chip_title|d618_verbatim_chip_summary)">(.*?)</string>', s):
        print(p.split('/')[3], m.group(1), '=', repr(m.group(2)))

# Where does the keyword array live inside a file, and which keys exist for correction settings?
p = 'app/src/main/res/values/settings_search_keywords.xml'
s = open(p, encoding='utf-8').read()
for m in re.finditer(r'<item>(d618_verbatim_chip|c06_llm_threshold|d353_autocorrect[^|]*)\|([^<]*)</item>', s):
    print('kw', m.group(1), '=', repr(m.group(2)))
