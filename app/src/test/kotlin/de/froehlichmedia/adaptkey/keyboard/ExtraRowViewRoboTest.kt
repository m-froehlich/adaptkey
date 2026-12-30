// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.theme.KeyboardSkin
import de.froehlichmedia.adaptkey.theme.SkinResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

/** D-694: the order of the extra row's buttons, and that they never overlap on a narrow phone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "mdpi")
class ExtraRowViewRoboTest {
    
    private fun buttons(widthDp: Int, canProofread: Boolean): List<TextView> {
        val row = ExtraRowView(RuntimeEnvironment.getApplication())
        row.visibility = View.VISIBLE
        row.proofreadButtonVisible = canProofread
        repeat(2) {
            row.forceLayout()
            row.measure(
                View.MeasureSpec.makeMeasureSpec(widthDp, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(ExtraRowView.ROW_HEIGHT_DP, View.MeasureSpec.EXACTLY)
            )
            row.layout(0, 0, widthDp, ExtraRowView.ROW_HEIGHT_DP)
            ShadowLooper.idleMainLooper()
        }
        val content = row.getChildAt(0) as ViewGroup
        return (0 until content.childCount).map { content.getChildAt(it) as TextView }.filter { it.visibility == View.VISIBLE }.sortedBy { it.left }
    }
    
    @Test
    fun theButtonsAreInTheirOrder() {
        val expected = listOf("😊", ExtraRowView.INCOGNITO_ICON, "📝", ExtraRowView.GLIDE_ICON, "LLM", "⋮")
        assertEquals(expected, buttons(411, true).map { it.text.toString() })
        assertEquals(expected - "📝", buttons(411, false).map { it.text.toString() })
    }
    
    @Test
    fun everyButtonIsDescribed() {
        assertTrue(buttons(411, true).none { it.contentDescription.isNullOrBlank() })
    }
    
    @Test
    fun theLlmButtonHasTheShapeOfTheOthersAndReadableAmber() {
        val context = RuntimeEnvironment.getApplication()
        for (choice in KeyboardSkin.entries) {
            val skin = SkinResolver.resolve(choice, context)
            val row = ExtraRowView(context)
            val content = row.getChildAt(0) as ViewGroup
            val button = (0 until content.childCount).map { content.getChildAt(it) as TextView }.first { it.text.toString() == "LLM" }
            row.applySkin(skin)
            for (active in listOf(true, false)) {
                row.llmActive = active
                val background = button.background as GradientDrawable
                assertEquals("$choice $active", skin.buttonCornerRadiusDp, background.cornerRadius)
                assertEquals("$choice $active", if (active) skin.extraRowButtonActive else skin.extraRowButton, background.color!!.defaultColor)
                assertEquals("$choice $active", context.getColor(R.color.llm_button_text_on_light), button.currentTextColor)
            }
        }
    }
    
    @Test
    fun theButtonsNeverOverlap() {
        for (width in listOf(320, 360, 411)) {
            for (canProofread in listOf(false, true)) {
                val buttons = buttons(width, canProofread)
                assertEquals(if (canProofread) 6 else 5, buttons.size)
                assertTrue("$width $canProofread", buttons.first().left >= 0 && buttons.last().right <= width)
                assertTrue("$width $canProofread", buttons.zipWithNext().all { (a, b) -> a.right <= b.left })
            }
        }
    }
}
