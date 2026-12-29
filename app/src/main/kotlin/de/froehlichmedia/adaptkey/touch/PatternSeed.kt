// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.touch

import kotlin.math.abs

/**
 * D-68: derives sensible initial per-key touch zones (T-03) directly from an explicitly chosen typing
 * pattern, instead of guessing it from a short typing sample (the old T-04 auto-detection).
 *
 * The shape follows the pattern's physical reach: for a one-sided finger/thumb pattern, keys near that
 * hand's "home" third stay tight and precise; the zone widens and grows less certain the further a key is
 * from home, deliberately smearing into the neighbouring key's territory at the far edge. Thumb patterns
 * start less precise even at home (short lever, awkward angle) and widen further still, with extra
 * widening the closer a key is to the top row - a thumb's hardest reach is the far top corner, not just
 * sideways. Two-thumb typing has no left/right skew at all: a flat, moderately wide zone on every key.
 *
 * D-71: the systematic-offset *direction* is also seeded now, not left at zero. A one-sided pattern's far
 * reach is a fixed-pivot arc (the wrist for a finger, the base of the thumb for a thumb), which physically
 * tends to fall short of the visual target the further it reaches - this is not a personal habit to wait
 * and learn, it is the same physical undershoot for essentially anyone typing this way, so it is safe to
 * seed directly: the expected strike point is nudged towards home, growing with reach, and for a thumb
 * also downwards (towards the home row) the closer a key is to the top row. Two-thumb typing keeps no
 * directional skew at all, matching its flat spread.
 *
 * D-235: the horizontal spread/shift is scaled against a single *reference* half-width (an ordinary letter
 * key's, the median across [geometry]) rather than each key's own actual half-width. A key that is
 * deliberately widened beyond that reference (L-02's period/comma) exists specifically to reduce mistaps -
 * scaling its seeded tolerance by its own (larger) half-width would give it an even bigger absolute zone for
 * free, exactly cancelling the reason it was widened in the first place, while a narrower key (e.g. a
 * shrunk symbol-page key) would get an undeservedly tight one. Vertical spread still uses each key's own
 * half-height - no comparable deliberate height-widening exists in this app to correct for.
 *
 * D-656: the seed can cover more than the char keys - the letters surface's Backspace and Enter join the
 * seeded set ([geometry]), because they contest every tap in the likelihood model and must not start from
 * a bare default there. The *reference* statistics (keyboard width, row span, median half-width) are
 * derived from [referenceGeometry] instead - kept at the CHAR subset by every caller - so extending the
 * seeded set with the two action keys cannot move any existing key's seed by a pixel: the reach model's
 * home fraction, row fractions and spread scale all stay exactly what they always were, and the action
 * keys simply receive the same reach-shaped treatment any other row-end key gets. (Backspace/Enter share
 * their rows with char keys - the bottom row's comma/period and the third row's letters - so the row span
 * is unaffected by them in practice; the reference-subset rule makes that a guarantee, not an accident.)
 */
object PatternSeed {
    
    /**
     * Seeds initial per-key statistics for [pattern] from [geometry] (typically
     * `AdaptKeyboardView.charKeyGeometry()`). [TypingPattern.UNKNOWN] seeds nothing, so an explicit
     * "not chosen" state leaves any existing model untouched.
     *
     * @param pattern the user's explicitly chosen typing pattern
     * @param geometry every seedable key's geometry (centre and half-size) - the CHAR keys plus, since
     *   D-656, Backspace and Enter on the letters surface
     * @param referenceGeometry the geometry the reference statistics (keyboard width, row span, median
     *   half-width, D-235) derive from - the CHAR subset, so the D-656 action keys cannot skew them;
     *   defaults to [geometry] itself, the pre-D-656 behaviour every existing caller and test keeps
     * @return per-key seed statistics, ready for [OffsetModel.restore]; empty for [TypingPattern.UNKNOWN]
     *   or empty [geometry]
     */
    fun seed(
        pattern: TypingPattern,
        geometry: List<OffsetModel.Candidate>,
        referenceGeometry: List<OffsetModel.Candidate> = geometry
    ): Map<String, OffsetModel.Stat> {
        if (pattern == TypingPattern.UNKNOWN || geometry.isEmpty() || referenceGeometry.isEmpty()) {
            return emptyMap()
        }
        // D-235: the median is robust against the handful of deliberately widened/narrowed outliers
        // (period/comma, ...) that would otherwise skew a plain mean. D-656: computed over
        // [referenceGeometry], the CHAR subset, so the seeded action keys cannot move the reference.
        val keyboardWidth = (referenceGeometry.maxOf { it.centerX + it.halfWidth } - referenceGeometry.minOf { it.centerX - it.halfWidth }).toDouble()
        val minY = referenceGeometry.minOf { it.centerY }
        val maxY = referenceGeometry.maxOf { it.centerY }
        val referenceHalfWidth = referenceGeometry.map { it.halfWidth }.sorted().let { it[it.size / 2] }.toDouble()
        val result = HashMap<String, OffsetModel.Stat>()
        for (c in geometry) {
            val rowFraction = if (maxY > minY) ((c.centerY - minY) / (maxY - minY)).toDouble() else 0.0
            val shape = shapeFor(pattern, c, keyboardWidth, rowFraction, referenceHalfWidth)
            result[c.id] = OffsetModel.Stat(
                count = SEED_COUNT,
                meanDx = shape.meanDx,
                meanDy = shape.meanDy,
                m2Dx = shape.stdDevX * shape.stdDevX * (SEED_COUNT - 1L),
                m2Dy = shape.stdDevY * shape.stdDevY * (SEED_COUNT - 1L)
            )
        }
        return result
    }
    
    /** The seeded shape for one key: symmetric spread ([stdDevX] / [stdDevY]) plus a directional bias
     * ([meanDx] / [meanDy], D-71) shifting the expected strike point away from the key's own centre. */
    private data class Shape(val stdDevX: Double, val stdDevY: Double, val meanDx: Double, val meanDy: Double)
    
    /**
     * D-702: the apostrophe key is aimed at deliberately instead of being hit in the flow of typing, so neither the
     * spread nor the shift that grow with the reach apply to it. Seeded like a letter it took taps far inside `l`.
     */
    private fun apostropheShape(pattern: TypingPattern, c: OffsetModel.Candidate, referenceHalfWidth: Double): Shape {
        val stdDevYFactor = when (pattern) {
            TypingPattern.TWO_THUMBS -> TWO_THUMBS_STD_Y
            TypingPattern.LEFT_THUMB, TypingPattern.RIGHT_THUMB -> THUMB_BASE_VERT_STD
            else -> INDEX_BASE_VERT_STD
        }
        return Shape(APOSTROPHE_STD_X * referenceHalfWidth, stdDevYFactor * c.halfHeight, 0.0, 0.0)
    }
    
    private fun shapeFor(
        pattern: TypingPattern,
        c: OffsetModel.Candidate,
        keyboardWidth: Double,
        rowFraction: Double,
        referenceHalfWidth: Double
    ): Shape {
        if (c.id == APOSTROPHE_KEY_ID) {
            return apostropheShape(pattern, c, referenceHalfWidth)
        }
        if (pattern == TypingPattern.TWO_THUMBS) {
            // No positional skew at all - flat spread, no directional bias.
            return Shape(TWO_THUMBS_STD_X * referenceHalfWidth, TWO_THUMBS_STD_Y * c.halfHeight, 0.0, 0.0)
        }
        val isThumb = pattern == TypingPattern.LEFT_THUMB || pattern == TypingPattern.RIGHT_THUMB
        val homeFraction = when (pattern) {
            TypingPattern.LEFT_INDEX_FINGER -> INDEX_HOME_FRACTION
            TypingPattern.RIGHT_INDEX_FINGER -> 1.0 - INDEX_HOME_FRACTION
            TypingPattern.LEFT_THUMB -> THUMB_HOME_FRACTION
            TypingPattern.RIGHT_THUMB -> 1.0 - THUMB_HOME_FRACTION
            else -> 0.5
        }
        val homeX = homeFraction * keyboardWidth
        val awayFromHome = c.centerX - homeX
        val reach = (abs(awayFromHome) / (keyboardWidth / 2.0)).coerceIn(0.0, 1.0)
        val baseX = if (isThumb) THUMB_BASE_STD else INDEX_BASE_STD
        val gainX = if (isThumb) THUMB_REACH_GAIN else INDEX_REACH_GAIN
        var stdDevXFactor = baseX + gainX * reach
        var stdDevYFactor = if (isThumb) THUMB_BASE_VERT_STD else INDEX_BASE_VERT_STD
        // D-71: the far-reach undershoot, growing with reach, pointed back towards home (opposite sign
        // from awayFromHome) - zero at home, where there is no reason to expect a directional bias.
        var shiftXFactor = (if (isThumb) THUMB_SHIFT_GAIN else INDEX_SHIFT_GAIN) * reach
        var meanDy = 0.0
        if (isThumb) {
            // Thumb top-row refinement: a thumb struggles more with the far/top row than with pure sideways
            // reach, so widen both axes further the closer a key is to the top row (1 = top row, 0 = bottom
            // letter row), and the same reach also undershoots downwards, towards the home row.
            val topRowPenalty = 1.0 - rowFraction
            stdDevYFactor += THUMB_TOP_ROW_VERT_GAIN * topRowPenalty
            stdDevXFactor += THUMB_TOP_ROW_HORIZ_GAIN * topRowPenalty
            shiftXFactor += THUMB_TOP_ROW_SHIFT_GAIN * topRowPenalty
            meanDy = THUMB_TOP_ROW_SHIFT_GAIN * topRowPenalty * c.halfHeight
        }
        val meanDx = if (awayFromHome > 0.0) -shiftXFactor * referenceHalfWidth else if (awayFromHome < 0.0) shiftXFactor * referenceHalfWidth else 0.0
        return Shape(stdDevXFactor * referenceHalfWidth, stdDevYFactor * c.halfHeight, meanDx, meanDy)
    }
    
    // Seed sample count - just above OffsetModel.DEFAULT_WARMUP_SAMPLES (20), so resolve() uses the seeded
    // likelihood immediately, but a user's first few dozen real taps can still meaningfully pull it towards
    // their own behaviour.
    private const val SEED_COUNT = 25L
    
    // Normalised home position (fraction of keyboard width) for a left-hand pattern; the right-hand pattern
    // mirrors it as (1 - fraction).
    private const val INDEX_HOME_FRACTION = 1.0 / 6.0
    private const val THUMB_HOME_FRACTION = 0.20
    
    // Horizontal spread as a fraction of a key's half-width: base (at home) + gain * reach (0..1).
    private const val INDEX_BASE_STD = 0.35
    private const val INDEX_REACH_GAIN = 0.9
    private const val THUMB_BASE_STD = 0.55
    private const val THUMB_REACH_GAIN = 1.1
    
    // Vertical spread as a fraction of a key's half-height, flat (no reach dependency) for fingers.
    private const val INDEX_BASE_VERT_STD = 0.45
    private const val THUMB_BASE_VERT_STD = 0.5
    
    // Thumb-only extra widening the closer a key is to the top row.
    private const val THUMB_TOP_ROW_VERT_GAIN = 0.6
    private const val THUMB_TOP_ROW_HORIZ_GAIN = 0.3
    
    // D-71: horizontal undershoot-towards-home bias as a fraction of a key's half-width, at full reach (0
    // at home, growing linearly with reach) - deliberately smaller than the matching spread gain above, so
    // the shifted expected point still sits within (or just at the edge of) the key's own territory rather
    // than fully inside the home-side neighbour; the spread already covers the rest of the uncertainty.
    private const val INDEX_SHIFT_GAIN = 0.5
    private const val THUMB_SHIFT_GAIN = 0.6
    
    // D-71: thumb-only extra undershoot (both horizontal and, via meanDy, vertical) the closer a key is to
    // the top row - the same compounding reach that widens the spread there also biases the strike point.
    private const val THUMB_TOP_ROW_SHIFT_GAIN = 0.35
    
    // Two-thumb typing: flat, moderately wide, no positional skew at all.
    private const val TWO_THUMBS_STD_X = 0.65
    private const val TWO_THUMBS_STD_Y = 0.55
    
    // D-702: the apostrophe key right of `l`/`m`. With 0.45 it could still win a tap in the corner of a narrowly
    // learned `l` once its own spread had grown to the variance ceiling.
    private const val APOSTROPHE_KEY_ID = "c:'"
    private const val APOSTROPHE_STD_X = 0.35
}
