// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.suggestion

import de.froehlichmedia.adaptkey.dictionary.CorrectionConfidence
import de.froehlichmedia.adaptkey.touch.OffsetModel
import de.froehlichmedia.adaptkey.touch.TapPoint

/**
 * D-39: raw-coordinate per-character correction.
 * 
 * Correction should not work from the committed characters alone but from the retained raw tap coordinates
 * per character (T-02 / T-05). For an unknown word, this walks it character by character and, using each
 * tap's raw position and the personal offset model (T-03), considers the geometrically next-most-plausible
 * key - not the static QWERTZ adjacency map used elsewhere (D-28 / D-38 / D-41), but the actual runner-up
 * under the user's own learned strike distribution at that exact tap. This recovers cases where the original
 * per-tap key resolution ([OffsetModel.resolve]) picked the wrong key out of two genuinely close candidates -
 * something the static adjacency map cannot see, since it never looks at where the tap actually landed.
 * 
 * Only a single-position substitution is attempted per candidate spelling, since most single-key slips are
 * one position off; heavily garbled tokens (many typos at once) are left to the tier-3 mini-LLM, which tends
 * to recognise the intended word from context instead.
 */
object RawCoordinateCorrection {
    
    /**
     * D-473: a single candidate respelling and the real evidence behind it - previously [respellings] threw
     * the score away after using it only to order candidates, so the caller (D-39's own consumer,
     * [de.froehlichmedia.adaptkey.AdaptKeyService.rawCoordinateCorrection]) had no way to tell a genuinely
     * ambiguous tap apart from a merely plausible one; [CorrectionConfidence.forRawCoordinateCorrection]'s
     * own caller-side gating is exactly what that missing information is for.
     * 
     * @property word the respelled candidate (original case preserved)
     * @property gap the runner-up key's own score minus the actually-resolved key's own score, at the exact
     *           tap this substitution came from - negative in the normal case (the resolved key was itself
     *           the model's own best match, the runner-up merely close); non-negative means the touch
     *           model's own top pick for that tap already disagreed with what was resolved, which is direct
     *           evidence about which key was actually pressed, not a guess from spelling closeness
     */
    data class Respelling(val word: String, val gap: Double)
    
    /**
     * Candidate respellings of [token], one per character position, each substituting that position with the
     * geometrically next-most-plausible key under [offsetModel] - ordered best (most confident substitution)
     * first, by how close the runner-up key came to beating the key that was actually chosen. The caller is
     * expected to test each spelling against the dictionary and use the first known word.
     * 
     * @param token the composing token as typed (original case preserved in the output)
     * @param taps the raw `ACTION_DOWN` tap for each character, same order and length as [token]; a length
     *   mismatch (e.g. a desync after an edit) yields no candidates rather than risk a wrong substitution
     * @param keyCandidates every char key's geometry (id `"c:<char>"`), from the layout active while typing,
     *   with the same offset caps the original resolution used (D-039-followup)
     * @param offsetModel the personal offset model (T-03) used to score candidates; an untrained model still
     *   works (falls back to plain geometry, see [OffsetModel.rankedCandidates])
     * @return respellings ordered best-first; empty when the input is too short or inconsistent
     */
    fun respellings(
        token: String,
        taps: List<TapPoint>,
        keyCandidates: List<OffsetModel.Candidate>,
        offsetModel: OffsetModel
    ): List<Respelling> {
        if (token.isEmpty() || token.length != taps.size || keyCandidates.isEmpty()) {
            return emptyList()
        }
        val scored = ArrayList<Respelling>()
        for (i in token.indices) {
            val original = token[i]
            val actualId = keyId(original)
            val ranked = offsetModel.rankedCandidates(keyCandidates, taps[i].x, taps[i].y)
            val actualScore = ranked.firstOrNull { it.first.id == actualId }?.second ?: continue
            val (runnerUp, runnerUpScore) = ranked.firstOrNull { it.first.id != actualId } ?: continue
            val altChar = charOf(runnerUp.id) ?: continue
            val substituted = if (original.isUpperCase()) altChar.uppercaseChar() else altChar
            if (substituted == original) {
                continue
            }
            val respelling = token.substring(0, i) + substituted + token.substring(i + 1)
            // The gap is <= 0 in the normal case (the actual key was resolved as the best match); the closer
            // to zero, the more genuinely ambiguous the tap was between the two keys.
            scored.add(Respelling(respelling, runnerUpScore - actualScore))
        }
        return scored.sortedByDescending { it.gap }
    }
    
    /**
     * A-01: whether [typed] is a real word that [candidate] may not replace. autocorrectFor enforces the same, but
     * returns null for a protected word just like for "no correction found" - this fallback must not take that as
     * "try harder". A known word loses its protection only (§44) if it is dramatically rarer than [candidate].
     * D-722: a word typed in capitals ([Acronym.isAcronym]) always stays, known or not ("FSA" was replaced by "GSA").
     * 
     * @param typed the token as typed
     * @param candidate the known word that would replace it
     * @param provider the dictionary of the active language
     * 
     * @return true when [typed] has to stay
     */
    fun isProtected(typed: String, candidate: String, provider: SuggestionProvider): Boolean {
        if (Acronym.isAcronym(typed)) {
            return true
        }
        return if (provider.isKnownWord(typed)) !provider.shouldOverrideKnownWord(typed, candidate) else provider.isUsualForm(typed)
    }
    
    /**
     * Whether [match] may silently replace the typed token. D-039-followup: a protected known word (A-01) is
     * never replaced, whatever the touch evidence says ("ich" -> "och"). For any other token a non-negative
     * [Respelling.gap] is trusted outright (D-473), an ordinary one has to clear [autoApplyThreshold].
     * 
     * @param match the candidate respelling, already verified to be a known word
     * @param typedIsProtected [isProtected]'s result for this typed/candidate pair
     * @param prefixShiftsAway [CorrectionConfidence.prefixShiftsAway]'s result for this typed/candidate pair
     * @param autoApplyThreshold the active aggressiveness level's silent-apply threshold
     * 
     * @return true when the replacement may be applied
     */
    fun mayApply(match: Respelling, typedIsProtected: Boolean, prefixShiftsAway: Boolean, autoApplyThreshold: Double): Boolean {
        if (typedIsProtected) {
            return false
        }
        return match.gap >= 0.0 || CorrectionConfidence.forRawCoordinateCorrection(prefixShiftsAway) >= autoApplyThreshold
    }
    
    private fun keyId(c: Char): String {
        return "c:${c.lowercaseChar()}"
    }
    
    private fun charOf(id: String): Char? {
        return id.removePrefix("c:").singleOrNull()
    }
}
