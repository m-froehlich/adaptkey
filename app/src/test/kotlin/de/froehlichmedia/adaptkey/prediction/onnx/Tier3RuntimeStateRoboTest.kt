// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction.onnx

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Robolectric pins on the tier-3 runtime-state store (D-641 finding 3): every provider build attempt is
 * recorded as one of exactly three states the model screens render - UNKNOWN (never attempted: the
 * screens fall back to the honest file-based wording), BUILT (the only state "Bereit" may claim) and
 * FAILED (carrying the short error). A success clears a previous failure, `clear` outlives nothing -
 * model removal wipes the record - and the stored failure text is capped at the store's own budget.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Tier3RuntimeStateRoboTest {

    private val context: Context = RuntimeEnvironment.getApplication()

    @Test
    fun freshInstallReadsUnknown() {
        assertEquals(Tier3RuntimeState.ProviderBuild.UNKNOWN, Tier3RuntimeState.providerBuild(context))
        assertNull(Tier3RuntimeState.failure(context))
    }

    @Test
    fun successReadsBuiltAndClearsFailure() {
        Tier3RuntimeState.recordBuild(context, "NoClassDefFoundError: x")
        Tier3RuntimeState.recordBuild(context, null)
        assertEquals(Tier3RuntimeState.ProviderBuild.BUILT, Tier3RuntimeState.providerBuild(context))
        assertNull(Tier3RuntimeState.failure(context))
    }

    @Test
    fun failureCarriesTheShortError() {
        Tier3RuntimeState.recordBuild(context, "NoClassDefFoundError: de.froehlichmedia.adaptkey.prediction.onnx.BpeTokenizer")
        assertEquals(Tier3RuntimeState.ProviderBuild.FAILED, Tier3RuntimeState.providerBuild(context))
        assertEquals(
            "NoClassDefFoundError: de.froehlichmedia.adaptkey.prediction.onnx.BpeTokenizer",
            Tier3RuntimeState.failure(context)
        )
    }

    @Test
    fun storedFailureIsCapped() {
        Tier3RuntimeState.recordBuild(context, "SomeError: " + "x".repeat(300))
        assertEquals(160, Tier3RuntimeState.failure(context)!!.length)
    }

    @Test
    fun clearReturnsToUnknown() {
        Tier3RuntimeState.recordBuild(context, "SomeError: x")
        Tier3RuntimeState.clear(context)
        assertEquals(Tier3RuntimeState.ProviderBuild.UNKNOWN, Tier3RuntimeState.providerBuild(context))
        assertNull(Tier3RuntimeState.failure(context))
    }
    
    // D-641 finding 5 pins: the generation-health guard. The in-flight marker survives a process death
    // as the only witness, each dangling marker advances the crash streak, two deaths park generation
    // for the session, a survived generation resets the streak, a handled failure clears the marker
    // without touching the streak, and re-importing the model grants one fresh trial.
    
    @Test
    fun freshGenerationHealthIsClean() {
        assertEquals(0, Tier3RuntimeState.consumeDanglingGenerationMarker(context))
        assertFalse(Tier3RuntimeState.isGenerationSuspended(context))
    }
    
    @Test
    fun danglingMarkerAdvancesTheCrashStreak() {
        Tier3RuntimeState.recordGenerationAttempt(context)
        assertEquals(1, Tier3RuntimeState.consumeDanglingGenerationMarker(context))
        // Without a marker the streak carries - the reader must still see the level that parked it.
        assertEquals(1, Tier3RuntimeState.consumeDanglingGenerationMarker(context))
    }
    
    @Test
    fun twoGenerationDeathsParkGeneration() {
        Tier3RuntimeState.recordGenerationAttempt(context)
        Tier3RuntimeState.consumeDanglingGenerationMarker(context)
        Tier3RuntimeState.recordGenerationAttempt(context)
        Tier3RuntimeState.consumeDanglingGenerationMarker(context)
        assertTrue(Tier3RuntimeState.isGenerationSuspended(context))
    }
    
    @Test
    fun successResetsTheStreakAndClearsTheMarker() {
        Tier3RuntimeState.recordGenerationAttempt(context)
        Tier3RuntimeState.consumeDanglingGenerationMarker(context)
        Tier3RuntimeState.recordGenerationCompleted(context, success = true)
        assertEquals(0, Tier3RuntimeState.consumeDanglingGenerationMarker(context))
        assertFalse(Tier3RuntimeState.isGenerationSuspended(context))
    }
    
    @Test
    fun handledFailureClearsTheMarkerButKeepsTheStreak() {
        Tier3RuntimeState.recordGenerationAttempt(context)
        Tier3RuntimeState.consumeDanglingGenerationMarker(context)
        Tier3RuntimeState.recordGenerationCompleted(context, success = false)
        assertEquals(1, Tier3RuntimeState.consumeDanglingGenerationMarker(context))
    }
    
    @Test
    fun reImportingTheModelGrantsAFreshTrial() {
        Tier3RuntimeState.recordGenerationAttempt(context)
        Tier3RuntimeState.consumeDanglingGenerationMarker(context)
        Tier3RuntimeState.recordGenerationAttempt(context)
        Tier3RuntimeState.consumeDanglingGenerationMarker(context)
        assertTrue(Tier3RuntimeState.isGenerationSuspended(context))
        Tier3RuntimeState.clearGenerationHistory(context)
        assertFalse(Tier3RuntimeState.isGenerationSuspended(context))
        assertEquals(0, Tier3RuntimeState.consumeDanglingGenerationMarker(context))
    }
}
