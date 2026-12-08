// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.suggestion

import android.view.ViewGroup
import android.widget.TextView
import de.froehlichmedia.adaptkey.suggestion.SuggestionController.DisplayItem
import de.froehlichmedia.adaptkey.suggestion.SuggestionController.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Pins [SuggestionBarView.setItems]' in-place chip reuse: same rendering, no new views per update. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SuggestionBarChipReuseRoboTest {
    
    private fun newBar() = SuggestionBarView(RuntimeEnvironment.getApplication())
    
    private fun chips(bar: SuggestionBarView): List<TextView> {
        val container = bar.getChildAt(0) as ViewGroup
        return (0 until container.childCount).map { container.getChildAt(it) as TextView }
    }
    
    private fun item(text: String, kind: Kind = Kind.NORMAL) = DisplayItem(text, kind, text)
    
    @Test
    fun `chips show the items in order and are reused across updates`() {
        val bar = newBar()
        bar.setItems(listOf(item("hallo", Kind.VERBATIM), item("Hallo"), item("halle")))
        val first = chips(bar)
        assertEquals(listOf("hallo", "Hallo", "halle"), first.map { it.text.toString() })
        
        bar.setItems(listOf(item("hall", Kind.VERBATIM), item("Halle")))
        val second = chips(bar)
        assertEquals(listOf("hall", "Halle"), second.map { it.text.toString() })
        assertSame(first[0], second[0])
        assertSame(first[1], second[1])
    }
    
    private fun styleOf(chip: TextView) =
        listOf(chip.typeface, chip.paint.isFakeBoldText, chip.paint.textSkewX, chip.currentTextColor, chip.textSize)
    
    @Test
    fun `a reused chip renders exactly like the unpooled builder's chip`() {
        val kinds = listOf(
            Kind.VERBATIM, Kind.NORMAL, Kind.EMOJI_SEARCH_QUERY, Kind.LEARNED, Kind.BLACKLIST_CONFIRM,
            Kind.LEARNED_CAPS_CONFIRM, Kind.CURSOR_CONTROL_DONE, Kind.CLIPBOARD, Kind.NORMAL
        )
        val reused = newBar()
        for (kind in kinds) {
            reused.setItems(listOf(item("w", kind)))
            val expected = newBar().unpooledChipForTest(item("w", kind))
            val actual = chips(reused)[0]
            assertEquals(kind.name, styleOf(expected), styleOf(actual))
            assertEquals(kind.name, listOf(expected.paddingLeft, expected.paddingRight, expected.gravity), listOf(actual.paddingLeft, actual.paddingRight, actual.gravity))
        }
    }
    
    @Test
    fun `clicking a reused chip reports the current item`() {
        val bar = newBar()
        val clicked = ArrayList<DisplayItem>()
        bar.onItemClick = SuggestionBarView.OnItemClickListener { clicked.add(it) }
        bar.setItems(listOf(item("a")))
        bar.setItems(listOf(item("b")))
        chips(bar)[0].performClick()
        assertEquals(listOf(item("b")), clicked)
    }
    
    @Test
    fun `special chips are replaced and an empty list clears the bar`() {
        val bar = newBar()
        bar.setItems(listOf(item("a"), item("…", Kind.LOADING)))
        assertEquals(2, chips(bar).size)
        bar.setItems(listOf(item("tip", Kind.FEATURE_TIP), item("b")))
        assertEquals(listOf("tip", "b"), chips(bar).map { it.text.toString() })
        bar.setItems(emptyList())
        assertEquals(0, chips(bar).size)
    }
}
