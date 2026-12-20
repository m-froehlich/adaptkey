// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.emoji

import kotlin.math.pow

/**
 * One persisted favorites entry (L-03, D-666): the exact emoji string plus its raw usage counter
 * and the (UTC) day of its last use - the two facts the decay ranking reads. The decay is
 * ranking-only: the stored counter stays raw and the gates read it directly (the D-411 pattern -
 * "rescaling is ranking-only, the raw count is what the gates read"); the aged score exists only
 * to order the list and to drive the sweep. Two tone variants of one emoji are two entries
 * (independent sequences), exactly like any other distinct string.
 */
data class FavoriteEntry(val emoji: String, val count: Int, val lastUsedDay: Long)

/**
 * Pure usage-count favorites policy (L-03, D-666) - the replacement for the MRU recents and the
 * D-665 toggle list. Favorites grow by *use* (`recordUse`), become visible from two uses
 * ([VISIBLE_THRESHOLD], the W-02 precedence: a one-off exot never reaches the front), decay in
 * *ranking* by a half-life over idle days ([HALF_LIFE_DAYS]), expire after [EXPIRY_DAYS] idle days
 * except that the sweep never shrinks the list below [FLOOR_SIZE] (the user's floor rule - the
 * current top-n simply never expire; explicit deletion may go below), and cap at [MAX_SIZE].
 * Favorites store exact emoji strings (never indices or category references), so dataset rebuilds
 * cannot corrupt them; an emoji that later leaves the dataset simply remains a favorited,
 * still-committable string - the same free-form rule the recents kept.
 */
object FavoriteEmojis {
    
    /** Capacity cap; the weakest entry beyond it drops when a new one is recorded. */
    const val MAX_SIZE = 64
    
    /** A usage count below this keeps an entry invisible (it sits in the store, never in the list). */
    const val VISIBLE_THRESHOLD = 2
    
    /** Half-life of the ranking decay, in days (the D-411/D-429 family). */
    const val HALF_LIFE_DAYS = 14.0
    
    /** Idle days after which the sweep removes an entry - unless the floor protects it. */
    const val EXPIRY_DAYS = 60
    
    /** The floor: decay never shrinks the list below this many entries (explicit deletion may). */
    const val FLOOR_SIZE = 6
    
    /** The fresh-install seed (D-666 call 2): the user's three picks plus the Unicode usage anchors. */
    val SEED_EMOJIS = listOf("👍", "😉", "😀", "😂", "❤️", "🙏")
    
    /** The seed's starting counter - holds the six visible and on top until real use overtakes them. */
    const val SEED_COUNT = 8
    
    private const val DAY_MS = 24L * 60 * 60 * 1000
    
    /**
     * The current UTC day number - the clock every decay computation runs against. Locale-free and
     * monotone; the store's persisted day values are produced by exactly this function.
     */
    fun today(): Long = System.currentTimeMillis() / DAY_MS
    
    /**
     * The fresh-install seed as ordinary entries (count [SEED_COUNT], last used today): written
     * verbatim into the store on the very first empty state, where they behave like every other
     * entry from then on - including decay outside the top-n and explicit deletion.
     */
    fun seedEntries(day: Long): List<FavoriteEntry> = SEED_EMOJIS.map { FavoriteEntry(it, SEED_COUNT, day) }
    
    /**
     * Records a use of [emoji]: an existing entry's count increments and its day refreshes; a new
     * one enters at count 1 (invisible - it must reach [VISIBLE_THRESHOLD] before it shows). The
     * result is the aged-score ranking, capped at [MAX_SIZE] (the weakest entry drops).
     *
     * @throws IllegalArgumentException if [emoji] is empty
     */
    fun recordUse(entries: List<FavoriteEntry>, emoji: String, day: Long = today()): List<FavoriteEntry> {
        require(emoji.isNotEmpty()) { "emoji must not be empty" }
        val updated = if (entries.any { it.emoji == emoji }) {
            entries.map { if (it.emoji == emoji) it.copy(count = it.count + 1, lastUsedDay = day) else it }
        } else {
            entries + FavoriteEntry(emoji, 1, day)
        }
        return ranked(updated, day).take(MAX_SIZE)
    }
    
    /**
     * The emoji the favorites tab shows: entries with at least [VISIBLE_THRESHOLD] uses, in ranking
     * order (aged score descending, ties by last use - the list's stable order).
     */
    fun visible(entries: List<FavoriteEntry>, day: Long = today()): List<String> {
        return entries
            .filter { it.count >= VISIBLE_THRESHOLD }
            .let { ranked(it, day) }
            .map { it.emoji }
    }
    
    /**
     * Removes [emoji]'s entry outright (the confirmed delete chip) - the one operation allowed to
     * take the list below [FLOOR_SIZE]. No-op when the emoji has no entry.
     */
    fun remove(entries: List<FavoriteEntry>, emoji: String): List<FavoriteEntry> {
        require(emoji.isNotEmpty()) { "emoji must not be empty" }
        return entries.filterNot { it.emoji == emoji }
    }
    
    /**
     * The decay sweep, run at load (the day value makes it idempotent): entries idle for more than
     * [EXPIRY_DAYS] days are removed, weakest aged score first, but never more of them than would
     * leave [FLOOR_SIZE] entries behind - the current top-n never expire, even when all of them
     * are themselves expired. An explicit deletion is what takes the list below the floor; from
     * there only use refills it (the sweep removes nothing once len <= n).
     */
    fun sweep(entries: List<FavoriteEntry>, day: Long = today()): List<FavoriteEntry> {
        if (entries.size <= FLOOR_SIZE) {
            return entries
        }
        val expired = entries.filter { day - it.lastUsedDay > EXPIRY_DAYS }
        if (expired.isEmpty()) {
            return entries
        }
        val removable = expired.sortedBy { rankingScore(it, day) }.take(entries.size - FLOOR_SIZE)
        return entries.filterNot { it in removable }
    }
    
    /** The list in ranking order: aged score descending, ties by last use (most recent first). */
    private fun ranked(entries: List<FavoriteEntry>, day: Long): List<FavoriteEntry> {
        return entries.sortedWith(
            compareByDescending<FavoriteEntry> { rankingScore(it, day) }.thenByDescending { it.lastUsedDay }
        )
    }
    
    /**
     * The decayed ranking score: the raw count damped by a half-life over the entry's idle days
     * (`count * 0.5^(idleDays / [HALF_LIFE_DAYS])`) - ranking-only, the stored counter stays raw.
     */
    private fun rankingScore(entry: FavoriteEntry, day: Long): Double {
        val idleDays = (day - entry.lastUsedDay).coerceAtLeast(0)
        return entry.count * 0.5.pow(idleDays / HALF_LIFE_DAYS)
    }
}
