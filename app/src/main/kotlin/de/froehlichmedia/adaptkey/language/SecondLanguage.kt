// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.language

/** D-684: the language whose words the bar offers beside those of the active one. */
object SecondLanguage {
    
    /**
     * @param chosen the user's choice, or null if none was made
     * @param installed every installed language
     * @param active the active language
     *
     * @return the choice as long as it is installed; without a choice English, or the first other language if English is active
     */
    fun of(chosen: Language?, installed: Set<Language>, active: Language): Language? {
        if (chosen != null) {
            return chosen.takeIf { it in installed }
        }
        val others = installed - active
        return if (Language.ENGLISH in others) Language.ENGLISH else others.minOrNull()
    }
}
