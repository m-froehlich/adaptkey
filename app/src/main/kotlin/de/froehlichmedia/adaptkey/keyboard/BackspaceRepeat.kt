// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

import kotlin.math.pow

/**
 * Pure timing/policy for the accelerating backspace-on-hold behaviour (D-07 / D-31).
 *
 * Holding backspace starts repeating after [INITIAL_DELAY_MS]. Character-wise deletion starts at
 * [CHAR_START_DELAY_MS] and accelerates only **moderately** ([CHAR_ACCELERATION]) towards a floor
 * ([CHAR_MIN_DELAY_MS]), so it never runs away. Once roughly [WORD_MODE_AFTER_CHARS] characters have gone
 * it switches to **word-wise** deletion at a clearly **slower**, fixed cadence ([WORD_DELAY_MS]) - so the
 * jump into word deletion is a visible slow-down the user can follow and stop at the right moment.
 *
 * The delay is a function of how many characters have already been removed, so the service (which knows
 * that count and drives the deletion) can return the next delay each tick; the view only owns the timer.
 * The whole policy stays Android-free and unit-testable.
 */
object BackspaceRepeat {
    
    /** Delay before the first repeat fires, giving a normal tap room to be just a single deletion. */
    const val INITIAL_DELAY_MS = 400L
    
    /**
     * Character-wise starting interval; the moderate acceleration decays from here (D-56: a touch quicker;
     * §59: another ~9% quicker still, uniformly with [CHAR_MIN_DELAY_MS] so the decay curve's shape is
     * unchanged, only its overall speed).
     */
    const val CHAR_START_DELAY_MS = 150L
    
    /** Fastest character-wise interval the acceleration is clamped to (D-56 / §59, see [CHAR_START_DELAY_MS]). */
    const val CHAR_MIN_DELAY_MS = 45L
    
    /** Geometric decay factor per removed character - close to 1 so acceleration stays gentle (D-31). */
    const val CHAR_ACCELERATION = 0.90
    
    /** Characters removed during a hold before deletion switches from character-wise to word-wise. */
    const val WORD_MODE_AFTER_CHARS = 16
    
    /**
     * Word-wise deletion cadence: clearly slower than character-wise, so it is followable (D-31; §59: ~9%
     * quicker, matching the same round-number reduction applied to the character-wise interval above).
     */
    const val WORD_DELAY_MS = 300L
    
    /** Default repeat speed in percent: the tick timing above, unscaled. */
    const val DEFAULT_SPEED_PERCENT = 100
    
    /**
     * The selectable repeat speeds in percent, slowest first - the settings slider's stored values (50 % doubles
     * every tick delay, 300 % cuts it to a third).
     */
    val SPEED_STEPS_PERCENT: List<Int> = listOf(50, 75, 100, 150, 200, 300)
    
    /** Shortest tick delay any speed may produce, so even the fastest step stays a visible repeat. */
    const val MIN_TICK_DELAY_MS = 15L
    
    /**
     * Resolves a stored speed setting (the percent as a string, e.g. "150") into one of the
     * [SPEED_STEPS_PERCENT]; a missing, unparsable or off-step value (e.g. from a hand-edited backup) falls
     * back to [DEFAULT_SPEED_PERCENT] - the same position the settings slider shows for it, so the screen
     * never shows a different speed than the one in effect.
     *
     * @param key the stored value, or null when never written
     * @return the speed in percent, always one of [SPEED_STEPS_PERCENT]
     */
    fun speedPercentFromKey(key: String?): Int {
        val parsed = key?.trim()?.toIntOrNull() ?: return DEFAULT_SPEED_PERCENT
        return if (parsed in SPEED_STEPS_PERCENT) parsed else DEFAULT_SPEED_PERCENT
    }
    
    /**
     * The word-wise cadence ([WORD_DELAY_MS]) at the given repeat speed.
     *
     * @param speedFactor the repeat speed as a factor (1.0 = default); delays scale by 1 / [speedFactor]
     * @return the word-wise tick delay in milliseconds, never below [MIN_TICK_DELAY_MS]
     * @throws IllegalArgumentException when [speedFactor] is not positive
     */
    fun wordDelayMs(speedFactor: Double = 1.0): Long {
        require(speedFactor > 0.0) { "speedFactor must be > 0" }
        return Math.round(WORD_DELAY_MS / speedFactor).coerceAtLeast(MIN_TICK_DELAY_MS)
    }
    
    /**
     * Whether the deletion at this point in the hold should remove a whole word rather than a single
     * character (D-07): true once [charsDeleted] has reached [WORD_MODE_AFTER_CHARS].
     *
     * @param charsDeleted the number of characters already removed during the current hold
     * @return true when the next deletion should be word-wise
     */
    fun deletesWord(charsDeleted: Int): Boolean {
        return charsDeleted >= WORD_MODE_AFTER_CHARS
    }
    
    /**
     * The delay before the next deletion, given how many characters have been removed so far: the moderate
     * character-wise decay while below the word threshold, and the slower fixed word-wise cadence at/after
     * it (D-31). Every delay (start, floor and word cadence) is divided by [speedFactor], so the curve keeps
     * its shape at any speed; [speedFactor] 1.0 reproduces the unscaled timing exactly. No delay ever drops
     * below [MIN_TICK_DELAY_MS].
     *
     * @param charsDeleted the number of characters removed so far during the hold
     * @param speedFactor the user's repeat speed as a factor (1.0 = default, 2.0 = twice as fast)
     * @return the delay in milliseconds until the next deletion
     * @throws IllegalArgumentException when [charsDeleted] is negative or [speedFactor] is not positive
     */
    fun nextDelayMs(charsDeleted: Int, speedFactor: Double = 1.0): Long {
        require(charsDeleted >= 0) { "charsDeleted must be >= 0" }
        require(speedFactor > 0.0) { "speedFactor must be > 0" }
        if (deletesWord(charsDeleted)) {
            return wordDelayMs(speedFactor)
        }
        val floor = Math.round(CHAR_MIN_DELAY_MS / speedFactor).coerceAtLeast(MIN_TICK_DELAY_MS)
        val decayed = (CHAR_START_DELAY_MS / speedFactor * CHAR_ACCELERATION.pow(charsDeleted)).toLong()
        return decayed.coerceAtLeast(floor)
    }
}
