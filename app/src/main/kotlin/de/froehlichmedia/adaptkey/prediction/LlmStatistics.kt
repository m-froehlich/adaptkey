// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

import android.content.Context
import android.content.SharedPreferences
import java.time.LocalDate

/**
 * D-694 (LLM Integration): counts per day what the mini-LLM contributes and how long it computes, for the statistics on the
 * model screen. Only numbers are stored, never words, and days older than [DAYS] are deleted.
 *
 * May be used from several threads.
 *
 * @param prefs the file for the counters
 * @param today returns the current day as a running number
 */
class LlmStatistics(private val prefs: SharedPreferences, private val today: () -> Long = { LocalDate.now().toEpochDay() }) {
    
    /** What is counted. The order is that of the stored numbers, so new entries go to the end. */
    enum class Count {
        
        /** Questions about the right form answered from the user's own texts. */
        LEARNED_ANSWERS,
        
        /** Questions about the right form that needed the model. */
        LLM_ANSWERS,
        
        /** Words that appeared in the suggestion bar. */
        CHIPS,
        
        /** Those of them the model put into another form. */
        LLM_CHIPS,
        
        /** Suggested words the user tapped. */
        TAPS,
        
        /** Those of them the model put into another form. */
        LLM_TAPS,
        
        /** Milliseconds the model has computed, including answers that came too late. */
        MODEL_MS,
        
        /** Finished words autocorrect wanted to change, whether the model prevented it or not. */
        CORRECTIONS,
        
        /** Those of them the model left as typed. */
        PREVENTED_CORRECTIONS
    }
    
    /**
     * The sums of the last days.
     *
     * @property days the number of days on which anything was counted
     */
    class Summary internal constructor(val days: Int, private val sums: LongArray) {
        
        /** @return the sum of one counter */
        operator fun get(count: Count): Long = sums[count.ordinal]
        
        /** The estimated battery charge the model has used per day, in mAh. */
        val milliampereHoursPerDay: Double
            get() = this[Count.MODEL_MS] / MS_PER_HOUR * MODEL_MILLIAMPERES / days
    }
    
    /**
     * Adds to counters of the current day.
     *
     * @param counts the counters with what to add
     */
    fun add(vararg counts: Pair<Count, Long>) {
        synchronized(LOCK) {
            val day = today()
            val numbers = read(day) ?: LongArray(Count.entries.size)
            counts.forEach { (count, number) -> numbers[count.ordinal] += number }
            val edit = prefs.edit().putString(PREFIX + day, numbers.joinToString(","))
            prefs.all.keys.filter { key -> key.removePrefix(PREFIX).toLongOrNull()?.let { it <= day - DAYS } ?: false }.forEach { edit.remove(it) }
            edit.apply()
        }
    }
    
    /**
     * @return the sums of the last [DAYS] days including today, or null if nothing was counted
     */
    fun lastDays(): Summary? {
        val day = today()
        val used = (day - DAYS + 1..day).mapNotNull { read(it) }
        return if (used.isEmpty()) null else Summary(used.size, LongArray(Count.entries.size) { i -> used.sumOf { it[i] } })
    }
    
    private fun read(day: Long): LongArray? {
        val numbers = prefs.getString(PREFIX + day, null)?.split(',') ?: return null
        return LongArray(Count.entries.size) { numbers.getOrNull(it)?.toLongOrNull() ?: 0L }
    }
    
    companion object {
        
        /** So many days are kept and shown. */
        const val DAYS = 7
        
        private const val PREFIX = "day."
        private const val MS_PER_HOUR = 3_600_000.0
        
        /**
         * What the phone draws in addition while the model computes. Measured roughly on a Pixel 9a with the measuring app: 373 mA
         * more on average at one word per second, of which the model computes about 0.2 s (see the plan).
         */
        private const val MODEL_MILLIAMPERES = 1900
        
        /** Keyboard and settings screen use the same file. */
        private val LOCK = Any()
        
        /**
         * @param context any valid context
         *
         * @return the statistics of this app
         */
        fun of(context: Context): LlmStatistics = LlmStatistics(context.getSharedPreferences("adaptkey_llm_statistics", Context.MODE_PRIVATE))
    }
}
