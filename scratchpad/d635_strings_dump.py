# D-635 strings round: dump every locale's affected strings for review.
import glob, re, io, sys

sys.stdout.reconfigure(encoding='utf-8')
names = ['d626_tip_gesture_page_swipe', 'd19_surface_swipe_summary', 'd89_f08_desc', 'onboarding_gestures_body']
for f in sorted(glob.glob('app/src/main/res/values*/strings.xml')):
    content = io.open(f, encoding='utf-8').read()
    for n in names:
        m = re.search(r'<string name="%s">(.*?)</string>' % n, content, re.S)
        if m:
            print('%s|%s|%s' % (f.split('res')[1].strip('\\'), n, m.group(1)))
