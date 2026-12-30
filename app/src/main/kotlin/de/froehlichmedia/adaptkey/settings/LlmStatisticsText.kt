// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.content.Context
import android.os.BatteryManager
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.prediction.LlmStatistics
import de.froehlichmedia.adaptkey.prediction.LlmStatistics.Count
import java.text.NumberFormat

/** D-694: what the mini-LLM has contributed in the last days and what it has cost, as text for the settings. */
internal object LlmStatisticsText {
    
    /** The charge of the full battery, estimated from the present one; null if the phone does not tell. */
    private fun batteryMilliampereHours(context: Context): Double? {
        val manager = context.getSystemService(BatteryManager::class.java) ?: return null
        val percent = manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val microampereHours = manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER)
        // Some phones report nonsense here.
        return if (percent in 1..100) (microampereHours / 10.0 / percent).takeIf { it in 1_000.0..20_000.0 } else null
    }
    
    /**
     * @param context any valid context
     *
     * @return label and value of each figure, or an empty list while nothing has been counted
     */
    fun rows(context: Context): List<Pair<String, String>> {
        val summary = LlmStatistics.of(context).lastDays() ?: return emptyList()
        val percent = NumberFormat.getPercentInstance().apply { maximumFractionDigits = 1 }
        val integer = NumberFormat.getIntegerInstance()
        fun share(label: Int, part: Long, whole: Long): Pair<String, String> {
            val share = if (whole == 0L) "" else " (${percent.format(part.toDouble() / whole)})"
            return context.getString(label) to "${integer.format(part)} / ${integer.format(whole)}$share"
        }
        val used = summary.milliampereHoursPerDay
        val charge = batteryMilliampereHours(context)?.let { " (${percent.format(used / it)})" }.orEmpty()
        val learned = summary[Count.LEARNED_ANSWERS]
        return listOf(
            share(R.string.d694_stats_chips, summary[Count.LLM_CHIPS], summary[Count.CHIPS]),
            share(R.string.d694_stats_taps, summary[Count.LLM_TAPS], summary[Count.TAPS]),
            share(R.string.d694_stats_learned, learned, learned + summary[Count.LLM_ANSWERS]),
            share(R.string.d694_stats_prevented, summary[Count.PREVENTED_CORRECTIONS], summary[Count.CORRECTIONS]),
            context.getString(R.string.d694_stats_battery) to "${integer.format(used)} mAh$charge"
        )
    }
}
