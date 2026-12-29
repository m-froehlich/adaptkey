// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.language

import de.froehlichmedia.adaptkey.dictionary.CompoundSplit

/**
 * D-704: the Slovenian [LanguageRules] implementation. The word forms come from the reference lexicon Sloleks and are part of the
 * pack's data. The hooks for German compounds and inflection have no Slovenian equivalent.
 */
object SlovenianRules : LanguageRules {
    
    override fun blocksAsSplitPrefix(candidate: String, frequency: Long): Boolean = false
    
    override fun blocksAsFeminineAgentException(rightHalf: String, leftHalf: String, leftIsNoun: Boolean): Boolean = false
    
    override fun blocksAsCompoundPrefix(candidate: String, rightIsNoun: Boolean): Boolean = false
    
    override fun isPlausibleVerbInflection(token: String, isKnownWord: (String) -> Boolean): Boolean = false
    
    override fun isPlausibleAdjectiveComparative(token: String, isPlausiblePositive: (String) -> Boolean): Boolean = false
    
    override fun splitCompound(token: String, isKnownNoun: (String) -> Boolean, resolveRest: (String) -> String?): CompoundSplit.Result? = null
    
    /** "Ob 15. uri" has the word in front of the time or in a form that depends on the sentence, so nothing is suggested behind it. */
    override fun timeSuggestionWord(): String? = null
    
    override fun bundledConfusablesBlacklist(): Set<String> = emptySet()
    
    /** Slovenian writes decimals with a comma ("3,14"). */
    override fun decimalCommaGluesDigits(): Boolean = true
    
    /** A masculine and a feminine noun; a neuter one helps little more and would take the phone longer. */
    override fun caseProbe(): CaseProbe = CASE_PROBE
    
    private val CASE_PROBE = CaseProbe(nouns = listOf("prijatelj", "knjiga"), adjective = "nov", keepsOtherForms = true)
    
    override fun llmBrakeLead(): Float = 2f
}
