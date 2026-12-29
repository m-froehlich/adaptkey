// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

/**
 * D-702 (Apostrophe Seed and Growing Sticky Zone): how far Backspace currently reaches into its neighbour keys.
 *
 * The reach helps while several characters are deleted quickly, so it is off after a single Backspace and grows with
 * every further one that follows within the time window. A tap taken from a neighbour still deletes and keeps the window
 * open, but makes the zone smaller again: without that, somebody who goes on typing on a neighbour key right after a
 * fast series would keep deleting for as long as no pause is made.
 *
 * Free of Android types and of a clock of its own; the caller passes the time.
 */
class StickyBackspaceZone {

    /** The current step, from 0 (off) to the last entry of [FRACTIONS]. */
    var level = 0
        private set

    private var lastActivationAtMs: Long? = null
    private var lastWasRedirected = false

    /**
     * @param nowMs the current time
     * @param windowMs how long a Backspace keeps the zone alive
     *
     * @return whether the last Backspace is recent enough for the zone to count at all
     */
    fun isOpen(nowMs: Long, windowMs: Long): Boolean {
        val last = lastActivationAtMs ?: return false
        return nowMs - last <= windowMs
    }

    /**
     * The share of a neighbour key, measured from the side facing Backspace, that belongs to Backspace right now.
     *
     * @param isEnter whether the neighbour is Enter, which is guarded from the first Backspace on because a mistap there
     *        can send a message
     * @param nowMs the current time
     * @param windowMs how long a Backspace keeps the zone alive
     *
     * @return the share between 0 and 1; 0 means that the zone is off, including the gap between the two keys
     */
    fun fractionFor(isEnter: Boolean, nowMs: Long, windowMs: Long): Float {
        if (!isOpen(nowMs, windowMs)) {
            return 0f
        }
        val fraction = FRACTIONS[level]
        // Not right after a redirected tap: the minimum would otherwise keep Enter unreachable without a pause.
        return if (isEnter && !lastWasRedirected) maxOf(fraction, ENTER_MIN_FRACTION) else fraction
    }

    /**
     * Records a tap that hit Backspace itself.
     *
     * @param nowMs the current time
     * @param windowMs how long a Backspace keeps the zone alive
     */
    fun onBackspaceTap(nowMs: Long, windowMs: Long) {
        level = if (isOpen(nowMs, windowMs)) minOf(level + 1, FRACTIONS.lastIndex) else 0
        lastActivationAtMs = nowMs
        lastWasRedirected = false
    }

    /**
     * Records a tap on a neighbour key that the zone turned into a Backspace.
     *
     * @param nowMs the current time
     */
    fun onRedirectedTap(nowMs: Long) {
        level = maxOf(level - 1, 0)
        lastActivationAtMs = nowMs
        lastWasRedirected = true
    }

    /**
     * Records a deletion made by holding Backspace, which is no series of taps and therefore lets nothing grow.
     *
     * @param nowMs the current time
     */
    fun onHoldTick(nowMs: Long) {
        level = 0
        lastActivationAtMs = nowMs
        lastWasRedirected = false
    }

    /** Records a tap on any other key, which ends the series. */
    fun onOtherKey() {
        level = 0
        lastActivationAtMs = null
        lastWasRedirected = false
    }

    companion object {

        /** The share of a neighbour key per [level]; growing faster than linearly at first, 0.45 being D-361's old fixed value. */
        private val FRACTIONS = floatArrayOf(0f, 0.05f, 0.15f, 0.30f, 0.45f)

        private const val ENTER_MIN_FRACTION = 0.15f
    }
}
