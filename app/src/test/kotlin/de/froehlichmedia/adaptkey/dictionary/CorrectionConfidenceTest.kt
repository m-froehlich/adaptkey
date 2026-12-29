// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import de.froehlichmedia.adaptkey.dictionary.CorrectionConfidence.Nominal
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Unit tests for the D-353 confidence formula, calibrated against the app's own real regression corpus -
 * see [AutocorrectAggressiveness]'s own KDoc for the full worked numbers these mirror.
 */
class CorrectionConfidenceTest {
    
    @Test
    fun `forUnknownToken clamps to 1_0 for a frequency at or beyond the reference`() {
        assertEquals(1.0, CorrectionConfidence.forUnknownToken(1, 1_000_000L, Nominal.NONE, false, false))
    }
    
    @Test
    fun `forUnknownToken a cost-2 candidate scores lower than an otherwise identical cost-1 one`() {
        val cost1 = CorrectionConfidence.forUnknownToken(1, 1_000L, Nominal.NONE, false, false)
        val cost2 = CorrectionConfidence.forUnknownToken(2, 1_000L, Nominal.NONE, false, false)
        assertTrue(cost2 < cost1)
    }
    
    @Test
    fun `forUnknownToken D-116 a common noun is not held to the non-noun bar - Jahren`() {
        // "jahreb" -> "Jahren" (cost 1, frequency 2,000, tagged NOUN): must clear MEDIUM's own auto
        // threshold (0.75) - a flat noun penalty would have wrongly punished this exactly like a rare
        // proper-noun corpus artefact would be.
        val score = CorrectionConfidence.forUnknownToken(1, 2_000L, Nominal.NOUN, false, false)
        assertTrue(score >= AutocorrectAggressiveness.MEDIUM.autoApplyThreshold, "expected >= 0.75, was $score")
    }
    
    @Test
    fun `forUnknownToken D-114 a rare name stays below every aggressiveness level's auto threshold - Virgin`() {
        // "Virhin" -> "Virgin" (cost 1, frequency 62, D-114's own reported bug). D-611: the word is tagged as a
        // name since D-610, and only names still have to clear the high bar.
        val score = CorrectionConfidence.forUnknownToken(1, 62L, Nominal.NAME, false, false)
        for (level in AutocorrectAggressiveness.entries) {
            assertTrue(score < level.autoApplyThreshold, "expected < ${level.autoApplyThreshold} at $level, was $score")
        }
    }
    
    @Test
    fun `forUnknownToken D-611 a rare noun applies silently where a name of the same frequency does not`() {
        // "Ventil" (69) and "Virgin" (62) sit next to each other in frequency; the tag alone tells them apart.
        val medium = AutocorrectAggressiveness.MEDIUM.autoApplyThreshold
        assertTrue(CorrectionConfidence.forUnknownToken(1, 69L, Nominal.NOUN, false, false) >= medium)
        assertTrue(CorrectionConfidence.forUnknownToken(1, 69L, Nominal.NAME, false, false) < medium)
        // A noun has the bar of any other word: 12 clears it, 11 does not.
        for (nominal in listOf(Nominal.NOUN, Nominal.NONE)) {
            assertTrue(CorrectionConfidence.forUnknownToken(1, 12L, nominal, false, false) >= medium)
            assertTrue(CorrectionConfidence.forUnknownToken(1, 11L, nominal, false, false) < medium)
        }
    }
    
    @Test
    fun `D-611 a word that is also a name counts as a name`() {
        assertEquals(Nominal.NAME, Nominal.of(setOf(PartOfSpeech.NOUN, PartOfSpeech.PROPER_NOUN)))
        assertEquals(Nominal.NOUN, Nominal.of(setOf(PartOfSpeech.NOUN, PartOfSpeech.OTHER)))
        assertEquals(Nominal.NONE, Nominal.of(setOf(PartOfSpeech.VERB)))
        assertEquals(Nominal.NONE, Nominal.of(emptySet()))
    }
    
    @Test
    fun `D-611 two edits and a split keep the high bar for a rare noun`() {
        // "frueh" -> "Frust" (two edits) must not beat "früh"; "übrigebs" -> "übrig" + "EBS" (300, NOUN) must not apply silently.
        assertTrue(CorrectionConfidence.forUnknownToken(2, 157L, Nominal.NOUN, false, false) < AutocorrectAggressiveness.AGGRESSIVE.autoApplyThreshold)
        assertTrue(CorrectionConfidence.forSplit(325L, false, 300L, true) < CorrectionConfidence.SPLIT_AUTO_APPLY_CONFIDENCE)
    }
    
    @Test
    fun `forUnknownToken D-227 a rare non-noun clears MEDIUM's auto threshold - übrigens`() {
        // "übrigebs" -> "übrigens" (cost 1, frequency 79, tagged OTHER, D-227's own reported bug).
        val score = CorrectionConfidence.forUnknownToken(1, 79L, Nominal.NONE, false, false)
        assertTrue(score >= AutocorrectAggressiveness.MEDIUM.autoApplyThreshold, "expected >= 0.75, was $score")
    }
    
    @Test
    fun `forUnknownToken D-28 a cost-2 correction still clears MEDIUM's auto threshold - komplezz to komplett`() {
        val score = CorrectionConfidence.forUnknownToken(2, 40L, Nominal.NONE, false, false)
        assertTrue(score >= AutocorrectAggressiveness.MEDIUM.autoApplyThreshold, "expected >= 0.75, was $score")
    }
    
    @Test
    fun `forUnknownToken D-371 a digit-ending token clears AGGRESSIVE's auto threshold but not MEDIUM or CAUTIOUS`() {
        // An otherwise maximally-confident candidate (frequency at/beyond the reference, cost 1) for a
        // typed token ending in a digit (e.g. "Str12") - the digit-suffix cap must let AGGRESSIVE still
        // auto-apply while MEDIUM/CAUTIOUS are held back to a chip offer only.
        val score = CorrectionConfidence.forUnknownToken(1, 1_000_000L, Nominal.NONE, false, true)
        assertTrue(
            score >= AutocorrectAggressiveness.AGGRESSIVE.autoApplyThreshold,
            "expected >= AGGRESSIVE (${AutocorrectAggressiveness.AGGRESSIVE.autoApplyThreshold}), was $score"
        )
        assertTrue(
            score < AutocorrectAggressiveness.MEDIUM.autoApplyThreshold,
            "expected < MEDIUM (${AutocorrectAggressiveness.MEDIUM.autoApplyThreshold}), was $score"
        )
        assertTrue(
            score < AutocorrectAggressiveness.CAUTIOUS.autoApplyThreshold,
            "expected < CAUTIOUS (${AutocorrectAggressiveness.CAUTIOUS.autoApplyThreshold}), was $score"
        )
        for (level in AutocorrectAggressiveness.entries) {
            assertTrue(score >= level.chipOfferThreshold, "expected >= ${level.chipOfferThreshold} at $level, was $score")
        }
    }
    
    @Test
    fun `forUnknownToken D-371 a low-confidence digit-ending token still fails to auto-apply at any level`() {
        // The digit-suffix cap only ever lowers a score, never raises one - a candidate that would not have
        // cleared MEDIUM anyway (D-114's own Virgin case) must not be pushed up to AGGRESSIVE's threshold
        // just because the typed token also happens to end in a digit.
        val score = CorrectionConfidence.forUnknownToken(1, 62L, Nominal.NAME, false, true)
        for (level in AutocorrectAggressiveness.entries) {
            assertTrue(score < level.autoApplyThreshold, "expected < ${level.autoApplyThreshold} at $level, was $score")
        }
    }
    
    @Test
    fun `forUnknownToken D-609 a first-key neighbour substitution lifts a rare noun over MEDIUM`() {
        // D-611: "Pfeffer" (157), the reported case, needs no bonus any more, so this uses a noun with 9.
        // "ofeffer" -> "Pfeffer" (cost 1, frequency 157, tagged NOUN, real bundled data): the typed token's
        // only difference is its very first character (o/p are QWERTZ neighbours - the user's reported
        // left-index-finger class, mirror-cased q/w for the other hand). The plain noun curve alone scored
        // ~0.665, below even AGGRESSIVE's 0.70; the D-609 bonus lifts exactly this shape over
        // MEDIUM/AGGRESSIVE while CAUTIOUS keeps it chip-only, and every level's chip floor still clears.
        val score = CorrectionConfidence.forUnknownToken(1, 9L, Nominal.NOUN, false, false, firstKeyNeighbour = true)
        assertTrue(score >= AutocorrectAggressiveness.MEDIUM.autoApplyThreshold, "expected >= 0.75, was $score")
        assertTrue(score >= AutocorrectAggressiveness.AGGRESSIVE.autoApplyThreshold, "expected >= 0.70, was $score")
        assertTrue(score < AutocorrectAggressiveness.CAUTIOUS.autoApplyThreshold, "expected < 0.90, was $score")
        for (level in AutocorrectAggressiveness.entries) {
            assertTrue(score >= level.chipOfferThreshold, "expected >= ${level.chipOfferThreshold} at $level, was $score")
        }
    }
    
    @Test
    fun `forUnknownToken D-609 even a wrongly-set first-key flag cannot lift the D-114 Virgin case`() {
        // Belt-and-suspenders on top of the provider-level position needle: "Virgin" (62, NOUN) is D-114's
        // own reported bug, and its substitution sits at position 3 (h/g), so the provider never sets the
        // flag. This proves the bonus alone could not reopen it even if a caller ever mis-computed the
        // position: 62 stays below every aggressiveness level's auto threshold with the flag set.
        val score = CorrectionConfidence.forUnknownToken(1, 62L, Nominal.NAME, false, false, firstKeyNeighbour = true)
        for (level in AutocorrectAggressiveness.entries) {
            assertTrue(score < level.autoApplyThreshold, "expected < ${level.autoApplyThreshold} at $level, was $score")
        }
    }
    
    @Test
    fun `forUnknownToken D-609 the prefix cap still wins over the first-key neighbour bonus`() {
        // A cost-1 first-key neighbour slip that ALSO shifts a plausible German prefix (the
        // "aberkennen" -> "anerkennen" shape) must stay capped: the bonus is applied before capped(), so a
        // prefix-shifting candidate never silently applies at any level, exactly as before D-609.
        val score = CorrectionConfidence.forUnknownToken(1, 1_000_000L, Nominal.NOUN, true, false, firstKeyNeighbour = true)
        assertEquals(0.55, score, 1e-9)
    }
    
    @Test
    fun `forKnownWordOverride never fires beyond a single adjacent edit - D-113`() {
        assertEquals(0.0, CorrectionConfidence.forKnownWordOverride(2, 49L, 7228L, false))
    }
    
    @Test
    fun `forKnownWordOverride is 0 when the candidate is not actually more frequent`() {
        assertEquals(0.0, CorrectionConfidence.forKnownWordOverride(1, 1000L, 500L, false))
        assertEquals(0.0, CorrectionConfidence.forKnownWordOverride(1, 1000L, 1000L, false))
    }
    
    @Test
    fun `forKnownWordOverride D-244 the Ohren to Ihren regression stays below every aggressiveness level`() {
        // Real bundled frequencies: "Ohren" 170, "Ihren" 11,907 - ratio ~70x.
        val score = CorrectionConfidence.forKnownWordOverride(1, 170L, 11_907L, false)
        for (level in AutocorrectAggressiveness.entries) {
            assertTrue(score < level.autoApplyThreshold, "expected < ${level.autoApplyThreshold} at $level, was $score")
        }
    }
    
    @Test
    fun `forKnownWordOverride D-244 ddr to der clears MEDIUM and AGGRESSIVE's auto thresholds`() {
        // Real bundled frequencies: "ddr" 4,405, "der" 1,004,234 - ratio ~228x. CAUTIOUS is deliberately
        // stricter than today's pre-D-353 behaviour (only MEDIUM has to reproduce it exactly) and may
        // reject this case in exchange for admitting fewer, more certain corrections overall - see
        // AutocorrectAggressiveness's own KDoc.
        val score = CorrectionConfidence.forKnownWordOverride(1, 4_405L, 1_004_234L, false)
        assertTrue(score >= AutocorrectAggressiveness.MEDIUM.autoApplyThreshold, "expected >= MEDIUM, was $score")
        assertTrue(score >= AutocorrectAggressiveness.AGGRESSIVE.autoApplyThreshold, "expected >= AGGRESSIVE, was $score")
    }
    
    @Test
    fun `forKnownWordOverride due to die clears every aggressiveness level at an extreme ratio`() {
        assertEquals(1.0, CorrectionConfidence.forKnownWordOverride(1, 24L, 889_897L, false))
    }
    
    @Test
    fun `prefixShiftsAway D-354 aberkennen to anerkennen changes the recognised prefix`() {
        assertTrue(CorrectionConfidence.prefixShiftsAway("aberkennen", "anerkennen"))
    }
    
    @Test
    fun `prefixShiftsAway is false when the correction keeps the same prefix`() {
        assertFalse(CorrectionConfidence.prefixShiftsAway("aberkennen", "aberkennung"))
    }
    
    @Test
    fun `prefixShiftsAway is false when the typed token matches no plausible prefix at all - übrigebs`() {
        assertFalse(CorrectionConfidence.prefixShiftsAway("übrigebs", "übrigens"))
    }
    
    @Test
    fun `prefixShiftsAway D-354 aberkennen never clears any auto threshold but always clears every chip threshold`() {
        // "aberkennen" (unknown, frequency-wise plausible: cost 1, no dictionary entry, corrected to the
        // far more frequent "anerkennen", frequency 165) - the exact motivating case for D-354. Must be
        // capped below every AutocorrectAggressiveness auto threshold, yet still clear every chip threshold.
        val score = CorrectionConfidence.forUnknownToken(1, 165L, Nominal.NONE, true, false)
        for (level in AutocorrectAggressiveness.entries) {
            assertTrue(score < level.autoApplyThreshold, "expected < ${level.autoApplyThreshold} at $level, was $score")
            assertTrue(score >= level.chipOfferThreshold, "expected >= ${level.chipOfferThreshold} at $level, was $score")
        }
    }
    
    @Test
    fun `forSplit clamps to 1_0 when both halves are well above their own reference frequency`() {
        assertEquals(1.0, CorrectionConfidence.forSplit(100_000L, false, 100_000L, false))
    }
    
    @Test
    fun `forSplit D-473 der plus Kinderarzt scores low due to the rare noun half - real bundled frequencies`() {
        // "derkinderarzt" -> "der" (1,004,234, OTHER) + "Kinderarzt" (14, NOUN) - the historical D-203 good
        // split. The rare noun half now drags confidence below every auto-apply threshold (consistent with
        // forUnknownToken's own D-114 "Virgin" precedent for a rare noun candidate) - trySplit() itself
        // still finds and returns it (TokenRepairTest's own subject), only silent auto-apply is newly gated.
        val score = CorrectionConfidence.forSplit(1_004_234L, false, 14L, true)
        for (level in AutocorrectAggressiveness.entries) {
            assertTrue(score < level.autoApplyThreshold, "expected < ${level.autoApplyThreshold} at $level, was $score")
        }
    }
    
    @Test
    fun `forSplit D-504 Schwimmtasche - schwimmt plus Asche - can no longer apply silently`() {
        // "Schwimmtasche" -> "schwimmt" (51, OTHER) + "Asche" (264, NOUN) - the reported false-positive
        // split (nothing else in the dictionary is close enough to compete against it). D-473 first
        // reduced it from firing at every level to only AGGRESSIVE; D-504 ends it outright: either half
        // below SPLIT_SILENT_HALF_FREQUENCY (300 - both here) zeroes the score, so no aggressiveness
        // level and no setting can apply it silently any more. The split itself is still found and still
        // surfaces as a chip/live preview (TokenRepair never filters on confidence).
        val score = CorrectionConfidence.forSplit(51L, false, 264L, true)
        assertEquals(0.0, score)
    }
    
    @Test
    fun `forSplit D-504 sch plus Meissen - the reported junk-half split - scores 0_0`() {
        // Real bundled frequencies (dict.tsv line 20609): "sch" (84, OTHER) x "Meißen" (352, NOUN) -
        // the D-493 false positive. Pre-D-504 this scored 0.77 and applied silently at MEDIUM; the 84
        // half now fails SPLIT_SILENT_HALF_FREQUENCY outright (and the junk row itself is scheduled for
        // removal by the round's data part).
        assertEquals(0.0, CorrectionConfidence.forSplit(84L, false, 352L, true))
    }
    
    @Test
    fun `forSplit D-504 the silent half floor is a hard boundary at 300`() {
        assertEquals(0.0, CorrectionConfidence.forSplit(299L, false, 100_000L, false))
        assertEquals(0.0, CorrectionConfidence.forSplit(100_000L, false, 299L, true))
        val atFloor = CorrectionConfidence.forSplit(300L, false, 100_000L, false)
        assertTrue(
            atFloor >= CorrectionConfidence.SPLIT_AUTO_APPLY_CONFIDENCE,
            "expected a both-halves-at-floor split to clear the split's own bar, was $atFloor"
        )
    }
    
    @Test
    fun `forSplit D-504 a common two-word glue still applies silently`() {
        // The "gehört es" / "eh nicht" / "zum Beispiel" shapes: both halves ordinary, well-attested
        // words - the genuine missed-space recoveries the mechanism exists for must keep working.
        val score = CorrectionConfidence.forSplit(500L, false, 100_000L, false)
        assertTrue(
            score >= CorrectionConfidence.SPLIT_AUTO_APPLY_CONFIDENCE,
            "expected >= ${CorrectionConfidence.SPLIT_AUTO_APPLY_CONFIDENCE}, was $score"
        )
    }
    
    @Test
    fun `forSplit is multiplicative - one weak half tanks confidence even when the other is at maximum`() {
        val bothStrong = CorrectionConfidence.forSplit(100_000L, false, 100_000L, false)
        val oneWeak = CorrectionConfidence.forSplit(100_000L, false, 1L, true)
        assertTrue(oneWeak < bothStrong)
        assertTrue(oneWeak < AutocorrectAggressiveness.AGGRESSIVE.autoApplyThreshold, "expected a weak half to fail every level, was $oneWeak")
    }
    
    @Test
    fun `forRawCoordinateCorrection is 1_0 when the candidate does not shift the typed word's own prefix`() {
        assertEquals(1.0, CorrectionConfidence.forRawCoordinateCorrection(prefixShiftsAway = false))
    }
    
    @Test
    fun `forRawCoordinateCorrection D-473 a prefix-shifting candidate never clears any auto threshold - anspringen to abspringen`() {
        // "anspringen" (absent from the dictionary) silently corrected to "abspringen" (13, a genuine
        // prefix-changing substitution "an-" -> "ab-") - the reported bug: this path previously applied its
        // first known-word respelling unconditionally, bypassing prefixShiftsAway entirely.
        val score = CorrectionConfidence.forRawCoordinateCorrection(prefixShiftsAway = true)
        for (level in AutocorrectAggressiveness.entries) {
            assertTrue(score < level.autoApplyThreshold, "expected < ${level.autoApplyThreshold} at $level, was $score")
        }
    }
}
