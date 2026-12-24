// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

/**
 * D-691: how a learned word relates to the stock dictionary of its language, as shown by the Learned Words editor. The
 * order is the order of the editor's "In stock first" list: what can be forgotten without losing anything comes first.
 */
enum class StockRelation {
    
    /** In stock with the same spelling and the same categories. */
    SAME,
    
    /** In stock with the same spelling, but with other categories. */
    OTHER_CATEGORIES,
    
    /** In stock only with another capitalisation ("weg" beside "Weg"). */
    OTHER_SPELLING,
    
    /** Not in stock in any capitalisation. */
    NOT_IN_STOCK;
    
    companion object {
        
        /**
         * @param word the learned word's own spelling
         * @param categories the learned word's own categories
         * @param stockWord the spelling of the stock entry with the same letters, or null when there is none
         * @param stockCategories that stock entry's categories
         *
         * @return the relation of the learned word to the stock entry
         */
        fun of(word: String, categories: Set<PartOfSpeech>, stockWord: String?, stockCategories: Set<PartOfSpeech>): StockRelation {
            return when {
                stockWord == null -> NOT_IN_STOCK
                stockWord != word -> OTHER_SPELLING
                stockCategories != categories -> OTHER_CATEGORIES
                else -> SAME
            }
        }
    }
}
