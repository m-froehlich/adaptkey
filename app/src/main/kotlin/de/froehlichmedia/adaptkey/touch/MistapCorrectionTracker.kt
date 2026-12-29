// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.touch

/**
 * D-702 (Apostrophe Seed and Growing Sticky Zone): recognises a mistap that the user corrects at once, so that the
 * touch model can forget it - a character, exactly one Backspace, then a different character on a neighbouring key.
 *
 * Every press is announced by [onPress], but only a press that ends as a plain tap reaches [onCharTap] or
 * [onBackspaceTap]. A swipe, a hold, a long-press or a glide stroke in between therefore leaves a gap in the numbering,
 * and the three taps no longer count as one direct sequence.
 */
class MistapCorrectionTracker {

    /**
     * A tap with everything [OffsetModel.unrecord] needs to take it back.
     *
     * @property id the id of the key the tap was given to
     * @property centerX the key centre x at the time of the tap
     * @property centerY the key centre y at the time of the tap
     * @property x the raw tap x
     * @property y the raw tap y
     * @property weight the weight [OffsetModel.record] returned, or [OffsetModel.NOT_RECORDED_WEIGHT]
     * @property size the contact area of the tap
     */
    data class Tap(
        val id: String,
        val centerX: Float,
        val centerY: Float,
        val x: Float,
        val y: Float,
        val weight: Double,
        val size: Float
    )

    private var pressNumber = 0L
    private var candidate: Tap? = null
    private var candidatePress = 0L
    private var candidateAtMs = 0L
    private var isDeleted = false

    /** Announces a new press, whatever becomes of it. */
    fun onPress() {
        pressNumber++
    }

    /**
     * Records a character that was typed by a plain tap.
     *
     * @param tap the tap
     * @param nowMs the current time
     * @param isNeighbour tells whether two keys, given by their ids, lie directly next to each other
     *
     * @return the earlier tap that this one corrects and that the touch model should forget, or null
     */
    fun onCharTap(tap: Tap, nowMs: Long, isNeighbour: (String, String) -> Boolean): Tap? {
        val previous = candidate
        val isCorrection = previous != null && isDeleted && pressNumber == candidatePress + 2 &&
            nowMs - candidateAtMs <= MAX_CORRECTION_MS && previous.id != tap.id && isNeighbour(previous.id, tap.id)
        candidate = tap
        candidatePress = pressNumber
        candidateAtMs = nowMs
        isDeleted = false
        return if (isCorrection) previous else null
    }

    /** Records a Backspace that was typed by a plain tap. */
    fun onBackspaceTap() {
        isDeleted = candidate != null && pressNumber == candidatePress + 1
    }

    /** Forgets everything, e.g. when the field or the touch model changes. */
    fun reset() {
        candidate = null
        isDeleted = false
    }

    companion object {

        /** The longest time between the mistap and its correction; later the user may simply have changed their mind. */
        const val MAX_CORRECTION_MS = 3000L
    }
}
