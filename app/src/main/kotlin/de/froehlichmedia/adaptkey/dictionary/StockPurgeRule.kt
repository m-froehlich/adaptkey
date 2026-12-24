// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import de.froehlichmedia.adaptkey.capitalisation.CapitalisationEngine

/**
 * D-639/D-691: decides which learned words go after a dictionary update because the stock dictionary has them, too.
 *
 * | Learned word | normal | thorough |
 * |---|---|---|
 * | same spelling, never saved in the editor | goes | goes |
 * | same spelling, saved, same categories | goes | goes |
 * | same spelling, saved, other categories | stays | goes |
 * | only the first letter's case differs, stock offers both cases anyway | goes | goes |
 * | only the first letter's case differs otherwise, never saved | goes | goes |
 * | only the first letter's case differs otherwise, saved | stays | goes |
 * | other capitals ("MSCI" beside "msci") | stays | goes |
 * | a proper noun whose stock entry is neither noun nor name ("Fröhlich" beside "fröhlich") | stays | stays |
 *
 * "Saved" is the row's `user_edited` flag: an explicit Save in the Learned Words editor, or a case changed by a double Shift.
 */
object StockPurgeRule {
    
    private val NOMINAL = setOf(PartOfSpeech.NOUN, PartOfSpeech.PROPER_NOUN)
    
    /**
     * @param word the learned word's own spelling
     * @param categories the learned word's own categories
     * @param userEdited whether the user deliberately changed the learned word
     * @param stockWord the spelling of the stock entry with the same letters
     * @param stockCategories that stock entry's categories
     * @param thorough the user's setting, whether entries that differ from the stock go as well
     *
     * @return whether the learned word is to be deleted
     */
    fun goes(
        word: String,
        categories: Set<PartOfSpeech>,
        userEdited: Boolean,
        stockWord: String,
        stockCategories: Set<PartOfSpeech>,
        thorough: Boolean
    ): Boolean {
        if (word == stockWord) {
            return thorough || !userEdited || categories == stockCategories
        }
        if (PartOfSpeech.PROPER_NOUN in categories && stockCategories.none { it in NOMINAL }) {
            return false
        }
        if (thorough) {
            return true
        }
        val onlyFirstLetter = word.drop(1) == stockWord.drop(1)
        return onlyFirstLetter && (!userEdited || CapitalisationEngine.isAmbiguousCasing(stockCategories))
    }
}
