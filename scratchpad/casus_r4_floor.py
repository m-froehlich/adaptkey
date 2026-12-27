# SPDX-License-Identifier: GPL-3.0-or-later
# The D-654 round-4 service change: the promotion frequency floor (the "Torsos rescue anchor") in
# both walks. CRLF-preserving, exact-marker splices.
import io

p = r'app\src\main\kotlin\de\froehlichmedia\adaptkey\AdaptKeyService.kt'
with io.open(p, 'r', encoding='utf-8', newline='') as fh:
    text = fh.read()
nl = '\r\n' if '\r\n' in text else '\n'

# ---- the word-end walk's when-branch ----
old_we = (
    '                when {' + nl +
    '                    correction != null && correctedKnown(correction.corrected) -> {' + nl +
    '                        val form = correction.corrected' + nl +
    '                        if (form.lowercase() !in promotedKeys) {' + nl +
    '                            promoted.add(Tier3Suggestion(form, casusPromotionConfidence(promoted.size)))' + nl +
    '                            promotedKeys.add(form.lowercase())' + nl +
    '                        }' + nl +
    '                        firedCorrections.add(correction)' + nl +
    '                        diag("AdaptKeySuggest") {' + nl +
    '                            "tier3Inflection: inflect=[${correction.original}->${correction.corrected}] ms=$ms"' + nl +
    '                        }' + nl +
    '                        postInflectionApply(seq, previous, promoted.toList(), firedCorrections.toList(), continuations, extras)' + nl +
    '                    }' + nl +
    '                    correction != null -> {' + nl +
    '                        // The dictionary gate: the model\'s casus knowledge supplies the FORM,' + nl +
    '                        // the dictionary decides what is a word - a junk head the cap cannot' + nl +
    '                        // catch dies when the dictionary does not own the result.' + nl +
    '                        diag("AdaptKeySuggest") {' + nl +
    '                            "tier3Inflection: garbage=[${correction.original}->${correction.corrected}] ms=$ms"' + nl +
    '                        }' + nl +
    '                    }' + nl
)
new_we = (
    '                when {' + nl +
    '                    correction != null && correctedKnown(correction.corrected) &&' + nl +
    '                        casusFormFrequency(correction.corrected) >= Tier3Inflection.PROMOTION_FREQUENCY_FLOOR -> {' + nl +
    '                        val form = correction.corrected' + nl +
    '                        if (form.lowercase() !in promotedKeys) {' + nl +
    '                            promoted.add(Tier3Suggestion(form, casusPromotionConfidence(promoted.size)))' + nl +
    '                            promotedKeys.add(form.lowercase())' + nl +
    '                        }' + nl +
    '                        firedCorrections.add(correction)' + nl +
    '                        diag("AdaptKeySuggest") {' + nl +
    '                            "tier3Inflection: inflect=[${correction.original}->${correction.corrected}] ms=$ms"' + nl +
    '                        }' + nl +
    '                        postInflectionApply(seq, previous, promoted.toList(), firedCorrections.toList(), continuations, extras)' + nl +
    '                    }' + nl +
    '                    correction != null && correctedKnown(correction.corrected) -> {' + nl +
    '                        // The promotion frequency floor (the device round 3 call - the' + nl +
    '                        // "Torsos rescue anchor"): the dictionary owns the form, but too' + nl +
    '                        // rarely for the LLM\'s finding to flush it forward over more relevant' + nl +
    '                        // completions. The chip stays as delivered; the logged frequency tunes' + nl +
    '                        // the floor.' + nl +
    '                        diag("AdaptKeySuggest") {' + nl +
    '                            "tier3Inflection: floor=[${correction.original}->${correction.corrected}' + nl +
    '                                freq=${casusFormFrequency(correction.corrected)}] ms=$ms"' + nl +
    '                        }' + nl +
    '                    }' + nl +
    '                    correction != null -> {' + nl +
    '                        // The dictionary gate: the model\'s casus knowledge supplies the FORM,' + nl +
    '                        // the dictionary decides what is a word - a junk head the cap cannot' + nl +
    '                        // catch dies when the dictionary does not own the result.' + nl +
    '                        diag("AdaptKeySuggest") {' + nl +
    '                            "tier3Inflection: garbage=[${correction.original}->${correction.corrected}] ms=$ms"' + nl +
    '                        }' + nl +
    '                    }' + nl
)
assert text.count(old_we) == 1, ('word-end when', text.count(old_we))
text = text.replace(old_we, new_we)

# ---- the compose walk's when-branch ----
old_cw = (
    '                when {' + nl +
    '                    correction != null && correctedKnown(correction.corrected) -> {' + nl +
    '                        val form = correction.corrected' + nl +
    '                        if (form.lowercase() !in promotedKeys) {' + nl +
    '                            promoted.add(Tier3Suggestion(form, casusPromotionConfidence(promoted.size)))' + nl +
    '                            promotedKeys.add(form.lowercase())' + nl +
    '                        }' + nl +
    '                        firedCorrections.add(correction)' + nl +
    '                        diag("AdaptKeySuggest") {' + nl +
    '                            "tier3ComposeWalk: inflect=[${correction.original}->${correction.corrected}] ms=$ms"' + nl +
    '                        }' + nl +
    '                        postComposeWalkApply(seq, input, pending, promoted.toList(), firedCorrections.toList(), candidates, extras)' + nl +
    '                    }' + nl +
    '                    correction != null -> {' + nl +
    '                        diag("AdaptKeySuggest") {' + nl +
    '                            "tier3ComposeWalk: garbage=[${correction.original}->${correction.corrected}] ms=$ms"' + nl +
    '                        }' + nl +
    '                    }' + nl
)
new_cw = (
    '                when {' + nl +
    '                    correction != null && correctedKnown(correction.corrected) &&' + nl +
    '                        casusFormFrequency(correction.corrected) >= Tier3Inflection.PROMOTION_FREQUENCY_FLOOR -> {' + nl +
    '                        val form = correction.corrected' + nl +
    '                        if (form.lowercase() !in promotedKeys) {' + nl +
    '                            promoted.add(Tier3Suggestion(form, casusPromotionConfidence(promoted.size)))' + nl +
    '                            promotedKeys.add(form.lowercase())' + nl +
    '                        }' + nl +
    '                        firedCorrections.add(correction)' + nl +
    '                        diag("AdaptKeySuggest") {' + nl +
    '                            "tier3ComposeWalk: inflect=[${correction.original}->${correction.corrected}] ms=$ms"' + nl +
    '                        }' + nl +
    '                        postComposeWalkApply(seq, input, pending, promoted.toList(), firedCorrections.toList(), candidates, extras)' + nl +
    '                    }' + nl +
    '                    correction != null && correctedKnown(correction.corrected) -> {' + nl +
    '                        // The promotion frequency floor (the "Torsos rescue anchor"): the' + nl +
    '                        // dictionary owns the form, but too rarely for the LLM\'s finding to' + nl +
    '                        // flush it forward over more relevant completions.' + nl +
    '                        diag("AdaptKeySuggest") {' + nl +
    '                            "tier3ComposeWalk: floor=[${correction.original}->${correction.corrected}' + nl +
    '                                freq=${casusFormFrequency(correction.corrected)}] ms=$ms"' + nl +
    '                        }' + nl +
    '                    }' + nl +
    '                    correction != null -> {' + nl +
    '                        diag("AdaptKeySuggest") {' + nl +
    '                            "tier3ComposeWalk: garbage=[${correction.original}->${correction.corrected}] ms=$ms"' + nl +
    '                        }' + nl +
    '                    }' + nl
)
assert text.count(old_cw) == 1, ('compose when', text.count(old_cw))
text = text.replace(old_cw, new_cw)

# ---- the frequency helper beside casusPromotionConfidence ----
helper_old = (
    '    private fun casusPromotionConfidence(promotedIndex: Int): Double {' + nl +
    '        return 1.0 - promotedIndex * 0.025' + nl +
    '    }' + nl
)
helper_new = (
    '    private fun casusPromotionConfidence(promotedIndex: Int): Double {' + nl +
    '        return 1.0 - promotedIndex * 0.025' + nl +
    '    }' + nl +
    '    ' + nl +
    '    /**' + nl +
    '     * The corrected form\'s dictionary frequency, read with the gate\'s own lowercase fallback' + nl +
    '     * (a capitalised entry\'s declined form can sit under its fold key). The promotion' + nl +
    '     * frequency floor ([Tier3Inflection.PROMOTION_FREQUENCY_FLOOR]) compares against this.' + nl +
    '     */' + nl +
    '    private fun casusFormFrequency(word: String): Long {' + nl +
    '        val store = dictionaryStore' + nl +
    '        return maxOf(store.frequencyOf(word), store.frequencyOf(word.lowercase()))' + nl +
    '    }' + nl
)
assert text.count(helper_old) == 1, ('helper', text.count(helper_old))
text = text.replace(helper_old, helper_new)

with io.open(p, 'w', encoding='utf-8', newline='') as fh:
    fh.write(text)
print('floors ok')
