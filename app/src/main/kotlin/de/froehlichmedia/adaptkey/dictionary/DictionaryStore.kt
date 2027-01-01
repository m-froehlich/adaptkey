// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

/**
 * Data-access abstraction for the personal dictionary (tier-1 n-gram), the blacklist (A-04) and
 * part-of-speech annotations (§6).
 * 
 * All word arguments are matched case-insensitively; stored entries keep their canonical case. The one
 * deliberate exception is the D-606 casing-scoped blacklist family (`blacklistCasing` and friends), which
 * matches exact surfaces only - see its own KDoc for why.
 * Two implementations exist: {@link InMemoryDictionaryStore} (pure Kotlin, used for unit tests)
 * and {@link SqliteDictionaryStore} (the persistent on-device store). Ranking and policy live in
 * {@link DictionarySuggestionProvider}, not here, so this layer stays a thin store.
 */
interface DictionaryStore {
    
    /**
     * D-688: every word family [word] belongs to, whatever its casing, with the grammatical functions it has there.
     * "Polen" is a form of "Pole", of "Pol" and of the country itself.
     *
     * @param word the word to look up
     *
     * @return [WordFormsResult.Found] with one form per word family, [WordFormsResult.UnknownWord], or
     *         [WordFormsResult.NoData] if the installed dictionary has no form layer
     */
    fun readingsOf(word: String): WordFormsResult = WordFormsResult.NoData
    
    /**
     * D-688: the whole word family.
     *
     * @param lexeme a lexeme this store returned; it is only valid until the dictionary is reseeded
     *
     * @return all of its forms, or an empty list if the installed dictionary has no form layer
     */
    fun formsOf(lexeme: Lexeme): List<WordForm> = emptyList()
    
    /**
     * D-694: the most common word families of one part of speech.
     *
     * @param partOfSpeech the form layer's own code, e.g. "N"
     * @param limit how many families at most
     *
     * @return the families from common to rare, or an empty list if the installed dictionary has no form layer
     */
    fun lexemes(partOfSpeech: String, limit: Int): List<Lexeme> = emptyList()
    
    /**
     * D-688: the forms of [word] that have the wanted function, e.g. "Kinder" with "DAT" and "PL" gives "Kindern".
     *
     * @param word any form of the word
     * @param features the wanted features; a function matches only if it has all of them at once
     *
     * @return the matching forms of all word families [word] belongs to, or why there is no answer
     */
    fun forms(word: String, features: Set<String>): WordFormsResult = WordFormsResult.NoData
    
    /**
     * D-688: whether both words are forms of the same word family, e.g. "fuhr" and "fährt". Hardly used homographs do not
     * count.
     *
     * @param first a word, whatever its casing
     * @param second a word, whatever its casing
     *
     * @return true if they share a family; false if not, if one of them is unknown, or without a form layer
     */
    fun shareLexeme(first: String, second: String): Boolean {
        val families = readingsOf(first).usualLexemes()
        return families.isNotEmpty() && readingsOf(second).usualLexemes().any { it in families }
    }
    
    /**
     * D-688: whether the form layer knows [word] as a form in use, even if the word list does not contain it.
     *
     * @param word the word to look up, whatever its casing
     *
     * @return false for an unknown word, for one that only has forms with a usage mark, and without a form layer
     */
    fun isUsualForm(word: String): Boolean {
        return (readingsOf(word) as? WordFormsResult.Found)?.forms.orEmpty().any { form ->
            FormPatterns.RARE !in form.lexeme.features && form.bundles.any { bundle -> bundle.none { it.startsWith('*') } }
        }
    }
    
    /**
     * Inserts or replaces a unigram entry (used for seeding and imports).
     * 
     * @param entry the entry to store
     */
    fun putWord(entry: WordEntry)
    
    /**
     * Inserts or replaces a bigram count.
     * 
     * @param previousWord the preceding word
     * @param word the following word
     * @param count the co-occurrence count
     */
    fun putBigram(previousWord: String, word: String, count: Long)
    
    /**
     * Records one observation of [word] (adaptive learning): increments its unigram frequency and,
     * when [previousWord] is given, the corresponding bigram count - and, when [previousPreviousWord]
     * is *also* given (D-246: S-07 trigram support), the corresponding trigram count. Unknown words are
     * created. Trigrams are personal-only (no bundled seed, unlike the bigram table) - the trigram table
     * starts empty and grows purely from the user's own typing.
     * 
     * @param word the observed word
     * @param previousWord the word committed immediately before, or null
     * @param previousPreviousWord the word committed two positions before, or null (ignored unless
     *        [previousWord] is also given - a trigram needs both)
     * @param seedFrequency D-388: the frequency a genuinely new entry starts at (ignored when [word] is
     *        already learned - an existing entry is always reinforced by exactly one, regardless of this
     *        value). Defaults to 1, the historical behaviour; a caller promoting [word] from an
     *        accumulated pending count (see [de.froehlichmedia.adaptkey.AdaptKeyService.learnWord]) may
     *        pass that count instead, so the new entry starts reflecting how many times it was actually
     *        seen, not always exactly 1.
     * @param categoryHint D-404 (tier 3, non-LLM path): a part-of-speech to record when this entry's own
     *        category is still unset (never overrides an already-known category) - the caller's own
     *        capitalisation-based heuristic (a word typed capitalised mid-sentence, not at sentence start,
     *        is assumed to be a [PartOfSpeech.NOUN]). Ignored entirely once a category is already known.
     *        Also the trigger for this call's own conservative, lookup-only base-form link (see
     *        [LearnedLemmaLinking]): applied only the first time an entry's own lemma is still unset, in
     *        both directions - [word] linked to an already-learned base, or an already-learned word linked
     *        back to [word] as its own base - never a guessed write, only ever a link between two words
     *        already present in the learned lexicon.
     * @param spelling D-723: what the casing of [word] says about its spelling after the words before it
     */
    fun learn(
        word: String,
        previousWord: String?,
        previousPreviousWord: String? = null,
        seedFrequency: Long = 1L,
        categoryHint: PartOfSpeech? = null,
        spelling: SpellingEvidence = SpellingEvidence.NONE
    )
    
    /**
     * D-327: records only the n-gram context (bigram + trigram) of one observation of [word], WITHOUT
     * reinforcing its unigram frequency - the counterpart to [learn] for a word whose unigram is
     * deliberately skipped (a bundled word typed in its own bundled casing, D-186), so its next-word
     * context is still learned (S-07) even though the word itself is not reinforced into the Learned Words
     * editor. Mirrors [learn]'s own n-gram logic exactly; only the unigram write is omitted. Without this,
     * no next-word prediction ever accumulated for ordinary bundled vocabulary typed in its canonical casing
     * (e.g. "Mein Schatz" typed dozens of times never produced a "Schatz" suggestion after "Mein").
     * 
     * @param word the observed word
     * @param previousWord the word committed immediately before, or null (no bigram to record when null)
     * @param previousPreviousWord the word committed two positions before, or null (ignored unless
     *        [previousWord] is also given - a trigram needs both)
     * @param spelling D-723: what the casing of [word] says about its spelling after the words before it
     */
    fun learnContext(word: String, previousWord: String?, previousPreviousWord: String? = null, spelling: SpellingEvidence = SpellingEvidence.NONE)
    
    /**
     * D-723: the user has changed the casing of a word already learned in its context. The new one holds at once, also for trigrams
     * of the same pair after other words. Counts stay as they are, and n-grams not learned yet are not created.
     *
     * @param word the word in its new casing
     * @param previousWord the word before it
     */
    fun decideSpelling(word: String, previousWord: String)
    
    /**
     * D-723: how the user spells [word] after the words before it; the trigram counts before the bigram. A spelling the user has
     * rejected (D-606) does not count.
     *
     * @param previousPreviousWord the word two positions before, or null
     * @param previousWord the word before it
     * @param word the word in any casing
     *
     * @return the spelling, or null if none is known
     */
    fun spellingAfter(previousPreviousWord: String?, previousWord: String, word: String): String? {
        return (previousPreviousWord?.let { trigramWithTimestamp(it, previousWord, word)?.spelling }
            ?: learnedBigramWithTimestamp(previousWord, word)?.spelling)?.takeUnless(::isCasingBlacklisted)
    }
    
    /**
     * Reverses exactly one prior [learn] observation of [word] (A-07 undo of a rejected
     * autocorrect/split): decrements its unigram frequency and, when [previousWord] is given, the
     * corresponding bigram count, and, when [previousPreviousWord] is also given, the corresponding
     * trigram count (D-246) - each by exactly one, removing the entry entirely once its count reaches
     * zero, so a word [learn] had just created (frequency 1) is fully un-learned again rather than left
     * behind as a zero-frequency ghost [isKnownWord] would still report as known. Never called on its
     * own; always paired with the exact prior [learn] call it undoes, so the count can never go negative
     * in practice. Only ever touches the learned lexicon (D-177) - a bundled word's own frequency is
     * never affected, since [learn] never wrote there in the first place.
     * 
     * @param word the word to reverse
     * @param previousWord the word committed immediately before, or null
     * @param previousPreviousWord the word committed two positions before, or null
     */
    fun unlearn(word: String, previousWord: String?, previousPreviousWord: String? = null)
    
    /**
     * D-673: takes back exactly one [learnContext]; the word itself keeps its frequency.
     *
     * @param word the word
     * @param previousWord the word before it, or null, which leaves nothing to take back
     * @param previousPreviousWord the word two positions before, or null
     */
    fun unlearnContext(word: String, previousWord: String?, previousPreviousWord: String? = null)
    
    /**
     * D-177: permanently, irreversibly removes [word] from the learned lexicon regardless of its
     * accumulated frequency - unlike [unlearn], which only reverses exactly one prior observation and
     * leaves the rest intact. Never touches the bundled dictionary (nothing to remove there in the
     * first place - see [isBundledWord]). Used when the user rejects a self-taught word outright (the
     * G-04 drag-to-trash gesture, or the learned-words editor), not to undo a single commit.
     * 
     * @param word the word to forget entirely
     */
    fun forget(word: String)
    
    /**
     * D-177: whether [word] is part of the bundled dictionary asset, independent of any learning.
     * Distinguishes a real dictionary word - which must be permanently blacklisted to ever be
     * suppressed, since there is nothing to "forget" - from a purely self-taught one, which [forget]
     * can simply remove outright. A word can be both (e.g. a common bundled word the user has also
     * personally reinforced); this reports true regardless, since the bundled fact alone is what
     * matters for that decision.
     * 
     * @param word the word to check
     * @return true when [word] exists in the bundled dictionary
     */
    fun isBundledWord(word: String): Boolean
    
    /**
     * D-264: the bundled dictionary's own canonical spelling for [word] (independent of the learned
     * overlay), or null when [word] is not a bundled entry at all. Lets a caller tell "the user typed this
     * bundled word in its own already-canonical casing" (nothing to learn, [isBundledWord]'s original
     * D-186 scope) apart from "the user typed a bundled word in a persistently different casing" (a
     * genuine personal override, e.g. a preferred all-caps acronym spelling, worth learning like any other
     * not-yet-known word).
     * 
     * @param word the word to check (any case)
     * @return the bundled entry's own stored spelling, or null when [word] is not bundled
     */
    fun bundledCasingOf(word: String): String?
    
    /**
     * D-264: the learned overlay's own canonical spelling for [word] (independent of the bundled
     * dictionary), or null when no learned entry exists for it - whether a genuinely self-taught word, or
     * an established differently-cased override of an otherwise-bundled one ([bundledCasingOf]).
     * 
     * @param word the word to check (any case)
     * @return the learned entry's own stored spelling, or null when none exists
     */
    fun learnedCasingOf(word: String): String?
    
    /**
     * D-411: [word]'s own learned-only frequency and last-touched timestamp, separate from [entryOf]'s
     * merged bundled+learned view - exclusively for [DictionarySuggestionProvider]'s own ranking-only
     * recency/scale boost ([LearnedFrequencyBoost]). Never used for anything correctness-affecting (A-01's
     * known-word-override check, D-353's `CorrectionConfidence`) - those keep reading frequency from
     * [entryOf]/[frequencyOf] directly, unaffected by this method's existence.
     *
     * @param word the word to check (any case)
     * @return the learned frequency and last-touched epoch millis, or null when no learned entry exists
     */
    fun learnedFrequencyOf(word: String): LearnedFrequency?
    
    /**
     * D-404: sets (or clears, when [lemma] is null) an already-learned word's own base-form link directly -
     * a plain update, touching nothing else about the entry (frequency, category, last-touched); a no-op
     * when [word] is not currently a learned entry. Called by the Learned Words editor's own "Grundform"
     * dropdown (a power user manually correcting or removing a link the conservative lookup missed or got
     * wrong).
     *
     * @param word the learned word to (re)link (any case)
     * @param lemma the base form's own key to link to, or null to clear an existing link
     */
    fun setLearnedLemma(word: String, lemma: String?)
    
    /**
     * D-177: every word currently in the learned lexicon (never the bundled dictionary), in canonical
     * case with its learned frequency, for the learned-words editor - including a word that could never
     * be reached any other way (e.g. one matching the current input, which S-02 always excludes from
     * the suggestion bar, so G-04's drag-to-trash structurally can never reach it either).
     *
     * @return the learned words, sorted by descending frequency
     */
    fun learnedWords(): List<WordEntry>
    
    /**
     * D-388: [learnedWords] plus each entry's own `lastTouched` stamp and base-form ([WordEntry.lemma])
     * link - originally built only for [de.froehlichmedia.adaptkey.settings.LearnedWordsActivity]'s own
     * sortable view, promoted onto the shared interface (D-389-followup) so
     * [LearnedWordExpirySweep] can group entries into word families without a store-specific downcast.
     * Unordered - the caller decides the actual display/processing order.
     *
     * @return every learned entry with its own last-touched timestamp (epoch millis) and lemma link
     */
    fun learnedWordsWithTimestamp(): List<LearnedWordEntry>
    
    /**
     * B-03/D-289: every learned hyphen-joined compound (e.g. "Trogata-Team") whose key starts with [prefix] -
     * the store side of the proactive compound-completion suggestion. The default returns none (fine for the
     * small in-memory store used in tests, which has no such notion); [SqliteDictionaryStore] overrides it
     * with an indexed query.
     * 
     * @param prefix the current composing token (any case)
     * @param limit the maximum number of entries to return
     * @return matching compound entries, sorted by descending frequency
     */
    fun learnedHyphenCompoundsByPrefix(prefix: String, limit: Int): List<WordEntry> = emptyList()
    
    /**
     * D-177: marks [word] as provisionally forgotten, recorded with [timestampMillis] but never
     * surfaced in the visible blacklist ([blacklistedWords]) - the "naively unlearn it, but remember
     * for a while in case it comes back" refinement: if [word] gets learned again before the mark
     * expires, that is treated as a genuinely recurring mistake (not a one-off typo/test word) and the
     * caller promotes it to a real, permanent blacklist entry instead of learning it again. Replaces
     * any existing mark for the same word (a fresh forget resets the expiry window).
     * 
     * @param word the word to mark
     * @param timestampMillis when it was marked (epoch millis)
     */
    fun markPendingBlacklist(word: String, timestampMillis: Long)
    
    /**
     * @param word the word to check
     * @return the epoch-millis timestamp [word] was marked at via [markPendingBlacklist], or null if it
     *         was never marked (or the mark has since been cleared) - the caller applies the expiry
     *         window, not this store
     */
    fun pendingBlacklistedSince(word: String): Long?
    
    /**
     * Clears a pending-blacklist mark for [word] - either because it expired unused, or because it was
     * just promoted to a real, permanent blacklist entry.
     * 
     * @param word the word to clear
     */
    fun clearPendingBlacklist(word: String)
    
    /**
     * @param prefix the (case-insensitive) prefix to match
     * @param limit the maximum number of entries to return
     * @return matching unigrams sorted by descending frequency
     */
    fun unigramsByPrefix(prefix: String, limit: Int): List<WordEntry>
    
    /**
     * D-695: all words with one of the given first and one of the given last letters, without a limit. A glide stroke fixes both.
     *
     * @param first the possible first letters, lower-case
     * @param last the possible last letters, lower-case
     *
     * @return the words in no particular order
     */
    fun wordsBetween(first: Set<Char>, last: Set<Char>): List<WordEntry> {
        return first.flatMap { unigramsByPrefix(it.toString(), Int.MAX_VALUE) }.filter { it.word.last().lowercaseChar() in last }
    }
    
    /**
     * @param previousWord the preceding word
     * @param word the following word
     * @return the stored bigram count, or 0 when unknown
     */
    fun bigramFrequency(previousWord: String, word: String): Long
    
    /**
     * D-365: [bigramFrequency]'s own learned-only contribution (the bundled contribution passes through
     * [bigramFrequency] minus this), so a caller can rescale just the personal reinforcement count for
     * ranking purposes - see [de.froehlichmedia.adaptkey.dictionary.LearnedBigramBoost]. [bigramFrequency]
     * itself stays the raw, unscaled combined count for every correctness-affecting read (e.g. [TokenRepair]'s
     * own `>= MIN_BIGRAM` merge gate).
     *
     * @param previousWord the preceding word
     * @param word the following word
     * @return the stored, self-learned-only bigram count, or 0 when unknown/never learned
     */
    fun learnedBigramFrequency(previousWord: String, word: String): Long

    /**
     * D-617: the bundled corpus's own bigram contribution in isolation - whether the BUNDLED table
     * carries [previousWord] -> [word] at all (the mirror of [learnedBigramFrequency]). [bigramFrequency]
     * stays the combined count for every ranking read; this exists only so the next-word window's
     * surface resolution can tell a corpus-owned continuation (the bundled spelling is the neutral
     * form, the D-603 §597 close-out) from a personal-only one (no bundled bigram carries the pair,
     * so the learned entry's own casing is the deliberately typed D-439 surface and must survive -
     * the user's "Marvin" -> "Fröhlich" class, erased to the bundled adjective's lowercase by §597's
     * unconditional resolution).
     *
     * @param previousWord the preceding word
     * @param word the following word
     * @return the bundled table's own bigram count, or 0 when unknown
     */
    fun bundledBigramFrequency(previousWord: String, word: String): Long = 0L
    
    /**
     * D-429: [learnedBigramFrequency]'s own last-touched timestamp alongside its count - exclusively for
     * [DictionarySuggestionProvider]'s own ranking-only recency boost ([LearnedBigramBoost]), mirroring
     * [learnedFrequencyOf]'s identical D-411 precedent for individual words. [learnedBigramFrequency]
     * itself stays the plain count for every correctness-affecting read (A-06's own merge gate).
     *
     * @param previousWord the preceding word
     * @param word the following word
     * @return the learned count and its last-touched epoch millis, or null when never learned
     */
    fun learnedBigramWithTimestamp(previousWord: String, word: String): LearnedNgram?
    
    /**
     * The most frequent successor words of [previousWord] by bigram count (D-43 next-word prediction), in
     * canonical case. The default returns none; both concrete stores override it with a bigram lookup.
     * 
     * @param previousWord the preceding word (case-insensitive)
     * @param limit the maximum number of successors to return
     * @return the successor words ordered by descending bigram count, in canonical case
     */
    fun nextWords(previousWord: String, limit: Int): List<String> = emptyList()
    
    /**
     * D-246: the stored, personal-only trigram count for the sequence [previousPreviousWord] ->
     * [previousWord] -> [word], or 0 when unknown/never observed.
     * 
     * @param previousPreviousWord the word committed two positions before
     * @param previousWord the word committed immediately before
     * @param word the following word
     * @return the stored trigram count, or 0 when unknown
     */
    fun trigramFrequency(previousPreviousWord: String, previousWord: String, word: String): Long = 0L
    
    /**
     * D-429: [trigramFrequency]'s own last-touched timestamp alongside its count - same purpose as
     * [learnedBigramWithTimestamp], for the trigram table. The default returns null (no trigram data
     * source, mirroring [trigramFrequency]'s own default); both concrete stores override it.
     *
     * @param previousPreviousWord the word committed two positions before
     * @param previousWord the word committed immediately before
     * @param word the following word
     * @return the count and its last-touched epoch millis, or null when never observed
     */
    fun trigramWithTimestamp(previousPreviousWord: String, previousWord: String, word: String): LearnedNgram? = null
    
    /**
     * D-246: S-07's own two-word-context lookup, mirroring [nextWords]'s single-word one - the most
     * frequent successor words of the [previousPreviousWord] -> [previousWord] pair by personal trigram
     * count, in canonical case. The default returns none (no trigram data source); the two concrete
     * stores override it with a trigram lookup.
     * 
     * @param previousPreviousWord the word committed two positions before (case-insensitive)
     * @param previousWord the word committed immediately before (case-insensitive)
     * @param limit the maximum number of successors to return
     * @return the successor words ordered by descending trigram count, in canonical case
     */
    fun nextWordsTrigram(previousPreviousWord: String, previousWord: String, limit: Int): List<String> = emptyList()
    
    /**
     * D-694 (LLM Integration): the words the user has put after a context so far. Only the user's own text counts, not the dictionary.
     *
     * @param previousPreviousWord the word two positions before (case-insensitive), or null if only the word before counts
     * @param previousWord the word before (case-insensitive)
     * @param limit the maximum number of words
     *
     * @return the words in canonical case, the most frequent one first
     */
    fun learnedFollowers(previousPreviousWord: String?, previousWord: String, limit: Int): List<String> = emptyList()
    
    /**
     * @param word the word to look up
     * @return the unigram frequency, or 0 when unknown
     */
    fun frequencyOf(word: String): Long
    
    /**
     * @param word the word to check
     * @return true if the word exists as a unigram
     */
    fun isKnownWord(word: String): Boolean
    
    /**
     * @param word the word to look up
     * @return the part-of-speech tags, or an empty set when unknown/unannotated
     */
    fun partsOfSpeech(word: String): Set<PartOfSpeech>
    
    /**
     * D-214: [word]'s merged bundled+learned entry (frequency and part-of-speech together) from a single
     * lookup - both concrete stores already assemble this internally to answer [isKnownWord]/[frequencyOf]/
     * [partsOfSpeech] individually; exposed directly for a caller that needs more than one fact about the
     * *same* word (e.g. [TokenRepair]'s own split-candidate gate), which would otherwise re-fetch this
     * identical row three or four times over, once per fact, each its own store round-trip. Those three
     * methods keep their own simpler single-fact shape for callers that only ever need one.
     * 
     * @param word the word to look up
     * @return the merged entry, or null when [word] is not known in either source
     */
    fun entryOf(word: String): WordEntry?
    
    /**
     * @return every known word in canonical case (used by the single-edit autocorrect search)
     */
    fun allKnownWords(): List<String>
    
    /**
     * A bounded candidate set for the single-edit autocorrect of [token], so callers never scan the
     * whole lexicon on every keystroke. An edit-distance-1 match shares [token]'s first character and
     * differs in length by at most one, so a store may return just those; the caller still applies the
     * exact edit-distance test. The default implementation returns the whole lexicon (fine for the small
     * in-memory store used in tests); the SQLite store overrides it with an indexed query.
     * 
     * @param token the (case-insensitive) typed token being corrected
     * @return a superset of the edit-distance-1 words, in canonical case
     */
    fun correctionCandidates(token: String): List<String> = allKnownWords()
    
    /**
     * A bounded candidate set for the correction of [token] that also searches the additional first-character
     * buckets in [firstChars] (D-38): the token's keyboard-neighbour and umlaut-variant initial letters, so a
     * first-key typo (`eerden` -> `werden`) or a missing initial umlaut (`Uberblick` -> `Überblick`) can be
     * found. The default ignores [firstChars] (fine for the small in-memory store, which returns the whole
     * lexicon); the SQLite store overrides it with one indexed query per bucket.
     * 
     * @param token the (case-insensitive) typed token being corrected
     * @param firstChars the initial letters to search (should include the token's own first character)
     * @return a superset of the in-budget correction candidates, in canonical case
     */
    fun correctionCandidates(token: String, firstChars: Set<Char>): List<String> = correctionCandidates(token)
    
    /**
     * D-197: every word matching [token]'s length/first-character window - unlike [correctionCandidates],
     * never frequency-truncated. [de.froehlichmedia.adaptkey.dictionary.DictionarySuggestionProvider.diacriticRestoration]
     * needs this because its own per-candidate test (an umlaut/ß-fold equality check) is a cheap exact-match
     * string comparison, not the weighted edit-distance search [correctionCandidates]' frequency budget exists
     * to keep affordable on the per-keystroke hot path - so completeness matters far more here than staying
     * small, and a rare but correctly-spelled word (e.g. a low-frequency umlaut word crowded out by hundreds
     * of more common same-bucket entries) must not be silently excluded before diacritic restoration ever gets
     * to compare it. The default implementation is identical to [correctionCandidates] (fine for the small
     * in-memory store, which is never frequency-truncated to begin with); the SQLite store overrides it with
     * an unbounded version of the same indexed bucket query.
     * 
     * @param token the (case-insensitive) typed token being corrected
     * @param firstChars the initial letters to search (should include the token's own first character)
     * @return every candidate in the length/first-character window, in canonical case
     */
    fun diacriticCandidates(token: String, firstChars: Set<Char>): List<String> = correctionCandidates(token, firstChars)
    
    /**
     * Adds [word] to the blacklist under [category] (A-04), recording D-488 provenance.
     *
     * An already-existing row for the same word keeps its original provenance - only its category is
     * updated. This is what makes the idempotent per-start D-278 confusables seed
     * ([BlacklistOrigin.BUNDLED_SEED]) unable to clobber when/how a row actually came to be, and a
     * repeat gesture unable to reset an entry's age. A row removed via [unblacklist] is gone outright,
     * so a later re-add starts a fresh provenance.
     *
     * The defaults exist for tests and legacy call shapes only - every production write site passes
     * its real origin and timestamp explicitly.
     *
     * @param word the word to exclude
     * @param category the blacklist category
     * @param origin D-488: how this entry came to be (see [BlacklistOrigin])
     * @param addedAtMillis D-488: when the entry was written (epoch millis)
     */
    fun blacklist(
        word: String,
        category: BlacklistCategory,
        origin: BlacklistOrigin = BlacklistOrigin.UNKNOWN,
        addedAtMillis: Long = 0L
    )
    
    /**
     * D-488: [word]'s blacklist row together with its provenance, or null when the word is not
     * blacklisted.
     *
     * @param word the word to look up
     * @return the entry (origin [BlacklistOrigin.UNKNOWN] and timestamp 0 for a pre-D-488 row), or null
     */
    fun blacklistEntry(word: String): BlacklistEntry?
    
    /**
     * D-488: every blacklist row with its provenance, for the Blacklist editor's per-entry info popup.
     *
     * @return all entries, unordered
     */
    fun blacklistedEntries(): List<BlacklistEntry>
    
    /**
     * Removes [word] from the blacklist if present.
     * 
     * @param word the word to re-admit
     */
    fun unblacklist(word: String)
    
    /**
     * @param word the word to check
     * @return true if the word is blacklisted
     */
    fun isBlacklisted(word: String): Boolean
    
    /**
     * @param word the word to look up
     * @return the blacklist category, or null when the word is not blacklisted
     */
    fun blacklistCategory(word: String): BlacklistCategory?
    
    /**
     * Lists all currently blacklisted words (A-04 / C-05), e.g. for the settings editor.
     * 
     * @return the blacklisted words in their stored (lower-cased) key form, sorted alphabetically
     */
    fun blacklistedWords(): List<String>
    
    /**
     * D-606: adds a *casing-scoped* blacklist entry for the exact surface [surface] - the one
     * rejected spelling and nothing else. Where [blacklist] folds every key to lowercase (so a row
     * written for "Fröhlich" also suppresses "fröhlich"), this table matches case-sensitively by
     * design: blacklisting "Fröhlich" must never touch the bundled stock word "fröhlich", whose
     * readings, suggestions and next-word context keep working untouched. The only consumer is the
     * learning pipeline's promotion gate ([isCasingBlacklisted]) - a rejected surface can never be
     * promoted again, while every folded lookup ([isBlacklisted] and its ~22 call sites across
     * corrections, suggestions and glide) deliberately never consults this table.
     *
     * The provenance contract mirrors [blacklist]'s own: an already-existing row for the same exact
     * surface keeps its original origin/timestamp.
     *
     * @param surface the exact rejected spelling (e.g. "Fröhlich"); stored as-is
     * @param origin D-488-style provenance (see [BlacklistOrigin]) - the D-606 chip writes
     *        [BlacklistOrigin.CAPS_REJECT]
     * @param addedAtMillis when the entry was written (epoch millis)
     */
    fun blacklistCasing(
        surface: String,
        origin: BlacklistOrigin = BlacklistOrigin.UNKNOWN,
        addedAtMillis: Long = 0L
    )
    
    /**
     * D-606: [surface]'s casing-scoped row together with its provenance, or null when that exact
     * surface was never rejected. Purely exact-match: a query for "fröhlich" answers false even when
     * "Fröhlich" is rejected, and vice versa.
     *
     * @param surface the exact surface to look up
     * @return the entry, or null
     */
    fun casingBlacklistEntry(surface: String): BlacklistEntry?
    
    /**
     * D-606: every casing-scoped row, for the Blacklist editor (which lists them alongside the
     * folded entries, under their exact surface, so a rejected "Fröhlich" is findable and removable
     * there - removing it re-admits the surface to the learning pipeline).
     *
     * @return all entries, unordered; [BlacklistEntry.word] carries the exact surface
     */
    fun casingBlacklistedEntries(): List<BlacklistEntry>
    
    /**
     * D-606: removes the casing-scoped entry for the exact [surface], re-admitting it to the learning
     * pipeline. Exact-match like every method in this family - a folded [unblacklist] call with the
     * lowercase spelling never touches a casing row.
     *
     * @param surface the exact surface to re-admit
     */
    fun unblacklistCasing(surface: String)
    
    /**
     * D-606: whether the exact [surface] carries a casing-scoped rejection - the promotion gate's
     * only question. Never folds, and never consults the folded blacklist table: the stock word's
     * own readings stay live regardless of what happened to the capitalized spelling.
     *
     * @param surface the exact surface to check
     * @return true when that exact spelling was rejected via [blacklistCasing]
     */
    fun isCasingBlacklisted(surface: String): Boolean
    
    /**
     * @return true if no unigrams are stored yet (used to decide whether to seed)
     */
    fun isEmpty(): Boolean
    
    /**
     * A counter that changes after every write to the words, learned words, n-grams or word blacklist,
     * so callers can cache results derived from those and drop them once the store changed. Writes to
     * the casing blacklist and the pending-blacklist marks do not move it. Readable from any thread.
     *
     * @return the current write generation, or [UNTRACKED_GENERATION] when the store does not track
     *         writes (callers must then not cache)
     */
    fun writeGeneration(): Long = UNTRACKED_GENERATION
    
    /**
     * Refreshes in-memory read caches that another writer may have made stale. Blocking; call it off the
     * main thread.
     */
    fun warmCaches() {}
    
    /**
     * Runs [block] (a group of writes, possibly with the reads they depend on) as one transaction where
     * the store supports it, so a learn's several row writes commit once. Call it from the single
     * dictionary writer thread only.
     *
     * @param block the writes to group
     * @return [block]'s result
     */
    fun <T> inWriteTransaction(block: () -> T): T = block()
    
    /**
     * Whether reads may run on background threads while another thread writes. Callers keep work on a
     * store that is not (the in-memory bootstrap store) on the main thread.
     */
    val isThreadSafe: Boolean
        get() = false
    
    companion object {
        /** [writeGeneration]'s value for a store that does not track its writes. */
        const val UNTRACKED_GENERATION = -1L
    }
}
