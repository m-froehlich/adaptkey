// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import android.content.Context
import android.util.Log
import de.froehlichmedia.adaptkey.diagnostics.DiagnosticLog
import de.froehlichmedia.adaptkey.settings.SettingsStore

/**
 * D-639: the learned-words stock purge - one pass over one language's store, deleting every learned
 * word row the (freshly reseeded) bundled dictionary now covers ([StockPurgeRule]), resetting those
 * words' pending counts, and logging one X-01 diagnostic line with the cleaned count. Runs at the two
 * dictionary-install occasions ([DictionaryLoader.loadStores]'s bundled reseed and installed-pack reseed
 * branches) - "sofort" per the feature's own call, not calendar-throttled like the D-389 daily sweeps.
 *
 * The deletion criteria and the survivors live in [SqliteDictionaryStore.purgeLearnedCoveredByBundled]
 * and [StockPurgeRule] (the user's setting decides whether differing entries go as well; bigram/trigram rows and the
 * blacklists untouched). This object adds the two store-external halves the store itself cannot reach:
 * the [PendingLearnStore] reset (a separate prefs file, no longer-promotable counts for now-bundled words
 * would otherwise linger until their D-607 expiry) and the X-01 line.
 *
 * Kept as its own object (the [LearnedWordExpirySweep] shape) rather than inlined into [DictionaryLoader]:
 * the pending reset needs a [Context] the store methods deliberately never take, and the sweep is one
 * testable unit over "store + context" instead of logic smeared through the loader.
 *
 * Race note: the purge runs on the store-loading thread while the resident service's
 * [de.froehlichmedia.adaptkey.AdaptKeyService] writer may still hold learn tasks queued against the
 * pre-swap store instances (same database file). Such a late commit can re-create one purged row - it
 * self-heals at the next reseed's sweep, and ordinary typing cannot recreate the exact-surface class at
 * all (the service's bundled-casing branch skips the unigram, D-186/D-327), so the window is small and
 * bounded.
 */
object LearnedStockPurge {
    
    private const val TAG = "AdaptKeyDict"
    
    /** X-01 logcat hygiene: the line carries the count, plus at most this many words spelled out. */
    private const val MAX_WORDS_IN_LINE = 20
    
    /**
     * Purges [store]'s learned rows covered by its bundled dictionary and resets their pending counts.
     *
     * @param context any valid context (the [PendingLearnStore] reset needs one)
     * @param store the just-reseeded store to sweep
     * @return the purged words' keys (lower-cased), in no particular order
     */
    fun sweep(context: Context, store: SqliteDictionaryStore): List<String> {
        val thorough = SettingsStore.prefs(context)
            .getBoolean(SettingsStore.KEY_THOROUGH_STOCK_CLEANUP, SettingsStore.DEF_THOROUGH_STOCK_CLEANUP)
        val purged = store.purgeLearnedCoveredByBundled(thorough)
        purged.forEach { PendingLearnStore.clear(context, it) }
        // D-178 precedent: diagnostic yes, UI no. Same gate as the service's diag(): in a debuggable
        // build logcat stays on without the recording toggle, a release build only writes (and records)
        // while the user turned the toggle on. No password consideration - a dictionary load never sees
        // one.
        if (DiagnosticLog.active) {
            val words = if (purged.size <= MAX_WORDS_IN_LINE) purged.joinToString() else {
                purged.take(MAX_WORDS_IN_LINE).joinToString() + " … (+${purged.size - MAX_WORDS_IN_LINE})"
            }
            val message = "stock-purge: removed=${purged.size}${if (words.isEmpty()) "" else " [$words]"}"
            Log.d(TAG, message)
            DiagnosticLog.record("[$TAG] $message")
        }
        return purged
    }
}
