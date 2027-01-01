// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import de.froehlichmedia.adaptkey.gesture.WordExtent
import de.froehlichmedia.adaptkey.language.GermanRules
import de.froehlichmedia.adaptkey.language.LanguageRules
import de.froehlichmedia.adaptkey.suggestion.Acronym
import de.froehlichmedia.adaptkey.suggestion.Correction
import de.froehlichmedia.adaptkey.suggestion.DiacriticFolding
import de.froehlichmedia.adaptkey.suggestion.EditDistance
import de.froehlichmedia.adaptkey.suggestion.ForeignNearMiss
import de.froehlichmedia.adaptkey.suggestion.KeyboardProximity
import de.froehlichmedia.adaptkey.suggestion.KeyboardProximityQwertz
import de.froehlichmedia.adaptkey.suggestion.NoOpDiacriticFolding
import de.froehlichmedia.adaptkey.suggestion.SoundAlikeLetters
import de.froehlichmedia.adaptkey.suggestion.Suggestion
import de.froehlichmedia.adaptkey.suggestion.SuggestionProvider
import kotlin.math.pow

/**
 * Tier-1 suggestion provider over a {@link DictionaryStore}: personal n-gram completion with a
 * bigram context bonus, the blacklist (A-04) and the "valid words are not overwritten" rule (A-01).
 * 
 * Depends only on the {@link DictionaryStore} abstraction, so the ranking and policy are unit-tested
 * with the in-memory store; the SQLite store supplies the same behaviour on device.
 * 
 * @property store the backing dictionary store
 * @property maxCandidates the maximum number of suggestions returned
 * @property aggressiveness D-353: how eagerly [bestCorrection]/[fuzzyNeighbours] trust a correction
 *           candidate - see [AutocorrectAggressiveness] and [CorrectionConfidence] for the full mechanism
 *           this replaces D-114/D-227's frequency floor and D-244's flat ratio bar with. Defaults to
 *           [AutocorrectAggressiveness.DEFAULT]; production call sites pass the user's own configured
 *           level (see [de.froehlichmedia.adaptkey.AdaptKeyService])
 * @property languageRules D-410: the active language's own compound-split/verb-inflection/adjective-
 *           inflection protections (see [LanguageRules]) - delegated rather than hardcoded so a non-German
 *           store is never subject to German-specific morphology. Defaults to [GermanRules] so every
 *           existing caller that does not pass one explicitly keeps this class's historical behaviour
 *           unchanged; [de.froehlichmedia.adaptkey.AdaptKeyService] is the one production caller that
 *           resolves and passes the value matching the actually active language.
 * @property diacriticFolding D-435: the active language's own diacritic fold/unfold/first-character-variant
 *           handling (see [DiacriticFolding]) - delegated rather than hardcoded so a non-German store is
 *           never subject to (or, before this, silently starved of) German-specific umlaut handling. Unlike
 *           [languageRules], defaults to [NoOpDiacriticFolding], **not** [de.froehlichmedia.adaptkey.suggestion.Umlaut]
 *           - German's own diacritics are not a sensible fallback for a language that does not have them
 *           (see [de.froehlichmedia.adaptkey.language.DiacriticFoldingRegistry]); every existing German-
 *           context test/caller must now pass `Umlaut` explicitly.
 * @property now D-411/D-429: "now", for [LearnedFrequencyBoost]'s and [LearnedBigramBoost]'s own recency
 *           checks inside [score], [rankingBigramFrequency] and [nextWordSuggestions] - threaded through
 *           rather than read directly, so a caller's own tests stay deterministic (mirrors
 *           [InMemoryDictionaryStore]'s identical `clock` parameter). Defaults to the real wall clock.
 * @property keyboardProximity D-number (this round): the active layout's own physical key adjacency
 *           (see [KeyboardProximity]) - delegated rather than hardcoded so a non-QWERTZ layout is never
 *           subject to German's own key positions. Defaults to [KeyboardProximityQwertz] so every
 *           existing caller that does not pass one explicitly keeps this class's historical behaviour
 *           unchanged; [de.froehlichmedia.adaptkey.AdaptKeyService] is the one production caller that
 *           resolves and passes the value matching the actually active layout.
 * @property foreignCasing D-722: the spelling another installed language has for a lower-cased word, or null. Asked for a
 *           continuation this language's store holds no spelling of: [DictionaryStore] keeps n-grams in lower case only.
 */
class DictionarySuggestionProvider(
    private val store: DictionaryStore,
    private val maxCandidates: Int = 12,
    private val aggressiveness: AutocorrectAggressiveness = AutocorrectAggressiveness.DEFAULT,
    private val languageRules: LanguageRules = GermanRules,
    private val diacriticFolding: DiacriticFolding = NoOpDiacriticFolding,
    private val now: () -> Long = { System.currentTimeMillis() },
    private val keyboardProximity: KeyboardProximity = KeyboardProximityQwertz,
    private val foreignCasing: (String) -> String? = { null }
) : SuggestionProvider {
    
    // D-558: the competitor gate's one-entry memo (see competingLowercaseWord()'s own KDoc). The deferred
    // suggestion executor and the main commit thread both read and write it; a single volatile reference
    // to an immutable record keeps every read tear-free - a race can only ever cost one redundant scan,
    // never a token's answer attributed to another token.
    private data class CompetitorMemo(val token: String, val competitor: String?)
    
    @Volatile
    private var competitorMemo: CompetitorMemo? = null
    
    override fun suggestionsFor(
        input: String,
        previousWord: String?,
        previousPreviousWord: String?,
        includeExpensiveFallbacks: Boolean,
        bundledOnly: Boolean,
        isCancelled: () -> Boolean
    ): List<Suggestion> {
        val token = languageRules.lowercase(input)
        val candidates = obviousCandidates(token, previousWord, previousPreviousWord, includeExpensiveFallbacks, isCancelled, bundledOnly)
        // D-117: a longer token garbled by more than D-28's ordinary two-edit budget ("erkamm" for
        // "erkannt") still gets one more, wider-budget try - suggestion-only (never autocorrect, unlike
        // every other candidate source above, this one is deliberately never trusted enough for that) and
        // only once every cheaper, tighter search above found nothing at all, for the same reason as D-116:
        // this is a rare fallback, not a general loosening of D-28's own budget, which stays exactly as
        // tight as before for the common case. Gated on includeExpensiveFallbacks like D-116 (D-160).
        // D-431: deliberately not consulted by hasObviousCandidate() below - a match found only here is, by
        // this very method's own long-standing KDoc, "never trusted enough" even for a suggestion chip to
        // count as "something was found" for A-13's purposes.
        if (includeExpensiveFallbacks && candidates.isEmpty()) {
            for ((word, cost) in wideFuzzyNeighbours(token, isCancelled)) {
                if (candidates.containsKey(word) || store.isBlacklisted(word)) {
                    continue // A-04
                }
                // D-669: the incognito read gate - a learned-only word never surfaces from the wide
                // fallback either.
                if (bundledOnly && !store.isBundledWord(word)) {
                    continue
                }
                candidates[word] = Suggestion(word, scoreWithCost(word, store.frequencyOf(word), previousWord, previousPreviousWord, cost, bundledOnly))
            }
        }
        // D-503: the previous word's own n-gram continuations that still match what is being typed
        // (case- and umlaut-insensitively) are pinned ahead of the ordinary ranking - the bigram bonus
        // inside score()/scoreWithPrefixDistance() can only ever re-weight candidates that are already
        // in the pool, and the pool comes from a frequency-truncated prefix scan a mid-frequency partner
        // never survives. See pinnedContinuations()'s own KDoc.
        // D-558: the canonical capital form of the typed token itself ("Dur" for a typed "dur") first
        // competes with its own lowercase neighbour - see demoteCaseRewriteBelowCompetitor()'s own KDoc.
        // Deferred-pass only (D-208's tier): the hot path keeps its zero-added-cost prefix ranking, and
        // the steady-state order the user actually reads comes from this pass anyway.
        if (includeExpensiveFallbacks) {
            demoteCaseRewriteBelowCompetitor(token, candidates)
        }
        val pinned = pinnedContinuations(token, previousWord, previousPreviousWord, bundledOnly)
        val pinnedWords = pinned.mapTo(HashSet()) { it.word }
        val ranked = boostExactAcronymSibling(token, candidates.values)
            .filter { it.word !in pinnedWords }
            .sortedByDescending { it.score }
            .take(maxCandidates)
            .map { if (bundledOnly) it else spelledAsLearned(it, previousWord, previousPreviousWord) }
            .filter { it.word !in pinnedWords }
            .distinctBy { it.word }
        return (pinned + ranked).take(maxCandidates)
    }
    
    /** D-723: [suggestion] in the user's own spelling after the previous words, if there is one. */
    private fun spelledAsLearned(suggestion: Suggestion, previousWord: String?, previousPreviousWord: String?): Suggestion {
        val spelling = previousWord?.takeUnless { it.isBlank() }?.let { store.spellingAfter(previousPreviousWord, it, suggestion.word) } ?: return suggestion
        // Lower case stays open to the rules for capitals, e.g. after an explicit Shift.
        return suggestion.copy(word = spelling, isSpelled = spelling.any { it.isUpperCase() })
    }
    
    /**
     * D-630: among the prefix candidates whose surface is acronym-shaped, the exact-length match
     * (wkey == typed token) outranks the group's strictly longer completions regardless of the raw
     * frequency gap between the learned entries - after a typed "etf" the exact "ETF" leads its own
     * group, ahead of the longer "ETFs" the user's device learned later and typed more often.
     * 
     * The boost lives in the SCORE, deliberately not in a list reorder: the first cut rotated the
     * ranked list, and the device showed that this never arrives - the controller re-sorts by score
     * at several points (S-03's appended pass and S-04's resort() both run strict score order), so
     * the rotated order was discarded at the first resort. Rank-preserving outside the group: the
     * exact sibling's score rises to just above the best other group member, capped below the lowest
     * non-group score that sits above the group's ceiling, so no non-group candidate changes rank
     * (D-367's own "natu" precedent and ordinary completions keep their exact positions, and S-03/
     * S-04 then carry the order themselves). Rank-relevant only here, in the typing path - the
     * next-word window has no typed prefix to be exact against.
     */
    private fun boostExactAcronymSibling(token: String, candidates: Collection<Suggestion>): List<Suggestion> {
        val group = candidates.filter { Acronym.isAcronymish(it.word) }
        val exactWords = group.filter { it.word.lowercase() == token }.mapTo(HashSet()) { it.word }
        if (group.size < 2 || exactWords.isEmpty()) {
            return candidates.toList()
        }
        val ceiling = group.filter { it.word !in exactWords }.maxOf { it.score }
        val cap = candidates
            .filter { !Acronym.isAcronymish(it.word) && it.score > ceiling }
            .minOfOrNull { it.score }
        val epsilon = 1e-9.coerceAtLeast(ceiling * 1e-12)
        return candidates.map { suggestion ->
            if (suggestion.word in exactWords) {
                val target = minOf(ceiling + epsilon, cap?.minus(epsilon) ?: Double.MAX_VALUE)
                suggestion.copy(score = maxOf(suggestion.score, target))
            } else {
                suggestion
            }
        }
    }
    
    /**
     * D-431: whether [suggestionsFor] would find anything "obvious" for [input] without resorting to
     * [wideFuzzyNeighbours]'s own last-resort, never-trusted-even-for-a-chip fallback (D-117) - a real
     * prefix completion (including a D-144 umlaut-unfolded, D-328 neighbour-substituted, or D-453
     * consonant-doubled prefix variant),
     * a close ([MAX_CORRECTION_COST]) fuzzy match (D-12), or a recognised unhyphenated compound (D-116).
     * 
     * Used by [de.froehlichmedia.adaptkey.AdaptKeyService]'s own A-13 gate
     * ([de.froehlichmedia.adaptkey.suggestion.MissedBackspaceRecovery], D-377): "every other repair
     * mechanism has already had its own chance and failed" was never meant to require the *whole*
     * suggestion bar to end up empty - something can almost always be suggested - only that nothing
     * *obvious* turned up first. A-13's own recovered word is then offered regardless of whether
     * [wideFuzzyNeighbours] separately, coincidentally, also found some unrelated real word (see D-431's
     * own history entry for the concrete case this was reported against: `"welxmche"` for `"welche"`
     * wrongly suppressed by a cheaper, but wrong, wide-fuzzy match on `"welsche"`).
     * 
     * @param input the current composing token
     * @param previousWord the most recently committed word for n-gram context, or null at a fresh start
     * @param previousPreviousWord D-366: the word committed two positions before, or null when unknown
     * @return true when an ordinary (non-wide-fuzzy) candidate search already finds something
     */
    override fun hasObviousCandidate(input: String, previousWord: String?, previousPreviousWord: String?): Boolean {
        val token = languageRules.lowercase(input)
        return obviousCandidates(token, previousWord, previousPreviousWord, includeExpensiveFallbacks = true, isCancelled = { false }, bundledOnly = false).isNotEmpty()
    }
    
    /**
     * D-431: [suggestionsFor]'s own candidate search, minus [wideFuzzyNeighbours]'s last-resort fallback -
     * shared verbatim between [suggestionsFor] itself and [hasObviousCandidate], so the two can never drift
     * apart on what counts as "obvious".
     */
    private fun obviousCandidates(
        token: String,
        previousWord: String?,
        previousPreviousWord: String?,
        includeExpensiveFallbacks: Boolean,
        isCancelled: () -> Boolean,
        bundledOnly: Boolean
    ): LinkedHashMap<String, Suggestion> {
        // Keyed by canonical word so a word is never offered twice; insertion order is irrelevant since
        // the merged set is re-sorted by score before it is capped.
        val candidates = LinkedHashMap<String, Suggestion>()
        // Prefix completion, ranked by frequency + bigram context (shown from the very first letter, D-11).
        // D-144: unigramsByPrefix is a literal/raw prefix match (both stores) - it alone would never find
        // "tatsächlich" for a typed "tatsachl", violating this app's own founding "umlauts are ordinary
        // characters" principle for the one feature it names explicitly (suggestions). diacriticFolding's own
        // unfoldCandidates() tries every plausible unfolded spelling of the typed prefix - the literal token first (the
        // overwhelmingly common case, with nothing to unfold, costs exactly the one query it always did).
        // D-272: discounted by scoreWithPrefixDistance, not score - a candidate needing fewer additional
        // characters beyond what is already typed generally outranks one needing more, mirroring D-205's own
        // "closeness over raw frequency" principle for the fuzzy-match path (see scoreWithPrefixDistance's
        // own KDoc for why this needed its own, capped decay rather than reusing D-205's directly).
        for (prefixVariant in diacriticFolding.unfoldCandidates(token)) {
            for (entry in store.unigramsByPrefix(prefixVariant, maxCandidates * SCAN_FACTOR)) {
                if (candidates.containsKey(entry.word) || store.isBlacklisted(entry.word)) {
                    continue // A-04
                }
                // D-669: the incognito read gate - a learned-only word (the personal overlay's own
                // rows) never reaches the pool; the bundled dictionary's rows pass untouched.
                if (bundledOnly && !store.isBundledWord(entry.word)) {
                    continue
                }
                val extraLength = entry.word.length - token.length
                candidates[entry.word] =
                    Suggestion(entry.word, chipScoreWithPrefixDistance(entry.word, entry.frequency, previousWord, previousPreviousWord, extraLength, bundledOnly))
            }
        }
        // D-688: the endings of a name, offered from its apostrophe on ("ankara'" -> "Ankara'nın", "Ankara'da").
        languageRules.nameEndings(token)?.let { (name, endings) ->
            if (isKnownWord(name) && PartOfSpeech.PROPER_NOUN in store.partsOfSpeech(name) && (!bundledOnly || store.isBundledWord(name))) {
                val base = store.frequencyOf(name).toDouble()
                endings.forEachIndexed { rank, ending ->
                    val word = name + WordExtent.APOSTROPHE + ending
                    candidates.putIfAbsent(word, Suggestion(word, base / (rank + 2)))
                }
            }
        }
        // D-328: escalation - when the literal (and umlaut-unfolded) prefix found nothing at all, also try
        // prefix completions of keyboard-neighbour-substituted prefixes, so a typo early in a long word
        // ("vetmut..." -> "vermut...") still surfaces the intended completion mid-word rather than only once
        // the whole token is typed and the full-token edit-distance search (fuzzyNeighbours below) finally
        // comes within budget. Gated like D-116/D-117 on candidates being empty (the literal prefix already
        // had its chance) and on a longer minimum length (a neighbour substitution on a short token would
        // match far too much); capped like D-144's own unfold combinatorics so a long token cannot blow up
        // the number of indexed prefix scans. Each variant is fed through the same diacriticFolding.unfoldCandidates +
        // unigramsByPrefix loop as the literal token, so a typo plus a missing umlaut ("twtsach..." ->
        // "tatsächlich") is resolved in one pass. Suggestion-only by construction - it populates the same
        // candidates map, so S-02 (never the exact input) and A-04 (blacklist) apply unchanged.
        if (includeExpensiveFallbacks && candidates.isEmpty() && token.length >= MIN_NEIGHBOUR_PREFIX_LENGTH) {
            for (prefixVariant in neighbourPrefixVariants(token)) {
                if (isCancelled()) {
                    break
                }
                for (unfolded in diacriticFolding.unfoldCandidates(prefixVariant)) {
                    if (isCancelled()) {
                        break
                    }
                    for (entry in store.unigramsByPrefix(unfolded, maxCandidates)) {
                        if (candidates.containsKey(entry.word) || store.isBlacklisted(entry.word)) {
                            continue // A-04
                        }
                        // D-669: the incognito read gate, as in the literal pass above.
                        if (bundledOnly && !store.isBundledWord(entry.word)) {
                            continue
                        }
                        val extraLength = entry.word.length - token.length
                        candidates[entry.word] =
                            Suggestion(entry.word, chipScoreWithPrefixDistance(entry.word, entry.frequency, previousWord, previousPreviousWord, extraLength, bundledOnly))
                    }
                }
            }
        }
        // D-453: the same escalation shape as D-328 directly above, for the opposite typo class - a
        // consonant German spelling doubles that a fast/careless typist left single ("tipen" -> "tippen",
        // "bite" -> "bitte") rather than a wrong key. Also only once the literal prefix found nothing;
        // MIN_DOUBLING_PREFIX_LENGTH is lower than D-328's own minimum since the shortest real example is
        // only 4 characters and this variant set cannot explode combinatorially the way a neighbour
        // substitution can (see doubledConsonantPrefixVariants's own KDoc).
        if (includeExpensiveFallbacks && candidates.isEmpty() && token.length >= MIN_DOUBLING_PREFIX_LENGTH) {
            for (prefixVariant in doubledConsonantPrefixVariants(token)) {
                if (isCancelled()) {
                    break
                }
                for (unfolded in diacriticFolding.unfoldCandidates(prefixVariant)) {
                    if (isCancelled()) {
                        break
                    }
                    for (entry in store.unigramsByPrefix(unfolded, maxCandidates)) {
                        if (candidates.containsKey(entry.word) || store.isBlacklisted(entry.word)) {
                            continue // A-04
                        }
                        // D-669: the incognito read gate, as in the literal pass above.
                        if (bundledOnly && !store.isBundledWord(entry.word)) {
                            continue
                        }
                        val extraLength = entry.word.length - token.length
                        candidates[entry.word] =
                            Suggestion(entry.word, chipScoreWithPrefixDistance(entry.word, entry.frequency, previousWord, previousPreviousWord, extraLength, bundledOnly))
                    }
                }
            }
        }
        // D-12: also offer close real words - a single edit or an umlaut/ß variant - so a mistype or a
        // valid-but-wrong word still surfaces the intended one ("mut" -> "mit", "grun" -> "grün").
        // D-205: ranked by scoreWithCost, not score - a closer candidate generally outranks a farther,
        // merely more frequent one (see scoreWithCost's own KDoc).
        // D-208: moved behind includeExpensiveFallbacks (like D-116/D-117 below), unlike those NOT also
        // gated on candidates.isEmpty() - D-12's own basic behaviour ("mut" -> "mit") must still surface
        // even when prefix completion also found something for "mut" itself. Its own cost (a bucket scan
        // of up to ~2000 candidates plus a per-candidate edit-distance computation, §125/D-194's banding
        // notwithstanding) grows with the composing token's own length and was running on every keystroke
        // once the token reached MIN_FUZZY_LENGTH - a real, measured, felt slowdown mid-word on longer
        // words, distinct from D-160's own commit-adjacent empty-candidates escalation.
        if (includeExpensiveFallbacks) {
            for ((word, cost) in fuzzyNeighbours(token, isCancelled)) {
                if (candidates.containsKey(word) || store.isBlacklisted(word)) {
                    continue // A-04
                }
                // D-669: the incognito read gate - a learned-only word never reaches the pool here either.
                if (bundledOnly && !store.isBundledWord(word)) {
                    continue
                }
                candidates[word] = Suggestion(word, scoreWithCost(word, store.frequencyOf(word), previousWord, previousPreviousWord, cost, bundledOnly))
            }
        }
        // D-116: an unhyphenated compound whose exact form isn't itself in the dictionary but whose known
        // first part plus a resolvable rest reconstructs it - only attempted once prefix/fuzzy matching
        // found nothing at all, both because that is genuinely when it is needed (a real compound has no
        // single-word neighbour close enough for D-12 to find) and to keep it off the common keystroke path
        // entirely: it can run a handful of extra store lookups (D-138 is the standing reminder that
        // stacking several per-keystroke lookups is a real, previously-felt cost, not a theoretical one).
        // D-160: the empty-candidates gate alone proved insufficient - a long unknown compound satisfies it
        // on *every* keystroke, so exactly the worst-case token ran this (and the wide fuzzy below,
        // including this one's own inner highConfidenceCorrection pass) per keystroke, saturating the main
        // thread (spec §102). Both fallbacks now additionally honour includeExpensiveFallbacks: the hot
        // path passes false and re-runs with true in one deferred pass once the token has been stable.
        if (includeExpensiveFallbacks && candidates.isEmpty()) {
            // D-669: skipped in the incognito mode - the compound's first part is resolved from the
            // merged store view, so its reconstruction could lean on learned-only evidence.
            if (bundledOnly) {
                return candidates
            }
            compoundCandidate(token, previousWord)?.let { word ->
                candidates[word] = Suggestion(word, chipScore(word, store.frequencyOf(word), previousWord, previousPreviousWord, bundledOnly))
            }
        }
        return candidates
    }
    
    /**
     * D-116: recognises [token] as a plausible unhyphenated compound - a known noun (at least a handful of
     * characters) as the first part, followed by an optional Fugenelement and a remainder that is itself
     * known or a high-confidence (cost-1) correction of one, e.g. `beitragsjahreb` -> `Beitrag` + `s` +
     * `jahren` (the whole compound `Beitragsjahren` is too rare to be in the dictionary itself). Deliberately
     * **suggestion-only** - never wired into [autocorrectFor] / [highConfidenceCorrection] - because the
     * split point itself can be genuinely ambiguous between two equally valid readings (the classic German
     * compound-splitting counterexample "Wachstube" as "Wachs"+"tube" vs. "Wach"+"Stube"); offering a wrong
     * guess in the bar is harmless, silently committing one is not.
     * 
     * @param token the lower-cased composing token
     * @param previousWord the preceding word, threaded through to the rest correction's own bigram scoring
     * @return the reconstructed compound in natural German casing (capitalised first part, lower-case
     *         rest), or null when no plausible split exists
     */
    private fun compoundCandidate(token: String, previousWord: String?): String? {
        if (isKnownWord(token)) {
            return null
        }
        val result = languageRules.splitCompound(
            token,
            isKnownNoun = { candidate -> isKnownWord(candidate) && store.partsOfSpeech(candidate).contains(PartOfSpeech.NOUN) },
            resolveRest = { rest -> if (isKnownWord(rest)) rest else highConfidenceCorrection(rest, previousWord) }
        ) ?: return null
        return result.firstPart.replaceFirstChar { it.titlecase() } + result.fugenElement + result.rest
    }
    
    // D-202: reuses compoundCandidate() as-is (confirmed sufficient on its own) rather than a separate
    // recognition pass - context-free (no previousWord) since this only feeds a learning-throttle decision,
    // not a ranked suggestion, so the rest-correction's bigram tie-breaking among otherwise-equal candidates
    // does not matter here.
    override fun looksLikeUnsplitCompound(word: String): Boolean {
        return compoundCandidate(word.lowercase(), null) != null
    }
    
    // D-724: a known word is spelled as meant ("Sikh" is not "sich").
    private fun soundAlikesFor(token: String): SoundAlikeLetters {
        val letters = languageRules.soundAlikeLetters()
        return if (letters.occursIn(token) && !isKnownWord(token)) letters else SoundAlikeLetters.NONE
    }
    
    /**
     * Close real-word neighbours of [token] for the suggestion bar (D-12): candidates within one edit of
     * the token once German umlauts / ß are folded on both sides, so a diacritic-less typing matches its
     * correct form. The token itself is excluded (S-02 handles the verbatim case). Uses the same bounded,
     * indexed candidate set as the autocorrect, so it stays cheap per keystroke.
     * 
     * D-205: returns each candidate's own edit cost alongside it - [suggestionsFor] discounts [score] by it
     * ([scoreWithCost]) instead of ranking purely by frequency, so a candidate genuinely close to the typed
     * token generally outranks a farther one even when the farther one is far more frequent.
     * 
     * D-211: polls [isCancelled] once per candidate - the search runs on a background thread now (D-208),
     * so a superseded call stops partway through the (potentially large, D-209-uncapped) candidate list
     * instead of finishing pointless work; whatever was already gathered is still returned rather than
     * discarded, since a spent cycle can at least contribute what it found, but the caller checks staleness
     * again before ever applying it (see [de.froehlichmedia.adaptkey.AdaptKeyService]'s own KDoc).
     * 
     * @param token the lower-cased composing token
     * @param isCancelled polled once per candidate; true stops the scan early
     * @param soundAlikes the letters whose swap counts like a neighbouring key (D-724)
     * @return the neighbouring known words in canonical case, each paired with its edit cost
     */
    private fun fuzzyNeighbours(
        token: String,
        isCancelled: () -> Boolean,
        soundAlikes: SoundAlikeLetters = soundAlikesFor(token)
    ): List<Pair<String, Int>> {
        if (token.length < MIN_FUZZY_LENGTH) {
            return emptyList()
        }
        val folded = diacriticFolding.fold(token)
        val result = ArrayList<Pair<String, Int>>()
        for (candidate in similarWords(token, soundAlikes)) {
            if (isCancelled()) {
                break
            }
            val lower = candidate.lowercase()
            if (lower == token) {
                continue
            }
            val cost = correctionCost(folded, lower, MAX_CORRECTION_COST, soundAlikes)
            // D-353: a candidate must still clear the chip-offer confidence floor - see this class's own
            // companion KDoc / CorrectionConfidence for why this is the same formula bestCorrection() uses
            // for its own (higher) auto-apply decision, just compared against the lower of the two
            // thresholds - an implausible enough candidate (e.g. D-117's wider fallback deliberately stays
            // outside this, see its own KDoc) should not clutter the suggestion bar either, not just never
            // silently apply.
            if (cost <= MAX_CORRECTION_COST && candidateConfidence(token, candidate, lower, cost) >= aggressiveness.chipOfferThreshold) {
                result.add(candidate to cost)
            }
        }
        return result
    }
    
    /**
     * D-353: [CorrectionConfidence.forUnknownToken] for [candidate] as a replacement for [token], looking
     * up its frequency/noun-tag/prefix-shift signals from [store]. Shared between [fuzzyNeighbours]' own
     * chip-offer filter and [bestCorrection]'s auto-apply decision so both are always answering the exact
     * same question about the exact same candidate, just against different thresholds.
     * 
     * @param token the lower-cased typed token
     * @param candidate the candidate in its canonical (dictionary) case
     * @param candidateLower [candidate], already lower-cased by the caller (avoids a repeat lowercase() call)
     * @param cost the candidate's edit cost from [token]
     * @return the confidence in `[0, 1]`
     */
    private fun candidateConfidence(token: String, candidate: String, candidateLower: String, cost: Int): Double {
        val entry = store.entryOf(candidate)
        val frequency = entry?.frequency ?: 0L
        val nominal = entry?.let { CorrectionConfidence.Nominal.of(it.partsOfSpeech) } ?: CorrectionConfidence.Nominal.NAME
        // D-371: a digit-ending typed token (e.g. a house/model number glued onto a word, "Str12") caps the
        // resulting confidence so it can only ever auto-apply at AGGRESSIVE - see
        // CorrectionConfidence.DIGIT_SUFFIX_CONFIDENCE_CAP's own KDoc for the exact threshold placement.
        val endsInDigit = token.isNotEmpty() && token.last().isDigit()
        // D-609: a cost-1 substitution whose only difference is the very first character, with the two
        // characters being keyboard neighbours (o/p, q/w, ...), is a genuine first-key slip and earns
        // [CorrectionConfidence.FIRST_KEY_NEIGHBOUR_BONUS]. Cost 1 already implies an equal-length single
        // substitution, so a differing first pair of characters pins the substitution to position 0; a
        // mid-word slip ("Virhin" -> "Virgin", position 3) never gets the flag - the position is exactly
        // what separates D-114's protected case from the admitted one.
        val firstKeyNeighbour = cost <= ADJACENT_SUB_COST && token.isNotEmpty() && candidateLower.isNotEmpty() &&
            candidateLower.first() != token.first() &&
            keyboardProximity.adjacent(token.first(), candidateLower.first())
        return CorrectionConfidence.forUnknownToken(
            cost,
            frequency,
            nominal,
            CorrectionConfidence.prefixShiftsAway(token, candidateLower),
            endsInDigit,
            firstKeyNeighbour
        )
    }
    
    /**
     * D-117: [fuzzyNeighbours]'s own wider-budget sibling ([WIDE_CORRECTION_COST] instead of
     * [MAX_CORRECTION_COST]) for a token multiple typos have garbled past the ordinary D-28 budget, e.g.
     * `erkamm` -> `erkannt` (two substitutions plus an insertion). Restricted to a longer minimum length
     * ([MIN_WIDE_FUZZY_LENGTH]) than the ordinary fuzzy search, since a wide edit-cost budget on a short
     * token would match almost anything - and, like [fuzzyNeighbours], still only searches the token's own
     * first-character bucket (its own letter or a keyboard neighbour), so a token whose very *first* letter
     * is also badly garbled is still out of reach; a genuinely open question (see D-117's own spec entry),
     * not attempted here.
     * 
     * D-211: polls [isCancelled] once per candidate - see [fuzzyNeighbours]'s own KDoc for the reasoning.
     * 
     * @param token the lower-cased composing token
     * @param isCancelled polled once per candidate; true stops the scan early
     * @return the neighbouring known words in canonical case, each paired with its edit cost (D-205)
     */
    private fun wideFuzzyNeighbours(token: String, isCancelled: () -> Boolean): List<Pair<String, Int>> {
        if (token.length < MIN_WIDE_FUZZY_LENGTH) {
            return emptyList()
        }
        val soundAlikes = soundAlikesFor(token)
        val folded = diacriticFolding.fold(token)
        val result = ArrayList<Pair<String, Int>>()
        for (candidate in similarWords(token, soundAlikes)) {
            if (isCancelled()) {
                break
            }
            val lower = candidate.lowercase()
            if (lower == token) {
                continue
            }
            val cost = correctionCost(folded, lower, WIDE_CORRECTION_COST, soundAlikes)
            if (cost <= WIDE_CORRECTION_COST) {
                result.add(candidate to cost)
            }
        }
        return result
    }
    
    
    /**
     * The initial letters to search for correction candidates of [token] (D-38): its own first character,
     * its keyboard neighbours (so a first-key typo like `eerden` -> `werden` is reachable) and, since D-435,
     * [diacriticFolding]'s own known diacritic variants of that first character (for German, `a`/`o`/`u` ->
     * `ä`/`ö`/`ü`, so `Uberblick` -> `Überblick`) - a language with no diacritic handling of its own
     * ([NoOpDiacriticFolding]) simply contributes none here.
     * 
     * @param token the lower-cased token
     * @return the set of initial letters to search
     */
    private fun candidateFirstChars(token: String): Set<Char> {
        val first = token.firstOrNull() ?: return emptySet()
        val result = HashSet<Char>()
        result.add(first)
        result.addAll(keyboardProximity.neighboursOf(first))
        result.addAll(diacriticFolding.variantsOf(first))
        return result
    }
    
    /**
     * The words that may be meant by [token]. The store finds them by their first letter; D-698 adds the one word whose first
     * two letters are swapped ("ide" for "die"), which it would miss.
     *
     * D-724: a first letter that [soundAlikes] pairs with another one is also searched as that one ("cabel" for "Kabel"). These
     * are searches of their own, as a store cuts off the rarer words of any initial but the token's own.
     *
     * @param token the lower-cased token
     * @param soundAlikes the letters that sound alike
     *
     * @return the words in their dictionary spelling, not yet checked for their distance
     */
    private fun similarWords(token: String, soundAlikes: SoundAlikeLetters = SoundAlikeLetters.NONE): List<String> {
        var words = store.correctionCandidates(token, candidateFirstChars(token))
        for (partner in token.firstOrNull()?.let(soundAlikes::partnersOf).orEmpty()) {
            words = (words + store.correctionCandidates(partner + token.substring(1), setOf(partner))).distinct()
        }
        if (token.length < 2 || token[0] == token[1]) {
            return words
        }
        val swapped = store.entryOf("${token[1]}${token[0]}${token.substring(2)}")?.word
        return if (swapped == null || swapped in words) words else words + swapped
    }
    
    /**
     * D-328: every single-position keyboard-neighbour substitution of [token] (e.g. "vetmut" -> "vermut"),
     * capped at [MAX_NEIGHBOUR_PREFIX_VARIANTS]. Each variant, once fed back through
     * [diacriticFolding]'s own `unfoldCandidates` and [DictionaryStore.unigramsByPrefix] by the caller, reaches completions
     * whose real spelling the user mistyped at exactly one position - the prefix-completion counterpart of
     * [candidateFirstChars]'s own first-character neighbour broadening, extended to every position. Used only
     * as an escalation when the literal prefix found nothing, so a correctly-typed word never pays for it.
     * 
     * @param token the lower-cased composing token (already length-checked by the caller)
     * @return the distinct single-substitution variants, never including [token] itself
     */
    private fun neighbourPrefixVariants(token: String): List<String> {
        val results = LinkedHashSet<String>()
        for (i in token.indices) {
            for (neighbour in keyboardProximity.neighboursOf(token[i])) {
                if (!neighbour.isLetter()) {
                    continue // Digits are never a plausible word-initial letter.
                }
                if (results.size >= MAX_NEIGHBOUR_PREFIX_VARIANTS) {
                    return results.toList()
                }
                results.add(token.substring(0, i) + neighbour + token.substring(i + 1))
            }
        }
        return results.toList()
    }
    
    /**
     * D-453: every single-position "double this consonant" variant of [token] (e.g. "tipen" -> "tippen",
     * "bite" -> "bitte"), capped at [MAX_DOUBLING_PREFIX_VARIANTS] - the insertion counterpart of
     * [neighbourPrefixVariants]'s own substitution, fed through the identical
     * `diacriticFolding.unfoldCandidates` + [DictionaryStore.unigramsByPrefix] loop by the caller. Only
     * [DOUBLING_ELIGIBLE_CONSONANTS] are tried, and never at a position already doubled (that position is
     * already a length-2 run - doubling it again is never the fix). Used only as an escalation when the
     * literal prefix found nothing, so a correctly-typed word never pays for it.
     * 
     * @param token the lower-cased composing token (already length-checked by the caller)
     * @return the distinct single-consonant-doubled variants, never including [token] itself
     */
    private fun doubledConsonantPrefixVariants(token: String): List<String> {
        val results = LinkedHashSet<String>()
        for (i in token.indices) {
            val c = token[i]
            if (c !in DOUBLING_ELIGIBLE_CONSONANTS) {
                continue
            }
            if ((i > 0 && token[i - 1] == c) || (i + 1 < token.length && token[i + 1] == c)) {
                continue // Already doubled here - doubling it again is never the fix.
            }
            if (results.size >= MAX_DOUBLING_PREFIX_VARIANTS) {
                return results.toList()
            }
            results.add(token.substring(0, i + 1) + c + token.substring(i + 1))
        }
        return results.toList()
    }
    
    
    private fun substitutionCost(typed: Char, meant: Char, soundAlikes: SoundAlikeLetters): Int {
        return when {
            typed == meant -> 0
            keyboardProximity.adjacent(typed, meant) || soundAlikes.soundAlike(typed, meant) -> ADJACENT_SUB_COST
            else -> SUB_COST
        }
    }
    
    /**
     * The proximity-aware weighted edit cost between the folded token and a candidate (D-28 / D-38): a
     * neighbouring-key substitution costs [ADJACENT_SUB_COST], any other substitution or an insert/delete
     * [SUB_COST] / [INDEL_COST]. Used both to gate candidates and to rank the autocorrect by lowest cost.
     * 
     * §125 / D-194: [maxCost] is threaded straight into [EditDistance.weightedDistance]'s own banding -
     * every call site here only ever compares the result against a fixed ceiling anyway (see its own
     * KDoc), so passing that same ceiling in lets the DP stay within a band around it instead of scanning
     * the whole token/candidate pair, which is what actually mattered for the per-keystroke cost on long
     * tokens. Callers must pass their own real ceiling, not a stand-in - a narrower one here than the one
     * actually compared against downstream would wrongly clip candidates that should have qualified.
     * 
     * D-698: two swapped neighbouring letters are one slip and cost [SWAP_COST]. As two substitutions they were out of reach.
     *
     * @param foldedToken the umlaut-folded, lower-cased typed token
     * @param candidateLower the lower-cased candidate word
     * @param maxCost the same cost ceiling the caller will compare the result against
     * @param soundAlikes the letters whose swap counts like a neighbouring key (D-724); none where only real neighbours may count
     * @return the total weighted edit cost, or a value guaranteed to exceed [maxCost] when the true cost does
     */
    private fun correctionCost(
        foldedToken: String,
        candidateLower: String,
        maxCost: Int,
        soundAlikes: SoundAlikeLetters = SoundAlikeLetters.NONE
    ): Int {
        val foldedCandidate = diacriticFolding.fold(candidateLower)
        if (maxCost >= SWAP_COST && EditDistance.isSwap(foldedToken, foldedCandidate)) {
            return SWAP_COST
        }
        return EditDistance.weightedDistance(foldedToken, foldedCandidate, INDEL_COST, maxCost) { x, y -> substitutionCost(x, y, soundAlikes) }
    }
    
    /**
     * D-356: the exact, *unfolded* weighted distance between the literally typed [token] and
     * [candidateLower]'s own real spelling - the same substitution-cost shape [correctionCost] uses
     * (adjacent-key/other), just without any diacritic folding on either side, and with no cost ceiling
     * (real regression case: a candidate's own literal cost against a typo containing an actual umlaut can
     * exceed [correctionCost]'s own tight [MAX_CORRECTION_COST] band, e.g. the reported `"gedrücjz"` ->
     * `"gedruckt"` pairing costs `SUB_COST + 2 * ADJACENT_SUB_COST` here - well above the folded search's own
     * ceiling - so this must never be banded to that same budget or it would collapse to an uninformative
     * "exceeds" sentinel instead of a real, comparable magnitude).
     * 
     * Deliberately whole-string, not a per-character positional check - `ß` folds to a two-character `"ss"`
     * ([suggestion.Umlaut.fold]), so a fixed 1:1 character comparison could never handle it cleanly; a
     * genuine edit distance already resolves an `ß`-vs-`"ss"` difference via its own insert/delete step,
     * with no special case needed here at all.
     * 
     * Used only as [CandidateCost.literalCost], itself only ever a tie-break between candidates that
     * already share the same [correctionCost] - never a gate, and never capable of out-ranking a candidate
     * with a genuinely lower folded cost.
     * 
     * @param token the literally typed token, lower-cased, *not* diacritic-folded
     * @param candidateLower the candidate's own real spelling, lower-cased, *not* diacritic-folded
     * @param soundAlikes the same letters as for [correctionCost], or a neighbouring key would win every tie with them (D-724)
     * @return the exact weighted edit distance between the two literal spellings
     */
    private fun literalDistance(token: String, candidateLower: String, soundAlikes: SoundAlikeLetters): Int {
        if (EditDistance.isSwap(token, candidateLower)) {
            return SWAP_COST
        }
        return EditDistance.weightedDistance(token, candidateLower, INDEL_COST) { x, y -> substitutionCost(x, y, soundAlikes) }
    }
    
    /**
     * The known word [input] becomes by restoring only its German diacritics - a word whose umlaut/ß-folded
     * form equals the folded token but that carries the diacritics the user omitted (D-48: umlauts are
     * first-class characters): `konnen` → `können`, `russ` → `ruß`. Returns null when the token is already a
     * known word (A-01) or no pure-diacritic match exists.
     * 
     * Such a restoration must take precedence over an A-05 split, so a real umlaut word (`konnen`) is
     * corrected to `können`, never cut into fragments (`ko nen`).
     * 
     * D-197: draws candidates from [DictionaryStore.diacriticCandidates], not [DictionaryStore.correctionCandidates]
     * - this is an exact fold-equality test, not a weighted edit-distance search, so it needs the *complete*
     * length/first-character window, not [correctionCandidates]' frequency-truncated one. A rare but
     * correctly-spelled diacritic word was previously crowded out of the bounded candidate set by hundreds of
     * more common same-bucket words before ever reaching the comparison below, e.g. "Gruße" failing to
     * restore to "Grüße" (frequency 18) while falling back to an unrelated fuzzy match instead.
     * 
     * D-204: the fold-equality check itself now accepts either of [diacriticFolding]'s own `foldVariants`
     * variants for the candidate side, not only `fold`'s own "ss" convention - so a token typed via this app's own
     * long-press-alternative convention (e.g. "gruse" for "Grüße", `ß` reached by long-pressing `s`) is
     * recognised as an equally exact match, not left to the edit-cost-budgeted/frequency-floored fuzzy path.
     * 
     * @param input the composing token (any case)
     * @param previousWord the preceding word, for bigram tie-breaking among matches; may be null
     * @return the diacritic-restored known word in canonical case, or null
     */
    override fun diacriticRestoration(input: String, previousWord: String?, bundledOnly: Boolean): String? {
        val token = languageRules.lowercase(input)
        if (token.length < MIN_FUZZY_LENGTH || isKnownWord(token)) {
            return null
        }
        val folded = diacriticFolding.fold(token)
        return store.diacriticCandidates(token, candidateFirstChars(token))
            .asSequence()
            .filter { candidate ->
                val lower = candidate.lowercase()
                lower != token && diacriticFolding.foldVariants(lower).contains(folded) && !store.isBlacklisted(candidate)
            }
            // D-669: the incognito read gate - a restored word must be bundled, never a learned-only entry.
            .filter { !bundledOnly || store.isBundledWord(it) }
            .maxByOrNull { score(it, store.frequencyOf(it), previousWord, null, bundledOnly) }
    }
    
    /**
     * D-246: elevates the existing bigram baseline with the personal trigram table when
     * [previousPreviousWord] is known, via Stupid Backoff (Brants et al. 2007): a candidate with a real
     * trigram match scores by its trigram count (D-429: rescaled and recency-boosted via
     * [LearnedBigramBoost], the same as every other n-gram contribution in this class - previously the one
     * remaining place still scoring by the raw count directly); a candidate reached only through the
     * (bundled + personal) bigram signal scores by its bigram count discounted by [TRIGRAM_BACKOFF_WEIGHT]
     * - a soft preference, not a hard "trigram always wins" rule (mirrors [scoreWithCost]'s own soft
     * edit-cost discount), so an overwhelmingly more frequent bigram-only candidate can still outrank a
     * barely-seen trigram one. A word already scored via its trigram match is never re-added via the
     * bigram pass (the more specific signal always wins for that word, never blended with its own
     * less-specific estimate).
     * 
     * @param previousWord the most recently committed word
     * @param previousPreviousWord the word committed two positions before, or null when unknown - falls
     *        back to the plain bigram ranking, exactly as before D-246
     * @param atSentenceStart the D-654 M2 output suppression: true answers an empty list outright,
     *        before any store query runs - the D-651 legacy cross-sentence rows never surface at a
     *        sentence start (see [SuggestionProvider.nextWordSuggestions]'s own KDoc)
     * @return predicted next words, most likely first; never any at a sentence start
     */
    override fun nextWordSuggestions(
        previousWord: String,
        previousPreviousWord: String?,
        atSentenceStart: Boolean,
        bundledOnly: Boolean
    ): List<Suggestion> {
        if (previousWord.isBlank() || atSentenceStart) {
            return emptyList()
        }
        return cachedContinuations(previousWord, previousPreviousWord, bundledOnly)
    }
    
    /**
     * D-503: the previous word's own n-gram continuations that case-insensitively (and
     * umlaut-insensitively, per the umlaut principle - a typed "gaste" matches a continuation "Gäste")
     * start with the currently typed [token], as pinned suggestions for [suggestionsFor]'s leading
     * slots. The pinned order is exactly [orderedContinuations]'s own order (trigram-first Stupid
     * Backoff, then bigram count), so the bar while typing is precisely the blank-slate prediction
     * list filtered down to prefix matches - "Gäste" offered after "Liebe " keeps the first chip when
     * the user types on ("G"), instead of vanishing behind the frequency-truncated prefix pool that
     * [score]'s bigram bonus alone can never rescue (it only re-weights candidates already in the
     * pool). A-04 is already applied by [orderedContinuations]; S-02 is applied here
     * case-insensitively (a continuation typed out in full is complete, never offered as a chip).
     * 
     * D-503-followup (Variant B, the left-side gate): after a function word of the active language
     * ([LanguageRules.pinnedContinuationStopwords]) there is no pinning at all - an article's or a
     * preposition's continuation distribution is near-flat over the vocabulary, so its top continuations
     * are corpus/usage noise, not the personal signal D-503 exists for, and the learned article
     * continuations accumulate without bound during ordinary use (n-grams never decay). The gate is
     * deliberately about the PREVIOUS word only, so it covers the bundled tables, the learned tables
     * and the Stupid Backoff blend alike without any per-source reasoning. The continuations themselves
     * are untouched: they keep surfacing through the ordinary ranking ([score]'s D-366 bigram bonus
     * still applies) and the blank-slate prediction, only the *pinning* is suppressed - the bar after
     * "der " behaves exactly as it did before D-503.
     * 
     * Deliberately unconditional on [suggestionsFor]'s includeExpensiveFallbacks: the two indexed,
     * row-limited store queries behind [orderedContinuations] are the same ones the blank-slate
     * prediction already runs per commit, and the pinning must hold from the very first keystroke,
     * not only once the deferred pass has run.
     * 
     * @param token the lower-cased composing token
     * @param previousWord the most recently committed word, or null at a fresh start (no continuations)
     * @param previousPreviousWord the word committed two positions before, or null when unknown
     * @return the pinned continuations in n-gram order, most likely first
     */
    private fun pinnedContinuations(
        token: String,
        previousWord: String?,
        previousPreviousWord: String?,
        bundledOnly: Boolean
    ): List<Suggestion> {
        if (previousWord.isNullOrBlank() || token.isEmpty()) {
            return emptyList()
        }
        // D-503-followup: the left-side gate - checked before any store query runs, so a gated context
        // costs nothing beyond the set lookup. The previous word goes through the same lowercase+fold
        // the stopword entries were pre-folded with, so "Der" at a sentence start gates like "der" and
        // "für" matches its folded "fur" entry.
        if (diacriticFolding.fold(previousWord.lowercase()) in foldedPinningStopwords) {
            return emptyList()
        }
        val foldedToken = diacriticFolding.fold(token)
        return cachedContinuations(previousWord, previousPreviousWord, bundledOnly)
            .filter { continuation ->
                val lower = continuation.word.lowercase()
                lower != token && // S-02, case-insensitively
                    diacriticFolding.fold(lower).startsWith(foldedToken)
            }
            .map { it.copy(pinned = true) }
    }
    
    /**
     * D-503-followup: [LanguageRules.pinnedContinuationStopwords]'s entries pre-folded through this
     * provider's own [diacriticFolding] - the identical fold the typed token and the previous word go
     * through - so the gate in [pinnedContinuations] is one set membership check on the folded previous
     * word. Computed lazily once: [languageRules] and [diacriticFolding] are constructor-fixed per
     * provider instance, so the set can never go stale. Empty for every language that curates no list,
     * in which case the gate can never fire - exactly the pre-followup behaviour.
     */
    private val foldedPinningStopwords: Set<String> by lazy {
        languageRules.pinnedContinuationStopwords().mapTo(HashSet()) { diacriticFolding.fold(it.lowercase()) }
    }
    
    /**
     * One cached [orderedContinuations] result. It depends only on the store and on "now" (the n-gram
     * recency boost), so it stays valid while the store's write generation is unchanged and "now" lies
     * in [validFrom]..[validTo], the range over which every recency flag it used keeps its value.
     */
    private class ContinuationMemo(
        val previousWord: String,
        val previousPreviousWord: String?,
        val bundledOnly: Boolean,
        val generation: Long,
        val validFrom: Long,
        val validTo: Long,
        val continuations: List<Suggestion>
    )
    
    // Most recent first; guarded by itself (the main thread and the background suggestion executors
    // both read continuations).
    private val continuationMemos = ArrayDeque<ContinuationMemo>()
    
    /**
     * [orderedContinuations], cached per (previous word, word before that): the pinned continuations
     * are needed on every keystroke of a token and the next-word bar right after the commit, all for the
     * same context. Uncached when the store does not track its writes.
     */
    private fun cachedContinuations(previousWord: String, previousPreviousWord: String?, bundledOnly: Boolean): List<Suggestion> {
        val generation = store.writeGeneration()
        val at = now()
        if (generation == DictionaryStore.UNTRACKED_GENERATION) {
            return orderedContinuations(previousWord, previousPreviousWord, at, null, bundledOnly)
        }
        synchronized(continuationMemos) {
            continuationMemos.firstOrNull {
                it.previousWord == previousWord && it.previousPreviousWord == previousPreviousWord &&
                    it.bundledOnly == bundledOnly &&
                    it.generation == generation && at >= it.validFrom && at <= it.validTo
            }?.let { return it.continuations }
        }
        val range = RecencyRange()
        val result = orderedContinuations(previousWord, previousPreviousWord, at, range, bundledOnly)
        synchronized(continuationMemos) {
            continuationMemos.removeAll { it.previousWord == previousWord && it.previousPreviousWord == previousPreviousWord && it.bundledOnly == bundledOnly }
            continuationMemos.addFirst(ContinuationMemo(previousWord, previousPreviousWord, bundledOnly, generation, range.from, range.to, result))
            while (continuationMemos.size > CONTINUATION_MEMO_SIZE) {
                continuationMemos.removeLast()
            }
        }
        return result
    }
    
    /** Intersection of the [LearnedBigramBoost.stableRange]s of every boost one computation used. */
    private class RecencyRange {
        var from = Long.MIN_VALUE
        var to = Long.MAX_VALUE
        
        fun boost(count: Long, lastTouched: Long, now: Long): Double {
            val stable = LearnedBigramBoost.stableRange(count, lastTouched, now)
            from = maxOf(from, stable.first)
            to = minOf(to, stable.last)
            return LearnedBigramBoost.boost(count, lastTouched, now)
        }
    }
    
    /**
     * D-503: [nextWordSuggestions]'s continuation computation, factored out so [pinnedContinuations]
     * reuses the identical ordering (and the two can never drift apart): a candidate with a real
     * personal trigram match scores by its own (rescaled, recency-boosted) trigram count, every other
     * candidate by its rescaled bigram signal - discounted by [TRIGRAM_BACKOFF_WEIGHT] when two-word
     * context was available but did not itself match - exactly D-246's Stupid Backoff blend, with
     * D-365/D-429's LearnedBigramBoost rescaling. A-04 (blacklist) is filtered for both passes.
     * 
     * @param previousWord the most recently committed word (non-blank)
     * @param previousPreviousWord the word committed two positions before, or null when unknown
     * @param at "now" for every recency boost of this computation
     * @param range collects the clock range the result stays valid for, or null when not cached
     * @return the predicted next words, most likely first, capped to [maxCandidates]
     */
    private fun orderedContinuations(
        previousWord: String,
        previousPreviousWord: String?,
        at: Long,
        range: RecencyRange?,
        bundledOnly: Boolean
    ): List<Suggestion> {
        val hasTrigramContext = !previousPreviousWord.isNullOrBlank()
        val scores = LinkedHashMap<String, Double>()
        if (hasTrigramContext && !bundledOnly) {
            // D-669: the trigram table is personal-only by construction (no bundled seed), so the whole
            // pass is skipped under the incognito read gate rather than filtered.
            store.nextWordsTrigram(previousPreviousWord!!, previousWord, maxCandidates)
                .asSequence()
                .filter { !store.isBlacklisted(it) }
                .forEach { word ->
                    val trigram = store.trigramWithTimestamp(previousPreviousWord, previousWord, word)
                    val count = trigram?.count ?: 0L
                    val lastTouched = trigram?.lastTouched ?: 0L
                    scores[word] = range?.boost(count, lastTouched, at) ?: LearnedBigramBoost.boost(count, lastTouched, at)
                }
        }
        // The store already returns the successors ordered by bigram count; drop blacklisted words (A-04).
        // A candidate already scored via its trigram match keeps that score; every other candidate carries
        // its bigram count as the score - discounted by TRIGRAM_BACKOFF_WEIGHT only when two-word context
        // was actually available (a genuine backoff from a higher order that just didn't match this word),
        // never when previousPreviousWord is unknown - that case is plain bigram ranking, exactly as before
        // D-246, not a backoff from anything.
        // D-669: under the incognito read gate only bundled-surface continuations survive (a learned-only
        // continuation word is dropped), and rankingBigramFrequency contributes the bundled share alone.
        store.nextWords(previousWord, maxCandidates)
            .asSequence()
            .filter { !store.isBlacklisted(it) && it !in scores }
            .filter { !bundledOnly || store.isBundledWord(it) }
            .forEach { word ->
                // D-365: the learned share is rescaled via LearnedBigramBoost - see rankingBigramFrequency's
                // own KDoc - instead of counted as a flat +1-per-use raw count that a bundled bigram
                // co-occurring for some other candidate could otherwise swamp outright.
                val bigramScore = rankingBigramFrequency(previousWord, word, at, range, bundledOnly)
                // D-669: the backoff discount only applies when the trigram pass actually ran - in the
                // incognito mode there is no higher-order signal it could back off from.
                scores[word] = if (hasTrigramContext && !bundledOnly) bigramScore * TRIGRAM_BACKOFF_WEIGHT else bigramScore
            }
        // D-603: dedup fold-variant duplicates to one slot before the window cut. The learned overlay and
        // the bundled rows are the same candidate at different surfaces (a learned "Der" over the bundled
        // "der" row, "Gäste"/"Gaste", trigram path vs. bigram path) - before this fix each surface burned
        // its own window slot, and on a real device with months of history that floods the window with
        // die/Der + in/In + das/Das-style pairs while the genuinely next-ranked bundled candidate (e.g.
        // geht's after "wie") falls out (History §593's device reading, the user's own call to soften the
        // both-surfaces rule here: once an n-gram exists for one surface, only that surface is offered).
        // The higher-scoring surface wins the slot and keeps its word as the display/commit form; the
        // freed slots go to the next ranked candidates. Chip typing keeps its own surface rules (S-02/
        // D-196 untouched) - this dedup is the next-word window only.
        val deduped = LinkedHashMap<String, Pair<String, Double>>()
        for ((word, value) in scores) {
            val folded = diacriticFolding.fold(word.lowercase())
            val current = deduped[folded]
            if (current == null || current.second < value) {
                deduped[folded] = word to value
            }
        }
        return deduped.values
            .sortedByDescending { it.second }
            .take(maxCandidates)
            .map { (word, value) ->
                // D-603 close-out (user finding 2026-11-29): the window surfaces resolve through
                // canonicalWordFor, whose learned-overlay casing (D-264: the casing actually typed -
                // "Der"/"In"/"Das" at sentence starts) made bundled article rows read capitalised in
                // the next-word bar. The bundled dictionary's own stored spelling is the neutral form
                // here; §6 capitalises at the commit when the context says so (D-196: show = commit).
                // A learned word without a bundled reading (the D-264 all-caps acronym case) keeps its
                // typed surface - bundledCasingOf returns null for it.
                // D-617 (user finding 2026-12-03, the §597 rule's own cost): the bundled spelling is
                // the neutral form only where the BUNDLED corpus actually owns the continuation. When
                // no bundled bigram carries prev->word (bundledBigramFrequency == 0 - "Marvin" has no
                // bundled successor rows at all), the continuation is carried by the personal tables
                // alone, and the learned entry's casing is then the deliberately typed D-439 surface
                // ("Fröhlich", the surname against the bundled adjective) - resolving it to the
                // bundled adjective's lowercase erased the user's own name. Corpus-owned rows (the
                // bundled wie->der/das/in rows) keep §597's bundled casing unchanged, and the fold
                // dedup above is unaffected (one slot per candidate either way). The extra store
                // lookup fires only for a surfaced candidate whose learned casing differs from the
                // bundled one - an indexed (prevkey, wkey) read on at most the window's candidates.
                // D-629: the learned casing lookup is now UNCONDITIONAL. The D-617 shape gated it on a
                // bundled entry existing, so a continuation whose wkey the bundled dictionary does not
                // know at all never even asked the learned overlay: de carries neither an msci bigram nor
                // "world" (one store per language - DictionaryLoader's adaptkey_dictionary_<code>.db - so
                // the nl corpus's msci->world row never reaches it), the candidate arrives through the
                // learned bigram alone, and the old bundledSurface == null -> word branch surfaced the raw
                // lowercase wkey over the deliberately learned "World". With no bundled entry there is no
                // corpus rival, so the learned surface is the only casing evidence there is - personal-only
                // evidence in exactly D-617's own sense, one branch earlier.
                val surface = Suggestion(resolveContinuationSurface(previousWord, word, bundledOnly), value)
                if (bundledOnly) surface else spelledAsLearned(surface, previousWord, previousPreviousWord)
            }
    }
    
    /**
     * D-617/D-629 surface resolution, factored out of [orderedContinuations]' own tail so the window
     * and the D-641 M1 tier-3 next-word candidates share the one answer and can never drift apart
     * (the D-503 "the two can never drift apart" principle, one precedent later): the bundled
     * spelling is the neutral form only where the bundled corpus owns the continuation; a learned
     * entry's deliberately typed surface wins where the personal tables carry it alone (D-617), and
     * with no bundled entry at all the learned surface is the only casing evidence there is (D-629).
     * D-722: with neither, another language's spelling counts ("Trade" -> "Republic"); a foreign word typed
     * in its own spelling is never learned (D-494), so there is no learned surface to find.
     * D-723: all this only holds as long as the n-gram has no spelling of its own, see [spelledAsLearned].
     * Serves the next-word window directly and the M1 model candidates through
     * [resolveSurfaceForNextWord]'s override.
     *
     * @param previousWord the most recently committed word (the bundled-bigram evidence)
     * @param word the raw candidate (its lowercase form is the lookup key)
     * @param bundledOnly D-669: resolve to the bundled spelling only - the incognito read gate, so a
     *        personal casing override ("ETF" over "etf", the D-264 all-caps surface) never surfaces in
     *        a flagged field; a word with no bundled entry keeps its raw form.
     * @return the resolved surface
     */
    private fun resolveContinuationSurface(previousWord: String, word: String, bundledOnly: Boolean): String {
        if (bundledOnly) {
            return store.bundledCasingOf(word.lowercase()) ?: word
        }
        val wkey = word.lowercase()
        val bundledSurface = store.bundledCasingOf(wkey)
        val learnedSurface = store.learnedCasingOf(wkey)
        return when {
            bundledSurface == null && learnedSurface != null -> learnedSurface
            bundledSurface == null -> foreignCasing(wkey) ?: word
            learnedSurface == null || learnedSurface == bundledSurface -> bundledSurface
            store.bundledBigramFrequency(previousWord, wkey) > 0L -> bundledSurface
            else -> learnedSurface
        }
    }
    
    override fun resolveSurfaceForNextWord(previousWord: String, word: String, bundledOnly: Boolean): String {
        return resolveContinuationSurface(previousWord, word, bundledOnly)
    }
    
    override fun isKnownWord(word: String): Boolean {
        val key = languageRules.lowercase(word)
        return store.isKnownWord(key) && !store.isBlacklisted(key) // A-04
    }
    
    /**
     * D-587: the veto's frequency half - the same store entry view [isKnownWord] consults (bundled
     * + learned merged, case-folded), deliberately NOT the blacklist-filtered verdict, so the
     * D-106 stage-2 veto in [de.froehlichmedia.adaptkey.AdaptKeyService.knownInOtherLanguage] sees
     * the word's genuine standing in this language: a blacklisted word is not a correction target
     * here, but it is still a word of this language, and its real frequency is what the
     * VETO_FOREIGN_FREQUENCY bar is calibrated against (see CorrectionConfidence's own KDoc for
     * the D-164 sue/due reasoning).
     */
    override fun frequencyOf(word: String): Long {
        return store.frequencyOf(languageRules.lowercase(word))
    }
    
    override fun autocorrectFor(input: String, previousWord: String?, bundledOnly: Boolean): String? {
        return bestCorrection(input, previousWord, MAX_CORRECTION_COST, bundledOnly = bundledOnly)?.candidate
    }
    
    /**
     * D-207: answers [autocorrectFor] and [highConfidenceCorrection] together from the single, wider
     * ([MAX_CORRECTION_COST]) search - a cost-1 candidate always wins that search's own cost-first ranking
     * whenever one exists (see [bestCorrection]'s own KDoc), so it is exactly the candidate
     * [highConfidenceCorrection]'s tighter budget would separately have found; re-running that narrower
     * search again on the same token would only ever rediscover the same winner. Replaces the two
     * independent `store.correctionCandidates()` searches [de.froehlichmedia.adaptkey.AdaptKeyService]'s
     * `finalizeAndCommit()` previously ran on every commit for this reason alone.
     */
    override fun bestCorrectionFor(
        input: String,
        previousWord: String?,
        bundledOnly: Boolean,
        isCancelled: () -> Boolean
    ): Correction? {
        val best = bestCorrection(input, previousWord, MAX_CORRECTION_COST, isCancelled, bundledOnly) ?: return null
        return Correction(best.candidate, best.cost <= ADJACENT_SUB_COST, best.alternatives)
    }
    
    /**
     * The autocorrection for [input], restricted to a low edit cost - a single neighbouring-key
     * substitution or better (D-67). Used to veto an A-05 split so a split never beats a much safer
     * whole-word correction, e.g. `kleiben` -> `kleinen` (a single adjacent `b`/`n` slip) must win over
     * `klei` + `en`.
     * 
     * @param input the current composing token
     * @param previousWord the most recently committed word for n-gram context, or null at a fresh start
     * @return the high-confidence autocorrect replacement, or null when none qualifies
     */
    override fun highConfidenceCorrection(input: String, previousWord: String?, bundledOnly: Boolean): String? {
        return bestCorrection(input, previousWord, ADJACENT_SUB_COST, bundledOnly = bundledOnly)?.candidate
    }
    
    /**
     * Shared candidate search behind [autocorrectFor] and [highConfidenceCorrection] (D-38 / D-67): only a
     * bounded candidate set is scanned (not the whole lexicon). The cheap pure distance test runs before
     * the per-candidate blacklist query, so the DB is touched only for real matches. D-12 / D-28: umlauts /
     * ß are folded and neighbouring-key typos are cheap, so "grun"→"grün" and "komplezz"→"komplett". D-38:
     * also search neighbour / umlaut first-char buckets, and rank by the lowest edit cost first (frequency
     * only breaks ties), so "dasy" corrects to "dass" (one adjacent edit) rather than the more frequent
     * "das" (a deletion).
     * 
     * D-207: returns the winning candidate's own edit cost alongside it (not just the word) - lets
     * [bestCorrectionFor] answer the high-confidence question from this one search's own result, instead
     * of running a second, narrower search over the same candidates purely to re-derive it.
     * 
     * D-356: candidates tied on [correctionCost] (folded on both sides, so an umlaut/ß difference costs
     * nothing there) are now additionally ranked by [literalDistance] - the *unfolded* distance to what was
     * actually typed - before frequency ever gets a vote. Real reported case: typing `"gedrücjz"` (a genuine
     * `ü`, not a lazy `u`) ties `"gedrückt"` and `"gedruckt"` at the same folded cost, and `"gedruckt"`
     * (unrelated to the umlaut at all - "printed" vs. "pressed") then won purely on being the more frequent
     * word in the corpus - discarding the fact that the user had gone to the trouble of actually typing a
     * real `ü`, not a plain `u`, which is itself real evidence of intent. [literalDistance] only ever
     * *reorders ties* - it can never change which candidates qualify or beat a candidate with a genuinely
     * lower folded cost, so it cannot reopen any of [CorrectionConfidence]'s own calibrated regression cases
     * (see [AutocorrectAggressiveness]), which never tie in the first place.
     * 
     * @param input the current composing token
     * @param previousWord the most recently committed word for n-gram context, or null at a fresh start
     * @param maxCost the inclusive edit-cost ceiling a candidate must stay within
     * @param isCancelled polled per candidate; once true the scan stops and null is returned
     * @return the best-ranked candidate within [maxCost] and its own cost, or null when none qualifies
     */
    private fun bestCorrection(
        input: String,
        previousWord: String?,
        maxCost: Int,
        isCancelled: () -> Boolean = { false },
        bundledOnly: Boolean = false
    ): CandidateCost? {
        val token = languageRules.lowercase(input)
        if (token.length < MIN_AUTOCORRECT_LENGTH) {
            return null
        }
        // D-404-followup: a word typed entirely in capitals ("ETF", "AVD") is never autocorrected away,
        // known or not, and regardless of how confident/frequent a candidate looks - typing in capitals is
        // itself the user's own explicit, deliberate signal that this is an acronym, not a typo. Checked
        // against [input] (the original typed casing), not [token] (already folded to lower-case above),
        // and ahead of every other branch below, including the isKnownWord/shouldOverrideKnownWord one -
        // this is an absolute veto, not merely a higher bar the way D-403's own learnedCasingOf exemption
        // is (that one only protects a word already learned; an acronym must never be corrected away even
        // on its very first, not-yet-learned typing - see AdaptKeyService.learnThresholdFor's own identical
        // Acronym.isAcronym check for the matching "promotes at the ordinary threshold" half of this).
        if (Acronym.isAcronym(input)) {
            return null
        }
        val folded = diacriticFolding.fold(token)
        // A-01 below only lets a known token be replaced by a candidate within ADJACENT_SUB_COST, and the
        // scan's winner is the lowest-cost candidate, so a known token never needs the wider budget.
        val tokenIsKnown = isKnownWord(token)
        val scanCost = if (tokenIsKnown) minOf(maxCost, ADJACENT_SUB_COST) else maxCost
        val soundAlikes = if (tokenIsKnown) SoundAlikeLetters.NONE else languageRules.soundAlikeLetters()
        val ranked = similarWords(token, soundAlikes)
            .asSequence()
            .takeWhile { !isCancelled() }
            .filter { it.lowercase() != token }
            // D-669: the incognito read gate - a silent rewrite in a flagged field never targets a
            // learned-only word. The per-candidate bundled check is an indexed read and only pays on
            // flagged fields (rare); the ordinary field's scan is untouched.
            .filter { !bundledOnly || store.isBundledWord(it) }
            .mapNotNull { candidate ->
                val cost = correctionCost(folded, candidate.lowercase(), scanCost, soundAlikes)
                // D-220: the cost check runs before frequencyOf() is ever called, not after - the token's
                // own first-character bucket is uncapped (D-209), so a common initial letter (e.g. H/G) can
                // hold hundreds of candidates most of which the cheap, pure-CPU cost check alone already
                // rejects; querying every one of them for its frequency regardless (the previous order) was
                // measured (via D-217's handleKey timing) as the actual dominant cost of every commit -
                // finalizeAndCommit()'s own new D-220 timing log showed bestCorrectionMs at 200-400ms for an
                // already-correct, common-initial-letter word (isKnownWord() alone does not short-circuit
                // this search - see the A-01 override check below - so the search always ran regardless).
                // The blacklist is a pure filter, so it runs after the cheap cost check (A-04).
                if (cost > scanCost || store.isBlacklisted(candidate)) {
                    return@mapNotNull null
                }
                // Both stores answer frequencyOf() as entryOf()?.frequency ?: 0.
                val frequency = store.entryOf(candidate)?.frequency ?: 0L
                // D-356: only ever consulted as a tie-break (see compareBy below) - computed here, once per
                // already cost-filtered candidate, rather than inside the comparator itself, which would
                // otherwise re-run this DP on every pairwise comparison minWithOrNull makes.
                val literalCost = literalDistance(token, candidate.lowercase(), soundAlikes)
                CandidateCost(candidate, cost, literalCost, score(candidate, frequency, previousWord))
            }
            .sortedWith(compareBy({ it.cost }, { it.literalCost }, { -it.score }))
            .toList()
        val best = ranked.firstOrNull() ?: return null
        if (isCancelled()) {
            return null
        }
        // A-01: a valid word is never overwritten - except (§44/D-113) when the candidate is both a
        // single adjacent-key-level edit away (cost <= ADJACENT_SUB_COST, not the full two-edit
        // autocorrect budget) AND dramatically more frequent (shouldOverrideKnownWord()). D-113:
        // restricting the override to the strict single-adjacent-edit tier is what keeps it to genuine
        // cheap-typo cases ("due"->"die", "ddr"->"der", both cost 1) without also firing on two real,
        // unrelated words that merely happen to sit within the wider two-edit autocorrect budget
        // ("spreche" is a cost-2 edit from "Sprache" - e/a are not adjacent keys - so a common verb form
        // was losing to a far more frequent, but entirely different, noun).
        if (tokenIsKnown) {
            if (!(best.cost <= ADJACENT_SUB_COST && shouldOverrideKnownWord(token, best.candidate))) {
                return null
            }
        } else if (languageRules.isPlausibleVerbInflection(token, ::isKnownWord)) {
            // D-115 / D-125: an unknown but regular ("weak") verb inflection of a known infinitive
            // ("beurteilst" of "beurteilen") is protected outright, with no ratio-override - unlike a
            // literal known word, it has no recorded frequency of its own to compare against a candidate's,
            // so §44's ratio check would always trivially fire (0 * ratio <= anything) if applied here.
            return null
        } else if (languageRules.isPlausibleAdjectiveComparative(token, ::isPlausiblePositiveStem)) {
            // D-252: the adjective counterpart of the verb-inflection protection above, same reasoning -
            // "zuversichtlicher" (unknown, no dictionary entry of its own) must not lose to some other,
            // cost-1-adjacent, more-frequent candidate the way "beurteilst" would without the verb check.
            return null
        } else if (candidateConfidence(token, best.candidate, best.candidate.lowercase(), best.cost) < aggressiveness.autoApplyThreshold) {
            // D-353: replaces D-114/D-227's own per-candidate frequency-floor rejection (previously applied
            // during the scan above, to every candidate) with a single confidence check on the winner - see
            // CorrectionConfidence/AutocorrectAggressiveness for the graduated measure and its calibration.
            return null
        } else if (isUsualForm(token)) {
            // D-688: a real inflected form the word list does not contain ("verziehst") is no typo.
            return null
        } else if (languageRules.isNameWithEnding(token)) {
            // D-688: "Ankara'da" follows from the name; the apostrophe is typed on purpose.
            return null
        }
        if (tokenIsKnown) {
            return best
        }
        val alternatives = ranked.takeWhile { it.cost == best.cost && it.literalCost == best.literalCost }.distinctBy { it.candidate.lowercase() }.drop(1)
            .filter { candidateConfidence(token, it.candidate, it.candidate.lowercase(), it.cost) >= aggressiveness.autoApplyThreshold }
        return best.copy(alternatives = alternatives.take(MAX_ALTERNATIVES).map { it.candidate })
    }
    
    /**
     * D-252: whether [stem] is a plausible positive (base) adjective for [AdjectiveInflection] - known
     * *and* not a noun, since German nouns take no comparative/superlative degree at all. Without the noun
     * exclusion, a bare known-word check would treat "docker" as a plausible comparative of "dock"
     * (`NOUN`), the same over-triggering [TokenRepair.isAlreadyRecognised] already had to guard against.
     * 
     * @param stem the candidate reconstructed positive adjective (already lower-cased)
     * @return true when [stem] is known and not tagged [PartOfSpeech.NOUN]/[PartOfSpeech.PROPER_NOUN]
     */
    private fun isPlausiblePositiveStem(stem: String): Boolean {
        val entry = store.entryOf(stem) ?: return false
        return !(entry.partsOfSpeech.contains(PartOfSpeech.NOUN) || entry.partsOfSpeech.contains(PartOfSpeech.PROPER_NOUN))
    }
    
    /**
     * §44 / D-244 / D-353: a candidate overrides A-01 when [CorrectionConfidence.forKnownWordOverride]'s
     * frequency-ratio score clears [AutocorrectAggressiveness.autoApplyThreshold] - deliberately extreme by
     * construction (see that object's own KDoc for the log-scaled ratio calibration), so an ordinary pair
     * of genuinely different, comparably common words never gets remotely close to it and A-01 keeps
     * protecting every normal known word exactly as before. Without this, a stray adjacent-key slip that
     * happens to also spell a real (but rare) word is permanently protected from correction: "due" (a rare
     * loanword, frequency 24 in the bundled corpus) blocked any correction to "die" (frequency ~890000)
     * outright, simply for existing in the dictionary at all - regardless of how implausible it is that
     * "due" was actually intended over "die".
     * 
     * D-244 / D-353: originally a flat 100x bar, replaced by [CorrectionConfidence]'s log-scaled ratio
     * curve after a real regression - "Ohren" (ears, frequency 170, an entirely ordinary, unambiguous
     * German word) was silently overridden to "Ihren" (frequency 11,907 - `o`/`i` are QWERTZ-adjacent)
     * purely because 170*50 <= 11,907 under the original, even looser 50x bar. Confirmed against the real
     * corpus, not guessed: 70x (`Ohren`/`Ihren`) is not remotely close to the 37,000x+ ratios the real
     * blacklisted-confusable cases (`due`/`die`, `ddr`/`der`, ~228x) actually sit at. D-353 additionally
     * guarantees this floor holds at *every* [AutocorrectAggressiveness] level, not only the default one -
     * see that enum's own KDoc for the exact calibration.
     * 
     * D-403: never overrides a word the user has personally taught the keyboard - checked via
     * [DictionaryStore.learnedCasingOf], true for both a fully self-taught word and a deliberately
     * different-cased override of an otherwise-bundled entry (D-264) alike, before the ratio is even
     * computed. This ratio was calibrated against *bundled* corpus rarity (a genuinely rare but real
     * dictionary word); a learned word's own frequency is a fundamentally different kind of number by
     * construction - [DictionaryStore.learn] sets it to exactly the word's own reinforcement count,
     * starting at 1 - so without this exemption, almost any freshly-promoted word (an acronym like
     * "kWp"/"AVD", an abbreviation, anything) stayed permanently defenceless against this override for any
     * ordinary, moderately common cost-1-adjacent word, no matter how many times it had already been
     * deliberately taught.
     * 
     * D-404 Tier 2: never overrides a word with a candidate from the *same* D-412 word family (checked via
     * [sameWordFamily], before the ratio is computed) - e.g. a typed "Kugel" must never be silently swapped
     * for the far more frequent plural sibling "Kugeln". The ratio rule exists for coincidental dictionary
     * noise (a rare, unrelated entry that happens to collide, `due`/`ddr`); a same-family candidate is by
     * definition a genuine, currently-in-use word of the same family the user may simply have chosen
     * deliberately, so hierarchy rule 1 (§6: explicit input always wins) applies unconditionally, with no
     * ratio to weigh at all. Missing lemma data on either side (a word/language the D-412 linking passes
     * never reached) yields no family match, leaving the ratio check as the only signal, exactly as before.
     */
    override fun shouldOverrideKnownWord(word: String, candidate: String): Boolean {
        if (store.learnedCasingOf(word) != null) {
            return false
        }
        val wordLower = word.lowercase()
        val candidateLower = candidate.lowercase()
        if (sameWordFamily(wordLower, candidateLower)) {
            return false
        }
        val confidence = CorrectionConfidence.forKnownWordOverride(
            ADJACENT_SUB_COST,
            store.frequencyOf(wordLower),
            store.frequencyOf(candidateLower),
            CorrectionConfidence.prefixShiftsAway(wordLower, candidateLower)
        )
        // D-688: the form layer also knows families the single lemma link cannot express ("sprächen"/"Sprachen"). Asked
        // last, because it is the most expensive question and most words never get here.
        return confidence >= aggressiveness.autoApplyThreshold && !store.shareLexeme(wordLower, candidateLower)
    }
    
    override fun foreignNearMisses(input: String, bundledOnly: Boolean): List<ForeignNearMiss.Target> {
        val token = languageRules.lowercase(input)
        // Real forms count, but not merely plausible ones as in bestCorrection(): "bite" would pass for a form of "bien".
        if (!languageRules.correctsForeignNearMisses() || token.length < MIN_AUTOCORRECT_LENGTH || Acronym.isAcronym(input) || isKnownWord(token) || isUsualForm(token)) {
            return emptyList()
        }
        val folded = diacriticFolding.fold(token)
        val doubled = doubledConsonantPrefixVariants(folded).toSet()
        return similarWords(token).distinct().mapNotNull { candidate ->
            val lower = candidate.lowercase()
            val kind = when {
                diacriticFolding.fold(lower) in doubled -> ForeignNearMiss.Kind.DOUBLE_CONSONANT
                correctionCost(folded, lower, ADJACENT_SUB_COST) == ADJACENT_SUB_COST -> ForeignNearMiss.Kind.ADJACENT_KEY
                else -> return@mapNotNull null
            }
            val frequency = store.entryOf(candidate)?.frequency ?: 0L
            if (frequency < ForeignNearMiss.MIN_TARGET_FREQUENCY || store.isBlacklisted(candidate) || (bundledOnly && !store.isBundledWord(candidate))) {
                return@mapNotNull null
            }
            // A missing double consonant is trusted like a neighbouring key.
            val confidence = candidateConfidence(token, candidate, lower, ADJACENT_SUB_COST)
            ForeignNearMiss.Target(candidate, frequency, kind, confidence >= aggressiveness.autoApplyThreshold)
        }
    }
    
    override fun neighbouringKeyWords(input: String, bundledOnly: Boolean, isCancelled: () -> Boolean): List<Suggestion> {
        return fuzzyNeighbours(languageRules.lowercase(input), isCancelled, SoundAlikeLetters.NONE)
            .filter { (word, cost) -> cost <= ADJACENT_SUB_COST && !store.isBlacklisted(word) && (!bundledOnly || store.isBundledWord(word)) }
            .map { (word, cost) -> Suggestion(word, scoreWithCost(word, store.frequencyOf(word), null, null, cost, bundledOnly)) }
            .sortedByDescending { it.score }
    }
    
    // Like a known word (A-01), a blacklisted form has no protection.
    override fun isUsualForm(word: String): Boolean = languageRules.lowercase(word).let { !store.isBlacklisted(it) && store.isUsualForm(it) }
    
    /**
     * D-404 Tier 2: whether [wordLower] and [candidateLower] resolve to the same D-412 word family - either
     * one is the other's [WordEntry.lemma] base form, or both share a common base (e.g. "lief"/"läuft", both
     * linked to "laufen"). Reuses [DictionaryStore.entryOf] rather than a dedicated lemma lookup, since a
     * bundled+learned merged entry is exactly what a family check should compare against (D-404's own
     * learned-word lemma links, D-323/D-324, count too). Family-key resolution mirrors
     * [LearnedWordExpirySweep]'s own `entry.lemma ?: entry.word` grouping, lower-cased on both sides since
     * [WordEntry.lemma] is stored in the base entry's own canonical case, not [wordLower]'s lower-case key.
     * 
     * @param wordLower the known typed word, already lower-cased
     * @param candidateLower the correction candidate, already lower-cased
     * @return true when both resolve to the same family key; false when either is unknown or unlinked
     */
    private fun sameWordFamily(wordLower: String, candidateLower: String): Boolean {
        val wordFamily = store.entryOf(wordLower)?.let { (it.lemma ?: it.word).lowercase() } ?: return false
        val candidateFamily = store.entryOf(candidateLower)?.let { (it.lemma ?: it.word).lowercase() } ?: return false
        return wordFamily == candidateFamily
    }
    
    /**
     * D-558: [SuggestionProvider.competingLowercaseWord]'s own implementation, with a one-entry memo.
     *
     * The gate question is answered from the same bounded, indexed candidate scan the autocorrect uses,
     * tightened to the adjacent-key tier ([ADJACENT_SUB_COST] - a competitor the user could have hit by
     * one neighbouring-key slip), filtered to candidates that offer a genuine *lowercase* reading (never
     * noun-only: "Note" offers no lowercase alternative to "Bote"), and calibrated on the A-01 override
     * curve at this level's chip-offer bar - see [SuggestionProvider.competingLowercaseWord]'s own KDoc
     * for the reasoning and [CapitalisationEngine]'s rule-3 gate for the consumer. Worked real-corpus
     * numbers (bundled dict_de.tsv): "dur"/"dir" ratio 25.4x -> confidence 0.52, clearing every level's
     * chip bar (MEDIUM 0.30 included), so "dur" is no longer force-capitalised; "werte"/"werde" ratio
     * 1.3x -> 0.04 and "tag"/"tat" (competitor less frequent than the noun) -> 0.0, both far below it, so
     * "werte" and "tag" stay force-capitalised exactly as before.
     *
     * Cost discipline: the memo makes the three legitimate callers per token cycle - the deferred pass's
     * demotion below, the deferred pending preview, and the commit-side gate - share one scan per token
     * (a single previous-token entry; races between the main thread and the deferred executor are benign,
     * worst case one redundant scan). The whole method pre-checks the token's own part-of-speech tags
     * first, so every non-noun-only token ("mit", "teile", an unknown word) exits after one indexed
     * lookup without ever touching the candidate scan.
     *
     * @param input the current composing token (any case)
     * @return the highest-frequency competing lowercase neighbour in its canonical case, or null
     */
    override fun competingLowercaseWord(input: String): String? {
        val token = languageRules.lowercase(input)
        if (token.length < MIN_AUTOCORRECT_LENGTH || Acronym.isAcronym(input)) {
            return null
        }
        competitorMemo?.takeIf { it.token == token }?.let { memo ->
            return memo.competitor
        }
        val result = computeCompetingLowercaseWord(token)
        competitorMemo = CompetitorMemo(token, result)
        return result
    }
    
    private fun computeCompetingLowercaseWord(token: String): String? {
        val pos = store.partsOfSpeech(token)
        // §6 rule 3 only ever fires for a noun-only token, so nothing else needs the scan (the noun-only
        // shape inlined here rather than reaching into the capitalisation package for it).
        if (!(pos.isNotEmpty() && pos.all { it == PartOfSpeech.NOUN || it == PartOfSpeech.PROPER_NOUN })) {
            return null
        }
        // The capitals of a known acronym are its spelling, not a rule-3 decision, and the commit restores them before
        // it asks this gate. So "lim" must not take the "LLM" chip away from a typed "llm".
        if (store.entryOf(token)?.word?.let(Acronym::isAcronymish) == true) {
            return null
        }
        val folded = diacriticFolding.fold(token)
        var best: String? = null
        var bestFrequency = 0L
        for (candidate in store.correctionCandidates(token, candidateFirstChars(token))) {
            val lower = candidate.lowercase()
            if (lower == token || correctionCost(folded, lower, ADJACENT_SUB_COST) > ADJACENT_SUB_COST) {
                continue
            }
            if (store.isBlacklisted(candidate)) {
                continue // A-04
            }
            val entry = store.entryOf(candidate) ?: continue
            val candidatePos = entry.partsOfSpeech
            // A noun-only neighbour ("Note" next to "Bote") is no alternative lowercase reading at all -
            // only a word with at least one non-nominal reading can be what the user actually meant.
            if (candidatePos.isNotEmpty() && candidatePos.all { it == PartOfSpeech.NOUN || it == PartOfSpeech.PROPER_NOUN }) {
                continue
            }
            val confidence = CorrectionConfidence.forKnownWordOverride(
                ADJACENT_SUB_COST,
                store.frequencyOf(token),
                entry.frequency,
                CorrectionConfidence.prefixShiftsAway(token, lower)
            )
            if (confidence >= aggressiveness.chipOfferThreshold && entry.frequency > bestFrequency) {
                best = candidate
                bestFrequency = entry.frequency
            }
        }
        return best
    }
    
    /**
     * D-558: the bar-side half of the same gate. When the typed token exactly matches the lowercase form
     * of a noun-only dictionary word ("dur" -> "Dur"), the prefix scan holds that capital form as an
     * exact, cost-0 completion - it outranked the far more plausible lowercase neighbour ("dir" scored
     * 127 against "Dur"'s 501, behind only the unrelated "durch"), reading as the bar agreeing with the
     * commit-side capitalisation the gate above now withholds. Once a competitor exists, the case-only
     * rewrite is scored one [FUZZY_COST_DECAY] step down instead - what was literally typed stays the
     * better-supported reading, the same D-356 principle ("respect the evidence in what was actually
     * typed") applied to case: "dur" ranks "durch", "dir", "der", ... above "Dur", and "mut" ranks "mit"
     * first with "Mut" demoted but still offered (a tap commits it, so a deliberate noun keeps its chip).
     * Without a competitor the capital form keeps its exact rank untouched - "haus" still offers "Haus"
     * first, exactly as before.
     *
     * @param token the lower-cased composing token
     * @param candidates the merged candidate pool, keyed by canonical word, not yet pinned-merged
     */
    private fun demoteCaseRewriteBelowCompetitor(token: String, candidates: LinkedHashMap<String, Suggestion>) {
        val rewrite = candidates.keys.firstOrNull { it != token && it.lowercase() == token } ?: return
        val pos = store.partsOfSpeech(token)
        if (!(pos.isNotEmpty() && pos.all { it == PartOfSpeech.NOUN || it == PartOfSpeech.PROPER_NOUN })) {
            return
        }
        competingLowercaseWord(token) ?: return
        val demoted = candidates[rewrite] ?: return
        candidates[rewrite] = demoted.copy(score = demoted.score * FUZZY_COST_DECAY)
    }
    
    /** A correction candidate with its edit cost and n-gram score, for the D-38 cost-first ranking. */
    /**
     * @property cost the folded (umlaut/ß-insensitive) edit cost - the primary ranking key
     * @property literalCost D-356: the unfolded distance to what was literally typed - a tie-break only,
     *           consulted purely to order candidates that already share the same [cost]
     * @property alternatives see [Correction.alternatives]; filled for the winner only
     */
    private data class CandidateCost(
        val candidate: String,
        val cost: Int,
        val literalCost: Int,
        val score: Double,
        val alternatives: List<String> = emptyList()
    )
    
    /**
     * D-411: [frequency] (the caller's own already-merged bundled+learned figure, e.g. from [DictionaryStore.
     * entryOf]/[DictionaryStore.unigramsByPrefix]/[DictionaryStore.frequencyOf]) with its learned component
     * replaced by [LearnedFrequencyBoost]'s scaled, ranking-only equivalent - see [rankingFrequency]'s own
     * KDoc for why this is safe to apply here, at the single shared root every ranking score passes through,
     * without ever touching a correctness-affecting decision.
     * 
     * D-365/D-366: the bigram/trigram bonus below is the same shared root's other half - [previousWord]'s
     * own contribution rescaled via [rankingBigramFrequency], and, when [previousPreviousWord] is also known,
     * elevated further by a genuine personal trigram match, exactly like [nextWordSuggestions]'s own D-246
     * Stupid Backoff blend. Every ordinary suggestionsFor() call site threads [previousPreviousWord] through
     * from the very start, so this signal no longer disappears the moment the user starts typing.
     */
    private fun score(
        word: String,
        frequency: Long,
        previousWord: String?,
        previousPreviousWord: String? = null,
        bundledOnly: Boolean = false
    ): Double {
        val base = rankingFrequency(word, frequency, bundledOnly)
        if (previousWord == null) {
            return base
        }
        // D-366: the same Stupid Backoff preference [nextWordSuggestions] already applies (D-246) - a
        // genuine personal trigram match for this exact candidate elevates it beyond the plain bigram
        // signal, instead of the richer two-word-context signal only ever mattering for S-07's own
        // blank-slate prediction and vanishing the moment the user starts typing. [LearnedBigramBoost]
        // (D-365/D-429) scales the trigram's own raw count, and applies the same recency boost, the same
        // way it treats a learned bigram count - a small, personal-only reinforcement count needs the same
        // curve to compete meaningfully against a corpus-scale contribution, regardless of which n-gram
        // order it came from.
        // D-669: the trigram branch is skipped under the incognito read gate - the table is personal-only
        // by construction, and the bigram contribution below carries the bundled share alone.
        if (previousPreviousWord != null && !bundledOnly) {
            val trigram = store.trigramWithTimestamp(previousPreviousWord, previousWord, word)
            if (trigram != null && trigram.count > 0L) {
                return base + LearnedBigramBoost.boost(trigram.count, trigram.lastTouched, now()) * BIGRAM_WEIGHT
            }
            return base + rankingBigramFrequency(previousWord, word, now(), null, bundledOnly) * BIGRAM_WEIGHT * TRIGRAM_BACKOFF_WEIGHT
        }
        return base + rankingBigramFrequency(previousWord, word, now(), null, bundledOnly) * BIGRAM_WEIGHT
    }
    
    /**
     * D-365: [DictionaryStore.bigramFrequency] with its learned contribution ([DictionaryStore.
     * learnedBigramFrequency]'s own raw, +1-per-use count) replaced by [LearnedBigramBoost]'s scaled,
     * recency-aware (D-429) equivalent - the bundled contribution passes through untouched. Ranking-only,
     * mirroring [rankingFrequency]'s own D-411 precedent exactly: [TokenRepair]'s `>= MIN_BIGRAM` merge
     * gate (A-06) keeps reading [DictionaryStore.bigramFrequency] directly, never through this.
     * 
     * @param previousWord the preceding word
     * @param word the candidate word
     * @return the bundled bigram count plus the learned count's scaled, ranking-only equivalent
     */
    private fun rankingBigramFrequency(previousWord: String, word: String, at: Long, range: RecencyRange?, bundledOnly: Boolean = false): Double {
        val total = store.bigramFrequency(previousWord, word)
        // D-669: under the incognito read gate the learned contribution is skipped outright - the bundled
        // share alone ranks (the LearnedBigramBoost would read personal recency data for nothing).
        val learned = if (bundledOnly) LearnedNgram(0L, 0L) else store.learnedBigramWithTimestamp(previousWord, word) ?: LearnedNgram(0L, 0L)
        val bundledOnlyShare = total - learned.count
        val boost = range?.boost(learned.count, learned.lastTouched, at) ?: LearnedBigramBoost.boost(learned.count, learned.lastTouched, at)
        return bundledOnlyShare.toDouble() + boost
    }
    
    /**
     * D-411: [mergedFrequency] with its learned contribution ([DictionaryStore.learnedFrequencyOf]'s own raw
     * count) removed and replaced by [LearnedFrequencyBoost]'s scaled, recency-aware equivalent - the bundled
     * contribution (if any) passes through untouched. [score] is the *only* place this runs, and [score] is
     * used solely for ranking/ordering already-accepted candidates against each other (prefix completion,
     * fuzzy-suggestion ordering, and - only as a cost tiebreaker, never a gate - [bestCorrection]/
     * [diacriticRestoration]'s own candidate selection). Every correctness-affecting frequency read in this
     * class ([candidateConfidence], [shouldOverrideKnownWord], [isPlausiblePositiveStem]) calls
     * [DictionaryStore.entryOf]/[DictionaryStore.frequencyOf] directly instead, never through [score], so
     * this boost can never change what gets silently auto-applied - only how candidates already cleared for
     * display are ordered.
     * 
     * @param word the candidate word
     * @param mergedFrequency the already-merged bundled+learned frequency the caller looked up
     * @return [mergedFrequency] as a [Double], with its learned share replaced by the boosted equivalent
     */
    private fun rankingFrequency(word: String, mergedFrequency: Long, bundledOnly: Boolean = false): Double {
        // D-669: under the incognito read gate the learned share is subtracted and the boost skipped -
        // the bundled corpus's own contribution alone ranks the bundled candidates.
        if (bundledOnly) {
            val learned = store.learnedFrequencyOf(word) ?: return mergedFrequency.toDouble()
            return (mergedFrequency - learned.frequency).toDouble()
        }
        val learned = store.learnedFrequencyOf(word) ?: return mergedFrequency.toDouble()
        val bundledShare = mergedFrequency - learned.frequency
        return bundledShare + LearnedFrequencyBoost.boost(learned.frequency, learned.lastTouched, now())
    }
    
    /**
     * D-590: chip-only lemma-family frequency inheritance - the §4-2 counterpart of the D-589 verb-tail
     * purge. A rare but real inflected form of a big lemma (`kämen` of `kommen`, `Oktobers` of `Oktober`)
     * carries almost no corpus frequency of its own and lost the bar's head slots to unrelated words;
     * here a damped share of the lemma's own ranking frequency flows into the chip score:
     * `max(own, β · F(lemma))`.
     * 
     * Deliberately chip-only, and deliberately NOT part of [score] itself: [score] stays the
     * own-frequency ranking root that every silent-correction decision reads ([bestCorrection]'s
     * cost-tie ordering and [diacriticRestoration]'s fold-equal selection are silent paths, and the
     * plan pins them to own-frequency-based behaviour - "stille Korrektur bleibt own-frequenz-basiert";
     * [candidateConfidence]/[shouldOverrideKnownWord] never ran through [score] to begin with). The
     * inheritance lives in [chipScoreWithPrefixDistance]'s *completion* paths only (and [chipScore]'s
     * compound reconstruction) - not in the fuzzy paths and not on a fold-equal exact surface, the two
     * measured crossings that shaped those guards (see [chipScore]'s own KDoc) - so it can reorder what
     * is *offered* while typing a longer form, but never what is silently applied and never the
     * curated exact-match/contraction slot order.
     * 
     * No build-time minting (the D-568 `ands` lesson): the mechanism reads the D-412 lemma column as the
     * data ships it - an unlinked row (`kämen` has carried no link since the D-586/D-589 data rounds
     * depleted the plan's own example) keeps its own ranking, and nothing is synthesised for it.
     * Guardrails: no inheritance across a [PartOfSpeech.PROPER_NOUN] family (a proper noun's family is
     * its name, not its "base word's" usage mass), never across a self-link, and the inherited share is
     * capped at [LEMMA_INHERITANCE_CAP] - below every curated register floor (the D-583 contraction
     * floors sit at 6,000, the chat floors at 15,000), so an inherited form can never leapfrog a
     * curated floor on inheritance alone. The calibration caught the loose version of exactly that:
     * at cap 10,000 the everyday noun "Macht" (4,839, lemma `machen`) inherited ~9,386 and pushed the
     * curated contraction chip "mach's" (6,000, cost-2 from the typed "machs") out of the @3 slots -
     * the cap went to 5,000 and every contraction case measures Vorher = Nachher again (History §604).
     * The lemma-family wins all inherit below 5,000, so the tightening cost none of them.
     * 
     * Cost note: the two extra indexed lookups ([DictionaryStore.entryOf] for the word's own lemma link
     * and for the lemma entry) are gated behind the [LEMMA_INHERITANCE_CAP] check on [ownRanking], so the
     * hot path's high-frequency candidates pay nothing; only the low-own tail with a real lemma link
     * does - the same bounded-lookup discipline as [candidateConfidence]'s existing entry reads.
     * 
     * @param word the candidate word
     * @param ownRanking the candidate's own already-learned-boosted ranking frequency ([rankingFrequency])
     * @return [ownRanking], or the capped damped lemma share when that is the larger of the two
     */
    private fun lemmaFamilyRanking(word: String, ownRanking: Double): Double {
        if (ownRanking >= LEMMA_INHERITANCE_CAP) {
            return ownRanking
        }
        val entry = store.entryOf(word) ?: return ownRanking
        if (entry.partsOfSpeech.contains(PartOfSpeech.PROPER_NOUN)) {
            return ownRanking
        }
        val lemma = entry.lemma ?: return ownRanking
        if (lemma.equals(word, ignoreCase = true)) {
            return ownRanking
        }
        val lemmaEntry = store.entryOf(lemma) ?: return ownRanking
        if (lemmaEntry.partsOfSpeech.contains(PartOfSpeech.PROPER_NOUN)) {
            return ownRanking
        }
        val inherited = (LEMMA_INHERITANCE_BETA * rankingFrequency(lemma, lemmaEntry.frequency))
            .coerceAtMost(LEMMA_INHERITANCE_CAP)
        return maxOf(ownRanking, inherited)
    }
    
    /**
     * D-205: [score], discounted by how far [word] actually is from the typed token - raised directly from
     * the user's own position that a candidate's *closeness* to the actual mistake should generally matter
     * more for the suggestion bar's ranking than how often it is used overall, mirroring [bestCorrection]'s
     * already-shipped cost-first autocorrect ranking (`compareBy({it.cost}, {-it.score})`) - but as a soft
     * preference here, not a hard rule, since this ranking also has to sit alongside candidate sources with
     * no cost concept at all (an ordinary prefix completion is cost 0 by construction). [FUZZY_COST_DECAY]
     * is applied once per cost step (`FUZZY_COST_DECAY^cost`), so an overwhelmingly more frequent but
     * farther candidate can still occasionally win - calibrated against the real bundled `dict_de.tsv`
     * frequency range (roughly 8 to 1,000,000): at 0.01, a cost-1 candidate needs ~100x the frequency of a
     * cost-0 one to outrank it, a cost-2 candidate ~10,000x - both achievable at the corpus's extremes, not
     * as a matter of course. A considered starting point, not yet device-tuned - easy to retune here alone,
     * no call site depends on its exact value.
     * 
     * @param word the candidate word
     * @param frequency the candidate's dictionary frequency
     * @param previousWord the preceding word, for the same bigram bonus [score] applies
     * @param previousPreviousWord the word before that, for the same trigram bonus [score] applies (D-366)
     * @param cost the candidate's edit cost from the typed token (0 for an exact/prefix match)
     * @return [score]'s own result, discounted by [FUZZY_COST_DECAY] raised to the power of [cost]
     */
    private fun scoreWithCost(
        word: String,
        frequency: Long,
        previousWord: String?,
        previousPreviousWord: String?,
        cost: Int,
        bundledOnly: Boolean = false
    ): Double {
        return score(word, frequency, previousWord, previousPreviousWord, bundledOnly) * FUZZY_COST_DECAY.pow(cost)
    }
    
    /**
     * D-272: [score], discounted by how many characters [word] still extends beyond the typed prefix - the
     * user's own position, directly stated, that within a shared-prefix "family" the completion closer to
     * what has actually been typed so far should generally win over a merely more frequent, longer one
     * (`"natürlich"` before `"natürliche"` for a typed `"natürl"`), mirroring [scoreWithCost]'s already-
     * shipped "closeness over raw frequency" principle for the fuzzy-match path - as a soft preference, not
     * a hard rule, for the same reason [scoreWithCost] is soft: an overwhelmingly more frequent candidate can
     * still win.
     * 
     * Deliberately **not** [scoreWithCost]'s own [FUZZY_COST_DECAY] reused verbatim: checked against the real
     * bundled `dict_de.tsv`, a flat per-character exponential decay strong enough to flip a close, 1-character
     * German inflection pair (`"wichtig"` 1342 vs. `"wichtige"` 4330, needing a ratio below ~0.31) compounds
     * far too aggressively over the 4-7 extra characters an entirely ordinary longer completion needs
     * (`"Informationen"` 1913 vs. `"informiert"` 312 for a typed `"inform"` - `"Informationen"`'s own, correct
     * frequency lead was getting *inverted*, near-erased behind a candidate needing 3 fewer characters).
     * [PREFIX_LENGTH_DECAY_CAP] resolves this: the decay differentiates real closeness only up to that many
     * extra characters: `"natürlich"`/`"natürliche"` (3 vs. 4, both under the cap) are still told apart, while
     * `"informiert"`/`"Informationen"` (4 vs. 7, both at-or-past the cap) receive the *same* factor once
     * capped and fall back to plain, undistorted frequency ranking against each other - exactly where the
     * "how many more characters" signal genuinely stops being a meaningful proxy for likelihood. A considered
     * starting point checked against several real word families, not exhaustively device-tuned - easy to
     * retune here alone, no call site depends on its exact value.
     * 
     * @param word the candidate word
     * @param frequency the candidate's dictionary frequency
     * @param previousWord the preceding word, for the same bigram bonus [score] applies
     * @param previousPreviousWord the word before that, for the same trigram bonus [score] applies (D-366)
     * @param extraLength how many characters longer [word] is than the typed prefix (0 for an exact/complete
     *        match); a negative value (an umlaut-unfolded search variant briefly shorter than the literal
     *        typed prefix) is treated as 0
     * @return [score]'s own result, discounted by [PREFIX_LENGTH_DECAY] raised to the power of [extraLength]
     *         clamped to [PREFIX_LENGTH_DECAY_CAP]
     */
    private fun scoreWithPrefixDistance(
        word: String,
        frequency: Long,
        previousWord: String?,
        previousPreviousWord: String?,
        extraLength: Int,
        bundledOnly: Boolean = false
    ): Double {
        return score(word, frequency, previousWord, previousPreviousWord, bundledOnly) * PREFIX_LENGTH_DECAY.pow(extraLength.coerceIn(0, PREFIX_LENGTH_DECAY_CAP))
    }
    
    /**
     * D-590: [score] with the chip-only lemma-family inheritance applied ([lemmaFamilyRanking]) - the
     * ranking root of the suggestion-bar *completion* paths that have no edit-cost concept of their own
     * (the prefix completion pool and [compoundCandidate]'s reconstruction). Two deliberate exclusions
     * carry the plan's "chip-only, regressionsarm" line:
     * 
     * - the *fuzzy* paths ([scoreWithCost] - D-12 and D-117) keep the plain `score`: the fuzzy pool is
     *   correction-adjacent space, and an inherited value there crosses tiers exactly where the curated
     *   contraction surfaces live (measured: `Siebs` inheriting from `sieben` pushed the curated chip
     *   `sieh's` down a slot, History §604);
     * - within the completion pool itself, a candidate *fold-equal to what was typed* (`extraLength == 0`,
     *   the D-558 case-rewrite slot) keeps its own frequency - that surface is owned by S-02/D-558's own
     *   semantics (typed-in-full/exact input is already the closest match; see [demoteCaseRewriteBelowCompetitor]),
     *   and inheritance there pushed `Machs` (own 20, lemma `Mach` 3,000) over the curated contraction
     *   chip `mach's` (6,000, cost-2 from the typed "machs") - the measured flip that shaped this guard.
     * 
     * The silent paths ([bestCorrection], [diacriticRestoration]) keep the plain `score` throughout - see
     * [lemmaFamilyRanking]'s own KDoc.
     * 
     * @param word the candidate word
     * @param frequency the candidate's dictionary frequency
     * @param previousWord the preceding word, for the same bigram bonus [score] applies
     * @param previousPreviousWord the word before that, for the same trigram bonus [score] applies
     * @return [score]'s own result with the damped lemma share folded into the base frequency
     */
    private fun chipScore(
        word: String,
        frequency: Long,
        previousWord: String?,
        previousPreviousWord: String? = null,
        bundledOnly: Boolean = false
    ): Double {
        // D-669: the lemma-family inheritance reads merged entries (a learned lemma link is personal
        // evidence), so it is skipped under the incognito read gate along with the boosts.
        return if (bundledOnly) {
            score(word, frequency, previousWord, previousPreviousWord, bundledOnly)
        } else {
            lemmaFamilyRanking(word, score(word, frequency, previousWord, previousPreviousWord, bundledOnly))
        }
    }
    
    /**
     * D-590: [scoreWithPrefixDistance]'s chip counterpart - the same [PREFIX_LENGTH_DECAY] discount
     * (with its own [PREFIX_LENGTH_DECAY_CAP]) around the lemma-inherited base ([chipScore]), so the
     * "closeness over raw frequency" principle keeps ruling the completion family exactly as before.
     * Deliberately inheritance-free at [extraLength] == 0: a fold-equal exact surface is what was
     * actually typed (or its own case variant) - the D-558 slot, whose ranking stays own-frequency-based
     * (see [chipScore]'s own KDoc for the measured `Machs`/`mach's` flip that fixed this guard).
     */
    private fun chipScoreWithPrefixDistance(
        word: String,
        frequency: Long,
        previousWord: String?,
        previousPreviousWord: String?,
        extraLength: Int,
        bundledOnly: Boolean = false
    ): Double {
        if (extraLength <= 0) {
            return scoreWithPrefixDistance(word, frequency, previousWord, previousPreviousWord, extraLength, bundledOnly)
        }
        return chipScore(word, frequency, previousWord, previousPreviousWord, bundledOnly) * PREFIX_LENGTH_DECAY.pow(extraLength.coerceIn(0, PREFIX_LENGTH_DECAY_CAP))
    }
    
    companion object {
        
        private const val MIN_AUTOCORRECT_LENGTH = 2
        // Fuzzy bar suggestions kick in from the third letter; on 1-2 letters the prefix completion alone
        // is both plenty and more precise (D-11 / D-12).
        private const val MIN_FUZZY_LENGTH = 3
        private const val SCAN_FACTOR = 2
        // Contexts kept by the continuation cache: the current token's and the few just before it.
        private const val CONTINUATION_MEMO_SIZE = 4
        private const val BIGRAM_WEIGHT = 10.0
        
        // D-246: Stupid Backoff's own literature-established discount (Brants et al., "Large Language
        // Models in Machine Translation", 2007) - applied to a bigram-only candidate's score whenever a
        // trigram context was available but did not itself match that candidate, so a real (if sparse)
        // trigram match is preferred, not blindly required, over a merely more frequent bigram-only word.
        private const val TRIGRAM_BACKOFF_WEIGHT = 0.4
        
        // D-28 proximity-aware correction budget: a neighbouring-key substitution costs 1, any other
        // substitution or an insert/delete costs 2, and a candidate is accepted up to a total cost of 2 -
        // i.e. any single edit, or two edits that are both cheap (adjacent-key or umlaut-fold).
        private const val ADJACENT_SUB_COST = 1
        private const val SUB_COST = 2
        private const val INDEL_COST = 2
        private const val SWAP_COST = 2
        
        /** Every further word costs the mini-LLM time; more than two hardly ever contain the right one. */
        private const val MAX_ALTERNATIVES = 2
        private const val MAX_CORRECTION_COST = 2
        
        // D-117: a considered, not-yet-device-tuned starting point for the wider, suggestion-only fallback
        // budget - loose enough to reach "erkamm" -> "erkannt" (cost 4: two adjacent-key substitutions plus
        // an insertion), restricted to longer tokens ([MIN_WIDE_FUZZY_LENGTH]) so it stays meaningfully
        // scoped rather than a general loosening of D-28's own tight, autocorrect-grade budget.
        private const val WIDE_CORRECTION_COST = 4
        private const val MIN_WIDE_FUZZY_LENGTH = 6
        
        // D-205: see scoreWithCost()'s own KDoc for the calibration reasoning against the real bundled
        // dict_de.tsv frequency range.
        private const val FUZZY_COST_DECAY = 0.01
        
        // D-272: see scoreWithPrefixDistance()'s own KDoc for the calibration reasoning against the real
        // bundled dict_de.tsv - 0.3 flips every close, 1-character-gap inflection pair checked there, and the
        // cap of 4 keeps a genuinely longer completion needing several more characters from being crowded out
        // by a much rarer, merely-shorter one once both are past the point where "how many more characters"
        // stops being a meaningful signal.
        private const val PREFIX_LENGTH_DECAY = 0.3
        private const val PREFIX_LENGTH_DECAY_CAP = 4
        
        // D-590: chip-only lemma-family inheritance - see lemmaFamilyRanking()'s own KDoc. β damps the
        // lemma's ranking frequency into its rare inflected forms; the cap sits below EVERY curated
        // register floor (the D-583 contraction floors at 6,000, the chat floors at 15,000) so an
        // inherited form can never leapfrog a curated floor on inheritance alone - the first calibration
        // (cap 10,000) crossed the contraction floor via Macht/machen vs mach's and was tightened to
        // 5,000 with every lemma-family win intact (History §604). A considered
        // starting point in the same "not yet device-tuned" class as FUZZY_COST_DECAY/PREFIX_LENGTH_DECAY -
        // retunable here alone, no call site depends on the exact values.
        private const val LEMMA_INHERITANCE_BETA = 0.1
        private const val LEMMA_INHERITANCE_CAP = 5_000.0
        
        // D-328: neighbour-substituted prefix escalation - a typo early in a long word ("vetmut..." for
        // "vermut...") is invisible to both the literal prefix scan (no shared prefix) and the full-token
        // edit-distance search (too far while still partial). Only trying prefix completions of a corrected
        // prefix reaches it mid-word. L >= 5 keeps the neighbour substitution specific enough to be useful
        // (on a 2-3 letter token it would match far too much); the variant cap bounds the indexed scans.
        private const val MIN_NEIGHBOUR_PREFIX_LENGTH = 5
        private const val MAX_NEIGHBOUR_PREFIX_VARIANTS = 24
        
        // D-453: consonant-doubling prefix escalation - a fast/careless typist often leaves a consonant
        // single where German orthography doubles it after a short stressed vowel ("tipen" -> "tippen",
        // "bite" -> "bitte"). L >= 3 stays lower than D-328's own MIN_NEIGHBOUR_PREFIX_LENGTH deliberately -
        // the shortest real example ("bite") is only 4 characters, and unlike a neighbour substitution
        // (which multiplies by every adjacent key) this variant set is naturally bounded by the token's own
        // length already, so a lower minimum does not risk the same combinatorial noise. The consonant set
        // is exactly the letters German spelling actually doubles - not an exhaustive alphabet scan.
        private const val MIN_DOUBLING_PREFIX_LENGTH = 3
        private const val MAX_DOUBLING_PREFIX_VARIANTS = 24
        private val DOUBLING_ELIGIBLE_CONSONANTS = setOf('b', 'd', 'f', 'g', 'k', 'l', 'm', 'n', 'p', 'r', 's', 't')
    }
}
