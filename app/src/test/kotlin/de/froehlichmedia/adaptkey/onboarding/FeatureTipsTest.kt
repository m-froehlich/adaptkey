// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.onboarding

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Unit tests for [FeatureTips], D-560's pure state machine: exactly one active tip, the tap/budget/
 * field-change endings, the D-563 two-commit budget (and the arming commit never counting toward
 * it), and the "flag write happens exactly once, at arming" contract the service relies on.
 */
class FeatureTipsTest {
    
    private fun tips(): FeatureTips = FeatureTips()
    
    private fun arm(tips: FeatureTips, text: String = "✨ tip"): Boolean =
        tips.arm(FeatureTipId.AUTOCORRECT, text)
    
    @Test
    fun `arm activates the tip and reports the flag write exactly once`() {
        val tips = tips()
        
        assertTrue(arm(tips, "typed -> committed"))
        
        assertEquals(FeatureTipId.AUTOCORRECT, tips.active?.id)
        assertEquals("typed -> committed", tips.active?.chipText)
    }
    
    @Test
    fun `a second arm while one is active is refused and keeps the first`() {
        val tips = tips()
        arm(tips, "first")
        
        assertFalse(arm(tips, "second"))
        
        assertEquals("first", tips.active?.chipText)
    }
    
    @Test
    fun `after a tap the next trigger arms again`() {
        val tips = tips()
        arm(tips, "first")
        
        tips.onTap()
        
        assertNull(tips.active)
        assertTrue(arm(tips, "second"))
    }
    
    @Test
    fun `a tap does nothing when no tip is active`() {
        val tips = tips()
        
        tips.onTap()
        
        assertNull(tips.active)
    }
    
    @Test
    fun `the first commit keeps the tip and the second yields the bar`() {
        val tips = tips()
        arm(tips)
        
        tips.onWordCommitted()
        assertEquals(FeatureTips.COMMIT_BUDGET - 1, 1)
        assertTrue(tips.active != null, "one committed word keeps the tip up")
        
        tips.onWordCommitted()
        assertNull(tips.active, "the second committed word yields the bar")
    }
    
    @Test
    fun `a commit counts nothing while no tip is active`() {
        val tips = tips()
        
        tips.onWordCommitted()
        tips.onWordCommitted()
        
        assertNull(tips.active)
        // The counter never accumulated - the next armed tip gets its full budget.
        arm(tips)
        tips.onWordCommitted()
        assertTrue(tips.active != null)
    }
    
    @Test
    fun `a field change ends the tip and keeps it ended through further commits`() {
        val tips = tips()
        arm(tips)
        
        tips.onFieldFinished()
        
        assertNull(tips.active)
        tips.onWordCommitted()
        assertNull(tips.active)
    }
    
    @Test
    fun `the budget constant is the decided two commits`() {
        // D-563 (Nutzer-Call 2026-11-18, §4 of plan feature-tips.md): gone "nach dem nächsten oder
        // übernächsten Wort" was decided as exactly two commits. Pinned so a retune is a conscious
        // change here, not an accident elsewhere.
        assertEquals(2, FeatureTips.COMMIT_BUDGET)
    }
    
    @Test
    fun `the D-632 alt-swipe tip arms exactly once like every event tip`() {
        val tips = tips()
        
        assertTrue(tips.arm(FeatureTipId.ALT_SWIPE, "✨ swipe on . or ,"))
        assertEquals(FeatureTipId.ALT_SWIPE, tips.active?.id)
        // The one-active rule: a second arm (a second swipe-open while the tip is up) is refused and
        // never marks the tip - the store decides when it may fire again, the machine only shapes the
        // window.
        assertFalse(tips.arm(FeatureTipId.ALT_SWIPE, "second"))
        assertEquals("✨ swipe on . or ,", tips.active?.chipText)
        
        // And after the budget ends it, the trigger may arm it again (the store keeps it silent on
        // device; the machine's own contract is untouched).
        tips.onWordCommitted()
        tips.onWordCommitted()
        assertNull(tips.active)
        assertTrue(tips.arm(FeatureTipId.ALT_SWIPE, "again"))
    }
    
    @Test
    fun `the D-642 space-update tip arms exactly once like every event tip`() {
        val tips = tips()
        
        assertTrue(tips.arm(FeatureTipId.SPACE_UPDATE_SHORTCUT, "✨ update waiting"))
        assertEquals(FeatureTipId.SPACE_UPDATE_SHORTCUT, tips.active?.id)
        // The one-active rule is the flag-write contract's other half: a rejected arm (another tip
        // was active at the marker's switch-on) returns false - and the service writes the store
        // flag only after a successful arm, so nothing is marked shown and the next marker-visible
        // refresh tries again (the D-642 self-healing).
        assertFalse(tips.arm(FeatureTipId.AUTOCORRECT, "the active tip wins"))
        assertEquals("✨ update waiting", tips.active?.chipText)
        
        // And after the budget ends it, the trigger may arm it again (the store keeps it silent on
        // device; the machine's own contract is untouched).
        tips.onWordCommitted()
        tips.onWordCommitted()
        assertNull(tips.active)
        assertTrue(tips.arm(FeatureTipId.SPACE_UPDATE_SHORTCUT, "again"))
    }
    
    @Test
    fun `every feature tip id - the D-632 one included - derives a unique store key`() {
        // The persistence contract behind "resetAll() deckt ihn": FeatureTipStore.resetAll() and the
        // backup exclusion both iterate FeatureTipId.entries and match by the KEY_PREFIX, so a new
        // enum entry is automatically resettable and backup-excluded as long as its key derives
        // uniquely. This pin fails the moment an entry would collide or escape that derivation.
        val keys = FeatureTipId.entries.map { FeatureTipStore.keyFor(it) }
        assertEquals(FeatureTipId.entries.size, keys.toSet().size)
        assertTrue(keys.contains("feature_tip_shown_alt_swipe"))
        assertTrue(keys.contains("feature_tip_shown_space_update_shortcut"))
        assertTrue(keys.all { it.startsWith(FeatureTipStore.KEY_PREFIX) })
    }
}
