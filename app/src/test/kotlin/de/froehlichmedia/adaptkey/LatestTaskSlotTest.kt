// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey

import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The "latest request wins" helpers behind the async suggestion pass and the commit plan: a newer
 * generation makes older results stale, and a plan is handed over only for an equal key.
 */
class LatestTaskSlotTest {
    
    private val executor = Executors.newSingleThreadExecutor()
    
    @AfterEach
    fun tearDown() {
        executor.shutdownNow()
    }
    
    @Test
    fun `an older generation is stale once a newer one started`() {
        val gate = GenerationGate()
        val first = gate.advance()
        assertTrue(gate.isCurrent(first))
        val second = gate.advance()
        assertFalse(gate.isCurrent(first))
        assertTrue(gate.isCurrent(second))
        assertEquals(second, gate.current())
    }
    
    @Test
    fun `results of superseded requests are dropped, only the latest is applied`() {
        // The hot-pass shape: every key dispatches, results post back in completion order, and only the
        // one whose token is still current may touch the bar.
        val gate = GenerationGate()
        val applied = mutableListOf<String>()
        val results = listOf("H", "Ha", "Hau").map { input -> gate.advance() to input }
        for ((token, input) in results) {
            if (gate.isCurrent(token)) {
                applied += input
            }
        }
        assertEquals(listOf("Hau"), applied)
    }
    
    @Test
    fun `a finished plan for the same key is a hit`() {
        val slot = LatestTaskSlot<String, String>()
        slot.request("haus") { "Haus" }.run()
        val taken = slot.take("haus", maxWaitMs = 0)
        assertEquals(LatestTaskSlot.Status.HIT, taken.status)
        assertEquals("Haus", taken.value)
    }
    
    @Test
    fun `a different key is a miss`() {
        val slot = LatestTaskSlot<String, String>()
        slot.request("haus") { "Haus" }.run()
        val taken = slot.take("hause", maxWaitMs = 30)
        assertEquals(LatestTaskSlot.Status.MISS, taken.status)
        assertNull(taken.value)
        assertEquals(LatestTaskSlot.Status.MISS, LatestTaskSlot<String, String>().take("haus", 30).status)
    }
    
    @Test
    fun `a plan failing its validity check is stale`() {
        val slot = LatestTaskSlot<String, String>()
        slot.request("haus") { "Haus" }.run()
        assertEquals(LatestTaskSlot.Status.STALE, slot.take("haus", 0) { false }.status)
    }
    
    @Test
    fun `a newer request cancels the older computation`() {
        val slot = LatestTaskSlot<String, String>()
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        var sawCancel = false
        val old = slot.request("hau") { isCancelled ->
            started.countDown()
            release.await(5, TimeUnit.SECONDS)
            sawCancel = isCancelled()
            if (sawCancel) null else "Hau"
        }
        executor.execute(old)
        assertTrue(started.await(5, TimeUnit.SECONDS))
        val queuedStale = slot.request("haus-old") { "never" }
        val latest = slot.request("haus") { "Haus" }
        release.countDown()
        executor.execute(queuedStale)
        executor.execute(latest)
        assertNull(old.get(5, TimeUnit.SECONDS))
        assertTrue(sawCancel)
        // Queued but superseded before it started: skipped without running the computation.
        assertNull(queuedStale.get(5, TimeUnit.SECONDS))
        // Await the latest task's own completion first: take() deliberately never waits for a task that
        // has not started yet (Status.QUEUED), and on a loaded machine the single-thread executor may not
        // have dispatched it by the time take() runs - the assertion would then race the executor
        // (observed: 1 in 3 runs failed on a loaded host before this ordering).
        assertEquals("Haus", latest.get(5, TimeUnit.SECONDS))
        assertEquals("Haus", slot.take("haus", 1000).value)
        assertEquals(LatestTaskSlot.Status.MISS, slot.take("hau", 0).status)
    }
    
    @Test
    fun `a running plan is waited for within the bound`() {
        val slot = LatestTaskSlot<String, String>()
        val started = CountDownLatch(1)
        val task = slot.request("haus") { started.countDown(); Thread.sleep(50); "Haus" }
        executor.execute(task)
        assertTrue(started.await(5, TimeUnit.SECONDS))
        val taken = slot.take("haus", maxWaitMs = 5000)
        assertEquals(LatestTaskSlot.Status.WAITED, taken.status)
        assertEquals("Haus", taken.value)
    }
    
    @Test
    fun `a plan still running past the bound times out`() {
        val slot = LatestTaskSlot<String, String>()
        val release = CountDownLatch(1)
        val started = CountDownLatch(1)
        val task = slot.request("haus") { started.countDown(); release.await(5, TimeUnit.SECONDS); "Haus" }
        executor.execute(task)
        assertTrue(started.await(5, TimeUnit.SECONDS))
        val startedAt = System.nanoTime()
        val taken = slot.take("haus", maxWaitMs = 30)
        val waitedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt)
        release.countDown()
        assertEquals(LatestTaskSlot.Status.TIMED_OUT, taken.status)
        assertTrue(waitedMs in 25..1000, "waited $waitedMs ms")
    }
    
    @Test
    fun `a plan queued behind another computation is not waited for`() {
        val slot = LatestTaskSlot<String, String>()
        val release = CountDownLatch(1)
        executor.execute { release.await(5, TimeUnit.SECONDS) }
        val task = slot.request("haus") { "Haus" }
        executor.execute(task)
        val startedAt = System.nanoTime()
        val taken = slot.take("haus", maxWaitMs = 5000)
        val waitedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt)
        release.countDown()
        assertEquals(LatestTaskSlot.Status.QUEUED, taken.status)
        assertNull(taken.value)
        assertTrue(waitedMs < 1000, "waited $waitedMs ms")
    }
    
    @Test
    fun `a finished plan failing its validity check is no longer held`() {
        val slot = LatestTaskSlot<String, String>()
        slot.request("haus") { "Haus" }.run()
        assertTrue(slot.holds("haus") { true })
        assertFalse(slot.holds("haus") { false })
        slot.request("maus") { null }.run()
        assertFalse(slot.holds("maus"))
        val pending = slot.request("laus") { "Laus" }
        assertTrue(slot.holds("laus") { false })
        pending.run()
        assertFalse(slot.holds("laus") { false })
    }
    
    @Test
    fun `holds and clear`() {
        val slot = LatestTaskSlot<String, String>()
        assertFalse(slot.holds("haus"))
        val task = slot.request("haus") { "Haus" }
        assertTrue(slot.holds("haus"))
        assertFalse(slot.holds("maus"))
        slot.clear()
        assertFalse(slot.holds("haus"))
        task.run()
        assertNull(task.get())
        assertEquals(LatestTaskSlot.Status.MISS, slot.take("haus", 0).status)
    }
}
