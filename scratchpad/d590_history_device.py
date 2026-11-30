import io

addendum = (
    'Device addendum (2026-11-29, the user\'s cycle on 1.3.46/646): confirmed - "Klappt alles". The '
    'lemma-family chips and the contraction regression probes read clean on the user\'s device; no '
    'irritant reported, nothing re-opened. D-590 is device-confirmed; next per §5: M11 (D-591, the '
    'EN colloquial round) or the small lemma-link completion data round (the kämen-class activator '
    'with its link-hygiene pass), the user\'s pick.\n'
)

p = 'doc/books/AdaptKey-History.md'
t = io.open(p, encoding='utf-8').read()
anchor = 'constant-tuning class (chipOfferThreshold), not the lemma pass.'
assert t.count(anchor) == 1
assert 'Device addendum (2026-11-29, the user' not in t
t = t.replace(anchor, anchor + '\n\n' + addendum.rstrip('\n') + '\n')
io.open(p, 'w', encoding='utf-8', newline='').write(t)
print('History §604 device addendum appended')
