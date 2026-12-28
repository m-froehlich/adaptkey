// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.content.Intent
import android.os.Looper
import android.view.View
import android.widget.Button
import androidx.appcompat.app.AlertDialog
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.keyboard.AdaptKeyboardView
import de.froehlichmedia.adaptkey.onboarding.WizardStep
import de.froehlichmedia.adaptkey.touch.OffsetModel
import de.froehlichmedia.adaptkey.touch.OffsetStore
import de.froehlichmedia.adaptkey.touch.TypingPattern
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

/**
 * Robolectric test (JVM, no emulator) driving the real [CalibrationActivity] UI - not just its pure
 * helper logic - to rule out an Android-lifecycle-specific bug (layout timing, a stale keyboard instance,
 * etc.) that a plain unit test of the store layer alone cannot catch.
 * 
 * D-237: [CalibrationActivity] merged the old separate `TouchModelActivity` in - a style button no longer
 * persists immediately, it previews the style live and asks for confirmation first (see
 * [CalibrationActivity.previewAndConfirm]).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CalibrationActivityRoboTest {
    
    @Test
    fun `tapping a pattern button previews it live but does not persist until confirmed`() {
        val calibration = Robolectric.buildActivity(CalibrationActivity::class.java).setup().get()
        val keyboard = calibration.findViewById<AdaptKeyboardView>(R.id.calibration_keyboard)
        
        val button = calibration.findViewById<Button>(R.id.calibration_two_thumbs)
        assertNotNull("the Both Thumbs button must exist and be found", button)
        button.performClick()
        
        // Previewed live on the same keyboard view - but not yet the actually stored pattern.
        assertNotNull("the preview must be shown immediately, before any confirmation", keyboard.offsetModel?.spreadFor("c:1"))
        assertEquals(TypingPattern.UNKNOWN, OffsetStore.loadDetectedPattern(calibration))
        
        confirmDialog()
        
        assertEquals(TypingPattern.TWO_THUMBS, OffsetStore.loadDetectedPattern(calibration))
        val seeded = OffsetStore.load(calibration)
        assertEquals(
            "TWO_THUMBS must have seeded every char key, including the number row (D-72)",
            true,
            seeded.totalSamples > 0L
        )
        assertNotNull("the number row must be seeded too (D-72)", seeded.spreadFor("c:1"))
        // The same activity's keyboard must reflect the now-persisted model directly - no second
        // activity/screen needed any more.
        assertEquals(0.0, keyboard.offsetModel!!.spreadFor("c:1")!!.meanDx, 1e-9)
    }
    
    @Test
    fun `cancelling the confirmation reverts the live preview back to the actual persisted model`() {
        val calibration = Robolectric.buildActivity(CalibrationActivity::class.java).setup().get()
        val keyboard = calibration.findViewById<AdaptKeyboardView>(R.id.calibration_keyboard)
        
        calibration.findViewById<Button>(R.id.calibration_right_thumb).performClick()
        cancelDialog()
        
        // Nothing was ever persisted, so the actual model is still empty.
        assertEquals(TypingPattern.UNKNOWN, OffsetStore.loadDetectedPattern(calibration))
        assertNull("the preview must be reverted once the switch is cancelled", keyboard.offsetModel?.spreadFor("c:1"))
    }
    
    @Test
    fun `OK closes the screen without touching an existing style or its learned zones`() {
        val context = RuntimeEnvironment.getApplication()
        val learned = OffsetModel()
        learned.restore(mapOf("c:a" to OffsetModel.Stat(count = 50L, meanDx = 3.0)))
        OffsetStore.save(context, learned)
        OffsetStore.saveDetectedPattern(context, TypingPattern.RIGHT_THUMB)
        val calibration = Robolectric.buildActivity(CalibrationActivity::class.java).setup().get()
        
        calibration.findViewById<Button>(R.id.calibration_done).performClick()
        
        assertTrue(calibration.isFinishing)
        assertEquals(TypingPattern.RIGHT_THUMB, OffsetStore.loadDetectedPattern(calibration))
        assertEquals(3.0, OffsetStore.load(calibration).spreadFor("c:a")!!.meanDx, 1e-9)
    }
    
    @Test
    fun `OK is shown outside the setup wizard only`() {
        val calibration = Robolectric.buildActivity(CalibrationActivity::class.java).setup().get()
        assertEquals(View.VISIBLE, calibration.findViewById<Button>(R.id.calibration_done).visibility)
        assertNull(calibration.findViewById<Button>(R.id.wizard_next))
        
        val wizard = Robolectric.buildActivity(CalibrationActivity::class.java, wizardIntent()).setup().get()
        assertEquals(View.GONE, wizard.findViewById<Button>(R.id.calibration_done).visibility)
        assertEquals(View.VISIBLE, wizard.findViewById<Button>(R.id.wizard_next).visibility)
    }
    
    @Test
    fun `moving on in the wizard applies the both-thumbs default when nothing was chosen`() {
        val calibration = Robolectric.buildActivity(CalibrationActivity::class.java, wizardIntent()).setup().get()
        
        calibration.findViewById<Button>(R.id.wizard_next).performClick()
        
        assertTrue(calibration.isFinishing)
        assertEquals(TypingPattern.TWO_THUMBS, OffsetStore.loadDetectedPattern(calibration))
        assertTrue(OffsetStore.load(calibration).totalSamples > 0L)
    }
    
    @Test
    fun `moving on in the wizard never overwrites an already chosen style (D-485)`() {
        OffsetStore.saveDetectedPattern(RuntimeEnvironment.getApplication(), TypingPattern.LEFT_THUMB)
        val calibration = Robolectric.buildActivity(CalibrationActivity::class.java, wizardIntent()).setup().get()
        
        calibration.findViewById<Button>(R.id.wizard_next).performClick()
        
        assertEquals(TypingPattern.LEFT_THUMB, OffsetStore.loadDetectedPattern(calibration))
    }
    
    @Test
    fun `moving on in the wizard keeps touch zones learned without a style`() {
        val context = RuntimeEnvironment.getApplication()
        val learned = OffsetModel()
        learned.restore(mapOf("c:a" to OffsetModel.Stat(count = 50L, meanDx = 3.0)))
        OffsetStore.save(context, learned)
        val calibration = Robolectric.buildActivity(CalibrationActivity::class.java, wizardIntent()).setup().get()
        
        calibration.findViewById<Button>(R.id.wizard_next).performClick()
        
        val model = OffsetStore.load(context)
        assertEquals(3.0, model.spreadFor("c:a")!!.meanDx, 1e-9)
        assertNotNull("a key without data is filled", model.spreadFor("c:b"))
    }
    
    @Test
    fun `closing the wizard here chooses no style`() {
        val calibration = Robolectric.buildActivity(CalibrationActivity::class.java, wizardIntent()).setup().get()
        
        calibration.findViewById<Button>(R.id.wizard_close).performClick()
        
        assertTrue(calibration.isFinishing)
        assertEquals(TypingPattern.UNKNOWN, OffsetStore.loadDetectedPattern(calibration))
    }
    
    private fun wizardIntent(): Intent = SettingsScreenActivity.wizardIntent(RuntimeEnvironment.getApplication(), WizardStep.TYPING)
    
    private fun latestAlertDialog(): AlertDialog {
        return ShadowDialog.getLatestDialog() as AlertDialog
    }
    
    private fun confirmDialog() {
        latestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        shadowOf(Looper.getMainLooper()).idle()
    }
    
    private fun cancelDialog() {
        latestAlertDialog().getButton(AlertDialog.BUTTON_NEGATIVE).performClick()
        shadowOf(Looper.getMainLooper()).idle()
    }
}
