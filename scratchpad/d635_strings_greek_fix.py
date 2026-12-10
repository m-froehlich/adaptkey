# D-635 Greek follow-up: the tip carries the accusative pair, the body the genitive one.
import io, re, sys

sys.stdout.reconfigure(encoding='utf-8')
f = 'app/src/main/res/values-el/strings.xml'
content = io.open(f, encoding='utf-8', newline='').read()
failures = []

def swap(name, old, new):
    global content
    pattern = re.compile(r'(<string name="%s">)(.*?)(</string>)' % name, re.S)
    m = pattern.search(content)
    body = m.group(2)
    if old not in body:
        failures.append('%s: %r not found' % (name, old))
        return
    body = body.replace(old, new)
    content = content[:m.start(2)] + body + content[m.end(2):]

swap('d626_tip_gesture_page_swipe', 'αριθμούς/σύμβολα', 'σύμβολα')
swap('onboarding_gestures_body', 'αριθμών/συμβόλων', 'συμβόλων')

with io.open(f, 'w', encoding='utf-8', newline='') as out:
    out.write(content)

if failures:
    print('FAILURES:')
    for x in failures:
        print(' - ' + x)
    sys.exit(1)
print('greek pairs applied')
