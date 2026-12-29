// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.suggestion

import de.froehlichmedia.adaptkey.suggestion.EmojiReplacement.Step
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** D-682: Backspace after an emoji has replaced a word. */
class EmojiReplacementTest {
    
    private val replacement = EmojiReplacement("danke", "🙏", "ja ")
    
    @Test
    fun `one tap is enough without the double tap`() {
        assertEquals(Step.RESTORE, replacement.step("ja 🙏", needsTwoTaps = false, isSecondTap = false))
    }
    
    @Test
    fun `with the double tap the first one deletes the emoji and a fast second one restores the word`() {
        assertEquals(Step.DELETE_EMOJI, replacement.step("ja 🙏", needsTwoTaps = true, isSecondTap = false))
        val deleted = replacement.copy(isEmojiDeleted = true)
        assertEquals(Step.RESTORE, deleted.step("ja ", needsTwoTaps = true, isSecondTap = true))
        assertEquals(Step.OVER, deleted.step("ja ", needsTwoTaps = true, isSecondTap = false))
        assertEquals(Step.OVER, deleted.step("ja", needsTwoTaps = true, isSecondTap = true))
    }
    
    @Test
    fun `white space behind the emoji goes first, other text ends it`() {
        assertEquals(Step.ORDINARY, replacement.step("a 🙏 ", needsTwoTaps = false, isSecondTap = false))
        assertEquals(Step.OVER, replacement.step("a 🙏x", needsTwoTaps = false, isSecondTap = false))
        assertEquals(Step.OVER, replacement.step("nein 🙏", needsTwoTaps = false, isSecondTap = false))
        assertEquals(Step.OVER, replacement.step("", needsTwoTaps = false, isSecondTap = false))
    }
}
