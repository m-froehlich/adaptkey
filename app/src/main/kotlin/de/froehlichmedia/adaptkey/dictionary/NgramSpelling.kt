// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

/** D-723: how much the casing of a committed word says about how the user spells it after the words before it. */
enum class SpellingEvidence {
    
    /** Nothing: the casing comes from a suggestion, a correction or a rule. */
    NONE,
    
    /** The word stands as the user typed it. */
    TYPED,
    
    /** The user has changed the casing on purpose. */
    DECIDED
}

/**
 * D-723: the spelling of the last word of a learned bigram or trigram. The keys of the n-gram tables are lower case, and a word that
 * is usually lower case can be part of a name here ("Trade Republic", "die Grünen").
 *
 * @property word the spelling to offer, or null as long as none is known
 * @property rival a different spelling typed once; typed again, it takes over
 */
data class NgramSpelling(val word: String? = null, val rival: String? = null) {
    
    /**
     * @param typed the word as it stands in the text
     * @param evidence what its casing says
     * @param familiar the spellings already known for the word; one of them, or any if there is none, counts from the first time on
     *
     * @return the spelling after this observation
     */
    fun after(typed: String, evidence: SpellingEvidence, familiar: Collection<String>): NgramSpelling {
        return when {
            evidence == SpellingEvidence.NONE -> this
            typed == word -> copy(rival = null)
            evidence == SpellingEvidence.DECIDED || typed == rival -> NgramSpelling(typed)
            word == null && (familiar.isEmpty() || typed in familiar) -> NgramSpelling(typed)
            else -> copy(rival = typed)
        }
    }
    
    /** @return the spelling after one observation of [typed] was taken back */
    fun without(typed: String): NgramSpelling = if (rival == typed) copy(rival = null) else this
    
    companion object {
        
        val UNKNOWN = NgramSpelling()
    }
}
