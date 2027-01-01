// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.language

import de.froehlichmedia.adaptkey.dictionary.CompoundSplit
import de.froehlichmedia.adaptkey.suggestion.SoundAlikeLetters

/**
 * D-410: the seam between language-agnostic core logic and the handful of genuinely language-specific
 * grammar/orthography rules this app implements - today exclusively German (A-05's inseparable-prefix and
 * feminine-agent-suffix split vetoes, D-116/D-115/D-125/D-252's compound/verb/adjective morphology
 * protections, S-08's "Uhr" time suggestion, A-04's bundled cross-language-confusables blacklist, A-12/
 * D-320's decimal-comma digit gluing). Before D-410 each of these lived as an unconditional global `object`
 * singleton, applied identically regardless of which language was actually active - see AdaptKey-History.md
 * D-410 for the full design discussion (including what was deliberately left out of this pass and why).
 * 
 * [LanguageRulesRegistry.rulesFor] resolves the instance for a given [Language], mirroring
 * [de.froehlichmedia.adaptkey.keyboard.LayoutRegistry]'s existing `Map<Language, X>` pattern. A language
 * without its own real implementation gets [NoOpLanguageRules] - every check below defaults to "does not
 * apply" rather than silently inheriting another language's grammar.
 */
interface LanguageRules {
    
    /**
     * A-05 / D-249: whether [candidate] must be rejected outright as the left half of a word split - a
     * known inseparable verb prefix (or similar) that is not, itself, a genuinely common standalone word.
     * 
     * @param candidate the lower-cased left half being considered
     * @param frequency [candidate]'s own standalone dictionary frequency, for the exemption check
     */
    fun blocksAsSplitPrefix(candidate: String, frequency: Long): Boolean
    
    /**
     * A-05 / D-261: whether [rightHalf] must be rejected as the right half of a word split because
     * [leftHalf] is a plausible agent-noun stem whose genuine feminine form is [rightHalf] glued on, not a
     * real two-word split.
     * 
     * @param rightHalf the lower-cased right half being considered
     * @param leftHalf the lower-cased left half being considered
     * @param leftIsNoun whether [leftHalf] itself resolves to a noun in the active dictionary
     */
    fun blocksAsFeminineAgentException(rightHalf: String, leftHalf: String, leftIsNoun: Boolean): Boolean
    
    /**
     * A-05 / D-404-followup: whether [candidate] must be rejected as the left half of a word split when
     * [rightIsNoun] - a known compound-forming particle/adverb (e.g. "schon" in "Schonfenster") that,
     * unlike [blocksAsSplitPrefix]'s inseparable verb prefixes, is also a perfectly ordinary standalone
     * word on its own, so it must not be blocked unconditionally - only when immediately glued to a noun,
     * the shape a genuine German compound takes ("schon gut" - "schon" followed by something that is not
     * a noun - must still split normally).
     * 
     * @param candidate the lower-cased left half being considered
     * @param rightIsNoun whether the right half resolves to a noun in the active dictionary
     */
    fun blocksAsCompoundPrefix(candidate: String, rightIsNoun: Boolean): Boolean
    
    /**
     * D-115 / D-125: whether [token] is a plausible regular verb inflection of a known infinitive, so it
     * must never be silently corrected or split.
     * 
     * @param isKnownWord looks up whether a candidate reconstructed infinitive is a known dictionary word
     */
    fun isPlausibleVerbInflection(token: String, isKnownWord: (String) -> Boolean): Boolean
    
    /**
     * D-252: whether [token] is a plausible regular adjective comparative/superlative of a known positive,
     * so it must never be silently corrected or split.
     * 
     * @param isPlausiblePositive whether a candidate reconstructed stem is a plausible positive adjective
     */
    fun isPlausibleAdjectiveComparative(token: String, isPlausiblePositive: (String) -> Boolean): Boolean
    
    /**
     * D-116: attempts to recognise [token] as a compound-word split (suggestion only, A-08).
     * 
     * @param isKnownNoun looks up whether a candidate first part is a known dictionary noun
     * @param resolveRest looks up whether a candidate remainder is itself acceptable
     */
    fun splitCompound(token: String, isKnownNoun: (String) -> Boolean, resolveRest: (String) -> String?): CompoundSplit.Result?
    
    /**
     * S-08 / D-137: the word to suggest after a typed time (`HH:MM `).
     * 
     * @return the suggestion word, or null when this language has no such convention
     */
    fun timeSuggestionWord(): String?
    
    /**
     * A-04 / D-176: the bundled cross-language-confusables/pre-reform-spelling blacklist seeded into this
     * language's own store on install.
     * 
     * @return the words to seed, or empty when this language curates no such list (see
     *         AdaptKey-Progress.md's own open TODO: only German has one today)
     */
    fun bundledConfusablesBlacklist(): Set<String>
    
    /**
     * A-12 / D-320: whether a digit right after this language's own sentence-punctuation auto-space, where
     * the punctuation was a comma, glues onto it as a decimal separator rather than confirming the space -
     * true only for a language whose own decimal convention uses a comma.
     */
    fun decimalCommaGluesDigits(): Boolean
    
    /**
     * D-688 (Dictionary Word Forms): the spelling under which the dictionary has [word]. Turkish and Azerbaijani pair I with ı and İ with i;
     * the usual rule would look for "irak" when "Irak" was typed, and correct it to "orak".
     */
    fun lowercase(word: String): String = word.lowercase()
    
    /**
     * D-688 (Dictionary Word Forms): whether the lower-cased [token] is a name with an ending this language attaches after an apostrophe
     * ("ankara'da"). Such a word is right although no dictionary has it: it is neither corrected nor split.
     */
    fun isNameWithEnding(token: String): Boolean = false
    
    /**
     * D-688 (Dictionary Word Forms): the endings that complete the lower-cased [token], a name whose apostrophe has just been typed.
     * 
     * @return the name and its endings, the most common first; null if the language has no such endings or none fits
     */
    fun nameEndings(token: String): NameEndings? = null
    
    /**
     * D-503-followup: this language's own function words (articles, determiners, prepositions,
     * conjunctions) after which D-503's n-gram pinning is switched off entirely. An n-gram continuation
     * of such a word carries almost no information about the continuation's *identity* - the
     * distribution after an article or a preposition is near-flat over a huge vocabulary - so the
     * pinned leading slots there are corpus/usage noise ("der" -> "Stadt"), not the personal signal
     * D-503 exists for ("Liebe" -> "Gäste"). The gate is deliberately *left-side* (it asks about the
     * PREVIOUS word, never about the continuation) so it covers the bundled tables, the learned
     * bigram/trigram tables and the Stupid Backoff blend alike: learned article continuations
     * accumulate without bound during ordinary use (no decay exists for n-grams), which is exactly the
     * flood this list prevents. The continuations themselves are untouched - they keep surfacing
     * through the ordinary frequency ranking (and the blank-slate prediction), and [score]'s D-366
     * bigram bonus keeps applying; only the *pinning* is suppressed.
     * 
     * Matched case-insensitively and umlaut-folded by the caller (the same diacritic fold the typed
     * token goes through), so "Der" at a sentence start gates the same as "der". Pronouns are
     * deliberately not part of this concept ("ich" -> "bin/habe" is a genuine, informative signal).
     * 
     * @return the function words, lower-cased; empty when this language curates no list, in which case
     *         D-503's pinning applies unconditionally (the pre-followup behaviour)
     */
    fun pinnedContinuationStopwords(): Set<String> = emptySet()
    
    /**
     * D-694: the words with which the mini-LLM is asked for the case of the next word.
     *
     * @return the probe words, or null for a language in which the words keep their form (the default)
     */
    fun caseProbe(): CaseProbe? = null
    
    /**
     * D-697: how clearly the mini-LLM has to prefer another word of nearly the same glide shape, as a difference of log
     * probabilities, see [de.froehlichmedia.adaptkey.glide.GlideChoice]. The model knows the languages differently well.
     *
     * @return the measured lead, or null where the choice does not find more of the meant words or has not been measured
     */
    fun llmGlideLead(): Float? = null
    
    /**
     * D-697: how much more likely than the typed word a correction has to be for the mini-LLM to let it pass, as a difference of
     * log probabilities, see [de.froehlichmedia.adaptkey.prediction.AutocorrectBrake]. A larger lead keeps more right words, but
     * also more typing errors.
     *
     * @return the measured lead, or null where too many typing errors would stay or nothing has been measured
     */
    fun llmBrakeLead(): Float? = null
    
    /**
     * D-698: whether the mini-LLM may choose among several corrections that are equally close to the typed word, see
     * [de.froehlichmedia.adaptkey.prediction.AutocorrectBrake.choose]. Only used together with [llmBrakeLead].
     *
     * @return true where the measurement found more right corrections and hardly any wrong ones
     */
    fun llmChoosesCorrection(): Boolean = false
    
    /**
     * D-687: whether a foreign word one slip away from a common word of this language may be corrected, see
     * [de.froehlichmedia.adaptkey.suggestion.ForeignNearMiss].
     *
     * @return true where the word pairs have been reviewed
     */
    fun correctsForeignNearMisses(): Boolean = false
    
    /**
     * D-724: the letters this language writes for the same sound. Swapping them in an unknown word counts as little as a
     * neighbouring key.
     *
     * @return the pairs; only ones whose letters can really be mistaken for each other, not merely ones a dictionary could repair
     */
    fun soundAlikeLetters(): SoundAlikeLetters = SoundAlikeLetters.NONE
    
    /**
     * @return D-687: words that were on [bundledConfusablesBlacklist] in earlier versions and have to disappear from existing
     *         installations
     */
    fun retiredConfusablesBlacklist(): Set<String> = emptySet()
}

/** D-410: the default - no language-specific grammar/orthography rule applies. */
object NoOpLanguageRules : LanguageRules {
    override fun blocksAsSplitPrefix(candidate: String, frequency: Long): Boolean = false
    override fun blocksAsFeminineAgentException(rightHalf: String, leftHalf: String, leftIsNoun: Boolean): Boolean = false
    override fun blocksAsCompoundPrefix(candidate: String, rightIsNoun: Boolean): Boolean = false
    override fun isPlausibleVerbInflection(token: String, isKnownWord: (String) -> Boolean): Boolean = false
    override fun isPlausibleAdjectiveComparative(token: String, isPlausiblePositive: (String) -> Boolean): Boolean = false
    override fun splitCompound(token: String, isKnownNoun: (String) -> Boolean, resolveRest: (String) -> String?): CompoundSplit.Result? = null
    override fun timeSuggestionWord(): String? = null
    override fun bundledConfusablesBlacklist(): Set<String> = emptySet()
    override fun decimalCommaGluesDigits(): Boolean = false
}

/**
 * D-410: resolves each [Language]'s own [LanguageRules] - mirrors
 * [de.froehlichmedia.adaptkey.keyboard.LayoutRegistry]'s identical `Map<Language, X>` shape.
 */
object LanguageRulesRegistry {
    
    private val RULES: Map<Language, LanguageRules> = mapOf(
        Language.GERMAN to GermanRules,
        Language.ENGLISH to EnglishRules,
        Language.GREEK to GreekRules,
        Language.FRENCH to FrenchRules,
        Language.SPANISH to SpanishRules,
        Language.PORTUGUESE to PortugueseRules,
        Language.ITALIAN to ItalianRules,
        Language.DUTCH to DutchRules,
        Language.POLISH to PolishRules,
        Language.TURKISH to TurkishRules,
        Language.SWEDISH to SwedishRules,
        Language.NORWEGIAN to NorwegianRules,
        Language.DANISH to DanishRules,
        Language.FINNISH to FinnishRules,
        Language.CZECH to CzechRules,
        Language.SLOVAK to SlovakRules,
        Language.HUNGARIAN to HungarianRules,
        Language.ROMANIAN to RomanianRules,
        Language.CROATIAN to CroatianRules,
        Language.BOSNIAN to BosnianRules,
        Language.SERBIAN to SerbianRules,
        Language.ESTONIAN to EstonianRules,
        Language.LATVIAN to LatvianRules,
        Language.LITHUANIAN to LithuanianRules,
        Language.INDONESIAN to IndonesianRules,
        Language.MALAY to MalayRules,
        Language.SWAHILI to SwahiliRules,
        Language.TAGALOG to TagalogRules,
        Language.RUSSIAN to RussianRules,
        Language.UKRAINIAN to UkrainianRules,
        Language.AZERBAIJANI to AzerbaijaniRules,
        Language.UZBEK to UzbekRules,
        Language.SLOVENIAN to SlovenianRules
    )
    
    /**
     * @param language a keyboard-typing language
     * @return its own [LanguageRules], or [NoOpLanguageRules] for a language without any real
     *         implementation yet
     */
    fun rulesFor(language: Language): LanguageRules = RULES[language] ?: NoOpLanguageRules
}

/**
 * @property name the name before the apostrophe, as typed
 * @property endings the endings that fit it, without the apostrophe
 */
data class NameEndings(val name: String, val endings: List<String>)
