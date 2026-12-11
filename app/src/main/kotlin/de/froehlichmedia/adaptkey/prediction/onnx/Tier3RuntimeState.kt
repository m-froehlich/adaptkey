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
    
    /** Stored values: [BUILT] when the provider started, [FAILED_PREFIX] plus the error when not. */
    private const val BUILT = "built"
    private const val FAILED_PREFIX = "failed:"
    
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
     * Clears the record - called when the model is removed, so no stale failure outlives its model.
     *
     * @param context any valid context
     */
    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .remove(KEY_PROVIDER_BUILD)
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
}
