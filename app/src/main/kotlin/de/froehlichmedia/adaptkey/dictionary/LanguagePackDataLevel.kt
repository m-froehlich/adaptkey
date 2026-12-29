// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

/**
 * D-688: which kinds of data a language pack contains, as a number that only ever grows. A pack declares it in the third
 * line of its `version.txt`.
 *
 * It exists because an app skips the files of a pack it does not know. If a later app version knew only the pack's version
 * number, it would take such a pack for current and never offer the missing part. So the level that was really read in is
 * recorded with the install, and a lower level than the catalog's counts as an update.
 *
 * A new kind of data gets the next number here, together with the code that reads it.
 */
object LanguagePackDataLevel {
    
    /** Everything up to `diacritics.tsv`. Also the level of every pack and install without a declared one. */
    const val BASIC = 1
    
    /** Additionally `forms.tsv`: word families with their grammatical features. */
    const val WORD_FORMS = 2
    
    /** D-703: additionally `emoji.tsv`: the search terms of the emoji. */
    const val EMOJI = 3
    
    /** The highest level this app version can read. */
    const val SUPPORTED = EMOJI
}
