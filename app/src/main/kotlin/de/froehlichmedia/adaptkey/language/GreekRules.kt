// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.language

/** D-697: Greek has no grammar or orthography rules of its own yet, only the measured limits of the mini-LLM. */
object GreekRules : LanguageRules by NoOpLanguageRules {
    
    override fun llmGlideLead(): Float = 4f
    
    override fun llmBrakeLead(): Float = 4f
    
    override fun llmChoosesCorrection(): Boolean = true
}
