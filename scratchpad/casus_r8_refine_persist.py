# SPDX-License-Identifier: GPL-3.0-or-later
# The D-654 round-8 service change: the REFINE-COMPLETION PERSISTENCE - the round-6 persistence
# mechanism retargeted from the compose walk's fires (the wrong instrument - every logged fire was
# a wrong correction) to the signal the device logs prove works: the refine's own casus completion
# ("Kanz" -> Kanzlers LED, then the deferred pass killed it). The cache + the prefix-match re-ride
# in the refresh, exactly the round-6 shape.
# CRLF-preserving, exact-marker splices.
import io

p = r'app\src\main\kotlin\de\froehlichmedia\adaptkey\AdaptKeyService.kt'
with io.open(p, 'r', encoding='utf-8', newline='') as fh:
    text = fh.read()
nl = '\r\n' if '\r\n' in text else '\n'

# ---- 1. the fields (beside lastLlmCorrections) ----
fields_old = (
    '    private var lastLlmCorrections: Map<String, String> = emptyMap()' + nl
)
fields_new = (
    '    private var lastLlmCorrections: Map<String, String> = emptyMap()' + nl +
    '    // D-654 round 8 (the user\'s call - "deliver results"): the REFINE\'s own casus completion,' + nl +
    '    // persisted across the next keystrokes\' refreshes while the growing composing token still' + nl +
    '    // prefix-matches it (both directions). The device logs prove this signal works - "Kanz" ->' + nl +
    '    // Kanzlers LED the bar (History §686/§687) - and that the deferred refine pass\' richer' + nl +
    '    // candidate set kills the lead (Kant jumped ahead); the persistence re-rides the form' + nl +
    '    // through every refresh so the lead survives. Cleared at the word-end beat (a committed' + nl +
    '    // word starts a new context). Display state only, the D-648 channel\'s shape.' + nl +
    '    private var lastRefinePromotions: List<Tier3Suggestion> = emptyList()' + nl +
    '    private var lastRefineWalkToken: String? = null' + nl
)
assert text.count(fields_old) == 1, ('fields', text.count(fields_old))
text = text.replace(fields_old, fields_new)

# ---- 2. the write in applyTier3Outcome (the refine's non-empty completion caches) ----
write_old = (
    '        controller.update(input, outcome.suggestions + extras, pending)' + nl +
    '        showSuggestionsAndScheduleResort()' + nl + 
    '    }' + nl + 
    '    ' + nl +
    '    /**' + nl +
    '     * D-122: while the user is actively re-editing an existing word mid-word'
)
write_new = (
    '        controller.update(input, outcome.suggestions + extras, pending)' + nl +
    '        showSuggestionsAndScheduleResort()' + nl +
    '        // D-654 round 8: the refine\'s own casus completion persists across the next' + nl +
    '        // keystrokes\' refreshes while the growing token prefix-matches (the deferred refine' + nl +
    '        // pass\' richer candidate set killed the "Kanzlers" lead in the device log - Kant' + nl +
    '        // jumped ahead). The persistence re-rides the form through every refresh so the lead' + nl +
    '        // survives; the word-end beat clears it.' + nl +
    '        if (outcome.activated && outcome.tier3.suggestions.isNotEmpty()) {' + nl +
    '            lastRefinePromotions = outcome.tier3.suggestions' + nl +
    '            lastRefineWalkToken = input' + nl +
    '        }' + nl +
    '    }' + nl +
    '    ' + nl +
    '    /**' + nl +
    '     * D-122: while the user is actively re-editing an existing word mid-word'
)
assert text.count(write_old) == 1, ('write', text.count(write_old))
text = text.replace(write_old, write_new)

# ---- 3. the helper (beside the refresh's persistence site) ----
helper_old = (
    '        val previous = previousWord' + nl +
    '        val sentence = "$tokenContextBefore$input"' + nl
)
helper_new = (
    '        val previous = previousWord' + nl +
    '        val sentence = "$tokenContextBefore$input"' + nl +
    '        // D-654 round 8: the refine\'s persisted casus completion re-rides the refresh while' + nl +
    '        // it prefix-matches the growing token (both directions) - the "Kanzlers" lead' + nl +
    '        // survives the deferred pass and the next keystrokes (History §686/§687).' + nl +
    '        val persistedPromotions = refinePromotionsFor(input)' + nl +
    '        val effectiveCandidates = if (persistedPromotions.isEmpty()) {' + nl +
    '            candidates' + nl +
    '        } else {' + nl +
    '            val windowMax = candidates.maxOf { it.score }.coerceAtLeast(1.0)' + nl +
    '            candidates + persistedPromotions.mapIndexed { index, form ->' + nl +
    '                Suggestion(form.word, windowMax * 1.25 - index * windowMax * 0.01)' + nl +
    '            }' + nl +
    '        }' + nl
)
assert text.count(helper_old) == 1, ('helper-site', text.count(helper_old))
text = text.replace(helper_old, helper_new)

# ---- 4. the usages: the bar + the orchestrator + the sync branch carry the effective list ----
use_pairs = [
    ('            val outcome = tier3.predict(input, previous, sentence, candidates, settings.llmActivationThreshold, config.maxSuggestions)',
     '            val outcome = tier3.predict(input, previous, sentence, effectiveCandidates, settings.llmActivationThreshold, config.maxSuggestions)'),
    ('        controller.update(input, candidates + extras, pending)',
     '        controller.update(input, effectiveCandidates + extras, pending)'),
    ('                orchestrator.predict(input, previous, sentence, candidates, threshold, limit)',
     '                orchestrator.predict(input, previous, sentence, effectiveCandidates, threshold, limit)'),
]
for old, new in use_pairs:
    assert text.count(old) == 1, (old[:60], text.count(old))
    text = text.replace(old, new)

# ---- 5. the helper fun (before refreshSuggestions' KDoc... place before the private fun refreshSuggestions declaration) ----
helper_anchor = '    private fun refreshSuggestions('
helper_new_fun = (
    '    /**' + nl +
    '     * D-654 round 8: the refine\'s persisted casus completion that still prefix-matches the' + nl +
    '     * growing composing token (both directions: the token evolved from the refined fragment,' + nl +
    '     * and each persisted form still starts with the grown token) - empty when the cache is' + nl +
    '     * stale (a new word, a broken prefix).' + nl +
    '     */' + nl +
    '    private fun refinePromotionsFor(input: String): List<Tier3Suggestion> {' + nl +
    '        val promotions = lastRefinePromotions' + nl +
    '        val walkedToken = lastRefineWalkToken ?: return emptyList()' + nl +
    '        if (promotions.isEmpty() || input.isEmpty() || walkedToken.isEmpty()) {' + nl +
    '            return emptyList()' + nl +
    '        }' + nl +
    '        val lower = input.lowercase()' + nl +
    '        if (!lower.startsWith(walkedToken.lowercase())) {' + nl +
    '            return emptyList()' + nl +
    '        }' + nl +
    '        return promotions.filter { it.word.lowercase().startsWith(lower) }' + nl +
    '    }' + nl +
    '    ' + nl
)
assert text.count(helper_anchor) == 1, ('helper anchor', text.count(helper_anchor))
text = text.replace(helper_anchor, helper_new_fun + helper_anchor)

# ---- 6. the clear at the word-end beat ----
clear_old = (
    '    private fun showNextWordPredictions(justPromoted: String? = null) {' + nl +
    '        handler.removeCallbacks(resortRunnable)' + nl +
    '        lastTier3Result = Tier3Result.EMPTY' + nl +
    '        lastLlmOnlySurfaces = emptySet()' + nl
)
clear_new = (
    '    private fun showNextWordPredictions(justPromoted: String? = null) {' + nl +
    '        handler.removeCallbacks(resortRunnable)' + nl +
    '        lastTier3Result = Tier3Result.EMPTY' + nl +
    '        lastLlmOnlySurfaces = emptySet()' + nl +
    '        // D-654 round 8: a committed word starts a new context - the refine\'s persisted' + nl +
    '        // completion was judged for the previous token\'s casus and must not leak into it.' + nl +
    '        lastRefinePromotions = emptyList()' + nl +
    '        lastRefineWalkToken = null' + nl
)
assert text.count(clear_old) == 1, ('clear', text.count(clear_old))
text = text.replace(clear_old, clear_new)

with io.open(p, 'w', encoding='utf-8', newline='') as fh:
    fh.write(text)
print('refine persistence ok')
