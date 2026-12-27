# SPDX-License-Identifier: GPL-3.0-or-later
# The D-654 round-5 service change: the promotion frequency resolves through the LEMMA LINKS
# (their first production use) - the base form carries the robust frequency; no link -> the
# flexion's own. CRLF-preserving, exact-marker splices.
import io

p = r'app\src\main\kotlin\de\froehlichmedia\adaptkey\AdaptKeyService.kt'
with io.open(p, 'r', encoding='utf-8', newline='') as fh:
    text = fh.read()
nl = '\r\n' if '\r\n' in text else '\n'

# ---- splice 1: the word-end walk's promotion branch (the lemma-aware gate) ----
old_we = (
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
    '                            "tier3Inflection: floor=[${correction.original}->${correction.corrected} " +' + nl +
    '                                "freq=${casusFormFrequency(correction.corrected)}] ms=$ms"' + nl +
    '                        }' + nl +
    '                    }' + nl
)
new_we = (
    '                when {' + nl +
    '                    correction != null && correctedKnown(correction.corrected) -> {' + nl +
    '                        val form = correction.corrected' + nl +
    '                        // D-654 round 4 (the user\'s call): the promotion frequency resolves' + nl +
    '                        // through the LEMMA LINKS\' first production use - the LLM finds the' + nl +
    '                        // flexion form, the lemma link finds the base form, and the BASE form' + nl +
    '                        // carries the robust frequency (declined forms are systematically' + nl +
    '                        // rarer than their base - the surface floor blocked legitimate' + nl +
    '                        // corrections like "Kabels" 22 whose lemma "Kabel" sits at 270). No' + nl +
    '                        // link -> the flexion form\'s own frequency (the conservative path).' + nl +
    '                        val (freq, lemma) = casusPromotionFrequency(form)' + nl +
    '                        if (freq >= Tier3Inflection.PROMOTION_FREQUENCY_FLOOR) {' + nl +
    '                            if (form.lowercase() !in promotedKeys) {' + nl +
    '                                promoted.add(Tier3Suggestion(form, casusPromotionConfidence(promoted.size)))' + nl +
    '                                promotedKeys.add(form.lowercase())' + nl +
    '                            }' + nl +
    '                            firedCorrections.add(correction)' + nl +
    '                            diag("AdaptKeySuggest") {' + nl +
    '                                "tier3Inflection: inflect=[${correction.original}->${correction.corrected}] ms=$ms"' + nl +
    '                            }' + nl +
    '                            postInflectionApply(seq, previous, promoted.toList(), firedCorrections.toList(), continuations, extras)' + nl +
    '                        } else {' + nl +
    '                            diag("AdaptKeySuggest") {' + nl +
    '                                "tier3Inflection: floor=[${correction.original}->${correction.corrected} " +' + nl +
    '                                    (lemma?.let { "lemma=$it " } ?: "no-lemma ") +' + nl +
    '                                    "freq=$freq] ms=$ms"' + nl +
    '                            }' + nl +
    '                        }' + nl +
    '                    }' + nl
)
assert text.count(old_we) == 1, ('word-end when', text.count(old_we))
text = text.replace(old_we, new_we)

# ---- splice 2: the compose walk's promotion branch ----
old_cw = (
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
    '                            "tier3ComposeWalk: floor=[${correction.original}->${correction.corrected} " +' + nl +
    '                                "freq=${casusFormFrequency(correction.corrected)}] ms=$ms"' + nl +
    '                        }' + nl +
    '                    }' + nl
)
new_cw = (
    '                when {' + nl +
    '                    correction != null && correctedKnown(correction.corrected) -> {' + nl +
    '                        val form = correction.corrected' + nl +
    '                        // The lemma-aware promotion frequency (the round 4 call - see the' + nl +
    '                        // word-end walk\'s own branch for the full rationale).' + nl +
    '                        val (freq, lemma) = casusPromotionFrequency(form)' + nl +
    '                        if (freq >= Tier3Inflection.PROMOTION_FREQUENCY_FLOOR) {' + nl +
    '                            if (form.lowercase() !in promotedKeys) {' + nl +
    '                                promoted.add(Tier3Suggestion(form, casusPromotionConfidence(promoted.size)))' + nl +
    '                                promotedKeys.add(form.lowercase())' + nl +
    '                            }' + nl +
    '                            firedCorrections.add(correction)' + nl +
    '                            diag("AdaptKeySuggest") {' + nl +
    '                                "tier3ComposeWalk: inflect=[${correction.original}->${correction.corrected}] ms=$ms"' + nl +
    '                            }' + nl +
    '                            postComposeWalkApply(seq, input, pending, promoted.toList(), firedCorrections.toList(), candidates, extras)' + nl +
    '                        } else {' + nl +
    '                            diag("AdaptKeySuggest") {' + nl +
    '                                "tier3ComposeWalk: floor=[${correction.original}->${correction.corrected} " +' + nl +
    '                                    (lemma?.let { "lemma=$it " } ?: "no-lemma ") +' + nl +
    '                                    "freq=$freq] ms=$ms"' + nl +
    '                            }' + nl +
    '                        }' + nl +
    '                    }' + nl
)
assert text.count(old_cw) == 1, ('compose when', text.count(old_cw))
text = text.replace(old_cw, new_cw)

# ---- splice 3: the helper -> the lemma-aware version ----
helper_old = (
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
helper_new = (
    '    /**' + nl +
    '     * D-654 round 4 (the user\'s call): the promotion gate\'s frequency, resolved through the' + nl +
    '     * LEMMA LINKS\' first production use - the LLM finds the flexion form, the lemma link' + nl +
    '     * finds the base form, and the BASE form carries the robust frequency (declined forms are' + nl +
    '     * systematically rarer than their base - the surface floor blocked legitimate corrections' + nl +
    '     * like "Kabels" 22 whose lemma "Kabel" sits at 270; the failure class stays blocked -' + nl +
    '     * "Torsos" resolves to "Torso" at 33). No link -> the flexion form\'s own frequency (the' + nl +
    '     * conservative path). The reads ride the gate\'s own lowercase fallback (a capitalised' + nl +
    '     * entry\'s declined form can sit under its fold key).' + nl +
    '     *' + nl +
    '     * @return the frequency to gate on and the resolved lemma (null = the no-lemma path -' + nl +
    '     *         the diag\'s path instrument)' + nl +
    '     */' + nl +
    '    private fun casusPromotionFrequency(word: String): Pair<Long, String?> {' + nl +
    '        val store = dictionaryStore' + nl +
    '        val entry = store.entryOf(word) ?: store.entryOf(word.lowercase())' + nl +
    '        val lemma = entry?.lemma' + nl +
    '        return if (lemma != null) {' + nl +
    '            maxOf(store.frequencyOf(lemma), store.frequencyOf(lemma.lowercase())) to lemma' + nl +
    '        } else {' + nl +
    '            maxOf(store.frequencyOf(word), store.frequencyOf(word.lowercase())) to null' + nl +
    '        }' + nl +
    '    }' + nl
)
assert text.count(helper_old) == 1, ('helper', text.count(helper_old))
text = text.replace(helper_old, helper_new)

with io.open(p, 'w', encoding='utf-8', newline='') as fh:
    fh.write(text)
print('lemma gate ok')
