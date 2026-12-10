// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import java.util.Collections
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
 * [DictionaryWriter]: writes run in submission order (an unlearn never overtakes its learn), the keys a
 * queued write touches stay visible until it ran, and the barrier/await helpers see every earlier write.
 */
class DictionaryWriterTest {
    
    private val executor = Executors.newSingleThreadExecutor()
    private val errors = Collections.synchronizedList(mutableListOf<Throwable>())
    private val writer = DictionaryWriter(executor) { errors.add(it) }
    
    @AfterEach
    fun tearDown() {
        executor.shutdownNow()
    }
    
    @Test
    fun `writes run in submission order`() {
        val log = Collections.synchronizedList(mutableListOf<String>())
        writer.submit(listOf("haus")) { Thread.sleep(20); log.add("learn haus") }
        writer.submit(listOf("maus")) { log.add("learn maus") }
        writer.submit(listOf("haus")) { log.add("unlearn haus") }
        writer.awaitIdle()
        assertEquals(listOf("learn haus", "learn maus", "unlearn haus"), log)
    }
    
    @Test
    fun `a learn and its undo against a store end where they started`() {
        val store = InMemoryDictionaryStore()
        writer.submit(listOf("neu")) { store.inWriteTransaction { store.learn("neu", "ganz") } }
        writer.submit(listOf("neu")) { store.inWriteTransaction { store.unlearn("neu", "ganz") } }
        writer.awaitIdle()
        assertFalse(store.isKnownWord("neu"))
        assertEquals(0L, store.bigramFrequency("ganz", "neu"))
    }
    
    @Test
    fun `touched keys are pending until their write ran`() {
        val release = CountDownLatch(1)
        writer.submit(listOf("Haus")) { release.await(5, TimeUnit.SECONDS) }
        assertTrue(writer.hasPendingWrite("haus"))
        assertTrue(writer.hasPendingWrite("HAUS"))
        assertFalse(writer.hasPendingWrite("maus"))
        assertTrue(writer.isBusy())
        release.countDown()
        writer.awaitIdle()
        assertFalse(writer.hasPendingWrite("haus"))
        assertFalse(writer.isBusy())
    }
    
    @Test
    fun `a key touched by two writes stays pending until both ran`() {
        val release = CountDownLatch(1)
        val first = writer.submit(listOf("haus")) {}
        writer.submit(listOf("haus")) { release.await(5, TimeUnit.SECONDS) }
        first.get(5, TimeUnit.SECONDS)
        assertTrue(writer.hasPendingWrite("haus"))
        release.countDown()
        writer.awaitIdle()
        assertFalse(writer.hasPendingWrite("haus"))
    }
    
    @Test
    fun `awaiting writes touching an untouched word does not block`() {
        val release = CountDownLatch(1)
        writer.submit(listOf("haus")) { release.await(5, TimeUnit.SECONDS) }
        val startedAt = System.nanoTime()
        writer.awaitWritesTouching("maus")
        assertTrue(System.nanoTime() - startedAt < TimeUnit.SECONDS.toNanos(1))
        assertTrue(writer.isBusy())
        release.countDown()
        writer.awaitWritesTouching("haus")
        assertFalse(writer.isBusy())
    }
    
    @Test
    fun `the barrier completes only after every earlier write`() {
        val log = Collections.synchronizedList(mutableListOf<String>())
        writer.submit(listOf("a")) { Thread.sleep(20); log.add("a") }
        writer.submit(listOf("b")) { log.add("b") }
        val barrier = writer.barrier()
        // A background reader waits on the barrier, then sees both writes.
        val reader = Executors.newSingleThreadExecutor()
        try {
            val seen = reader.submit<List<String>> { barrier?.get(); log.toList() }.get(5, TimeUnit.SECONDS)
            assertEquals(listOf("a", "b"), seen)
        } finally {
            reader.shutdownNow()
        }
    }
    
    @Test
    fun `background writes are ordered but not waited for by awaitIdle, only by their own keys`() {
        val log = Collections.synchronizedList(mutableListOf<String>())
        val release = CountDownLatch(1)
        writer.submit(listOf("haus")) { log.add("learn haus") }
        writer.submit(listOf("haus", "häuser"), background = true) {
            release.await(5, TimeUnit.SECONDS)
            log.add("family haus")
        }
        val startedAt = System.nanoTime()
        writer.awaitIdle()
        writer.awaitWritesTouching("maus")
        assertTrue(System.nanoTime() - startedAt < TimeUnit.SECONDS.toNanos(1))
        assertEquals(listOf("learn haus"), log.toList())
        assertTrue(writer.hasPendingWrite("Häuser"))
        // A later ordinary write still runs after the background one.
        writer.submit(listOf("maus")) { log.add("learn maus") }
        release.countDown()
        writer.awaitWritesTouching("häuser")
        assertFalse(writer.hasPendingWrite("häuser"))
        writer.awaitIdle()
        assertEquals(listOf("learn haus", "family haus", "learn maus"), log.toList())
    }
    
    @Test
    fun `no barrier before the first write`() {
        assertNull(writer.barrier())
        writer.awaitIdle()
        assertFalse(writer.isBusy())
    }
    
    @Test
    fun `a failing write is reported and the queue carries on`() {
        val log = Collections.synchronizedList(mutableListOf<String>())
        writer.submit(listOf("a")) { throw IllegalStateException("boom") }
        writer.submit(listOf("b")) { log.add("b") }
        writer.awaitIdle()
        assertEquals(listOf("b"), log)
        assertEquals(1, errors.size)
        assertFalse(writer.hasPendingWrite("a"))
    }
    
    @Test
    fun `writes submitted after shutdown still run, inline`() {
        val log = Collections.synchronizedList(mutableListOf<String>())
        writer.submit(listOf("a")) { Thread.sleep(20); log.add("a") }
        writer.shutdown()
        writer.submit(listOf("b")) { log.add("b") }
        assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS))
        assertEquals(setOf("a", "b"), log.toSet())
    }
}
