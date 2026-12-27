# SPDX-License-Identifier: GPL-3.0-or-later
# Appends History §690 to AdaptKey-History.md BYTE-SAFELY: the book's tail carries legacy
# Latin-1 section signs (raw 0xA7 bytes, from earlier PowerShell appends) - a plain text
# rewrite would destroy them. This append encodes UTF-8 and demotes the section signs to the
# book's own raw-byte convention, so the file stays byte-homogeneous with §679-§689.
import io

path = r'doc\books\AdaptKey-History.md'

block = """
---

## §690 - the release decision: the LLM usage goes HARD-OFF (the topic is postponed to a more powerful AI), the code stays, the settings go gray - and the round-9 correction: the case keys move to the LanguageRules seam as per-language data (code round, D-654)

The user's verdict ("Die aktuelle Integration und die Erfolge des LLMs sind wirklich sehr
ernüchternd und wir drehen uns stark im Kreis.") and his decision: the topic is POSTPONED to a
more powerful AI later, and the coming release ships with the LLM usage completely OFF - "damit
ich damit eine neue Version guten Gewissens herausgeben kann". The shape, verbatim from his
instruction: the code is NOT removed (no released version carries the Qwen yet - there is nothing
to migrate away from), only the USAGE is disabled, HARDCODED, deliberately not a setting; the
legacy SmolLM removal code stays active; and every LLM setting is disabled (grayed out) so nobody
uses them in the release and forces migration coding later.

THE GATE: one constant in the service (LLM_USAGE_HARD_OFF = true, companion-scoped), checked at
the top of loadTier3ProviderAsync() - the provider never builds, llamaProvider stays null, and
every consumer (the composing refine, the word-end walk, the next-word path) runs inert on its
existing null gate: the release behaves exactly like the long-tested no-model state. One diag
line documents the state. The later round that re-enables the LLM flips the one constant.

THE SETTINGS: the three LLM preferences in the correction screen - the model slot (c06_model),
the C-06 threshold (c06_llm_threshold), the d641 next-word switch - are disabled
(isEnabled = false) with their stored values untouched: no string changes, no migration coding.
The model slot grays with the rest because importing would be a no-op under the gate.

THE ROUND-9 CORRECTION lands in the same round: the user's objection to the round-7 policy
("Willst du mir erzählen, dass du in den Code hart eingebaut hast, Dinge wie 'des' zu erkennen?
Und was ist mit anderen Sprachen? ... Das KANN MAN OHNE LLM NICHT WISSEN.") killed the hardcoded
determiner set - the case keys are now LanguageRules DATA: GermanRules carries the German
inventory (the determiner/possessive family des/eines/meines/deines/seines/ihres/eures/unseres/
dessen/deren plus the genitive prepositions wegen/trotz/während/aufgrund/infolge/anstatt/
anlässlich/bezüglich/hinsichtlich/ungeachtet/außerhalb/innerhalb/oberhalb/unterhalb/inmitten/
jenseits/diesseits/unweit), the interface default is EMPTY (English's genitive is the
preceding-word clitic - an empty set is the honest answer), and GenitivePromotion takes the
ACTIVE language's keys as a parameter (read live per bar build via
LanguageRulesRegistry.rulesFor(activeLanguage)). A language can no longer be the only one BY
CONSTRUCTION. The round-9b splice's broken field (its insertion had split tokenContextBefore
from its own setter - the first suite run caught the compile error) is repaired by dropping the
field: the keys are read live, no cache to go stale.

OPEN ITEM FLAGGED FOR THE USER: the deterministic genitive-pair collapse (§689) is TIER-1, not
LLM - it stays wired under the hard-off gate. It can be gated with the same one-line pattern if
it should also rest for the release.

Tests: the GenitivePromotionTest determiner pin rides the registry (German keys present, the
ambiguous der/den/dem/die absent, a no-inventory language never fires); the LanguageRulesTest
pin carries the German inventory itself. Full suite green (debug variant, 2529 tests, 0
failures). No C++ change. Bump 1.5.42/727 rides its own concluding commit (rounds 7-10 are all
unreleased - one slot covers them). Push rides the user's explicit instruction.
"""

data = block.encode('utf-8').replace(b'\xc2\xa7', b'\xa7')
with io.open(path, 'ab') as fh:
    fh.write(data)
print('appended', len(data), 'bytes')
