// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.clipboard

import android.icu.text.DisplayContext
import android.icu.text.RelativeDateTimeFormatter
import android.icu.util.ULocale
import java.util.Locale

/** D-676: the age of a clip in words, such as "5 min. ago". The words come from the system, which knows them in every language. */
class ClipAge(locale: Locale) {
    
    private val formatter = RelativeDateTimeFormatter.getInstance(
        ULocale.forLocale(locale), null, RelativeDateTimeFormatter.Style.SHORT, DisplayContext.CAPITALIZATION_NONE
    )
    
    /**
     * @param capturedAt when the clip was copied, in epoch milliseconds
     * @param now the current time, same base
     *
     * @return the age in minutes, hours or days, whichever is the largest full unit
     */
    fun text(capturedAt: Long, now: Long): String {
        val minutes = (now - capturedAt) / 60_000
        return when {
            minutes < 1 -> formatter.format(RelativeDateTimeFormatter.Direction.PLAIN, RelativeDateTimeFormatter.AbsoluteUnit.NOW)
            minutes < 60 -> past(minutes, RelativeDateTimeFormatter.RelativeUnit.MINUTES)
            minutes < 24 * 60 -> past(minutes / 60, RelativeDateTimeFormatter.RelativeUnit.HOURS)
            else -> past(minutes / (24 * 60), RelativeDateTimeFormatter.RelativeUnit.DAYS)
        }
    }
    
    private fun past(count: Long, unit: RelativeDateTimeFormatter.RelativeUnit): String {
        return formatter.format(count.toDouble(), RelativeDateTimeFormatter.Direction.LAST, unit)
    }
}
