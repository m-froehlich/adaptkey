# -*- coding: utf-8 -*-
# D-586: insert the Progress entry exactly once (after the D-585 entry's closing line).
from pathlib import Path

p = Path(r'doc/books/AdaptKey-Progress.md')
data = p.read_text(encoding='utf-8')
marker = 'D-586 [German Confusables Audit]'
assert data.count(marker) == 0, 'entry already present - refusing to double-insert'
entry = Path(r'scratchpad/d586_progress_entry.md').read_text(encoding='utf-8')
anchor = 'Nächste Runde per §5: M6 (D-586, DE-Konfusables-Audit).'
i = data.find(anchor)
assert i >= 0, 'anchor not found'
insert_at = data.find('\n', i) + 1
data = data[:insert_at] + '\n' + entry + data[insert_at:]
p.write_text(data, encoding='utf-8', newline='\n')
t = p.read_text(encoding='utf-8')
print('occurrences now:', t.count(marker))
assert t.count(marker) == 1
