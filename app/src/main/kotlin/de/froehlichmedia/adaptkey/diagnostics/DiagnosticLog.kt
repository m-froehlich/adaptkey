// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.diagnostics

import android.os.SystemClock

/**
 * D-139/D-110: the app-wide, in-memory diagnostic log - opt-in (default off, see the `d_diag_enabled`
 * setting), a rolling 1-minute window ([DiagnosticRingBuffer]), never written to disk, never transmitted
 * anywhere. [AdaptKeyService] records into it while typing; [de.froehlichmedia.adaptkey.settings.
 * DiagnosticLogActivity] reads it back for viewing/sharing. A plain singleton `object`, not a bound
 * service - both call sites run in the same process, so a shared in-memory instance is all that is needed.
 *
 * [enabled] must be kept in sync with the persisted setting by whoever reads settings (`AdaptKeyService.
 * applySettings()`) - this object does not read `SharedPreferences` itself, keeping it free of any
 * `Context` dependency. D-150: password-field text must never reach this log at all, regardless of
 * [enabled] - that exclusion is enforced by the caller (`AdaptKeyService.diag()`), not here, since only the
 * caller knows the currently focused field's kind.
 *
 * D-675: the incognito opt-in is enforced HERE, at the sink, not at the callers - [incognitoSuppressed]
 * is kept in sync by the service (focused field incognito-effective AND the recording opt-in off), and
 * while it stands neither [record] nor [active] lets anything through. The sink-level placement is what
 * makes the switch cover the whole line stream: the keyboard body's and the suggestion bar's own
 * touch-stream lines (`AdaptKeyTouch`, D-655/D-631) consult [active] and [record] directly and bypass the
 * service's diag() choke point by their documented surface-facts rationale - with the switch off, an
 * incognito field goes completely quiet in the in-app log (and pauses the debug-build logcat
 * diagnostics) anyway, which is what the user actually sees on the device.
 */
object DiagnosticLog {
    
    // D-150: a single repro fits comfortably within a much shorter window than the original 5 minutes -
    // shortened at the user's own request, since 5 minutes of typing produced far more log volume (and
    // far more to read through/share) than a repro actually needs.
    /** Entries older than this (relative to the newest one) are dropped automatically. */
    private const val RETENTION_MS = 60 * 1000L
    
    private val buffer = DiagnosticRingBuffer(RETENTION_MS)
    
    /** Whether recording is currently active - mirrors the settings toggle; cleared entries when turned off. */
    @Volatile
    var enabled: Boolean = false
        set(value) {
            field = value
            if (!value) {
                clear()
            }
        }
    
    /** Whether this is a debuggable build - logcat diagnostics stay on there without the toggle. */
    @Volatile
    var debugBuild: Boolean = false
    
    /**
     * D-675: whether incognito-field diagnostics are suppressed - kept in sync by the service (the
     * focused field is incognito-effective AND the user has not switched the incognito recording on,
     * default OFF). While true, [record] drops everything and [active] reads false, so the in-app log
     * goes fully quiet and even the debug-build logcat diagnostics pause until the field changes or
     * the switch is flipped - the switch's effect is immediate, mid-field included.
     */
    @Volatile
    var incognitoSuppressed: Boolean = false
    
    /**
     * Whether diagnostic lines should be built and written at all (logcat and the ring buffer): in a
     * debuggable build, or while recording is on - never while [incognitoSuppressed] stands.
     */
    val active: Boolean
        get() = (debugBuild || enabled) && !incognitoSuppressed
    
    /**
     * Records [message] if [enabled] and the D-675 incognito suppression does not stand - a cheap no-op
     * otherwise, so call sites can call this unconditionally without their own enabled-check.
     *
     * @param message the diagnostic text
     */
    @Synchronized
    fun record(message: String) {
        if (!enabled || incognitoSuppressed) {
            return
        }
        buffer.record(SystemClock.elapsedRealtime(), message)
    }
    
    /** @return every currently retained entry, oldest first */
    @Synchronized
    fun snapshot(): List<DiagnosticEntry> = buffer.entries()
    
    /** Discards every entry (e.g. when the toggle is turned off, or on explicit request from the viewer). */
    @Synchronized
    fun clear() {
        buffer.clear()
    }
}
