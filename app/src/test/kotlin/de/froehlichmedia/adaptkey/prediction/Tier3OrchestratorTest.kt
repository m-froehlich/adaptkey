// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

import de.froehlichmedia.adaptkey.suggestion.Suggestion
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Unit tests for the tier-3 orchestration (§9): confidence gating, activation and the merge.
 */
class Tier3OrchestratorTest {
    
    /** A controllable available backend returning a fixed result. */
    private class FakeTier3Provider(private val result: Tier3Result) : Tier3Provider {
        
        var lastRequest: Tier3Request? = null
        
        override val isAvailable: Boolean = true
        
        override fun predict(request: Tier3Request): Tier3Result {
            lastRequest = request
            return result
        }
    }
    
    @Test
    fun `the no-op backend leaves the tier-1 suggestions untouched and inert`() {
        val orchestrator = Tier3Orchestrator()
        val tier1 = listOf(Suggestion("der", 30.0), Suggestion("die", 10.0))
        val outcome = orchestrator.predict("d", null, "d", tier1, LlmActivationThreshold.HIGH, limit = 8)
        
        assertFalse(outcome.activated)
        assertSame(tier1, outcome.suggestions)
        assertNull(outcome.capitalisation)
        assertEquals(Tier3Result.EMPTY, outcome.tier3)
        assertEquals(0.75, outcome.tier1Confidence)
    }
    
    @Test
    fun `a confident tier-1 keeps an available backend dormant`() {
        val provider = FakeTier3Provider(Tier3Result(listOf(Tier3Suggestion("das", 0.9))))
        val orchestrator = Tier3Orchestrator(provider)
        // Confidence 1.0 (single candidate) stays above every threshold.
        val tier1 = listOf(Suggestion("der", 30.0))
        val outcome = orchestrator.predict("d", null, "d", tier1, LlmActivationThreshold.MEDIUM, limit = 8)
        
        assertFalse(outcome.activated)
        assertSame(tier1, outcome.suggestions)
        assertNull(provider.lastRequest)
    }
    
    @Test
    fun `an uncertain tier-1 activates the backend and merges its result`() {
        val proposal = CapitalisationProposal("Der", 0.9)
        val provider = FakeTier3Provider(Tier3Result(listOf(Tier3Suggestion("die", 0.9), Tier3Suggestion("das", 0.8)), proposal))
        val orchestrator = Tier3Orchestrator(provider)
        // Two equal candidates -> confidence 0.5, below the HIGH threshold (0.75).
        val tier1 = listOf(Suggestion("der", 10.0), Suggestion("die", 10.0))
        val outcome = orchestrator.predict("d", "und", "und d", tier1, LlmActivationThreshold.HIGH, limit = 8)
        
        assertTrue(outcome.activated)
        assertEquals(proposal, outcome.capitalisation)
        assertTrue(outcome.suggestions.any { it.word == "das" })
        // die is offered by both tiers, so it leads the merge.
        assertEquals("die", outcome.suggestions.first().word)
        assertEquals(Tier3Request("d", "und", "und d"), provider.lastRequest)
    }
    
    @Test
    fun `the refinement completion displaces the dictionary base forms`() {
        // The Qwen3 device round 7 call: the completion is CONTEXT-CONDITIONED (the model saw
        // the sentence - its form carries the casus: "türkischen" after "des", a declined
        // form), the dictionary completions are context-free base forms (Tod/Teil/Tag - the
        // genitive slot makes them wrong). Weighted above the dictionary's normalised maximum,
        // the completion leads whenever the C-06 gate fired; the dictionary quality only
        // decides whether the form merges with a dict entry or stands alone (amber).
        val provider = FakeTier3Provider(Tier3Result(listOf(Tier3Suggestion("türkischen", 1.0))))
        val orchestrator = Tier3Orchestrator(provider)
        // Three candidates -> confidence ~0.42, below the HIGH threshold (0.75).
        val tier1 = listOf(Suggestion("Tod", 10.0), Suggestion("Teil", 8.0), Suggestion("Tag", 6.0))
        val outcome = orchestrator.predict("t", "des", "Das Kabel des t", tier1, LlmActivationThreshold.HIGH, limit = 8)
        
        assertTrue(outcome.activated)
        assertEquals("türkischen", outcome.suggestions.first().word)
        // The base forms follow, their relative dictionary order intact.
        assertEquals(listOf("Tod", "Teil", "Tag"), outcome.suggestions.drop(1).take(3).map { it.word })
    }
    
    @Test
    fun `a completion the gate does not know is dropped before it can lead`() {
        // The Qwen3 device round 8 call: the model continues ANY fragment - a typo's letter run
        // gets a plausible letter appended ("dmm" -> "dmmk") and the refinement weight would
        // promote that echo to the bar's first slot (the measured merged=[dmmk] bar). A
        // completion the gate does not know is the model amplifying noise; the base forms stay.
        val provider = FakeTier3Provider(Tier3Result(listOf(Tier3Suggestion("dmmk", 1.0))))
        val orchestrator = Tier3Orchestrator(provider, completionKnown = { it == "türkischen" })
        val tier1 = listOf(Suggestion("Tod", 10.0), Suggestion("Teil", 8.0))
        val outcome = orchestrator.predict("dmm", "des", "Das Kabel des dmm", tier1, LlmActivationThreshold.HIGH, limit = 8)
        
        assertTrue(outcome.activated)
        assertTrue(outcome.suggestions.none { it.word == "dmmk" })
        assertEquals("Tod", outcome.suggestions.first().word)
        // The gate lives in the raw result too - the diagnostics show what SURVIVED.
        assertTrue(outcome.tier3.suggestions.isEmpty())
    }
    
    @Test
    fun `a known completion passes the gate and leads`() {
        val provider = FakeTier3Provider(Tier3Result(listOf(Tier3Suggestion("türkischen", 1.0))))
        val orchestrator = Tier3Orchestrator(provider, completionKnown = { it == "türkischen" })
        val tier1 = listOf(Suggestion("Tod", 10.0), Suggestion("Teil", 8.0))
        val outcome = orchestrator.predict("t", "des", "Das Kabel des t", tier1, LlmActivationThreshold.HIGH, limit = 8)
        
        assertEquals("türkischen", outcome.suggestions.first().word)
        assertEquals("türkischen", outcome.tier3.suggestions.single().word)
    }
    
    // ---- the M5 PREFIX clause: REVERTED with the device round 7 evidence (2026-12-14) --------
    // With the clause active for every prefix fragment, the model's amplifications ("bu" ->
    // "buchbaus", "Di" -> "Dzplatz", "ka" -> "kauflosen") survived the gate and LED the typing
    // bar via the refinement weight - the round-8 garbage echo class back at the top. The gate
    // stays known-only; the OOV question stays parked with data (the device data now confirms
    // the plan's original parking: the OOV completion class IS the noise class).
    
    @Test
    fun `an unknown completion dies even for a real-word prefix fragment - the M5 revert`() {
        // The round-7 device evidence: with the prefix clause, the model's amplifications of
        // prefix fragments led the typing bar ("bu" -> "buchbaus", "Di" -> "Dzplatz"). The gate
        // is back to known-only, prefix fragment or not.
        val provider = FakeTier3Provider(Tier3Result(listOf(Tier3Suggestion("Künstlerin", 1.0))))
        val orchestrator = Tier3Orchestrator(provider, completionKnown = { false })
        val tier1 = listOf(Suggestion("Tod", 10.0), Suggestion("Teil", 8.0))
        val outcome = orchestrator.predict("Künstl", "des", "Das Atelier des Künstl", tier1, LlmActivationThreshold.HIGH, limit = 8)
        
        assertTrue(outcome.activated)
        assertTrue(outcome.suggestions.none { it.word == "Künstlerin" })
        assertEquals("Tod", outcome.suggestions.first().word)
        assertTrue(outcome.tier3.suggestions.isEmpty())
    }
}
