// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

import android.graphics.drawable.GradientDrawable
import android.text.Spanned
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.graphics.ColorUtils
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.codemode.CodeModeSign
import de.froehlichmedia.adaptkey.theme.KeyboardSkin
import de.froehlichmedia.adaptkey.theme.SkinResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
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
        val expected = listOf("😊", "📝", ExtraRowView.GLIDE_ICON, "LLM", ExtraRowView.MODES_ICON, "⋮")
        assertEquals(expected, buttons(411, true).map { it.text.toString() })
        assertEquals(expected - "📝", buttons(411, false).map { it.text.toString() })
    }
    
    @Test
    fun everyButtonIsDescribed() {
        assertTrue(buttons(411, true).none { it.contentDescription.isNullOrBlank() })
    }
    
    /** D-729 */
    @Test
    fun theModeButtonShowsTheModes() {
        val context = RuntimeEnvironment.getApplication()
        val skin = SkinResolver.original(context)
        val row = ExtraRowView(context)
        val content = row.getChildAt(0) as ViewGroup
        val button = (0 until content.childCount).map { content.getChildAt(it) as TextView }.single { it.text.toString() == ExtraRowView.MODES_ICON }
        val isLocked = { (button.text as Spanned).getSpans(0, button.text.length, CodeModeSign.SignSpan::class.java).single().isLocked }
        val isHighlighted = { (button.background as GradientDrawable).color!!.defaultColor == skin.extraRowButtonActive }
        assertFalse(isHighlighted())
        assertEquals("Modes", button.contentDescription)
        row.modes = ExtraRowView.Modes(isCode = true)
        assertEquals(CodeModeSign.TEXT, button.text.toString())
        assertFalse(isLocked())
        assertTrue(isHighlighted())
        assertEquals("Modes: Code mode", button.contentDescription)
        row.modes = ExtraRowView.Modes(isCode = true, isCodeForApp = true)
        assertTrue(isLocked())
        row.applySkin(skin)
        assertTrue(isHighlighted())
        row.modes = ExtraRowView.Modes(isIncognito = true, isCode = true)
        assertEquals(ExtraRowView.INCOGNITO_ICON, button.text.toString())
        assertEquals("Modes: Incognito mode, Code mode", button.contentDescription)
        row.modes = ExtraRowView.Modes()
        assertEquals(ExtraRowView.MODES_ICON, button.text.toString())
        assertFalse(isHighlighted())
    }
    
    /** D-729 */
    @Test
    fun theCodeModeSignIsReadableInEverySkin() = assertSignIsReadable()
    
    @Test
    @Config(qualifiers = "night")
    fun theCodeModeSignIsReadableInEveryDarkSkin() = assertSignIsReadable()
    
    private fun assertSignIsReadable() {
        val context = RuntimeEnvironment.getApplication()
        for (choice in KeyboardSkin.entries) {
            val skin = SkinResolver.resolve(choice, context)
            val row = ExtraRowView(context)
            row.modes = ExtraRowView.Modes(isCode = true)
            row.applySkin(skin)
            val content = row.getChildAt(0) as ViewGroup
            val button = (0 until content.childCount).map { content.getChildAt(it) as TextView }.single { it.text.toString() == CodeModeSign.TEXT }
            val contrast = ColorUtils.calculateContrast(button.currentTextColor, skin.extraRowButtonActive)
            assertTrue("$choice $contrast", contrast >= 4.5)
        }
    }
    
    /** D-732 */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun theLlmSignStaysOnOneLineWithAnyFontSize() {
        for (scale in listOf(1f, 1.5f, 2f)) {
            RuntimeEnvironment.setFontScale(scale)
            val button = buttons(320, true).single { it.text.toString() == LlmSign.TEXT }
            assertEquals("$scale", 1, button.lineCount)
            assertEquals("$scale", 28f, button.layout.getLineWidth(0), 0.5f)
            // The font of the glide sign leaves much room above and below the stroke, which itself fits.
            val tooHigh = buttons(320, true).filter { it.layout.height > it.height }.map { it.text.toString() } - ExtraRowView.GLIDE_ICON
            assertEquals("$scale", emptyList<String>(), tooHigh)
        }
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
