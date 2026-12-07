// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.gesture

import de.froehlichmedia.adaptkey.keyboard.InputSurface
import de.froehlichmedia.adaptkey.keyboard.KeyCode
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * Unit tests for the pure per-gesture swipe-travel requirement (§4 / D-20 / D-35 / D-631 / D-632) - the
 * four threshold classes the view's release-time dispatch (and its D-380 long-press gate) ask for. The
 * calibrated shape (D-46 key-width distance, D-57's ±15%, D-508's percentage scales) is pinned here so
 * refactors cannot silently re-tune a gesture the device already calibrated; the D-631 word-delete class
 * is the D-631 round's own addition, and D-632's instant alt-popup swipe shares it (the generalized
 * per-key class).
 */
class SwipeThresholdTest {
    
    // Fixed geometry mirroring the view's dp bases at density 1: 110 px field base, 44 px space base,
    // 44 px per-key base. Width 360 px = a compact phone keyboard (ten 36 px key-widths).
    private val fieldBase = 110f
    private val spaceBase = 44f
    private val perKeyBase = 44f
    private val width = 360
    
    private fun required(
        keyCode: KeyCode,
        direction: SwipeDirection,
        widthPx: Int = width,
        fieldScale: Float = 1f,
        spaceScale: Float = 1f,
        char: Char? = null,
        surface: InputSurface = InputSurface.LETTERS,
        urlMode: Boolean = false,
        emailMode: Boolean = false
    ): Float = SwipeThreshold.requiredTravelPx(
        keyCode = keyCode,
        direction = direction,
        keyboardWidthPx = widthPx,
        fieldSwipeThresholdPx = fieldBase,
        spaceSwipeThresholdPx = spaceBase,
        perKeySwipeThresholdPx = perKeyBase,
        fieldSwipeScaleFactor = fieldScale,
        spaceSwipeScaleFactor = spaceScale,
        char = char,
        surface = surface,
        urlMode = urlMode,
        emailMode = emailMode
    )
    
    @Test
    fun `the word-delete swipe travels in the small per-key class, not the field distance (D-631)`() {
        // G-02: swipe left on backspace - 44 px at the default scale, width-independent. The field
        // class for the same width would be max(110, 108) * 0.85 = 93.5 px, the distance the gesture
        // could never travel in practice.
        assertEquals(44f, required(KeyCode.DELETE, SwipeDirection.LEFT))
        assertEquals(44f, required(KeyCode.DELETE, SwipeDirection.RIGHT))
        // Width-independent: a tablet keyboard does not widen the word-delete requirement.
        assertEquals(44f, required(KeyCode.DELETE, SwipeDirection.LEFT, widthPx = 800))
    }
    
    @Test
    fun `the word-delete class scales with the field-gesture percentage (D-508)`() {
        assertEquals(44f * 1.2f, required(KeyCode.DELETE, SwipeDirection.LEFT, fieldScale = 1.2f))
        // Below the default scale the caller's SwipeGesture.classify step floors every direction at
        // the 44 px space base, so the user-facing requirement never drops below the direction-detection
        // floor - this pin documents the shape, the floor itself lives at the call site.
        assertEquals(44f * 0.9f, required(KeyCode.DELETE, SwipeDirection.LEFT, fieldScale = 0.9f))
    }
    
    @Test
    fun `the instant alt-popup swipe on period and comma travels in the same per-key class (D-632)`() {
        // Both keys, every popup direction (left / right / up) - "ohne Verzögerung" means the same 44 px
        // per-key world the word delete rides, not the field distance.
        assertEquals(44f, required(KeyCode.CHAR, SwipeDirection.LEFT, char = '.'))
        assertEquals(44f, required(KeyCode.CHAR, SwipeDirection.RIGHT, char = '.'))
        assertEquals(44f, required(KeyCode.CHAR, SwipeDirection.UP, char = '.'))
        assertEquals(44f, required(KeyCode.CHAR, SwipeDirection.LEFT, char = ','))
        assertEquals(44f, required(KeyCode.CHAR, SwipeDirection.UP, char = ','))
        // Width-independent, like every per-key swipe.
        assertEquals(44f, required(KeyCode.CHAR, SwipeDirection.LEFT, widthPx = 800, char = '.'))
        // The D-508 field percentage scales it the same way it scales the word delete.
        assertEquals(44f * 1.2f, required(KeyCode.CHAR, SwipeDirection.LEFT, fieldScale = 1.2f, char = ','))
    }
    
    @Test
    fun `a downward stroke on period keeps the dismissal's field distance (G-03 untouched by D-632)`() {
        // The downward swipe is the global escape hatch - the per-key class must not shorten it.
        assertEquals(110f, required(KeyCode.CHAR, SwipeDirection.DOWN, char = '.'))
        assertEquals(110f, required(KeyCode.CHAR, SwipeDirection.DOWN, char = ','))
    }
    
    @Test
    fun `the alt-popup class stays off URL mode, email mode and non-letters surfaces (D-632 gating)`() {
        // URL/email mode reshapes the letters surface's bottom row: the period key carries the TLD
        // popups there and the page swipe stays - the ordinary classes apply, horizontal AND vertical.
        assertEquals(93.5f, required(KeyCode.CHAR, SwipeDirection.LEFT, urlMode = true, char = '.'))
        assertEquals(110f, required(KeyCode.CHAR, SwipeDirection.UP, urlMode = true, char = '.'))
        assertEquals(93.5f, required(KeyCode.CHAR, SwipeDirection.LEFT, emailMode = true, char = ','))
        // A non-letters surface (the D-19 page swipe world) likewise.
        assertEquals(93.5f, required(KeyCode.CHAR, SwipeDirection.LEFT, surface = InputSurface.SYMBOLS, char = '.'))
        assertEquals(110f, required(KeyCode.CHAR, SwipeDirection.UP, surface = InputSurface.SYMBOLS, char = '.'))
    }
    
    @Test
    fun `vertical gestures on backspace keep the plain field distance (D-46, D-631 leaves them alone)`() {
        // Up opens the settings row (§48), down dismisses (G-03) - the three-key-width world.
        // max(110, 3 * 360/10 = 108) = 110.
        assertEquals(110f, required(KeyCode.DELETE, SwipeDirection.UP))
        assertEquals(110f, required(KeyCode.DELETE, SwipeDirection.DOWN))
    }
    
    @Test
    fun `the space-bar language swipe keeps its hardened small class (D-57, D-508)`() {
        assertEquals(44f * SwipeThreshold.SPACE_SWIPE_FACTOR, required(KeyCode.SPACE, SwipeDirection.LEFT))
        assertEquals(44f * SwipeThreshold.SPACE_SWIPE_FACTOR, required(KeyCode.SPACE, SwipeDirection.RIGHT))
        assertEquals(
            44f * SwipeThreshold.SPACE_SWIPE_FACTOR * 1.1f,
            required(KeyCode.SPACE, SwipeDirection.LEFT, spaceScale = 1.1f)
        )
        // Width-independent - the space class never scales with the keyboard width either.
        assertEquals(
            44f * SwipeThreshold.SPACE_SWIPE_FACTOR,
            required(KeyCode.SPACE, SwipeDirection.LEFT, widthPx = 800)
        )
    }
    
    @Test
    fun `the horizontal page swipe keeps the trimmed three-key-width distance (D-46, D-57)`() {
        // max(110, 108) * 0.85 = 93.5 px on the 360 px keyboard.
        assertEquals(93.5f, required(KeyCode.CHAR, SwipeDirection.LEFT))
        // A narrow keyboard below the fixed base falls back to it (D-46's fallback).
        assertEquals(110f * SwipeThreshold.PAGE_SWIPE_FACTOR, required(KeyCode.CHAR, SwipeDirection.RIGHT, widthPx = 0))
        // A wide keyboard's key-widths dominate the fixed base: max(110, 3 * 800/10 = 240) * 0.85.
        assertEquals(204f, required(KeyCode.CHAR, SwipeDirection.LEFT, widthPx = 800))
        // The D-508 field percentage scales the whole requirement including the factors.
        assertEquals(93.5f * 1.15f, required(KeyCode.CHAR, SwipeDirection.LEFT, fieldScale = 1.15f))
    }
    
    @Test
    fun `vertical field gestures keep the plain three-key-width distance (D-46)`() {
        assertEquals(110f, required(KeyCode.CHAR, SwipeDirection.UP))
        assertEquals(110f, required(KeyCode.CHAR, SwipeDirection.DOWN))
        assertEquals(110f * 1.15f, required(KeyCode.CHAR, SwipeDirection.DOWN, fieldScale = 1.15f))
    }
}
