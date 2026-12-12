// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction.llama

/**
 * The scheduling policy for the tier-3 KV-cache prime (the qwen3-model-transfer plan, M3):
 * the debounced re-sync that keeps the persistent cache tracking the REAL editor text when
 * the caret reaches a new position without a commit of its own (external moves, field entry,
 * the reclaim paths' caret displacements - every route through the service's single
 * scheduleReclaimAndChipRefresh() choke point).
 *
 * The prime moves the sync work a request would run (tokenize + the §3.1 window cap + LCP
 * truncation + tail decode) EARLY into the caret's own debounce window, so the next request
 * finds the cache already in shape and pays append cost only - and a caret jump that left
 * text behind truncates the cache before any stale continuation can be asked for. It IS
 * native inference (a sync can decode), so it answers to the same gates the request dispatch
 * answers to, plus the D-650 absolute: nothing from a password field is ever processed.
 * Kept pure so the gate matrix is unit-testable; the service re-evaluates the same predicate
 * at schedule time and again at run time (the debounce window can change the field, the
 * battery state or the threshold).
 */
object Tier3CacheSyncPolicy {
    
    /**
     * The plan's 180 ms debounce (§3.2): coalesces a caret drag's burst of intermediate
     * positions into one prime at the resting position. Deliberately NOT the reclaim's own
     * 100 ms beat - the prime is a second, independent consumer of the same caret-move event,
     * with its own (heavier) work per fire.
     */
    const val DEBOUNCE_MS = 180L
    
    /**
     * Whether a caret move should (re)arm the debounced prime.
     *
     * @param hasProvider a llama provider is built (no provider: nothing to prime)
     * @param isPasswordField the D-650 absolute - nothing from a password field is ever
     *        processed, and the prime reads editor text and feeds it to the model
     * @param generationSuspended the crash guard has parked generation (the prime decodes)
     * @param llmDisabled C-06 is DISABLED (no request can ever fire, priming is pure waste)
     * @param powerSaveMode the battery-saver pause (both dispatches gate on it, so does the prime)
     */
    fun shouldSchedule(
        hasProvider: Boolean,
        isPasswordField: Boolean,
        generationSuspended: Boolean,
        llmDisabled: Boolean,
        powerSaveMode: Boolean
    ): Boolean {
        return hasProvider && !isPasswordField && !generationSuspended && !llmDisabled && !powerSaveMode
    }
}
