# SPDX-License-Identifier: GPL-3.0-or-later
# The D-654 round-7 service changes: the compose walk REMOVED (its fires were wrong-cas junk),
# the M5 prefix clause reverted (the device data refutes it), position-aware cuts.
import io

p = r'app\src\main\kotlin\de\froehlichmedia\adaptkey\AdaptKeyService.kt'
with io.open(p, 'r', encoding='utf-8', newline='') as fh:
    text = fh.read()
nl = '\r\n' if '\r\n' in text else '\n'

def cut_after(start_marker, end_marker, label):
    global text
    s = text.find(start_marker)
    assert s != -1, (label, 'start', -1)
    e = text.find(end_marker, s)
    assert e != -1, (label, 'end', -1)
    text = text[:s] + text[e:]

# ---- 1. the compose-walk schedule call out of refreshSuggestions ----
cut_after(
    '        // D-654 round 3: the compose-mode casus walk (the plan §3.2 pulled in - the user\'s',
    '        val threshold = settings.llmActivationThreshold',
    'schedule-call'
)

# ---- 2. the persistence block out (it sits between the sentence line and the §9/C-06 comment) ----
cut_after(
    '        // D-654 round 6: the compose walk\'s promoted forms persist while they prefix-match',
    '        // §9 / C-06: consult tier 3 when the tier-1 confidence is below the threshold',
    'persistence-block'
)

# ---- 3. the whole compose-walk region out (the fields through postComposeWalkApply) ----
cut_after(
    '    // D-654 round 3: the compose-mode casus walk (the plan §3.2 pulled in - the user\'s open',
    '    /**' + nl + '     * D-654 round 3 (History §683; the device round 2 log refuted',
    'compose-walk-region'
)

# ---- 4. the M5 wiring out of the orchestrator build ----
m5_old = (
    '                    }, fragmentIsDictPrefix = { fragment ->' + nl +
    '                        // M5 (the plan\'s gate refinement, the user\'s call to build): the PREFIX' + nl +
    '                        // clause - the completions of real-word prefixes re-open ("Künstl" ->' + nl +
    '                        // "Künstlerin"), the pure-noise fragments (a prefix of nothing) stay' + nl +
    '                        // dead. One store query per request (the clause is input-dependent).' + nl +
    '                        dictionaryStore.unigramsByPrefix(fragment.lowercase(), 1).isNotEmpty()' + nl +
    '                    })' + nl
)
m5_new = '                    })' + nl
assert text.count(m5_old) == 1, ('m5 wiring', text.count(m5_old))
text = text.replace(m5_old, m5_new)

with io.open(p, 'w', encoding='utf-8', newline='') as fh:
    fh.write(text)
print('service splices ok')
