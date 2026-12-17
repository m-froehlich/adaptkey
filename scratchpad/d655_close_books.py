# -*- coding: utf-8 -*-
# D-655 close: History §691 device-confirmation addendum (CP1252 append, byte-consistent with the
# file's tail) + Progress D-655 status flip and device-cycle paragraph (UTF-8 byte splice, matching
# the neighborhood's encoding). The History/Progress books are mixed-encoding files - never rewrite
# them from a decoded string.
import io

# 1) History append
section = (
    'DEVICE CONFIRMED (2026-12-17): the user\'s cycle on 1.5.43/728 closes the round - "Einwandfrei!",\n'
    'the \u00a76 checklist answered by the all-clear and no rest-repro barTap lines shipped back. Plan\n'
    '`chip-tap-rescue.md` moves to done/ with the CLOSED header (the D-632 close precedent); Progress\n'
    'D-655 flips to RESOLVED device-confirmed. Docs-only - no code, no bump; push rides the user\'s\n'
    'explicit instruction.\n'
)
with open('doc/books/AdaptKey-History.md', 'ab') as f:
    f.write(b'\n' + section.encode('cp1252'))
print('history appended')

# 2) Progress splice
p = 'doc/books/AdaptKey-Progress.md'
data = open(p, 'rb').read()

needle = 'IMPLEMENTIERT (2026-12-17, History \u00a7691)'.encode('utf-8')
repl = 'RESOLVED, GER\u00c4TE-BEST\u00c4TIGT (2026-12-17, History \u00a7691)'.encode('utf-8')
at = data.find(needle)
assert at > 0, 'status needle not found'
data = data[:at] + repl + data[at + len(needle):]

para = (
    'GER\u00c4TE-RUNDE (2026-12-17, 1.5.43/728): \'Einwandfrei!\' - der Nutzer schlie\u00dft die Runde ab, die\n'
    '\u00a76-Checkliste des Plans ist damit all-clear und keine Rest-Repro-barTap-Zeilen kommen zur\u00fcck;\n'
    'der Plan `chip-tap-rescue.md` wandert nach done/ (History \u00a7691 tr\u00e4gt das datierte Addendum).\n'
    'Docs-only - kein Code, kein Bump; Push f\u00e4hrt der Nutzer.'
).encode('utf-8')
anchor = '\n\n- **D-654'.encode('utf-8')
at2 = data.find(anchor)
assert at2 > 0, 'anchor not found'
data = data[:at2] + b'\n\n' + para + b'\n\n' + data[at2:]

open(p, 'wb').write(data)
print('progress spliced; flip:', 'RESOLVED, GER\u00c4TE-BEST\u00c4TIGT'.encode('utf-8') in data,
      '; para:', para[:24].encode('utf-8') in data)
