// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.language

import de.froehlichmedia.adaptkey.dictionary.CompoundSplit

/**
 * D-450: the Slovak [LanguageRules] implementation - built via the Language Contribution Guide's own §8
 * pipeline, from the English Wiktionary's own coverage of Slovak (no native edition exists on kaikki.org,
 * confirmed directly - and this particular fallback source turned out the smallest of any language pack this
 * project has built, see `AdaptKey-Progress.md`'s own D-450 entry). Like every other implemented language,
 * only three of the nine hooks are naively fillable: [decimalCommaGluesDigits] and [timeSuggestionWord] are
 * plain locale facts, [bundledConfusablesBlacklist] would reuse a real confusables scan. The remaining six
 * hooks encode German-specific compounding/inflection grammar with no Slovak equivalent implemented yet.
 */
object SlovakRules : LanguageRules {
    
    override fun blocksAsSplitPrefix(candidate: String, frequency: Long): Boolean = false
    
    override fun blocksAsFeminineAgentException(rightHalf: String, leftHalf: String, leftIsNoun: Boolean): Boolean = false
    
    override fun blocksAsCompoundPrefix(candidate: String, rightIsNoun: Boolean): Boolean = false
    
    override fun isPlausibleVerbInflection(token: String, isKnownWord: (String) -> Boolean): Boolean = false
    
    override fun isPlausibleAdjectiveComparative(token: String, isPlausiblePositive: (String) -> Boolean): Boolean = false
    
    override fun splitCompound(token: String, isKnownNoun: (String) -> Boolean, resolveRest: (String) -> String?): CompoundSplit.Result? = null
    
    /** Slovak has no single-word equivalent to German's S-08 "Uhr" convention after a typed time. */
    override fun timeSuggestionWord(): String? = null
    
    /**
     * D-450: deliberately not curated into a blacklist this round - the same "cannot confidently separate a
     * genuine short word from real corpus noise without native fluency" reasoning every other implemented
     * language documents for its own scan applies here too.
     */
    override fun bundledConfusablesBlacklist(): Set<String> = emptySet()
    
    /** Slovak writes decimals with a comma ("3,14"), like every other implemented language here. */
    override fun decimalCommaGluesDigits(): Boolean = true
    
    /** D-698: a masculine and one other noun; more of them would take the phone too long. */
    override fun caseProbe(): CaseProbe = CASE_PROBE
    
    private val CASE_PROBE = CaseProbe(nouns = listOf("muž", "kniha"), adjective = "nový", keepsOtherForms = true)
    
    override fun llmBrakeLead(): Float = 2f
}
