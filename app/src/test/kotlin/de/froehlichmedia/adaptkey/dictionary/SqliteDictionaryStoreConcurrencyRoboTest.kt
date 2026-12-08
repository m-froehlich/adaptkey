// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * The SQLite store's read caches under concurrent use: readers on background threads while writers
 * (on the same instance and on a second one, like the settings editors) learn, forget and blacklist.
 * Once the writers stop, every cached read must match a freshly opened instance.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SqliteDictionaryStoreConcurrencyRoboTest {
    
    private val words = listOf("haus", "hase", "hose", "maus", "laus", "baum")
    
    @Test(timeout = 60_000)
    fun cachedReadsMatchTheDatabaseAfterConcurrentWrites() {
        val name = "concurrency.db"
        val app = RuntimeEnvironment.getApplication()
        val store = SqliteDictionaryStore(app, name)
        val editor = SqliteDictionaryStore(app, name)
        words.forEach { store.putWord(WordEntry(it, 10L)) }
        
        val stop = AtomicBoolean(false)
        val start = CountDownLatch(1)
        val failure = java.util.concurrent.atomic.AtomicReference<Throwable>()
        val pool = Executors.newFixedThreadPool(5)
        repeat(2) {
            pool.execute {
                runCatching {
                    start.await()
                    while (!stop.get()) {
                        words.forEach { word ->
                            store.entryOf(word)
                            store.isBlacklisted(word)
                            store.bigramFrequency("der", word)
                        }
                    }
                }.onFailure { failure.compareAndSet(null, it) }
            }
        }
        val writers = listOf(store, store, editor).mapIndexed { index, writer ->
            pool.submit {
                runCatching {
                    start.await()
                    repeat(150) { i ->
                        val word = words[(i + index) % words.size]
                        when ((i + index) % 4) {
                            0 -> writer.learn(word, "der")
                            1 -> writer.blacklist(word, BlacklistCategory.USER)
                            2 -> writer.unblacklist(word)
                            else -> writer.forget(word)
                        }
                    }
                }.onFailure { failure.compareAndSet(null, it) }
            }
        }
        start.countDown()
        writers.forEach { it.get(50, TimeUnit.SECONDS) }
        stop.set(true)
        pool.shutdown()
        assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS))
        failure.get()?.let { throw it }
        
        val fresh = SqliteDictionaryStore(app, name)
        words.forEach { word ->
            assertEquals(word, fresh.isBlacklisted(word), store.isBlacklisted(word))
            assertEquals(word, fresh.isBlacklisted(word), editor.isBlacklisted(word))
            assertEquals(word, fresh.entryOf(word), store.entryOf(word))
            assertEquals(word, fresh.entryOf(word), editor.entryOf(word))
            assertEquals(word, fresh.learnedFrequencyOf(word), store.learnedFrequencyOf(word))
            assertEquals(word, fresh.bigramFrequency("der", word), store.bigramFrequency("der", word))
        }
        fresh.close()
        editor.close()
        store.close()
    }
}
