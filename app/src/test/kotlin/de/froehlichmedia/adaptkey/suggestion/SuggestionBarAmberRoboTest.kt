// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.suggestion

import de.froehlichmedia.adaptkey.suggestion.SuggestionController.DisplayItem
import de.froehlichmedia.adaptkey.suggestion.SuggestionController.Kind
import de.froehlichmedia.adaptkey.theme.KeyboardSkin
import de.froehlichmedia.adaptkey.theme.SkinResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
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
    
    private fun item(word: String, fromLlm: Boolean = false, kind: Kind = Kind.NORMAL, diffStart: Int = -1) =
        DisplayItem(word, kind, word, fromLlm = fromLlm, llmDiffStart = diffStart)
    
    private fun chips(bar: SuggestionBarView): List<android.widget.TextView> {
        val container = bar.getChildAt(0) as android.view.ViewGroup
        return (0 until container.childCount).map { container.getChildAt(it) as android.widget.TextView }
    }
    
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
    
    // ---- D-654 M4: the amber diff span - the "LLM-changed portion" class -------------------
    
    private fun foregroundSpans(textView: android.widget.TextView): List<Pair<IntRange, Int>> {
        val text = textView.text as? android.text.Spanned ?: return emptyList()
        return text.getSpans(0, text.length, android.text.style.ForegroundColorSpan::class.java)
            .map { span ->
                (text.getSpanStart(span) until text.getSpanEnd(span)) to span.foregroundColor
            }
    }
    
    @Test
    fun `a corrected chip renders exactly the difference portion amber`() {
        val skin = SkinResolver.resolve(KeyboardSkin.ORIGINAL, context)
        val bar = newBar()
        // "Teufel" -> "Teufels": the dict-sourced prefix "Teufel" keeps the ordinary colour, the
        // corrected tail "s" renders amber (the D-648 whole-chip tint narrowed to the diff).
        bar.setItems(listOf(item("Teufels", fromLlm = true, diffStart = 6), item("Jahres")))
        val teufelSpans = foregroundSpans(chips(bar)[0])
        assertEquals(2, teufelSpans.size)
        assertEquals(0 until 6 to skin.barText, teufelSpans.first { it.second == skin.barText }.let { it.first to it.second })
        assertEquals(6 until 7 to skin.barTier3Text, teufelSpans.first { it.second == skin.barTier3Text }.let { it.first to it.second })
        // The unmarked neighbour carries no spans at all.
        assertTrue(foregroundSpans(chips(bar)[1]).isEmpty())
    }
    
    @Test
    fun `reused chips rebind the diff span in place - plain to corrected and back`() {
        val skin = SkinResolver.resolve(KeyboardSkin.ORIGINAL, context)
        val bar = newBar()
        bar.setItems(listOf(item("Teufel")))
        val chip = chips(bar)[0]
        assertEquals(skin.barText, chip.currentTextColor)
        assertTrue(foregroundSpans(chip).isEmpty())
        
        // The correction lands: the same in-place chip now spans the diff.
        bar.setItems(listOf(item("Teufels", fromLlm = true, diffStart = 6)))
        assertEquals(chip, chips(bar)[0])
        assertEquals(2, foregroundSpans(chip).size)
        assertEquals(6 until 7 to skin.barTier3Text, foregroundSpans(chip).first { it.second == skin.barTier3Text }.let { it.first to it.second })
        
        // The bar refreshes without the correction: the span is gone, the whole ordinary colour back.
        bar.setItems(listOf(item("Teufel")))
        assertEquals(chip, chips(bar)[0])
        assertTrue(foregroundSpans(chip).isEmpty())
        assertEquals(skin.barText, chip.currentTextColor)
    }
    
    @Test
    fun `a whole-amber chip carries no partial span`() {
        // The refine path's LLM-only words: amber whole (the D-648 semantics unchanged), no span.
        val skin = SkinResolver.resolve(KeyboardSkin.ORIGINAL, context)
        val bar = newBar()
        bar.setItems(listOf(item("spazieren", fromLlm = true)))
        assertEquals(skin.barTier3Text, chips(bar)[0].currentTextColor)
        assertTrue(foregroundSpans(chips(bar)[0]).isEmpty())
    }
    
    @Test
    fun `the diff span rebuilds with the new skin on an applySkin switch`() {
        val bar = newBar()
        bar.applySkin(SkinResolver.resolve(KeyboardSkin.ORIGINAL, context))
        bar.setItems(listOf(item("Teufels", fromLlm = true, diffStart = 6)))
        val otherSkin = SkinResolver.resolve(KeyboardSkin.GBOARD, context)
        bar.applySkin(otherSkin)
        val spans = foregroundSpans(chips(bar)[0])
        assertEquals(2, spans.size)
        assertEquals(0 until 6 to otherSkin.barText, spans.first { it.second == otherSkin.barText }.let { it.first to it.second })
        assertEquals(6 until 7 to otherSkin.barTier3Text, spans.first { it.second == otherSkin.barTier3Text }.let { it.first to it.second })
    }
}
