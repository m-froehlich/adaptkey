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

/** Pins that [AdaptKeyboardView]'s row-affecting setters only rebuild on a real change, and batch. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RebuildGuardRoboTest {
    
    private fun newView(): AdaptKeyboardView {
        val view = AdaptKeyboardView(RuntimeEnvironment.getApplication())
        view.measure(
            View.MeasureSpec.makeMeasureSpec(1080, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        view.layout(0, 0, view.measuredWidth, view.measuredHeight)
        return view
    }
    
    @Test
    fun `re-setting unchanged values does not rebuild`() {
        val view = newView()
        val before = view.rebuildCount
        view.proportions = view.proportions
        view.showNumberRow = view.showNumberRow
        view.numberRowRevealed = view.numberRowRevealed
        view.surface = view.surface
        view.symbolPage = view.symbolPage
        view.layoutKind = view.layoutKind
        view.urlMode = view.urlMode
        view.emailMode = view.emailMode
        view.apostropheKeyMode = view.apostropheKeyMode
        view.apostropheTypingEnglish = view.apostropheTypingEnglish
        view.letterHints = HashMap(view.letterHints)
        view.showEmojiKey = view.showEmojiKey
        view.systemLocale = view.systemLocale
        assertEquals(before, view.rebuildCount)
    }
    
    @Test
    fun `a changed value still rebuilds`() {
        val view = newView()
        val before = view.rebuildCount
        view.showNumberRow = !view.showNumberRow
        assertEquals(before + 1, view.rebuildCount)
    }
    
    @Test
    fun `batchUpdate rebuilds once for several changes`() {
        val view = newView()
        val before = view.rebuildCount
        view.batchUpdate {
            showNumberRow = !showNumberRow
            layoutKind = LayoutKind.LATIN_QWERTY
            urlMode = true
            batchUpdate { emailMode = true }
        }
        assertEquals(before + 1, view.rebuildCount)
    }
    
    @Test
    fun `batchUpdate without changes does not rebuild`() {
        val view = newView()
        val before = view.rebuildCount
        view.batchUpdate { showNumberRow = showNumberRow }
        assertEquals(before, view.rebuildCount)
    }
    
    @Test
    fun `switchPage builds the target rows once`() {
        val view = newView()
        val before = view.rebuildCount
        view.switchPage(InputSurface.SYMBOLS, 2)
        assertEquals(before + 1, view.rebuildCount)
        assertEquals(InputSurface.SYMBOLS, view.surface)
        assertEquals(2, view.symbolPage)
    }
}
