// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction.onnx

import android.content.Context

/**
 * D-641 device round finding 3: persists the tier-3 provider's last RUNTIME build outcome in its own
 * tiny prefs file, so the model screens can report the truth instead of the file state alone. Finding 2
 * proved that gap bites for real: the settings screen reads the model FILE ("Bereit") while the runtime
 * provider build had failed with a NoClassDefFoundError, and the whole LLM stayed silently dead. The
 * long-lived service is the one component that knows - it records every build attempt here (the
 * [de.froehlichmedia.adaptkey.touch.OffsetStore] precedent: the settings screens have no laid-out
 * keyboard, so they read what the running service wrote).
 *
 * Deliberately NOT in SettingsStore: this is runtime telemetry, not a user setting - it must not ride
 * the settings hierarchy pins, the search index or the backup export.
 */
object Tier3RuntimeState {
    
    private const val PREFS = "adaptkey_tier3_runtime"
    private const val KEY_PROVIDER_BUILD = "provider_build"
    private const val KEY_TOO_SLOW = "too_slow"
    
    /** Stored values: [BUILT] when the provider started, [FAILED_PREFIX] plus the error when not. */
    private const val BUILT = "built"
    private const val FAILED_PREFIX = "failed:"
    
    /** Keys of the generation-health record (finding 5): the in-flight marker and the crash streak. */
    private const val KEY_GENERATION_ATTEMPT = "generation_attempt"
    private const val KEY_GENERATION_CRASH_STREAK = "generation_crash_streak"
    
    /**
     * How many consecutive process deaths DURING generation park the LLM for the session (finding 5):
     * a native crash inside the model's Run() is uncatchable, so without this guard every provider
     * build re-fired the generation and re-crashed the keyboard in a loop. Two deaths park it; any
     * survived generation resets the streak, and re-importing the model clears the history.
     */
    const val GENERATION_CRASH_LIMIT = 2
    
    /** Cap for the stored failure text - the screens show one status line, not a stack trace. */
    private const val FAILURE_MAX_CHARS = 160
    
    /** How the last build attempt went - the three states the screens render. */
    enum class ProviderBuild { UNKNOWN, BUILT, FAILED }
    
    /**
     * Records one provider build attempt. Called on the main thread after every attempt (per process
     * start and per reconcile), so a success clears a previous failure's stale record and vice versa.
     *
     * @param context any valid context
     * @param error the failure's short form ("SimpleName: message"), or null when the build succeeded
     */
    fun recordBuild(context: Context, error: String?) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_PROVIDER_BUILD, if (error == null) BUILT else FAILED_PREFIX + error.take(FAILURE_MAX_CHARS))
            .apply()
    }
    
    /**
     * D-694: records whether the mini-LLM pauses because the phone is too slow, so that the model screen can say so.
     *
     * @param context any valid context
     * @param paused true once it pauses, false when a new process starts
     */
    fun recordTooSlow(context: Context, paused: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_TOO_SLOW, paused).apply()
    }
    
    /**
     * @param context any valid context
     * @return true while the mini-LLM pauses because the phone is too slow
     */
    fun isTooSlow(context: Context): Boolean {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_TOO_SLOW, false)
    }
    
    /**
     * Clears the whole runtime record - called when the model is removed, so neither a stale failure
     * nor a generation-health history outlives its model.
     *
     * @param context any valid context
     */
    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .remove(KEY_PROVIDER_BUILD)
            .remove(KEY_TOO_SLOW)
            .remove(KEY_GENERATION_ATTEMPT)
            .remove(KEY_GENERATION_CRASH_STREAK)
            .apply()
    }
    
    /**
     * @param context any valid context
     * @return the last build attempt's outcome; [ProviderBuild.UNKNOWN] when never attempted since this
     *         installation's last model change (the screens then fall back to the honest file-based
     *         wording instead of claiming a runtime state nobody verified)
     */
    fun providerBuild(context: Context): ProviderBuild {
        val value = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_PROVIDER_BUILD, null) ?: return ProviderBuild.UNKNOWN
        return if (value == BUILT) ProviderBuild.BUILT else ProviderBuild.FAILED
    }
    
    /**
     * @param context any valid context
     * @return the stored short failure text when the last attempt failed, null otherwise
     */
    fun failure(context: Context): String? {
        val value = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_PROVIDER_BUILD, null) ?: return null
        return if (value.startsWith(FAILED_PREFIX)) value.removePrefix(FAILED_PREFIX) else null
    }
    
    /**
     * Marks a generation as in flight (finding 5) - called immediately before every model Run() call
     * (refine, family learning, family reprocess, next-word). If the process dies inside the native
     * Run(), the marker stays behind as the only witness: the app's own log channel cannot see a
     * native crash.
     *
     * @param context any valid context
     */
    fun recordGenerationAttempt(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_GENERATION_ATTEMPT, true)
            .apply()
    }
    
    /**
     * Marks a generation as completed - the process SURVIVED the native Run(), so the stale marker
     * goes and the crash streak resets (a survived generation proves the model path works right now,
     * whatever happened in earlier processes). Also called on a HANDLED Java failure: the process
     * survived, so the marker must not dangle - but the streak stays, because a clean exception is
     * not evidence the native path works.
     *
     * @param context any valid context
     * @param success true when the generation produced an answer
     */
    fun recordGenerationCompleted(context: Context, success: Boolean) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.edit().remove(KEY_GENERATION_ATTEMPT).apply()
        if (success) {
            prefs.edit().putInt(KEY_GENERATION_CRASH_STREAK, 0).apply()
        }
    }
    
    /**
     * Reads and clears a dangling in-flight marker at provider load (finding 5): a marker here means
     * the previous process died during generation. Each such death advances the crash streak; at
     * [GENERATION_CRASH_LIMIT] the session suspends generation (the guard must not keep re-entering
     * the native crash in a loop - the keyboard stays usable and the log names the state).
     *
     * @param context any valid context
     * @return the current crash streak (0 when the previous session's generations all completed)
     */
    fun consumeDanglingGenerationMarker(context: Context): Int {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val streak = prefs.getInt(KEY_GENERATION_CRASH_STREAK, 0)
        if (!prefs.getBoolean(KEY_GENERATION_ATTEMPT, false)) {
            return streak
        }
        val next = streak + 1
        prefs.edit().remove(KEY_GENERATION_ATTEMPT).putInt(KEY_GENERATION_CRASH_STREAK, next).apply()
        return next
    }
    
    /**
     * @param context any valid context
     * @return true when the crash streak reached [GENERATION_CRASH_LIMIT] - generation stays parked
     *         for this session; a survived generation or a model re-import resets it
     */
    fun isGenerationSuspended(context: Context): Boolean {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_GENERATION_CRASH_STREAK, 0) >= GENERATION_CRASH_LIMIT
    }
    
    /**
     * Clears the generation-health history - the recovery path: re-importing the model grants one
     * fresh trial regardless of past crashes.
     *
     * @param context any valid context
     */
    fun clearGenerationHistory(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .remove(KEY_GENERATION_ATTEMPT)
            .remove(KEY_GENERATION_CRASH_STREAK)
            .apply()
    }
}
