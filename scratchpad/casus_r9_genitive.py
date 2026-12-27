# SPDX-License-Identifier: GPL-3.0-or-later
# The D-654 round-9 service wiring: the deterministic genitive promotion in both bars - the
# collapse feeds the candidates BEFORE the round-8 effectiveCandidates ride (the refine
# persistence) so both mechanisms compose. CRLF-preserving, exact-marker splices.
import io

p = r'app\src\main\kotlin\de\froehlichmedia\adaptkey\AdaptKeyService.kt'
with io.open(p, 'r', encoding='utf-8', newline='') as fh:
    text = fh.read()
nl = '\r\n' if '\r\n' in text else '\n'

# ---- 1. the import ----
imp_old = 'import de.froehlichmedia.adaptkey.prediction.Tier1Confidence'
imp_new = (
    'import de.froehlichmedia.adaptkey.prediction.GenitivePromotion' + nl +
    'import de.froehlichmedia.adaptkey.prediction.Tier1Confidence'
)
assert text.count(imp_old) == 1, ('import', text.count(imp_old))
text = text.replace(imp_old, imp_new)

# ---- 2. the collapse right after the candidate computation (the compose bar) ----
cand_old = (
    '        val candidatesMs = SystemClock.uptimeMillis() - candidatesStartedAt' + nl +
    '        diag("AdaptKeySuggest") { "refreshSuggestions: candidates=${candidates.size} tookMs=$candidatesMs for input=\\"$input\\" duringRepeat=$duringRepeat includeExpensiveFallbacks=$includeExpensiveFallbacks" }' + nl
)
cand_new = (
    '        val candidatesMs = SystemClock.uptimeMillis() - candidatesStartedAt' + nl +
    '        diag("AdaptKeySuggest") { "refreshSuggestions: candidates=${candidates.size} tookMs=$candidatesMs for input=\\"$input\\" duringRepeat=$duringRepeat includeExpensiveFallbacks=$includeExpensiveFallbacks" }' + nl +
    '        // D-654 round 9: the DETERMINISTIC genitive promotion - the casus engine\'s tier-1' + nl +
    '        // answer for the case six device rounds proved the mini-LLM cannot judge (its own' + nl +
    '        // completion of "des kanz" was the ADJECTIVE "kanzlerlichen" - History §687). The' + nl +
    '        // determiner before the composing fragment ("des", "eines") demands the genitive;' + nl +
    '        // the dict delivers both forms (the genitive entry with its lemma link back to the' + nl +
    '        // base) - the pair collapses to the genitive form at the base\'s own slot and score,' + nl +
    '        // the base leaving the bar ("die Grundform nicht mal mehr enthalten"). Pure tier-1:' + nl +
    '        // instant, no decode, no LLM.' + nl +
    '        val baseCandidates = candidates' + nl +
    '        val candidates = if (' + nl +
    '            composing.isNotEmpty() && GenitivePromotion.determinerIsGenitive(' + nl +
    '                tokenContextBefore.trimEnd().substringAfterLast(\' \', "")' + nl +
    '            )' + nl +
    '        ) {' + nl +
    '            GenitivePromotion.collapse(baseCandidates) { word -> dictionaryStore.entryOf(word)?.lemma }' + nl +
    '        } else {' + nl +
    '            baseCandidates' + nl +
    '        }' + nl
)
assert text.count(cand_old) == 1, ('candidates', text.count(cand_old))
text = text.replace(cand_old, cand_new)

# ---- 3. the word-end bar: the collapse on the continuations ----
we_old = (
    '        val continuations = if (previous == null) {' + nl +
    '            emptyList()' + nl +
    '        } else {' + nl +
    '            provider.nextWordSuggestions(previous, previousPreviousWord, atSentenceStart)' + nl +
    '        }' + nl
)
we_new = (
    '        val continuations = if (previous == null) {' + nl +
    '            emptyList()' + nl +
    '        } else {' + nl +
    '            provider.nextWordSuggestions(previous, previousPreviousWord, atSentenceStart)' + nl +
    '        }' + nl +
    '        // D-654 round 9: the deterministic genitive promotion on the word-end bar too - the' + nl +
    '        // committed word itself ("des", "eines") is the determiner; a delivered (base,' + nl +
    '        // genitive) pair collapses to the genitive at the base\'s own slot and score.' + nl +
    '        val collapsedContinuations = if (' + nl +
    '            previous != null && GenitivePromotion.determinerIsGenitive(previous)' + nl +
    '        ) {' + nl +
    '            GenitivePromotion.collapse(continuations) { word -> dictionaryStore.entryOf(word)?.lemma }' + nl +
    '        } else {' + nl +
    '            continuations' + nl +
    '        }' + nl
)
assert text.count(we_old) == 1, ('word-end', text.count(we_old))
text = text.replace(we_old, we_new)

# ---- 4. the word-end usages: the diag, the predictions, the walk ----
we_use_pairs = [
    ('        diag("AdaptKeySuggest") { "showNextWordPredictions: nextWordMs=${SystemClock.uptimeMillis() - nextWordStartedAt} count=${continuations.size}" }',
     '        diag("AdaptKeySuggest") { "showNextWordPredictions: nextWordMs=${SystemClock.uptimeMillis() - nextWordStartedAt} count=${collapsedContinuations.size}" }'),
    ('        val predictions = continuations + extraSuggestions',
     '        val predictions = collapsedContinuations + extraSuggestions'),
    ('        dispatchTier3Inflection(previous, beforeCursor, continuations, extraSuggestions, atSentenceStart)',
     '        dispatchTier3Inflection(previous, beforeCursor, collapsedContinuations, extraSuggestions, atSentenceStart)'),
]
for old, new in we_use_pairs:
    assert text.count(old) == 1, (old[:70], text.count(old))
    text = text.replace(old, new)

with io.open(p, 'w', encoding='utf-8', newline='') as fh:
    fh.write(text)
print('genitive wiring ok')
