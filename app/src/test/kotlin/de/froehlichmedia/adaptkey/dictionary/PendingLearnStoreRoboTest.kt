// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Robolectric test (JVM, no emulator) for the Android-facing [PendingLearnStore] IO (D-37): counting a
 * new word up, down and clearing it, backed by SharedPreferences. D-607: the expiry side - a count
 * untouched for 7 days restarts at 1 on the next increment, a pre-D-607 count without a stamp is
 * seeded as freshly touched (the migration rule - an update never voids earned counts), and the
 * once-a-day sweep reclaims only genuinely expired entries.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PendingLearnStoreRoboTest {
    
    /** The store's private prefs file, reopened raw to simulate legacy (no stamp) and stale states. */
    private fun rawPrefs(context: android.content.Context) =
        context.getSharedPreferences("adaptkey_pending_learn", android.content.Context.MODE_PRIVATE)
    
    private fun stampKey(word: String): String = "lastTouched:" + word.lowercase()
    
    private fun eightDaysAgo(): Long = System.currentTimeMillis() - 8L * 24 * 60 * 60 * 1000
    
    @Test
    fun incrementReturnsRisingCounts() {
        val context = RuntimeEnvironment.getApplication()
        assertEquals(1, PendingLearnStore.increment(context, "Backspace"))
        assertEquals(2, PendingLearnStore.increment(context, "backspace"))
        assertEquals(2, PendingLearnStore.count(context, "BACKSPACE"))
    }
    
    @Test
    fun decrementRemovesAtZero() {
        val context = RuntimeEnvironment.getApplication()
        PendingLearnStore.increment(context, "wort")
        PendingLearnStore.decrement(context, "wort")
        assertEquals(0, PendingLearnStore.count(context, "wort"))
        // Decrementing again stays at zero, no negative counts.
        PendingLearnStore.decrement(context, "wort")
        assertEquals(0, PendingLearnStore.count(context, "wort"))
    }
    
    @Test
    fun clearResetsTheCount() {
        val context = RuntimeEnvironment.getApplication()
        PendingLearnStore.increment(context, "haus")
        PendingLearnStore.increment(context, "haus")
        PendingLearnStore.clear(context, "haus")
        assertEquals(0, PendingLearnStore.count(context, "haus"))
    }
    
    @Test
    fun unknownWordCountsZero() {
        assertEquals(0, PendingLearnStore.count(RuntimeEnvironment.getApplication(), "nichts"))
    }
    
    @Test
    fun expiredCountRestartsAtOne() {
        val context = RuntimeEnvironment.getApplication()
        assertEquals(1, PendingLearnStore.increment(context, "wort"))
        val stale = eightDaysAgo()
        rawPrefs(context).edit().putLong(stampKey("wort"), stale).commit()
        // D-607: the 8-day-old count of 1 is void - this increment is a fresh first count, not a
        // promotion half a year apart.
        assertEquals(1, PendingLearnStore.increment(context, "wort"))
        assertEquals(1, PendingLearnStore.count(context, "wort"))
        // The stamp was refreshed with the touch, so the next increment counts up again.
        assertTrue(rawPrefs(context).getLong(stampKey("wort"), -1L) > stale)
        assertEquals(2, PendingLearnStore.increment(context, "wort"))
    }
    
    @Test
    fun freshCountStillCountsUp() {
        val context = RuntimeEnvironment.getApplication()
        assertEquals(1, PendingLearnStore.increment(context, "wort"))
        assertEquals(2, PendingLearnStore.increment(context, "wort"))
        assertEquals(2, PendingLearnStore.count(context, "wort"))
    }
    
    @Test
    fun legacyCountWithoutStampCountsUpAndSeedsFreshStamp() {
        val context = RuntimeEnvironment.getApplication()
        // A pre-D-607 entry: a count with no stamp at all - must never read as expired.
        rawPrefs(context).edit().putInt("wort", 1).commit()
        assertEquals(1, PendingLearnStore.count(context, "wort"))
        assertEquals(2, PendingLearnStore.increment(context, "wort"))
        assertEquals(2, PendingLearnStore.count(context, "wort"))
        // The migration seeded the stamp, so the entry is now on the ordinary expiry clock.
        assertTrue(rawPrefs(context).getLong(stampKey("wort"), -1L) >= 0L)
    }
    
    @Test
    fun countReadsExpiredCountAsZero() {
        val context = RuntimeEnvironment.getApplication()
        assertEquals(1, PendingLearnStore.increment(context, "wort"))
        rawPrefs(context).edit().putLong(stampKey("wort"), eightDaysAgo()).commit()
        assertEquals(0, PendingLearnStore.count(context, "wort"))
    }
    
    @Test
    fun decrementRemovesCountAndStampTogether() {
        val context = RuntimeEnvironment.getApplication()
        PendingLearnStore.increment(context, "wort")
        PendingLearnStore.decrement(context, "wort")
        assertFalse(rawPrefs(context).all.containsKey("wort"))
        assertFalse(rawPrefs(context).all.containsKey(stampKey("wort")))
        // A mid-count decrement keeps the stamp: an undo is not a touch, the expiry clock stands.
        PendingLearnStore.increment(context, "wort")
        PendingLearnStore.increment(context, "wort")
        PendingLearnStore.decrement(context, "wort")
        assertTrue(rawPrefs(context).all.containsKey(stampKey("wort")))
        assertEquals(1, PendingLearnStore.count(context, "wort"))
    }
    
    @Test
    fun clearRemovesCountAndStampTogether() {
        val context = RuntimeEnvironment.getApplication()
        PendingLearnStore.increment(context, "wort")
        PendingLearnStore.clear(context, "wort")
        assertFalse(rawPrefs(context).all.containsKey("wort"))
        assertFalse(rawPrefs(context).all.containsKey(stampKey("wort")))
    }
    
    @Test
    fun sweepExpiredRemovesOnlyExpiredCounts() {
        val context = RuntimeEnvironment.getApplication()
        // Fresh: touched moments ago - kept.
        PendingLearnStore.increment(context, "frisch")
        // Stale: touched 8 days ago - reclaimed.
        PendingLearnStore.increment(context, "alt")
        rawPrefs(context).edit().putLong(stampKey("alt"), eightDaysAgo()).commit()
        // Legacy: a pre-D-607 count with no stamp - kept (the migration rule).
        rawPrefs(context).edit().putInt("altbestand", 1).commit()
        
        val expired = PendingLearnStore.sweepExpired(context, System.currentTimeMillis())
        assertEquals(listOf("alt"), expired)
        assertEquals(1, PendingLearnStore.count(context, "frisch"))
        assertEquals(1, PendingLearnStore.count(context, "altbestand"))
        assertEquals(0, PendingLearnStore.count(context, "alt"))
        assertFalse(rawPrefs(context).all.containsKey("alt"))
        assertFalse(rawPrefs(context).all.containsKey(stampKey("alt")))
    }
    
    @Test
    fun sweepOnEmptyStoreReturnsNothing() {
        val context = RuntimeEnvironment.getApplication()
        assertTrue(PendingLearnStore.sweepExpired(context, System.currentTimeMillis()).isEmpty())
    }
}
