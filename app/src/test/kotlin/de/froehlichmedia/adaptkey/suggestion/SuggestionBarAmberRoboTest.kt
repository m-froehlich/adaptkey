// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.suggestion

import de.froehlichmedia.adaptkey.suggestion.SuggestionController.DisplayItem
import de.froehlichmedia.adaptkey.suggestion.SuggestionController.Kind
import de.froehlichmedia.adaptkey.theme.KeyboardSkin
import de.froehlichmedia.adaptkey.theme.SkinResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * D-648: the amber origin tint flows the PR-30 in-place chip flow end to end - an LLM-only item
 * renders `skin.barTier3Text` through reuse, in-place rebinding and a skin switch, every unmarked
 * chip keeps its own palette colour, and the tint never collides with the loading orange.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SuggestionBarAmberRoboTest {
    
    private val context = RuntimeEnvironment.getApplication()
    
    private fun newBar() = SuggestionBarView(context)
    
    private fun chips(bar: SuggestionBarView): List<android.widget.TextView> {
        val container = bar.getChildAt(0) as android.view.ViewGroup
        return (0 until container.childCount).map { container.getChildAt(it) as android.widget.TextView }
    }
    
    private fun item(word: String, fromLlm: Boolean = false, kind: Kind = Kind.NORMAL) =
        DisplayItem(word, kind, word, fromLlm = fromLlm)
    
    @Test
    fun `an LLM-only chip renders the amber skin colour, an unmarked one the ordinary text colour`() {
        val skin = SkinResolver.resolve(KeyboardSkin.ORIGINAL, context)
        val bar = newBar()
        bar.setItems(listOf(item("Wald", fromLlm = true), item("grüße")))
        val colours = chips(bar).map { it.currentTextColor }
        assertEquals(listOf(skin.barTier3Text, skin.barText), colours)
        assertNotEquals(skin.barLoadingText, skin.barTier3Text)
    }
    
    @Test
    fun `reused chips re-tint in place when the amber class changes`() {
        val skin = SkinResolver.resolve(KeyboardSkin.ORIGINAL, context)
        val bar = newBar()
        bar.setItems(listOf(item("Wald")))
        val plainChip = chips(bar)[0]
        assertEquals(skin.barText, plainChip.currentTextColor)
        
        bar.setItems(listOf(item("Wald", fromLlm = true)))
        assertEquals(plainChip, chips(bar)[0])
        assertEquals(skin.barTier3Text, chips(bar)[0].currentTextColor)
        
        bar.setItems(listOf(item("Wald")))
        assertEquals(plainChip, chips(bar)[0])
        assertEquals(skin.barText, chips(bar)[0].currentTextColor)
    }
    
    @Test
    fun `a stray fromLlm flag on a special kind never tints that kind amber`() {
        val skin = SkinResolver.resolve(KeyboardSkin.ORIGINAL, context)
        val bar = newBar()
        bar.setItems(listOf(item("\"Wald\"", fromLlm = true, kind = Kind.VERBATIM)))
        assertEquals(skin.barVerbatimText, chips(bar)[0].currentTextColor)
    }
    
    @Test
    fun `the amber colour holds across every skin and the night variant`() {
        val bar = newBar()
        for (skinName in KeyboardSkin.entries) {
            val skin = SkinResolver.resolve(skinName, context)
            bar.applySkin(skin)
            bar.setItems(listOf(item("Wald", fromLlm = true), item("grüße")))
            assertEquals(skinName.name, listOf(skin.barTier3Text, skin.barText), chips(bar).map { it.currentTextColor })
            assertNotEquals(skinName.name, skin.barLoadingText, skin.barTier3Text)
            assertNotEquals(skinName.name, skin.barLearnedText, skin.barTier3Text)
        }
    }
    
    @Test
    @Config(qualifiers = "night")
    fun `the night palette carries its own amber`() {
        val skin = SkinResolver.resolve(KeyboardSkin.ORIGINAL, context)
        val bar = newBar()
        bar.applySkin(skin)
        bar.setItems(listOf(item("Wald", fromLlm = true)))
        assertEquals(skin.barTier3Text, chips(bar)[0].currentTextColor)
        assertNotEquals(skin.barLoadingText, skin.barTier3Text)
    }
}
