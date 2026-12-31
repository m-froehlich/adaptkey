// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.touch

import de.froehlichmedia.adaptkey.keyboard.KeyboardForm
import java.util.Random
import kotlin.math.abs
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * D-712 (Touch Learning Core): simulated typing on a full letters page. The model learns every tap for the key it resolved to,
 * as in the app, so this shows whether learning feeds on its own mistakes. The user corrects every second mistap at once,
 * which the app unlearns (D-702). Before D-712 it more than doubled the mistaps of a
 * user who fits the seed.
 */
class TouchLearningSimulationTest {
    
    private val keys = buildList {
        val gap = 13.125f
        val rowHeight = 141.75f
        val rows = listOf(
            "1234567890".map { "c:$it" to 1f },
            "qwertzuiop".map { "c:$it" to 1f },
            "asdfghjkl'".map { "c:$it" to 1f },
            listOf("SHIFT" to 1.5f) + "yxcvbnm".map { "c:$it" to 1f } + ("DELETE" to 1.5f),
            listOf("SYMBOL" to 1.3f, "c:," to 1.4f, "SPACE" to 3.2f, "c:." to 1.4f, "ENTER" to 1.3f)
        )
        for ((index, row) in rows.withIndex()) {
            val unit = (1080f - gap * (row.size + 1)) / row.map { it.second }.sum()
            var left = gap
            for ((position, key) in row.withIndex()) {
                val (id, weight) = key
                val halfWidth = unit * weight / 2f
                val halfHeight = (rowHeight - gap) / 2f
                val isChar = id.startsWith("c:")
                add(
                    OffsetModel.Candidate(
                        id, left + halfWidth, gap + index * rowHeight + halfHeight, halfWidth, halfHeight,
                        maxDownwardOffsetFactor = if (index == 3) 0.25 else if (isChar && index < 3) 0.3 else null,
                        maxUpwardOffsetFactor = if (id == "ENTER") 0.25 else if (isChar && index in 1..3) 0.3 else null,
                        maxRightwardOffsetFactor = if (id == "c:m") 0.25 else if (isChar && position < row.lastIndex) 0.3 else null,
                        maxLeftwardOffsetFactor = if (id == "DELETE") 0.25 else if (isChar && position > 0) 0.3 else null
                    )
                )
                left += 2 * halfWidth + gap
            }
        }
    }
    
    private val space = keys.first { it.id == "SPACE" }
    private val seedable = keys - space
    private val reference = keys.filter { it.id.startsWith("c:") }
    
    /**
     * Types [TEXT] over and over.
     *
     * @param pattern the typing style whose seed is used
     * @param learns whether the model learns
     * @param habitX a constant offset of the user in half-widths, or null for a user who strikes where the seed expects it
     *
     * @return the share of mistaps in the second half, in percent
     */
    private fun mistaps(pattern: TypingPattern, learns: Boolean, habitX: Double?): Double {
        val random = Random(42)
        val seeds = PatternSeed.seed(pattern, seedable, reference)
        val model = OffsetModel().apply { activate(KeyboardForm.FULL_WIDTH, pattern, seedable, reference) }
        val text = TEXT.map { char -> keys.first { it.id == if (char == ' ') "SPACE" else "c:$char" } }
        var letters = 0
        var wrong = 0
        repeat(TAPS) { index ->
            val meant = text[index % text.size]
            val seed = seeds[meant.id]
            val habitDx = if (habitX != null) habitX * meant.halfWidth else seed?.meanDx ?: 0.0
            val habitDy = if (habitX != null) 0.0 else seed?.meanDy ?: 0.0
            val x = (meant.centerX + habitDx + 0.42 * 46.8 * random.nextGaussian()).toFloat()
            val y = (meant.centerY + habitDy + 0.35 * 64.3 * random.nextGaussian()).toFloat()
            // As in the view: the space bar takes every tap on it (D-27) and is not part of this measurement.
            val isOnSpace = abs(x - space.centerX) <= space.halfWidth && abs(y - space.centerY) <= space.halfHeight
            val resolved = if (isOnSpace) space else model.resolve(keys, x, y)!!
            val isCorrected = random.nextBoolean()
            if (learns) {
                val tap = model.record(resolved, x, y)
                if (resolved != meant && isCorrected) {
                    model.unrecord(tap)
                }
            }
            if (meant != space && index >= TAPS / 2) {
                letters++
                if (resolved != meant) wrong++
            }
        }
        return 100.0 * wrong / letters
    }
    
    @Test
    fun `learning does not harm a user who fits the seed`() {
        for (pattern in TypingPattern.entries.filter { it != TypingPattern.UNKNOWN }) {
            val seedOnly = mistaps(pattern, learns = false, habitX = null)
            val learned = mistaps(pattern, learns = true, habitX = null)
            assertTrue(learned <= seedOnly + 0.3, "$pattern: $learned % with learning, $seedOnly % with the seed alone")
        }
    }
    
    @Test
    fun `learning clearly helps a user who strikes elsewhere`() {
        for ((pattern, habit) in listOf(TypingPattern.LEFT_INDEX_FINGER to 0.3, TypingPattern.RIGHT_INDEX_FINGER to -0.3, TypingPattern.TWO_THUMBS to 0.4)) {
            val seedOnly = mistaps(pattern, learns = false, habitX = habit)
            val learned = mistaps(pattern, learns = true, habitX = habit)
            assertTrue(learned < seedOnly / 2, "$pattern: $learned % with learning, $seedOnly % with the seed alone")
        }
    }
    
    companion object {
        private const val TAPS = 20_000
        
        private const val TEXT = "heute morgen stand ich wieder eine halbe stunde im stau, weil auf der bruecke gebaut wird. " +
            "ich habe dann einfach das radio lauter gestellt und an den urlaub gedacht. vielleicht fahre ich naechste woche mit dem rad, " +
            "das ist gesund und geht am ende sogar schneller. kommst du am samstag zum essen vorbei, oder musst du noch arbeiten, " +
            "gib mir bitte kurz bescheid, damit ich genug einkaufen kann. max bringt seinen joghurt und quark selbst mit. "
    }
}
