// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

import android.view.View
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** D-727 (Brackets in Popups) and D-728 (Curly Brackets in Popups): what the popups of 9, 0, n and m really show. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "mdpi")
class BracketPopupRoboTest {
    
    private val view = AdaptKeyboardView(RuntimeEnvironment.getApplication())
    
    private fun field(name: String): Any? {
        return AdaptKeyboardView::class.java.getDeclaredField(name).apply { isAccessible = true }.get(view)
    }
    
    /** The cells of the popup of [char] from left to right, and the cell a straight release commits. */
    @Suppress("UNCHECKED_CAST")
    private fun popup(char: Char, widthDp: Int): Pair<String, String> {
        view.measure(
            View.MeasureSpec.makeMeasureSpec(widthDp, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        view.layout(0, 0, widthDp, view.measuredHeight)
        val key = (field("keyRects") as List<Pair<Key, *>>).first { it.first.char == char }.first
        AdaptKeyboardView::class.java.getDeclaredMethod("openPopup", Key::class.java, List::class.java)
            .apply { isAccessible = true }
            .invoke(view, key, key.alternatives)
        val cells = field("popupAlternatives") as List<String>
        return cells.joinToString(" ") to cells[field("popupSelectedIndex") as Int]
    }
    
    @Test
    fun `the brackets extend the popups outward and the release default stays`() {
        for (width in listOf(360, 411)) {
            assertEquals("< { [ ( ⁹" to "(", popup('9', width))
            assertEquals("> } ] ⁰ = )" to ")", popup('0', width))
            assertEquals("< { [ ( ñ" to "ñ", popup('n', width))
        }
    }
    
    @Test
    fun `on a phone the row of m turns around so the round bracket stays under the finger`() {
        for (width in listOf(360, 411)) {
            assertEquals("> } ] )" to ")", popup('m', width))
        }
    }
    
    @Test
    fun `on a wide screen the row of m follows to the right`() {
        assertEquals(") ] } >" to ")", popup('m', 800))
    }
    
    @Test
    fun `a letter of a language pack keeps its place beside the brackets`() {
        view.letterHints = mapOf('n' to "ń,ñ")
        
        assertEquals("< { [ ( ń ñ" to "ń", popup('n', 411))
    }
    
    @Test
    fun `with room on the right the closing brackets follow there`() {
        val key = KeyboardLayout.numberKey('0')
        
        val placement = HorizontalLongPressPopup.cornerRowPlacement(
            300f, key.alternatives, List(key.alternatives.size) { 40f }, 5f, 595f, key.extraSides
        )
        
        assertEquals(listOf("=", ")", "⁰", "]", "}", ">"), placement.alternatives)
        assertEquals(1, placement.preSelectedIndex)
    }
}
