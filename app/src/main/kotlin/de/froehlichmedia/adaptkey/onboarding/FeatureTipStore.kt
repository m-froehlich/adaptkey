// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.onboarding

import android.content.Context
import androidx.preference.PreferenceManager

/**
 * D-561: persists, per [FeatureTipId], whether that tip has already been announced - in the default
 * shared preferences, exactly like [OnboardingStore] and
 * `de.froehlichmedia.adaptkey.settings.SettingsStore.KEY_CALIBRATION_OFFERED` (D-304): one-time
 * announcement bookkeeping, not a `settings_preferences.xml` row and not a user setting.
 *
 * The flag is written at ARMING time (the tip's first display), never at dismissal: writing it at
 * the end would re-show the tip after every service restart within its budget window - exactly the
 * nagging this feature exists to avoid. The accepted trade-off: a crash between the first display
 * and the store write costs the tip. That is the harmless direction; the reverse is not.
 *
 * The keys are excluded from the backup export (`SettingsStore.exportableSettings` matches by
 * [KEY_PREFIX]): a freshly set-up device is meant to re-show the tips - deliberate re-discovery,
 * not lost data (same reasoning as D-304/D-389's own exclusions).
 */
object FeatureTipStore {
    
    /**
     * The key prefix every tip flag uses, the [FeatureTipId.name] lower-cased appended. The backup
     * exclusion in `SettingsStore` matches by this prefix, so a future [FeatureTipId] entry is
     * excluded automatically - the export's unknown-key fallthrough would otherwise carry every new
     * flag into the backup until someone remembered to list it.
     */
    const val KEY_PREFIX = "feature_tip_shown_"
    
    /** The stored flag key for [id] (e.g. `feature_tip_shown_autocorrect`). */
    fun keyFor(id: FeatureTipId): String = KEY_PREFIX + id.name.lowercase()
    
    /** @return true once [id]'s tip has been armed (shown) at least once on this device. */
    fun isShown(context: Context, id: FeatureTipId): Boolean {
        return PreferenceManager.getDefaultSharedPreferences(context).getBoolean(keyFor(id), false)
    }
    
    /** Records [id]'s tip as announced - called by the service right after a successful [FeatureTips.arm]. */
    fun markShown(context: Context, id: FeatureTipId) {
        PreferenceManager.getDefaultSharedPreferences(context).edit().putBoolean(keyFor(id), true).apply()
    }
    
    /**
     * D-626: the set of already-announced ids, read once per session by the service's
     * [GestureTipQueue.onSessionStarted] - the remaining gesture queue is derived from this, no
     * separate queue persistence of its own.
     */
    fun shownIds(context: Context): Set<FeatureTipId> {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        return FeatureTipId.entries.filterTo(HashSet()) { prefs.getBoolean(keyFor(it), false) }
    }
    
    /**
     * D-565: clears every tip flag, so each feature's next trigger announces again - the demo/lecture
     * reset behind the feature-overview page's dezent link. The service reads these flags freshly at
     * its trigger sites (never cached at startup), so this takes effect without any restart.
     */
    fun resetAll(context: Context) {
        val editor = PreferenceManager.getDefaultSharedPreferences(context).edit()
        FeatureTipId.entries.forEach { editor.remove(keyFor(it)) }
        editor.apply()
    }
}
