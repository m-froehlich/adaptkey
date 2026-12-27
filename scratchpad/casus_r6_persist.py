# SPDX-License-Identifier: GPL-3.0-or-later
# The D-654 round-6 service change: the compose walk drops the C-06 confidence gate (the device
# log showed it suppressing exactly the casus-critical "des" pauses) and the compose promotion
# PERSISTS across the next keystrokes' refreshes while the growing token prefix-matches (the
# round-5 log's promotion died ~1 s after it landed - the user never saw it).
# CRLF-preserving, exact-marker splices.
import io

p = r'app\src\main\kotlin\de\froehlichmedia\adaptkey\AdaptKeyService.kt'
with io.open(p, 'r', encoding='utf-8', newline='') as fh:
    text = fh.read()
nl = '\r\n' if '\r\n' in text else '\n'

# ---- splice 1: the C-06 confidence check OUT of the compose walk ----
old_gate = (
    '        // The C-06 activation rides the refine\'s own gate - the walk speaks only when the' + nl +
    '        // refine would (the same confidence measure, the same threshold).' + nl +
    '        val confidence = Tier1Confidence.confidence(displayed)' + nl +
    '        if (!Tier3Activation.shouldActivate(confidence, settings.llmActivationThreshold, true)) {' + nl +
    '            diag("AdaptKeySuggest") { "tier3ComposeWalk: skip c06-confidence" }' + nl +
    '            return' + nl +
    '        }' + nl
)
new_gate = (
    '        // D-654 round 6: NO C-06 confidence gate here - the device round 5\'s log showed the' + nl +
    '        // confidence check suppressing exactly the casus-critical pauses (17x skip at the' + nl +
    '        // "des" moments: tier-1 is CONFIDENT on the completions, but the casus of the next' + nl +
    '        // word is exactly what tier-1 cannot answer - the plan\'s open call 1 recommendation,' + nl +
    '        // now validated). The walk speaks whenever the sentence determines a casus; the' + nl +
    '        // C-06 DISABLED master switch, the setting, the battery-saver and the field gates' + nl +
    '        // above bound it.' + nl
)
assert text.count(old_gate) == 1, ('gate', text.count(old_gate))
text = text.replace(old_gate, new_gate)

# ---- splice 2: the unused imports out ----
old_imports = (
    'import de.froehlichmedia.adaptkey.prediction.Tier1Confidence' + nl +
    'import de.froehlichmedia.adaptkey.prediction.Tier3Activation' + nl +
    'import de.froehlichmedia.adaptkey.prediction.Tier3OriginMarking'
)
new_imports = 'import de.froehlichmedia.adaptkey.prediction.Tier3OriginMarking'
assert text.count(old_imports) == 1, ('imports', text.count(old_imports))
text = text.replace(old_imports, new_imports)

# ---- splice 3: the persistence fields beside composeWalkSeq ----
fields_old = (
    '    @Volatile' + nl +
    '    private var composeWalkSeq = 0' + nl
)
fields_new = (
    '    @Volatile' + nl +
    '    private var composeWalkSeq = 0' + nl +
    '    ' + nl +
    '    /**' + nl +
    '     * D-654 round 6: the compose walk\'s accumulated promoted forms, persisted across the next' + nl +
    '     * keystrokes\' refreshes while the growing composing token still prefix-matches them (both' + nl +
    '     * directions: the token evolved from the walked fragment, and each promoted form still' + nl +
    '     * starts with the grown token). The round-5 log\'s promotion died ~1 s after it landed -' + nl +
    '     * the next keystroke\'s refresh rebuilt the bar and the user never saw it. Cleared at the' + nl +
    '     * word-end beat (a committed word starts a new context - the promotions were judged for' + nl +
    '     * the previous token\'s casus).' + nl +
    '     */' + nl +
    '    private var lastComposePromotions: List<Tier3Suggestion> = emptyList()' + nl +
    '    private var lastComposeWalkToken: String? = null' + nl
)
assert text.count(fields_old) == 1, ('fields', text.count(fields_old))
text = text.replace(fields_old, fields_new)

# ---- splice 4: the refresh persistence (the effective candidates) ----
refresh_old = (
    '        val previous = previousWord' + nl +
    '        val sentence = "$tokenContextBefore$input"' + nl
)
refresh_new = (
    '        val previous = previousWord' + nl +
    '        val sentence = "$tokenContextBefore$input"' + nl +
    '        // D-654 round 6: the compose walk\'s promoted forms persist while they prefix-match' + nl +
    '        // the growing token (both directions) - they ride the refresh\'s own candidate list' + nl +
    '        // with the casus displacement scores, so the bar AND the refine\'s merge carry them' + nl +
    '        // (the round-5 log\'s promotion died at the very next keystroke\'s rebuild).' + nl +
    '        val persistedPromotions = composePromotionsFor(input)' + nl +
    '        val effectiveCandidates = if (persistedPromotions.isEmpty()) {' + nl +
    '            candidates' + nl +
    '        } else {' + nl +
    '            val windowMax = candidates.maxOf { it.score }.coerceAtLeast(1.0)' + nl +
    '            candidates + persistedPromotions.mapIndexed { index, form ->' + nl +
    '                Suggestion(form.word, windowMax * 1.25 - index * windowMax * 0.01)' + nl +
    '            }' + nl +
    '        }' + nl
)
assert text.count(refresh_old) == 1, ('refresh', text.count(refresh_old))
text = text.replace(refresh_old, refresh_new)

# ---- splice 5: the effective candidates into the bar + the refine dispatch ----
use_old = (
    '        controller.update(input, candidates + extras, pending)' + nl +
    '        showSuggestionsAndScheduleResort()' + nl
)
use_new = (
    '        controller.update(input, effectiveCandidates + extras, pending)' + nl +
    '        showSuggestionsAndScheduleResort()' + nl
)
assert text.count(use_old) == 1, ('use', text.count(use_old))
text = text.replace(use_old, use_new)

predict_old = (
    '                orchestrator.predict(input, previous, sentence, candidates, threshold, limit)' + nl
)
predict_new = (
    '                orchestrator.predict(input, previous, sentence, effectiveCandidates, threshold, limit)' + nl
)
assert text.count(predict_old) == 1, ('predict', text.count(predict_old))
text = text.replace(predict_old, predict_new)

sync_old = (
    '            val outcome = tier3.predict(input, previous, sentence, candidates, settings.llmActivationThreshold, config.maxSuggestions)' + nl
)
sync_new = (
    '            val outcome = tier3.predict(input, previous, sentence, effectiveCandidates, settings.llmActivationThreshold, config.maxSuggestions)' + nl
)
assert text.count(sync_old) == 1, ('sync', text.count(sync_old))
text = text.replace(sync_old, sync_new)

# ---- splice 6: the helper beside the compose-walk dispatch ----
helper_anchor = (
    '    private fun scheduleTier3ComposeWalk('
)
helper_new = (
    '    /**' + nl +
    '     * D-654 round 6: the compose walk\'s promoted forms that still prefix-match the growing' + nl +
    '     * composing token (both directions: the token evolved from the walked fragment, and each' + nl +
    '     * promoted form still starts with the grown token) - empty when the cache is stale (a new' + nl +
    '     * word, a broken prefix).' + nl +
    '     */' + nl +
    '    private fun composePromotionsFor(input: String): List<Tier3Suggestion> {' + nl +
    '        val promotions = lastComposePromotions' + nl +
    '        val walkedToken = lastComposeWalkToken ?: return emptyList()' + nl +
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
text = text.replace(helper_anchor, helper_new + helper_anchor)

# ---- splice 7: the cache write in postComposeWalkApply ----
write_old = (
    '            applyTier3Outcome(input, pending, outcome, extras, candidates)' + nl +
    '            for (correction in firedCorrections) {' + nl +
    '                lastLlmCorrections = lastLlmCorrections + (correction.corrected.lowercase() to correction.original)' + nl +
    '            }' + nl
)
write_new = (
    '            applyTier3Outcome(input, pending, outcome, extras, candidates)' + nl +
    '            for (correction in firedCorrections) {' + nl +
    '                lastLlmCorrections = lastLlmCorrections + (correction.corrected.lowercase() to correction.original)' + nl +
    '            }' + nl +
    '            // D-654 round 6: the promotion persists across the next keystrokes\' refreshes' + nl +
    '            // while the growing token prefix-matches (the round-5 log\'s promotion died ~1 s' + nl +
    '            // after it landed - the user never saw it).' + nl +
    '            lastComposePromotions = promoted' + nl +
    '            lastComposeWalkToken = input' + nl
)
assert text.count(write_old) == 1, ('write', text.count(write_old))
text = text.replace(write_old, write_new)

# ---- splice 8: the cache clear at the word-end beat ----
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
    '        // D-654 round 6: a committed word starts a new context - the compose walk\'s persisted' + nl +
    '        // promotions were judged for the previous token\'s casus and must not leak into it.' + nl +
    '        lastComposePromotions = emptyList()' + nl +
    '        lastComposeWalkToken = null' + nl
)
assert text.count(clear_old) == 1, ('clear', text.count(clear_old))
text = text.replace(clear_old, clear_new)

with io.open(p, 'w', encoding='utf-8', newline='') as fh:
    fh.write(text)
print('round 6 ok')
