# -*- coding: utf-8 -*-
# D-586 closure: the user calls the round closed without a device cycle (2026-11-29) -
# the audit acts in the silent-correction path, its verification is gate/golden-set/suite.
from pathlib import Path

# ---- Progress: IMPLEMENTED -> RESOLVED (user call, no device-testable surface)
p = Path(r'doc/books/AdaptKey-Progress.md')
data = p.read_text(encoding='utf-8')
old_head = ('- **D-586 [German Confusables Audit] - IMPLEMENTED (§600, de pack 59; bump 1.3.42/642 '
            '+ APK auf Nutzer-Ruf am Rundenende, Push = eigener git-Push, der zugleich das gehostete '
            'Archiv auf 59 setzt - D-580-Disziplin in-round):')
new_head = ('- **D-586 [German Confusables Audit] - RESOLVED (2026-11-29 geschlossen, Nutzer-Call: '
            'keine konkret testbare Geräte-Oberfläche - die Runde wirkt in der stillen Korrektur, ihr '
            'Nachweis ist Gate-Invariante + Golden-Set-Sicherheitsklasse + Suite statt eines '
            'Device-Zyklus; §600, de pack 59; bump 1.3.42/642 + APK, Push = eigener git-Push, der '
            'zugleich das gehostete Archiv auf 59 setzt - D-580-Disziplin in-round):')
assert data.count(old_head) == 1, 'progress head not found exactly once'
p.write_text(data.replace(old_head, new_head), encoding='utf-8', newline='\n')
print('Progress D-586 -> RESOLVED (closure per user call)')

# ---- History §600: closure note appended
h = Path(r'doc/books/AdaptKey-History.md')
hdata = h.read_text(encoding='utf-8')
tail_anchor = ('6395fa59227603995dbacf3c2098b14709b83086d7d8d9af075e3e3b1741f135 (37,132,408 bytes). '
               'The pack\npush happens through the user\'s own git push (no separate hosting step).')
assert hdata.count(tail_anchor) == 1, 'history tail anchor not found exactly once'
closure = ('\n\nRound closed 2026-11-29 on the user\'s call - no concretely device-testable surface: '
           'the audit acts in the silent-correction path (nothing that was silently rewritten before '
           'shows a chip or a marker), so its proof is the gate invariant, the 47-case golden-set '
           'safety class and the suite, not a device cycle. Pack 59 still reaches existing installs '
           'through the ordinary update marker + import once pushed. Next per §5: M7 (D-587), the '
           'veto frequency threshold - a small code round calibrated against the golden-set counter-'
           'cases this round stocked (aks-class).')
h.write_text(hdata.replace(tail_anchor, tail_anchor + closure), encoding='utf-8', newline='\n')
print('History §600 closure note appended')

# ---- Plan header M6 entry: closure marker
plan = Path(r'§')
pl = Path(r'doc/plan/dictionary-quality-next-level.md')
pdata = pl.read_text(encoding='utf-8')
old_end = 'Nächste Runde: M7 (D-587, Veto-Frequenzschwelle, kleine Code-Runde).**'
assert pdata.count(old_end) == 1, 'plan M6 entry end not found exactly once'
new_end = ('Nächste Runde: M7 (D-587, Veto-Frequenzschwelle, kleine Code-Runde). Runde 2026-11-29 '
           'auf Nutzer-Call geschlossen - keine konkrete Device-Testbarkeit, der Nachweis bleibt '
           'Gate/Golden-Set/Suite.**')
pl.write_text(pdata.replace(old_end, new_end), encoding='utf-8', newline='\n')
print('Plan M6 header entry closed')
