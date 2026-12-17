// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.language

import de.froehlichmedia.adaptkey.dictionary.AdjectiveInflection
import de.froehlichmedia.adaptkey.dictionary.CompoundSplit
import de.froehlichmedia.adaptkey.dictionary.RegularVerbInflection
import de.froehlichmedia.adaptkey.suggestion.Umlaut

/**
 * D-410: the German [LanguageRules] implementation - consolidates every genuinely German-specific
 * grammar/orthography rule this app implements today. Previously scattered across [TokenRepair]'s own
 * companion object, [de.froehlichmedia.adaptkey.AdaptKeyService]'s own constants, and unconditional calls
 * into [CompoundSplit]/[RegularVerbInflection]/[AdjectiveInflection] regardless of the active language - see
 * [LanguageRules]'s own KDoc and AdaptKey-History.md D-410 for the full background.
 */
object GermanRules : LanguageRules {
    
    override fun blocksAsSplitPrefix(candidate: String, frequency: Long): Boolean {
        return candidate in INSEPARABLE_PREFIXES && frequency <= PREFIX_COMMON_WORD_FREQUENCY_CEILING
    }
    
    override fun blocksAsFeminineAgentException(rightHalf: String, leftHalf: String, leftIsNoun: Boolean): Boolean {
        if (rightHalf != FEMININE_AGENT_SUFFIX || !leftIsNoun) {
            return false
        }
        if (leftHalf.endsWith(FEMININE_ER_SUFFIX)) {
            return true
        }
        return Umlaut.unfoldCandidates(leftHalf).any { it in FEMININE_AGENT_NOUN_STEMS }
    }
    
    override fun blocksAsCompoundPrefix(candidate: String, rightIsNoun: Boolean): Boolean {
        return rightIsNoun && candidate in COMPOUND_FORMING_PARTICLES
    }
    
    override fun isPlausibleVerbInflection(token: String, isKnownWord: (String) -> Boolean): Boolean {
        return RegularVerbInflection.isPlausibleInflection(token, isKnownWord)
    }
    
    override fun isPlausibleAdjectiveComparative(token: String, isPlausiblePositive: (String) -> Boolean): Boolean {
        return AdjectiveInflection.isPlausibleComparative(token, isPlausiblePositive)
    }
    
    override fun splitCompound(token: String, isKnownNoun: (String) -> Boolean, resolveRest: (String) -> String?): CompoundSplit.Result? {
        return CompoundSplit.split(token, isKnownNoun, resolveRest)
    }
    
    override fun timeSuggestionWord(): String = TIME_SUGGESTION_WORD
    
    override fun bundledConfusablesBlacklist(): Set<String> = BUNDLED_CONFUSABLES_BLACKLIST
    
    override fun decimalCommaGluesDigits(): Boolean = true
    
    /**
     * D-503-followup: German's function words after which D-503's n-gram pinning is switched off
     * entirely - see [LanguageRules.pinnedContinuationStopwords] for the mechanism and the rationale.
     * 
     * Scope, fixed in the round's discussion with the user (Variant B, the *left-side* gate):
     * definite/indefinite/negative articles and their inflections, the demonstrative determiner family,
     * the common prepositions (including the fused contractions "im"/"am"/"zum"/"zur"/"ins"/"ans"/
     * "vom"/"beim") and the coordinating/subordinating conjunctions. Grounded in the real bundled
     * `bigram.tsv`, not guessed: the top continuations after "der"/"die"/"das" are corpus-generic
     * Wikipedia-register nouns ("Stadt", "Zeit", "Gebiet"), and after "und" the entire top-8 are
     * function words themselves ("die", "der", "in", "das", "den", "dem", "im", "eine") - exactly the
     * flood the gate removes from the pinned slots.
     * 
     * Deliberately NOT on the list, both the user's own call: personal pronouns ("ich" -> "bin/habe"
     * is a genuine, informative signal - measured top counts after "ich" are an order of magnitude
     * below the articles', 306 vs. 13,868, so no flood shape exists there) and the possessive
     * determiners ("mein"/"dein"/... - "mein Schatz" is personal signal D-503 is meant to surface,
     * and their continuation counts are far too low to flood). Both are extend-as-real-cases-turn-up
     * decisions, like [COMPOUND_FORMING_PARTICLES]'s own precedent. The corpus/learned n-gram tables
     * themselves are untouched - only the pinning is gated.
     */
    override fun pinnedContinuationStopwords(): Set<String> = PINNING_STOPWORDS
    
    /**
     * D-654 round 9: the German genitive CASE KEYS - the determiners, possessives and prepositions
     * whose presence before the slot commits the following noun to the genitive. The casus
     * engine's deterministic machine reads this set (the collapse mechanic: a delivered (base,
     * genitive) pair collapses to the genitive form at the base's own slot - the base leaves the
     * bar). Per-language data, NOT hardcoded code: every language carries its own case-key
     * inventory (English's genitive is the preceding-word clitic "'s" - no following-noun
     * inflection, so an empty set is the honest answer there); the machine grows row by row as
     * language-pack data. Stored lower-cased; the caller matches case-insensitively.
     *
     * The inventory: the masculine/neuter genitive determiners ("des", "eines" - the article
     * family), the possessive determiners in their masculine/neuter genitive form ("meines
     * Vaters"), the demonstrative/relative genitive ("dessen"), and the genitive prepositions
     * ("wegen des Wetters", "trotz des Regens" - each unambiguously genitive). Deliberately NOT
     * in the set: "der" (feminine genitive and plural - the following noun does not inflect, and
     * the ambiguous readings would need the noun's own gender to resolve), "den" (accusative
     * masculine singular vs dative plural - ambiguous, the dative-plural row needs its own
     * disambiguation), and "dem" (dative).
     */
    override fun genitiveCaseKeys(): Set<String> = GENITIVE_CASE_KEYS
    
    private val GENITIVE_CASE_KEYS = setOf(
        // The definite article, masculine/neuter genitive.
        "des",
        // The indefinite article and possessive determiners, masculine/neuter genitive.
        "eines", "meines", "deines", "seines", "ihres", "eures", "unseres",
        // The demonstrative/relative genitive.
        "dessen", "deren",
        // The genitive prepositions - each unambiguously genitive.
        "wegen", "trotz", "während", "aufgrund", "infolge", "anstatt", "anlässlich",
        "bezüglich", "hinsichtlich", "ungeachtet", "außerhalb", "innerhalb", "oberhalb",
        "unterhalb", "inmitten", "jenseits", "diesseits", "unweit"
    )
    
    /**
     * D-503-followup: see [pinnedContinuationStopwords]. Stored lower-cased; the caller matches
     * umlaut-folded, so the "ü" in "für"/"über" is folded away the same way the typed text is.
     */
    private val PINNING_STOPWORDS = setOf(
        // Definite articles.
        "der", "die", "das",
        // Indefinite articles, all inflected forms.
        "ein", "eine", "einen", "einem", "einer", "eines",
        // Negative article, all inflected forms.
        "kein", "keine", "keinen", "keinem", "keiner", "keines",
        // Demonstrative determiner family.
        "dieser", "diese", "dieses", "diesem", "diesen",
        // Prepositions.
        "in", "an", "auf", "mit", "von", "zu", "bei", "nach", "aus", "vor",
        "über", "unter", "durch", "für", "um", "ohne", "gegen", "zwischen", "seit", "bis", "ab",
        // Fused preposition-article contractions.
        "im", "am", "zum", "zur", "ins", "ans", "vom", "beim",
        // Coordinating and subordinating conjunctions ("als" comparative included, "wie" deliberately
        // not - its interrogative reading dominates and its continuations are informative verbs).
        "und", "oder", "aber", "sondern", "denn", "sowie",
        "dass", "weil", "ob", "wenn", "bevor", "nachdem", "obwohl", "als"
    )
    
    /**
     * D-249: the German inseparable verb prefixes and productive negation/intensifying prefixes that
     * must never be accepted as the left half of a split - splitting either off is "so gut wie immer
     * falsch" (user's own assessment), e.g. "unglücklich" -> "un glücklich", "widersagen" -> "wider
     * sagen". Confirmed against the real dict_de.tsv, not guessed: several of these (e.g. "widersagen",
     * "entkoppeln") are not themselves dictionary entries while both the bare prefix ("wider", freq 598)
     * and the remaining stem ("sagen", freq 775) individually clear
     * [de.froehlichmedia.adaptkey.dictionary.TokenRepair.MIN_SPLIT_HALF_FREQUENCY] and neither is tagged a
     * noun, so [de.froehlichmedia.adaptkey.dictionary.TokenRepair]'s pre-existing gates alone do not catch
     * this shape. Deliberately excludes the Wechselpräfixe (über-/um-/durch-/unter-/voll-/hinter-/wieder-) -
     * each of those is also, itself, a common standalone German preposition/adverb/adjective (e.g. "wieder
     * holen" vs. "wiederholen" is the textbook case), so blocking them here would reject far more
     * genuine two-word missed-space splits than the compound-prefix false positives it would prevent -
     * left out deliberately, not merely forgotten.
     */
    private val INSEPARABLE_PREFIXES = setOf("ver", "zer", "ent", "emp", "be", "ge", "miss", "er", "un", "ur", "wider")
    
    /**
     * D-249: a member of [INSEPARABLE_PREFIXES] is exempted from the prefix-block rule entirely once its
     * own standalone dictionary frequency exceeds this ceiling - "er" (the personal pronoun, frequency
     * 120,975 in dict_de.tsv, by two-plus orders of magnitude the most frequent entry among the set) is
     * the one confirmed case: blocking it unconditionally would reject far more genuine two-word missed-
     * space splits (e.g. "erkommt" -> "er kommt") than the rare compound-verb false positive it would
     * catch. The other three dictionary hits in the set ("ver" 131, "ge" 250, "wider" 598) sit well below
     * this ceiling and are blocked normally; the remaining seven prefixes are not dictionary entries at
     * all (frequency 0) and are blocked unconditionally too. Calibrated against the real dictionary's own
     * frequency gap, not an arbitrary round number.
     */
    const val PREFIX_COMMON_WORD_FREQUENCY_CEILING = 5_000L
    
    /** D-261: the German feminine-agent-noun-forming suffix - see [blocksAsFeminineAgentException]. */
    private const val FEMININE_AGENT_SUFFIX = "in"
    
    /** D-261: the most productive German feminisation ending - see [blocksAsFeminineAgentException]. */
    private const val FEMININE_ER_SUFFIX = "er"
    
    /**
     * D-261: common German masculine agent/relation nouns, in their bare (un-umlauted) stem spelling,
     * whose feminine counterpart is formed with "+in" but which do not end in [FEMININE_ER_SUFFIX] - see
     * [blocksAsFeminineAgentException]. Calibrated, not exhaustive.
     */
    private val FEMININE_AGENT_NOUN_STEMS = setOf(
        "arzt", "chef", "koch", "nachbar", "student", "freund", "patient",
        "präsident", "polizist", "journalist", "könig", "graf", "gott"
    )
    
    /**
     * D-404-followup: common German adverbs/particles that frequently form the first element of a
     * compound noun ("Schonfenster", "Hochhaus", "Volltreffer", "Fernglas") - unlike D-249's
     * [INSEPARABLE_PREFIXES], each of these is also an entirely ordinary standalone word, so
     * [blocksAsCompoundPrefix] only ever blocks them when the right half is itself a noun: an uninflected
     * adjective/adverb glued directly onto a noun with nothing else in between is essentially always this
     * compound shape, never a genuine German phrase (normal phrase syntax requires an inflected ending
     * before a noun, e.g. "volles Glas", never bare "voll Glas"). Confirmed against the real repro
     * ("schon" `OTHER`, freq 11,685 - far too common for [PREFIX_COMMON_WORD_FREQUENCY_CEILING]'s own
     * exemption to help here, and rightly so: unlike D-249's verb prefixes, this rule was never meant to
     * exempt a common candidate, only to scope *when* it applies). Curated by hand, not algorithmically
     * derived - see [blocksAsCompoundPrefix]'s own KDoc for why no clean formal signal (bigram absence,
     * candidate length) reliably tells a genuine two-word phrase apart from this compound shape; not
     * claimed to be exhaustive, extend as further real cases turn up.
     */
    private val COMPOUND_FORMING_PARTICLES = setOf(
        "schon", "wohl", "hoch", "tief", "voll", "halb", "fern", "nah", "kaum", "fast"
    )
    
    /** S-08 / D-137: a typed time in German is essentially always followed by this word. */
    private const val TIME_SUGGESTION_WORD = "Uhr"
    
    // D-176/D-181: seeded once per installStores() call into the German store - see
    // AdaptKeyService.knownInOtherLanguage()'s own KDoc for the full reasoning. "aks" (D-172): a genuine
    // bundled English dictionary entry ("AKS", a Wikipedia-derived acronym, freq 18, PROPER_NOUN) was
    // tripping knownInOtherLanguage()'s cross-language shield and blocking "Aks" -> "als" - the identical
    // failure mode as "due"/"sue", fixed the identical way.
    //
    // D-206 (superseded 2026-09-17, see below): pre-1996-spelling-reform relics of otherwise ordinary,
    // high-frequency common words - originally a curated subset of dict_de.tsv's own ß-containing entries,
    // hand-picked (not a blanket rule) by checking each candidate against the real corpus frequencies: kept
    // only where the modern ss-form is the dominant, living spelling in the very same corpus (e.g. "muß"
    // vs. "muss") - never a genuinely modern long-vowel ß word that merely has a rarer Swiss-spelling
    // ss-counterpart present too (e.g. "große"/"grosse", "außerdem"/"ausserdem" - those were never on this
    // list, ß is correct and current there, and this distinction still matters exactly as much now that the
    // rest are gone). Deliberately excluded proper nouns/surnames/place names sharing the same ß-vs-ss shape
    // (e.g. "Keßler", "Reuß", "Elsaß") - a person's or place's own spelling is not an error to silently
    // correct - and excluded two outright coincidental collisions between different words that the naive
    // ß->ss substitution alone cannot tell apart ("Maße" != "Masse", "Buße" != "Busse"). This same curation
    // is exactly what makes the D-473-followup removal below safe: every remaining word on it had already
    // been vetted as "genuinely archaic, never a legitimately-still-current ß word."
    //
    // "daß" moved OFF this list (2026-09-03) as the first case of this exact pattern: explicit user
    // instruction to remove the word from the dictionary entirely instead of merely blacklisting it - kept
    // here would have been redundant once nothing was left in the dictionary to blacklist. "Strasse" (the
    // Swiss ss-spelling of "Straße") got the identical dictionary-removal treatment the same round, for the
    // same reason - it was never on this list at all (Swiss ss-spellings are deliberately not covered by
    // the rule above), so nothing to remove for it here.
    //
    // D-473-followup (2026-09-17): every remaining ß-archaic entry moved off this list too, per the user's
    // own correction of the original D-206 ask - blacklisting was the wrong mechanism throughout, not just
    // for "daß": "sie sollten wirklich aus dem Wörterbuch fliegen... das Wörterbuch muss damit nicht
    // geflutet werden." A blacklisted-but-present row still counts as a real, typeable dictionary word (by
    // design, so quoting old text still worked) - the user's actual intent was that these 24 words should
    // not exist in the dictionary at all any more; anyone who deliberately wants the archaic spelling can
    // teach it to their own personal dictionary instead. Removed from `dictionaries/de/dict.tsv` in the same
    // round (verified first: none of the 24 had any lemma-linked family member of their own to take with
    // them). "due"/"sue"/"ddr"/"aks" are a structurally different case - genuine cross-language/other-typo
    // confusables, not archaic spellings - and stay exactly as they were. D-610 adds "alge"/"maa"/"beete":
    // genuine German words whose casing-repair renames (Alte, Maa, Beste - real substantivized nouns) made
    // them cost-1 silent-pair neighbours of other real words; the pairs are legit-word-vs-legit-word, so the
    // curated waiver is the correct tool (the D-586/D-587 precedent), not a data change.
    private val BUNDLED_CONFUSABLES_BLACKLIST = setOf(
        "due", "sue", "ddr", "aks", "alge", "maa", "beete"
    )
}
