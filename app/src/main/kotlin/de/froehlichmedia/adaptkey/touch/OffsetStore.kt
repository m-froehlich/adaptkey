// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.touch

import android.content.Context
import android.content.SharedPreferences
import de.froehlichmedia.adaptkey.keyboard.KeyboardForm
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persists an {@link OffsetModel}'s aggregated statistics across sessions (T-03).
 *
 * Per keyboard form and key, the number of learned taps and the learned offset are stored as a compact JSON blob in
 * {@link android.content.SharedPreferences}, surviving app restarts. The seeds are derived from the typing pattern again.
 */
object OffsetStore {
    
    private const val PREFS = "adaptkey_offset_model"
    private const val KEY_OFFSETS = "offsets"
    
    // D-712: offsets in pixels with a learned zone size. Deliberately not converted, they were skewed by the old learning rule.
    private const val KEY_OLD_STATS = "stats"
    
    // D-716: the offsets were kept per screen orientation before. Those for landscape are dropped, as their keys no longer exist.
    private const val OLD_PORTRAIT = "PORTRAIT"
    
    private const val KEY_PATTERN = "typing_pattern"
    
    /**
     * D-239: the backing {@link SharedPreferences} file itself, so a long-lived component (the running
     * keyboard service) can register an {@link SharedPreferences.OnSharedPreferenceChangeListener} and
     * notice a change made from a completely different screen (`CalibrationActivity`'s style switch/reset)
     * live, instead of only ever re-reading this store at its own fixed lifecycle points (`onCreate`, a
     * non-restarting `onStartInputView`) - which a reset performed while the service stayed resident could
     * otherwise miss entirely, or (worse) have silently clobbered again on its own next save.
     *
     * @param context any valid context
     * @return the shared preferences file backing this store
     */
    fun prefs(context: Context): SharedPreferences {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    }
    
    /**
     * Loads what was learned.
     *
     * @param context any valid context (the input method service)
     * @return a model populated from storage, or an empty model when nothing is stored or parsing fails
     */
    fun load(context: Context): OffsetModel {
        val model = OffsetModel()
        val json = prefs(context).getString(KEY_OFFSETS, null) ?: return model
        runCatching {
            val stored = JSONObject(json)
            model.restore(
                KeyboardForm.entries.associateWith { form ->
                    val old = if (form == KeyboardForm.FULL_WIDTH) stored.optJSONObject(OLD_PORTRAIT) else null
                    val keys = stored.optJSONObject(form.name) ?: old ?: JSONObject()
                    keys.keys().asSequence().associateWith { id ->
                        val array = keys.getJSONArray(id)
                        OffsetModel.Stat(count = array.getLong(0), offsetX = array.getDouble(1), offsetY = array.getDouble(2))
                    }
                }
            )
        }
        return model
    }
    
    /**
     * Persists what was learned and removes the data of the format before D-712 (Touch Learning Core).
     *
     * @param context any valid context (the input method service)
     * @param model the model to store
     */
    fun save(context: Context, model: OffsetModel) {
        val stored = JSONObject()
        for ((form, stats) in model.snapshot()) {
            val keys = JSONObject()
            for ((id, stat) in stats) {
                keys.put(id, JSONArray().put(stat.count).put(stat.offsetX).put(stat.offsetY))
            }
            stored.put(form.name, keys)
        }
        prefs(context)
            .edit()
            .putString(KEY_OFFSETS, stored.toString())
            .remove(KEY_OLD_STATS)
            .apply()
    }
    
    /**
     * Persists the most recently detected typing pattern (T-04) so the settings screen, which has no
     * laid-out keyboard, can display it. Stored alongside the model because it is derived from it.
     *
     * @param context any valid context (the input method service)
     * @param pattern the detected pattern
     */
    fun saveDetectedPattern(context: Context, pattern: TypingPattern) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PATTERN, pattern.name)
            .apply()
    }
    
    /**
     * Loads the most recently detected typing pattern (T-04).
     *
     * @param context any valid context
     * @return the stored pattern, or [TypingPattern.UNKNOWN] when none is stored or it is unparseable
     */
    fun loadDetectedPattern(context: Context): TypingPattern {
        val name = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_PATTERN, null)
            ?: return TypingPattern.UNKNOWN
        return runCatching { TypingPattern.valueOf(name) }.getOrDefault(TypingPattern.UNKNOWN)
    }
}
