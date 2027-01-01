// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.proofread

import android.content.Context
import de.froehlichmedia.adaptkey.language.Language

/** The languages that can be proofread (D-673): those with a file in `assets/proofread/`. */
object ProofreadLanguages {
    
    private const val ASSETS = "proofread"
    
    private fun fileName(language: Language): String = language.code + ".tsv"
    
    /**
     * @param context any valid context
     * @param language a typing language
     *
     * @return whether texts in [language] can be proofread, once there is a model
     */
    fun isSupported(context: Context, language: Language): Boolean = fileName(language) in context.assets.list(ASSETS).orEmpty()
    
    /**
     * @param context any valid context
     * @param language a typing language
     *
     * @return what proofreading knows about [language], or null if the language cannot be proofread
     */
    fun load(context: Context, language: Language): ProofreadLanguage? {
        if (!isSupported(context, language)) {
            return null
        }
        return ProofreadLanguage.parse(context.assets.open("$ASSETS/${fileName(language)}").bufferedReader().use { it.readText() })
    }
}
