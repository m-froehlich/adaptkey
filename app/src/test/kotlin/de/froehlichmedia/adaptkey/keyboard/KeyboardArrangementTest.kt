// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

import de.froehlichmedia.adaptkey.touch.TypingPattern
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** D-716: which form a wide keyboard takes, where its parts lie and how high its rows are. */
class KeyboardArrangementTest {
    
    private val thumbs = listOf(TypingPattern.TWO_THUMBS, TypingPattern.LEFT_THUMB, TypingPattern.RIGHT_THUMB, TypingPattern.UNKNOWN)
    
    private fun forms(mode: SplitMode, width: Float = 800f) = TypingPattern.entries.associateWith { KeyboardArrangement.of(width, it, mode).form }
    
    @Test
    fun `below 600 dp nothing changes, whatever is chosen`() {
        for (mode in SplitMode.entries) {
            assertEquals(setOf(KeyboardForm.FULL_WIDTH), forms(mode, 599f).values.toSet())
            assertTrue(KeyboardForm.FULL_WIDTH !in forms(mode, 600f).values)
        }
        val phone = KeyboardArrangement.of(412f, TypingPattern.TWO_THUMBS, SplitMode.ALWAYS)
        assertEquals(HorizontalArea(0f, 412f), phone.letters)
        assertNull(phone.block)
    }
    
    @Test
    fun `without a mode the keyboard keeps the whole width`() {
        assertEquals(KeyboardForm.FULL_WIDTH, KeyboardArrangement.of(1280f, TypingPattern.TWO_THUMBS, null).form)
    }
    
    @Test
    fun `automatic splits for thumbs and keeps the letters together for an index finger`() {
        for ((pattern, form) in forms(SplitMode.AUTOMATIC)) {
            assertEquals(if (pattern in thumbs) KeyboardForm.SPLIT else KeyboardForm.NARROW, form, "$pattern")
        }
        assertEquals(setOf(KeyboardForm.SPLIT), forms(SplitMode.ALWAYS).values.toSet())
        assertEquals(setOf(KeyboardForm.NARROW), forms(SplitMode.NEVER).values.toSet())
    }
    
    @Test
    fun `the narrow keyboard lies at the typing hand with the block towards the middle`() {
        val left = KeyboardArrangement.of(1280f, TypingPattern.LEFT_INDEX_FINGER, SplitMode.AUTOMATIC)
        assertEquals(0f, left.letters.left)
        assertTrue(left.block!!.left > left.letters.right)
        
        val right = KeyboardArrangement.of(1280f, TypingPattern.RIGHT_INDEX_FINGER, SplitMode.AUTOMATIC)
        assertEquals(1280f, right.letters.right)
        assertTrue(right.block!!.right < right.letters.left)
        
        val centred = KeyboardArrangement.of(1280f, TypingPattern.TWO_THUMBS, SplitMode.NEVER)
        assertEquals(1280f, centred.letters.left + centred.block!!.right, 0.01f)
        assertTrue(centred.block!!.left > centred.letters.right)
    }
    
    @Test
    fun `nothing overlaps or sticks out at any width`() {
        for (width in 600..1600 step 10) for (pattern in TypingPattern.entries) for (mode in SplitMode.entries) {
            val arrangement = KeyboardArrangement.of(width.toFloat(), pattern, mode)
            val areas = listOfNotNull(arrangement.letters, arrangement.block, arrangement.rightLetters).sortedBy { it.left }
            val label = "$width $pattern $mode $areas"
            assertTrue(areas.first().left >= 0f && areas.last().right <= width + 0.01f, label)
            assertTrue(arrangement.pages.left >= 0f && arrangement.pages.right <= width + 0.01f, label)
            for ((area, next) in areas.zipWithNext()) {
                val betweenKeys = next.left - area.right + 2 * KeyboardArrangement.KEY_GAP_DP
                assertTrue(betweenKeys >= 13.99f, "$label: $betweenKeys")
            }
            // No letter gets narrower than on a phone held upright, even with twelve of them side by side.
            assertTrue(arrangement.lettersWidth >= 440f, label)
        }
    }
    
    @Test
    fun `the number field moves to the right half where the middle is out of reach`() {
        val tablet = KeyboardArrangement.of(1000f, TypingPattern.TWO_THUMBS, SplitMode.AUTOMATIC)
        assertEquals(500f, tablet.block!!.left + tablet.block!!.width / 2, 0.01f)
        
        val wide = KeyboardArrangement.of(1280f, TypingPattern.TWO_THUMBS, SplitMode.AUTOMATIC)
        assertEquals(24f, wide.rightLetters!!.left - wide.block!!.right + 2 * KeyboardArrangement.KEY_GAP_DP, 0.01f)
    }
    
    @Test
    fun `rows leave half of the screen to the app where they can and keep a size that can be hit`() {
        fun height(screen: Float, rows: Int = 4, chosen: Float = 54f) = KeyboardArrangement.rowHeight(KeyboardForm.SPLIT, rows, 7f, screen, chosen)
        
        assertEquals(40f, height(360f))
        assertEquals(40f, height(412f))
        assertEquals(36f, height(360f, rows = 5))
        assertEquals(54f, height(800f))
        assertEquals(46f, height(800f, chosen = 46f))
        val between = height(520f)
        assertTrue(between > 40f && between < 54f)
        assertEquals(260f, 44f + 5f + 7f + 4 * between, 0.01f)
        assertEquals(54f, KeyboardArrangement.rowHeight(KeyboardForm.FULL_WIDTH, 5, 14f, 360f, 54f))
    }
    
    @Test
    fun `an unknown stored mode falls back to automatic`() {
        for (mode in SplitMode.entries) {
            assertEquals(mode, SplitMode.fromKey(mode.key))
        }
        assertEquals(SplitMode.AUTOMATIC, SplitMode.fromKey("garbage"))
        assertEquals(SplitMode.AUTOMATIC, SplitMode.fromKey(null))
    }
}
