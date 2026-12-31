// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.touch

import de.froehlichmedia.adaptkey.keyboard.KeyboardForm
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** Unit tests for recognising a mistap that is corrected at once (D-702). */
class MistapCorrectionTrackerTest {

    private val tracker = MistapCorrectionTracker()
    private var now = 1_000L

    private fun tap(id: String) = MistapCorrectionTracker.Tap(id, OffsetModel.LearnedTap(KeyboardForm.FULL_WIDTH, id, 0.02, 0.1, 0.2))

    private fun type(id: String): MistapCorrectionTracker.Tap? {
        now += 200L
        tracker.onPress()
        return tracker.onCharTap(tap(id), now) { first, second -> setOf(first, second) == setOf("c:'", "c:l") }
    }

    private fun backspace() {
        now += 200L
        tracker.onPress()
        tracker.onBackspaceTap()
    }

    @Test
    fun `a character, one Backspace and a neighbouring key give back the first tap, and only once`() {
        type("c:'")
        backspace()

        assertEquals(tap("c:'"), type("c:l"))
        assertNull(type("c:'"))
    }

    @Test
    fun `a key further away is a change of mind`() {
        type("c:'")
        backspace()

        assertNull(type("c:a"))
    }

    @Test
    fun `the same key again corrects nothing`() {
        type("c:l")
        backspace()

        assertNull(type("c:l"))
    }

    @Test
    fun `two Backspaces are no direct correction`() {
        type("c:'")
        backspace()
        backspace()

        assertNull(type("c:l"))
    }

    @Test
    fun `without a Backspace nothing is corrected`() {
        type("c:'")

        assertNull(type("c:l"))
    }

    @Test
    fun `a press in between that was no tap breaks the sequence`() {
        type("c:'")
        tracker.onPress()
        backspace()
        assertNull(type("c:l"))

        type("c:'")
        backspace()
        tracker.onPress()
        assertNull(type("c:l"))
    }

    @Test
    fun `a late correction does not count`() {
        type("c:'")
        backspace()
        now += MistapCorrectionTracker.MAX_CORRECTION_MS

        assertNull(type("c:l"))
    }

    @Test
    fun `a reset forgets the tap`() {
        type("c:'")
        backspace()
        tracker.reset()

        assertNull(type("c:l"))
    }
}
