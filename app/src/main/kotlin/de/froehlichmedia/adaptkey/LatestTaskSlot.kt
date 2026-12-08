// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey

import java.util.concurrent.ExecutionException
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/**
 * A monotonically increasing token for "latest request wins" background work: a result computed for an
 * older token is stale and must be dropped. Safe from any thread.
 */
class GenerationGate {
    private val generation = AtomicInteger(0)
    
    /** Starts a new generation, making every earlier token stale. @return the new token */
    fun advance(): Int = generation.incrementAndGet()
    
    /** @return the current token */
    fun current(): Int = generation.get()
    
    /** @return whether [token] is still the latest */
    fun isCurrent(token: Int): Boolean = token == generation.get()
}

/**
 * Holds the one background computation that matters right now, keyed by its inputs: a newer [request]
 * cancels the older one (cooperatively, via the `isCancelled` it was given), and [take] hands the result
 * over only for an equal key. Owned by one thread (the main thread); the computation itself runs
 * wherever the caller executes the returned task.
 *
 * [take] only ever waits for a computation that has already started: one still queued (e.g. behind a
 * superseded computation finishing on a single-thread executor) would cost its full run on top of the
 * wait, so the caller is better off computing the result itself.
 */
class LatestTaskSlot<K : Any, P : Any> {
    
    /** How a [take] went. */
    enum class Status {
        /** The result was ready. */
        HIT,
        /** The result arrived within the bounded wait. */
        WAITED,
        /** A computation for the key was still running when the wait ran out. */
        TIMED_OUT,
        /** A computation for the key was requested but had not started yet; not waited for. */
        QUEUED,
        /** A result for the key exists but the caller's validity check rejected it. */
        STALE,
        /** Nothing was requested for this key, or its computation was cancelled or failed. */
        MISS
    }
    
    /** @property value the result, non-null exactly for [Status.HIT] and [Status.WAITED] */
    class Taken<P : Any>(val status: Status, val value: P?)
    
    private val gate = GenerationGate()
    private var key: K? = null
    private var task: FutureTask<P?>? = null
    private var started: AtomicBoolean? = null
    
    /**
     * Replaces the held computation with a new one for [key]. The caller executes the returned task.
     *
     * @param compute the computation; poll its argument and give up (return null) once it is true
     */
    fun request(key: K, compute: (isCancelled: () -> Boolean) -> P?): FutureTask<P?> {
        val token = gate.advance()
        val isCancelled = { !gate.isCurrent(token) }
        val hasStarted = AtomicBoolean(false)
        val newTask = FutureTask<P?> {
            hasStarted.set(true)
            if (isCancelled()) null else compute(isCancelled)
        }
        this.key = key
        task = newTask
        started = hasStarted
        return newTask
    }
    
    /**
     * @param isValid the same check [take] applies to a finished result
     * @return whether a computation for [key] is held that is still pending, or finished with a result
     *         that passes [isValid] - i.e. whether requesting it again would be wasted work
     */
    fun holds(key: K, isValid: (P) -> Boolean = { true }): Boolean {
        val held = task
        if (held == null || this.key != key) {
            return false
        }
        if (!held.isDone) {
            return true
        }
        val value = runCatching { held.get() }.getOrNull() ?: return false
        return isValid(value)
    }
    
    /** Cancels and forgets the held computation. */
    fun clear() {
        gate.advance()
        key = null
        task = null
        started = null
    }
    
    /**
     * @param key the inputs the caller needs a result for
     * @param maxWaitMs how long to block for a computation for [key] that has started but not finished;
     *        one that has not started is never waited for ([Status.QUEUED])
     * @param isValid a final check on a finished result (e.g. the data it read has not changed since)
     */
    fun take(key: K, maxWaitMs: Long, isValid: (P) -> Boolean = { true }): Taken<P> {
        val held = task
        if (held == null || this.key != key) {
            return Taken(Status.MISS, null)
        }
        val wasDone = held.isDone
        if (!wasDone && started?.get() != true) {
            return Taken(Status.QUEUED, null)
        }
        val value = try {
            if (wasDone) held.get() else held.get(maxWaitMs, TimeUnit.MILLISECONDS)
        } catch (e: TimeoutException) {
            return Taken(Status.TIMED_OUT, null)
        } catch (e: ExecutionException) {
            null
        } catch (e: InterruptedException) {
            Thread.currentThread().interrupt()
            null
        } ?: return Taken(Status.MISS, null)
        if (!isValid(value)) {
            return Taken(Status.STALE, null)
        }
        return Taken(if (wasDone) Status.HIT else Status.WAITED, value)
    }
}
