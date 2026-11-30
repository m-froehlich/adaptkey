// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import android.content.Context

/**
 * Tracks how often the user has committed a word that is not (yet) in the dictionary, so a genuinely new
 * word is only promoted to the learned lexicon after it has been seen a few times - not eagerly on the
 * first accept/autocorrect, which would otherwise learn typos as well (D-37). Backed by a small private
 * SharedPreferences file of its own, separate from the SQLite dictionary, so no schema migration is
 * needed; the counts are transient and cleared on promotion.
 *
 * Kept in its own object (Android glue, like the other stores); the promotion/threshold policy is applied
 * by the service.
 *
 * D-607: every count carries its own last-touched stamp ([increment]'s commit moment), and a count
 * untouched for [PENDING_EXPIRY_DAYS] days expires. Two halves of the same rule:
 *
 * - The lazy check inside [increment] is the correctness anchor: a stale count no longer silently
 *   completes its promotion threshold months later - the first increment after the window starts over
 *   at 1, so a word typed once and never again behaves exactly like a word never typed. Every further
 *   increment refreshes the stamp for free, so a word typed once every few days keeps counting up.
 * - [sweepExpired] is the same rule as a pure storage-reclaim pass (the service piggybacks it on the
 *   D-389 sweep's once-a-day throttle); it removes counts the lazy check would ignore forever.
 *
 * Migration (explicit user request): entries written before D-607 carry no stamp at all. They are
 * deliberately treated as *freshly touched*, never as expired - a legacy count keeps its value, the
 * stamp is seeded with "now" at its next increment, and [sweepExpired] skips it. An app update must
 * never void pending counts the user has already earned; they verjähren only 7 days after their last
 * real commit from the update onward.
 */
object PendingLearnStore {
    
    private const val PREFS = "adaptkey_pending_learn"
    
    /**
     * D-607: the stamp key namespace for [key]'s last-touched moment. The prefix can never collide with
     * a count key - a committed token never contains a colon, so no word lowercases to
     * "lastTouched:something".
     */
    private const val TOUCHED_PREFIX = "lastTouched:"
    
    /**
     * D-607: how long a pending count may go untouched before it expires, in whole days - deliberately
     * hard-wired (no setting, explicit user call), mirroring the D-177 pending-blacklist window's spirit
     * at its own 7-day default ([de.froehlichmedia.adaptkey.settings.AdaptSettings
     * .pendingBlacklistExpiryDays]'s DEFAULT_PENDING_BLACKLIST_EXPIRY_DAYS).
     */
    private const val PENDING_EXPIRY_DAYS = 7
    
    private const val DAY_MILLIS = 24 * 60 * 60 * 1000L
    
    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    
    private fun key(word: String): String = word.lowercase()
    
    private fun touchedKey(word: String): String = TOUCHED_PREFIX + word.lowercase()
    
    /**
     * D-607: whether a count stamped [lastTouched] has gone untouched past [PENDING_EXPIRY_DAYS] by
     * [now] - the same strictly-over boundary D-177's own pending-blacklist expiry check uses. A
     * pre-D-607 entry (no stamp at all, [lastTouched] `-1L`) is never expired: the migration rule keeps
     * every count the user already earned.
     */
    private fun isExpired(lastTouched: Long, now: Long): Boolean {
        return lastTouched >= 0 && now - lastTouched > PENDING_EXPIRY_DAYS * DAY_MILLIS
    }
    
    /**
     * Increments the pending count for [word]. D-607: stamps "now" as the count's last-touched moment;
     * a count whose stamp is past [PENDING_EXPIRY_DAYS] has expired and starts over at 1 rather than
     * counting the stale value up (see the class KDoc), and a pre-D-607 count with no stamp is counted
     * up normally while its fresh stamp is seeded - the migration rule.
     *
     * @param context any valid context
     * @param word the just-committed unknown word
     * @return the new pending count
     */
    fun increment(context: Context, word: String): Int {
        val p = prefs(context)
        val now = System.currentTimeMillis()
        val next = if (isExpired(p.getLong(touchedKey(word), -1L), now)) {
            1
        } else {
            p.getInt(key(word), 0) + 1
        }
        p.edit().putInt(key(word), next).putLong(touchedKey(word), now).apply()
        return next
    }
    
    /**
     * Decrements the pending count for [word] (a rejected correction), removing it at zero - count and
     * stamp together, so no orphaned stamp lingers. An undo is not a touch: as long as the count stays
     * above zero, its stamp (and therefore its expiry clock) is left exactly as the last real commit
     * wrote it.
     *
     * @param context any valid context
     * @param word the word to count down
     */
    fun decrement(context: Context, word: String) {
        val p = prefs(context)
        val next = p.getInt(key(word), 0) - 1
        if (next <= 0) {
            p.edit().remove(key(word)).remove(touchedKey(word)).apply()
        } else {
            p.edit().putInt(key(word), next).apply()
        }
    }
    
    /**
     * Clears the pending count for [word] (e.g. once it has been promoted to the dictionary), count and
     * stamp together.
     *
     * @param context any valid context
     * @param word the word to clear
     */
    fun clear(context: Context, word: String) {
        prefs(context).edit().remove(key(word)).remove(touchedKey(word)).apply()
    }
    
    /**
     * @param context any valid context
     * @param word the word to look up
     * @return the current pending count, or 0 when none - a count past [PENDING_EXPIRY_DAYS] reads as 0
     *         (it is expired, the next [increment] would start over at 1), while a pre-D-607 count with
     *         no stamp still reads as its stored value (the migration rule keeps it alive)
     */
    fun count(context: Context, word: String): Int {
        val p = prefs(context)
        val stored = p.getInt(key(word), 0)
        if (stored == 0) {
            return 0
        }
        if (isExpired(p.getLong(touchedKey(word), -1L), System.currentTimeMillis())) {
            return 0
        }
        return stored
    }
    
    /**
     * D-607: removes every pending count whose last-touched stamp is past [PENDING_EXPIRY_DAYS] by
     * [now], count and stamp together. Pure storage reclaim - the lazy check inside [increment] is the
     * correctness anchor (an expired count would start over at 1 even without this pass); this sweep
     * only keeps the file from carrying dead entries no future touch will ever read. A pre-D-607 entry
     * with no stamp is deliberately kept (see the class KDoc - the migration rule).
     *
     * @param context any valid context
     * @param now the current time (epoch millis) - injected, not read from the wall clock, so a caller
     *        (and its own tests) controls it explicitly
     * @return the words whose pending counts were removed, in no particular order (for logging; callers
     *         that only care about the reclaim having happened can ignore the return value)
     */
    fun sweepExpired(context: Context, now: Long): List<String> {
        val p = prefs(context)
        val expired = p.all.keys
            .filter { it.startsWith(TOUCHED_PREFIX) }
            .map { it.removePrefix(TOUCHED_PREFIX) }
            .filter { word ->
                isExpired(p.getLong(touchedKey(word), -1L), now) && p.getInt(key(word), 0) > 0
            }
        if (expired.isEmpty()) {
            return emptyList()
        }
        val editor = p.edit()
        expired.forEach { word ->
            editor.remove(key(word)).remove(touchedKey(word))
        }
        editor.apply()
        return expired
    }
}
