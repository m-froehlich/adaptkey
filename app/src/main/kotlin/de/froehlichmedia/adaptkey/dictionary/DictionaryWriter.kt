// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import java.util.concurrent.ExecutorService
import java.util.concurrent.Future
import java.util.concurrent.FutureTask
import java.util.concurrent.RejectedExecutionException

/**
 * Runs dictionary writes (learn, learnContext, unlearn, reinforcement) in submission order on one
 * background thread, so a commit never waits for SQLite writes on the main thread.
 *
 * Ordering: the executor must be single-threaded, so an undo/unlearn submitted after a learn always
 * runs after it. Every write also records the word keys it touches until it has run, so a main-thread
 * decision that reads exactly those rows (e.g. "is this word already learned?" for the word committed
 * a moment ago) can wait for them with [awaitWritesTouching] instead of reading a stale row. Background
 * readers that must see everything queued before them wait on [barrier].
 *
 * Safe to use from any thread; writes run in the order their [submit] calls returned.
 *
 * @param executor a single-threaded executor owned by this writer
 * @param onError called on the writer thread when a write throws; the queue carries on
 */
class DictionaryWriter(
    private val executor: ExecutorService,
    private val onError: (Throwable) -> Unit = {}
) {
    private val pendingKeys = HashMap<String, Int>()
    private val submitLock = Any()
    
    // The latest write of any kind, and the latest one not submitted as background.
    @Volatile
    private var last: Future<*>? = null
    @Volatile
    private var lastForeground: Future<*>? = null
    
    /**
     * Queues [write].
     *
     * @param keys the words whose rows [write] changes (any case)
     * @param background a write nobody used to wait for (e.g. the tier-3 family apply, which ran on its
     *        own thread before): still ordered with every other write and still covered by
     *        [awaitWritesTouching] for its [keys], but [awaitIdle] and [barrier] do not wait for it
     * @param write the write itself, run on the writer thread
     * @return a future that completes once [write] has run (successfully or not)
     */
    fun submit(keys: Collection<String>, background: Boolean = false, write: () -> Unit): Future<*> {
        val lowered = keys.map { it.lowercase() }
        synchronized(pendingKeys) {
            for (key in lowered) {
                pendingKeys[key] = (pendingKeys[key] ?: 0) + 1
            }
        }
        val task = FutureTask<Unit> {
            try {
                write()
            } catch (e: Exception) {
                onError(e)
            } finally {
                release(lowered)
            }
        }
        synchronized(submitLock) {
            try {
                executor.execute(task)
            } catch (e: RejectedExecutionException) {
                // Shut down (service teardown): keep the write rather than drop it.
                task.run()
            }
            last = task
            if (!background) {
                lastForeground = task
            }
        }
        return task
    }
    
    /** @return whether a queued or running write touches [word]'s rows */
    fun hasPendingWrite(word: String): Boolean {
        val key = word.lowercase()
        return synchronized(pendingKeys) { (pendingKeys[key] ?: 0) > 0 }
    }
    
    /** @return whether any write is queued or running */
    fun isBusy(): Boolean = last?.isDone == false
    
    /**
     * @return a future that completes once every non-background write submitted so far has run, or null
     *         when none was ever submitted
     */
    fun barrier(): Future<*>? = lastForeground
    
    /** Blocks until every non-background write submitted so far has run. */
    fun awaitIdle() {
        lastForeground?.let { runCatching { it.get() } }
    }
    
    /** Blocks until every write submitted so far has run, but only if one of them touches [word]. */
    fun awaitWritesTouching(word: String) {
        if (hasPendingWrite(word)) {
            last?.let { runCatching { it.get() } }
        }
    }
    
    /** Lets queued writes finish, then stops the thread. */
    fun shutdown() {
        executor.shutdown()
    }
    
    private fun release(keys: List<String>) {
        synchronized(pendingKeys) {
            for (key in keys) {
                val count = (pendingKeys[key] ?: 0) - 1
                if (count <= 0) {
                    pendingKeys.remove(key)
                } else {
                    pendingKeys[key] = count
                }
            }
        }
    }
}
