// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.theme

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import de.froehlichmedia.adaptkey.emoji.EmojiPanelView
import de.froehlichmedia.adaptkey.keyboard.AdaptKeyboardView
import de.froehlichmedia.adaptkey.keyboard.ExtraRowView
import de.froehlichmedia.adaptkey.suggestion.SuggestionBarView
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Every skinned view accepts a skin switch and still lays out and draws; touch geometry is skin-independent. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SkinViewsRoboTest {
    
    private val context = RuntimeEnvironment.getApplication()
    
    private fun layoutAndDraw(view: View): Int {
        view.measure(
            View.MeasureSpec.makeMeasureSpec(WIDTH_PX, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        view.layout(0, 0, WIDTH_PX, view.measuredHeight.coerceAtLeast(1))
        view.draw(Canvas(Bitmap.createBitmap(WIDTH_PX, view.measuredHeight.coerceAtLeast(1), Bitmap.Config.ARGB_8888)))
        return view.measuredHeight
    }
    
    @Test
    fun keyboardViewKeepsItsGeometryAcrossSkins() {
        val view = AdaptKeyboardView(context)
        val classicHeight = layoutAndDraw(view)
        val classicKeys = view.charKeyGeometry()
        for (skin in KeyboardSkin.entries) {
            view.applySkin(SkinResolver.resolve(skin, context))
            assertEquals(classicHeight, layoutAndDraw(view))
            assertEquals(classicKeys, view.charKeyGeometry())
        }
    }
    
    @Test
    fun otherSurfacesAcceptEverySkin() {
        val bar = SuggestionBarView(context)
        val row = ExtraRowView(context)
        val panel = EmojiPanelView(context)
        for (skin in KeyboardSkin.entries) {
            val resolved = SkinResolver.resolve(skin, context)
            bar.applySkin(resolved)
            row.applySkin(resolved)
            panel.applySkin(resolved)
            layoutAndDraw(bar)
            layoutAndDraw(panel)
        }
    }
    
    private companion object {
        const val WIDTH_PX = 1080
    }
}
