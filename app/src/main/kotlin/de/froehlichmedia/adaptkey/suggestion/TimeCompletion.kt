// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.suggestion

/**
 * D-657: recognises a bare digit run (or the dot-separated lazy-time spelling, "08.25") sitting
 * directly before the caret and reformats it into clock-time completion chips - the third sibling
 * of [TimePattern]'s own "typed `14:30 ` -> Uhr" shape (S-08) and [SpeedUnitCompletion]'s own km/h
 * completion (S-12), riding the same digit-commit gate (one shared lookback read, D-530). The chip
 * replaces the whole typed run on tap, which is why - unlike TimePattern's deliberate shape-only
 * stance (a `99:99` -> "Uhr" neighbour-word chip is harmless) - the value range here is validated
 * strictly (h 0-23, m 0-59, the user's named `3516` counter-example): this chip actively rewrites
 * text, so a range-impossible run must never offer one. The trigger is deliberately the *keystroke*
 * that lands the run's last digit/point, before any delimiter is typed - digits commit as invisible
 * standalone tokens (a leading digit is a delimiter, D-40's rule), so the user-visible moment is
 * exactly "the cursor stands behind the last digit"; after the first delimiter the chips are gone
 * (that state belongs to TimePattern's colon form alone - disjoint shapes, never both live).
 *
 * Deliberately offer-only, never autocorrect: nothing in this object touches any commit path - the
 * typed run commits exactly as typed, the chips apply per tap only (the D-238 chip-only precedent).
 * Nothing is learned either: a time format is not a word, and `learnWord` would refuse it anyway.
 *
 * Two chip families per the user's calls (2026-12-17): the bare form (no suffix, e.g. "08:25") is
 * universal in every language - it only spares the colon; the suffix form (e.g. "08:25 Uhr") joins
 * only where the language has a convention ([suffixWord], resolved by the caller via
 * LanguageRules.timeSuggestionWord - V1 German; null means bare chips only). A 4-digit run (or a
 * two-digit-hour dot form) offers the typed form only ("0825" -> "08:25..."); a 3-digit run (or
 * one-digit-hour dot form) offers both paddings ("825" -> "8:25..." and "08:25..."), each as the
 * suffix chip first, the bare chip second, so the bar reads as two colour groups. Transient flicker
 * while typing longer digit runs (a PLZ, a year: "2026" -> "20:26...") is accepted - offer-only,
 * gone with the next keystroke, and the bar is otherwise empty over pure digits, so nothing is
 * ever displaced.
 *
 * Maximality: the character immediately before the matched run must not be a digit, `.` , `,` or a
 * letter - a longer digit run ("10115", "10825") must not leak its tail as a shorter time, a
 * decimal/date neighbour must not turn its tail into one ("1.0825", "1.08.25", "12,5021" - the
 * German decimal comma is deliberately NOT a trigger either, the user's explicit V1 call), and a
 * run glued onto a word can never reach this gate in the first place (digits between letters stay
 * inside the composing token, D-40). The dot form rejects the same neighbours, so the lazy-time
 * spelling only ever fires when it genuinely sits alone before the caret.
 */
object TimeCompletion {
    
    /** One offered chip: [text] is committed verbatim on tap; [bare] marks the suffix-free variant. */
    data class Chip(val text: String, val bare: Boolean)
    
    /**
     * @property chips the chips to offer, in bar order (suffix chips first, bare chips second;
     *           both paddings in the 3-digit case, typed form first)
     * @property replaceLength how many characters immediately before the caret the run spans - the
     *           tap deletes exactly this run before committing the tapped chip's text
     */
    data class Result(val chips: List<Chip>, val replaceLength: Int)
    
    // D-657: a single-character negative lookbehind (bounded, like SpeedUnitCompletion's own) - only
    // a preceding digit, dot, comma or letter disqualifies a run; string start, whitespace and any
    // other separator are all fine ("um 0825" is the everyday case).
    private const val NOT_RUN_START = "\\p{L}\\d.,"
    private val DOT_RUN = Regex("(?<![$NOT_RUN_START])(\\d{1,2})\\.(\\d{2})\\z")
    private val DIGIT_RUN = Regex("(?<![$NOT_RUN_START])(\\d{3,4})\\z")
    
    /**
     * @param textBeforeCursor the text immediately before the cursor (the gate's shared lookback read)
     * @param suffixWord the language's time-suffix word ("Uhr"), or null for a language without the
     *        convention - bare chips only
     * @return the chips and the run length to replace, or null when the lookback's tail is no valid
     *         in-range time run
     */
    fun completionFor(textBeforeCursor: CharSequence, suffixWord: String?): Result? {
        val dot = DOT_RUN.find(textBeforeCursor)
        if (dot != null) {
            val hour = dot.groupValues[1]
            val minute = dot.groupValues[2]
            return if (inRange(hour, minute)) {
                Result(chips = chips(hour, minute, hour.length, suffixWord), replaceLength = dot.value.length)
            } else {
                null
            }
        }
        val run = DIGIT_RUN.find(textBeforeCursor) ?: return null
        val digits = run.value
        return if (digits.length == 4) {
            val hour = digits.substring(0, 2)
            val minute = digits.substring(2)
            if (inRange(hour, minute)) {
                Result(chips = chips(hour, minute, hour.length, suffixWord), replaceLength = digits.length)
            } else {
                null
            }
        } else {
            val hour = digits.substring(0, 1)
            val minute = digits.substring(1)
            if (inRange(hour, minute)) {
                Result(chips = chips(hour, minute, hour.length, suffixWord), replaceLength = digits.length)
            } else {
                null
            }
        }
    }
    
    private fun inRange(hour: String, minute: String): Boolean {
        return hour.toInt() <= 23 && minute.toInt() <= 59
    }
    
    /**
     * Builds the chips for one in-range time: the colon form of [hour]/[minute], padded to two hour
     * digits when [hourDigits] says the typed hour was single-digit. Family-grouped in bar order -
     * ALL suffix chips first (the ordinary colour group), then ALL bare chips (the dimmed group),
     * forms in the typed-first order within each group.
     */
    private fun chips(hour: String, minute: String, hourDigits: Int, suffixWord: String?): List<Chip> {
        val typed = "$hour:$minute"
        val padded = "0$typed"
        val forms = if (hourDigits == 1) listOf(typed, padded) else listOf(typed)
        return forms.filter { suffixWord != null }.map { Chip(text = "$it $suffixWord", bare = false) } +
            forms.map { Chip(text = it, bare = true) }
    }
}
