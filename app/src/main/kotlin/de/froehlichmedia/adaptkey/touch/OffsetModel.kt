// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.touch

import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/**
 * Personal 2D offset model (T-03): learns where the user strikes each key and gives a tap to the key that explains it best.
 *
 * D-712 (Touch Learning Core): only the **position** is learned. The size of a zone always comes from the seed of the typing
 * style ([PatternSeed]). A learned size made the most typed keys shrink, because taps at the edge of a zone were trusted
 * least, and their rarely typed neighbours took over the space.
 *
 * - **Learning step:** a tap moves the learned offset by `1 / (min(n, [MEMORY_TAPS]) + [SEED_MASS])` of its distance, where
 *   `n` starts at [SEED_MASS]. A few stray taps hardly move a zone, a habit wins over the seed, and old taps fade.
 * - **Fractions:** offsets are stored as fractions of the key's half-width and half-height, separately per [Orientation], so
 *   they hold for every keyboard height and key size.
 * - **Pages that do not learn:** with no active orientation (the symbol pages) taps are resolved by the key areas alone.
 * - **Caps** (D-109/D-133/D-231/D-233/D-397): the offset used for a key is bounded, the learned one is not.
 *
 * The class is free of Android dependencies; persistence is delegated to [OffsetStore].
 *
 * @property maxOffsetFactor the offset used for a key is capped to this fraction of its half-size
 */
class OffsetModel(val maxOffsetFactor: Double = DEFAULT_MAX_OFFSET_FACTOR) {
    
    /** The screen orientations with their own learned offsets. */
    enum class Orientation {
        PORTRAIT,
        LANDSCAPE
    }
    
    /**
     * What was learned for one key.
     *
     * @property count the number of taps learned
     * @property offsetX the learned strike point relative to the key centre, as a fraction of the half-width
     * @property offsetY the learned strike point relative to the key centre, as a fraction of the half-height
     */
    data class Stat(val count: Long, val offsetX: Double, val offsetY: Double)
    
    /**
     * The starting point for one key, derived from the typing style, in view pixels.
     *
     * @property meanDx the expected strike point relative to the key centre (D-71)
     * @property meanDy the expected strike point relative to the key centre (D-71)
     * @property stdDevX the horizontal size of the zone
     * @property stdDevY the vertical size of the zone
     */
    data class Seed(
        val meanDx: Double,
        val meanDy: Double,
        val stdDevX: Double,
        val stdDevY: Double
    )
    
    /**
     * A tap that was learned, as [unrecord] needs it to take the tap back.
     *
     * @property orientation the orientation the tap was learned for
     * @property id the id of the key the tap was given to
     * @property step the share of the distance the learned offset moved by
     * @property offsetX the tap relative to the key centre, as a fraction of the half-width
     * @property offsetY the tap relative to the key centre, as a fraction of the half-height
     */
    data class LearnedTap(val orientation: Orientation, val id: String, val step: Double, val offsetX: Double, val offsetY: Double)
    
    /**
     * A candidate key with the geometry needed to score and record a tap.
     *
     * @property maxDownwardOffsetFactor D-133: overrides [maxOffsetFactor] for this candidate's downward (+y) offset only,
     *           e.g. the bottom letter row's own harder bound against drifting toward the space bar; null means
     *           "use [maxOffsetFactor]", as for the other three
     * @property maxUpwardOffsetFactor D-231: the same for the upward (-y) direction, e.g. Enter toward Backspace
     * @property maxRightwardOffsetFactor D-233: the same for the rightward (+x) direction, e.g. `m` toward Backspace
     * @property maxLeftwardOffsetFactor D-233: the same for the leftward (-x) direction, e.g. Backspace toward `m`
     */
    data class Candidate(
        val id: String,
        val centerX: Float,
        val centerY: Float,
        val halfWidth: Float,
        val halfHeight: Float,
        val maxDownwardOffsetFactor: Double? = null,
        val maxUpwardOffsetFactor: Double? = null,
        val maxRightwardOffsetFactor: Double? = null,
        val maxLeftwardOffsetFactor: Double? = null
    )
    
    private val stats = Orientation.entries.associateWith { HashMap<String, Stat>() }
    
    /** The seeds of the keys currently shown; never persisted, always derived again (see [activate]). */
    private var seeds: Map<String, Seed> = emptyMap()
    
    /** The orientation being typed in, or null on a page that does not learn. */
    var orientation: Orientation? = Orientation.PORTRAIT
        private set
    
    private val activeStats: HashMap<String, Stat>?
        get() = orientation?.let { stats.getValue(it) }
    
    /** The number of taps learned, over all keys and orientations. */
    val totalSamples: Long
        get() = stats.values.sumOf { keys -> keys.values.sumOf { it.count } }
    
    /**
     * Prepares the model for the keys currently shown. Called whenever the model, the typing style or the layout changes.
     * An empty [geometry] (the view is not laid out yet) changes nothing.
     *
     * @param orientation the orientation to use and learn for, or null for a page that does not learn
     * @param pattern the chosen typing style; [TypingPattern.UNKNOWN] has no seeds, zones then start at the key centre
     * @param geometry every seedable key
     * @param referenceGeometry the char keys, from which the seed derives its reference sizes (D-656)
     */
    fun activate(orientation: Orientation?, pattern: TypingPattern, geometry: List<Candidate>, referenceGeometry: List<Candidate> = geometry) {
        if (geometry.isEmpty() || referenceGeometry.isEmpty()) {
            return
        }
        this.orientation = orientation
        seeds = if (orientation == null) emptyMap() else PatternSeed.seed(pattern, geometry, referenceGeometry)
    }
    
    /**
     * @param id the key id
     * @return what was learned for the key in the active orientation, or null when nothing was
     */
    fun statFor(id: String): Stat? = activeStats?.get(id)
    
    /**
     * @param id the key id
     * @return the seed of the key, or null when the typing style is unknown or the page does not learn
     */
    fun seedFor(id: String): Seed? = seeds[id]
    
    /**
     * The expected strike point of a key before any cap: the learned one, else the seed's, else the key centre.
     *
     * @param id the key id
     * @param halfWidth the key's half-width in view pixels
     * @param halfHeight the key's half-height in view pixels
     *
     * @return the offset from the key centre in view pixels
     */
    fun offsetFor(id: String, halfWidth: Float, halfHeight: Float): Pair<Double, Double> {
        val stat = statFor(id)
        if (stat != null) {
            return stat.offsetX * halfWidth to stat.offsetY * halfHeight
        }
        val seed = seeds[id] ?: return 0.0 to 0.0
        return seed.meanDx to seed.meanDy
    }
    
    /**
     * The expected strike point of a key as [resolve] uses it, i.e. with the caps of the candidate applied.
     *
     * @param candidate the key
     *
     * @return the offset from the key centre in view pixels
     */
    fun cappedOffsetFor(candidate: Candidate): Pair<Double, Double> {
        val (dx, dy) = offsetFor(candidate.id, candidate.halfWidth, candidate.halfHeight)
        val left = candidate.halfWidth * (candidate.maxLeftwardOffsetFactor ?: maxOffsetFactor)
        val right = candidate.halfWidth * (candidate.maxRightwardOffsetFactor ?: maxOffsetFactor)
        val up = candidate.halfHeight * (candidate.maxUpwardOffsetFactor ?: maxOffsetFactor)
        val down = candidate.halfHeight * (candidate.maxDownwardOffsetFactor ?: maxOffsetFactor)
        return dx.coerceIn(-left, right) to dy.coerceIn(-up, down)
    }
    
    /**
     * The size of a key's zone. It is never learned.
     *
     * @param id the key id
     * @param halfWidth the key's half-width in view pixels
     * @param halfHeight the key's half-height in view pixels
     *
     * @return the standard deviation in x and y, in view pixels
     */
    fun spreadFor(id: String, halfWidth: Float, halfHeight: Float): Pair<Double, Double> {
        val seed = seeds[id]
        if (seed != null) {
            return seed.stdDevX to seed.stdDevY
        }
        return max(halfWidth.toDouble(), 1.0) * DEFAULT_SIGMA_FACTOR to max(halfHeight.toDouble(), 1.0) * DEFAULT_SIGMA_FACTOR
    }
    
    /**
     * Learns a tap for the key it was given to.
     *
     * @param key the key
     * @param x the raw tap x (T-01 ACTION_DOWN)
     * @param y the raw tap y (T-01 ACTION_DOWN)
     *
     * @return the tap to pass to [unrecord] should it turn out to be a mistap, or null when this page does not learn
     */
    fun record(key: Candidate, x: Float, y: Float): LearnedTap? {
        val active = orientation ?: return null
        val halfWidth = max(key.halfWidth, 1f)
        val halfHeight = max(key.halfHeight, 1f)
        val count = statFor(key.id)?.count ?: 0L
        val (dx, dy) = offsetFor(key.id, halfWidth, halfHeight)
        val before = Stat(count, dx / halfWidth, dy / halfHeight)
        val tap = LearnedTap(
            orientation = active,
            id = key.id,
            step = 1.0 / (min(SEED_MASS + count, MEMORY_TAPS) + SEED_MASS),
            offsetX = ((x - key.centerX) / halfWidth).toDouble(),
            offsetY = ((y - key.centerY) / halfHeight).toDouble()
        )
        stats.getValue(active)[key.id] = Stat(
            count = count + 1L,
            offsetX = before.offsetX + tap.step * (tap.offsetX - before.offsetX),
            offsetY = before.offsetY + tap.step * (tap.offsetY - before.offsetY)
        )
        return tap
    }
    
    /**
     * Takes a learned tap back (D-140, D-702). Exact right after [record]; when more taps were learned for the key since then,
     * a close approximation.
     *
     * @param tap the value [record] returned; null changes nothing
     */
    fun unrecord(tap: LearnedTap?) {
        if (tap == null) {
            return
        }
        val keys = stats.getValue(tap.orientation)
        val stat = keys[tap.id] ?: return
        if (stat.count <= 1L) {
            keys.remove(tap.id)
            return
        }
        keys[tap.id] = Stat(
            count = stat.count - 1L,
            offsetX = (stat.offsetX - tap.step * tap.offsetX) / (1.0 - tap.step),
            offsetY = (stat.offsetY - tap.step * tap.offsetY) / (1.0 - tap.step)
        )
    }
    
    /** Whether taps are resolved by the key areas alone: on pages that do not learn and, without a typing style, for the first taps. */
    private fun isGeometric(): Boolean {
        val active = activeStats ?: return true
        return seeds.isEmpty() && active.values.sumOf { it.count } < WARMUP_TAPS
    }
    
    private fun squaredDistance(candidate: Candidate, x: Float, y: Float): Double {
        val dx = (x - candidate.centerX).toDouble()
        val dy = (y - candidate.centerY).toDouble()
        return dx * dx + dy * dy
    }
    
    private fun geometric(candidates: List<Candidate>, x: Float, y: Float): Candidate {
        val containing = candidates.firstOrNull { c ->
            x >= c.centerX - c.halfWidth && x <= c.centerX + c.halfWidth &&
                y >= c.centerY - c.halfHeight && y <= c.centerY + c.halfHeight
        }
        return containing ?: candidates.minBy { squaredDistance(it, x, y) }
    }
    
    private fun logLikelihood(candidate: Candidate, x: Float, y: Float): Double {
        val (offsetX, offsetY) = cappedOffsetFor(candidate)
        val (spreadX, spreadY) = spreadFor(candidate.id, candidate.halfWidth, candidate.halfHeight)
        val dx = (x - candidate.centerX - offsetX) / spreadX
        val dy = (y - candidate.centerY - offsetY) / spreadY
        return -0.5 * (dx * dx + dy * dy) - ln(spreadX) - ln(spreadY)
    }
    
    /**
     * Resolves a tap to the most likely key.
     *
     * @param candidates the keys eligible for this tap
     * @param x the raw tap x
     * @param y the raw tap y
     *
     * @return the chosen key, or null if [candidates] is empty
     */
    fun resolve(candidates: List<Candidate>, x: Float, y: Float): Candidate? {
        if (candidates.isEmpty()) {
            return null
        }
        if (isGeometric()) {
            return geometric(candidates, x, y)
        }
        return candidates.maxBy { logLikelihood(it, x, y) }
    }
    
    /**
     * Ranks every candidate for a tap, best first, with a comparable score (D-39): the one [resolve] uses, or the negated
     * squared distance to the centre while taps are resolved by the key areas. Lets a caller find the runner-up, the key a
     * tap could plausibly have meant instead.
     *
     * @param candidates the keys to rank; may be empty
     * @param x the raw tap x
     * @param y the raw tap y
     *
     * @return [candidates] paired with their score, sorted best first
     */
    fun rankedCandidates(candidates: List<Candidate>, x: Float, y: Float): List<Pair<Candidate, Double>> {
        val isGeometric = isGeometric()
        return candidates
            .map { it to if (isGeometric) -squaredDistance(it, x, y) else logLikelihood(it, x, y) }
            .sortedByDescending { it.second }
    }
    
    /** @return everything learned, per orientation and key id */
    fun snapshot(): Map<Orientation, Map<String, Stat>> = stats.mapValues { it.value.toMap() }
    
    /**
     * Replaces everything learned with [data].
     *
     * @param data what was learned, per orientation and key id
     */
    fun restore(data: Map<Orientation, Map<String, Stat>>) {
        for ((orientation, keys) in stats) {
            keys.clear()
            keys.putAll(data[orientation].orEmpty())
        }
    }
    
    companion object {
        
        // D-109: tightened from 0.9, where a learned zone could crowd into the neighbouring key.
        /** Default cap on the offset used for a key, as a fraction of the key half-size. */
        const val DEFAULT_MAX_OFFSET_FACTOR = 0.5
        
        /** The number of taps the seed counts as. */
        const val SEED_MASS = 25L
        
        /** From this many taps on, a key's old taps fade as fast as new ones come in. */
        const val MEMORY_TAPS = 300L
        
        /** Without a typing style, the number of taps before the model overrides plain geometry. */
        const val WARMUP_TAPS = 20L
        
        private const val DEFAULT_SIGMA_FACTOR = 0.6
    }
}
