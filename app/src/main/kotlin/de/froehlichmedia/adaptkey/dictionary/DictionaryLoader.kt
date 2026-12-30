// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import android.content.Context
import android.util.Log
import de.froehlichmedia.adaptkey.language.InstalledLanguagesStore
import de.froehlichmedia.adaptkey.language.Language
import java.io.IOException
import java.io.Reader

/**
 * Builds the per-language dictionary stores: [BUNDLED_LANGUAGES] are seeded on first run from their asset
 * bundled inside the APK itself; every other, D-280-installed language is seeded from
 * [LanguagePackStorage]'s copy on private storage instead (both are real Wikipedia-derived lexicons of the
 * same shape - a per-language folder holding `dict.tsv` unigrams + `bigram.tsv` bigrams, D-310 - just from a
 * different source: `app/src/main/assets/<code>/` here, [LanguagePackStorage]'s own per-device directory
 * there).
 * 
 * One [SqliteDictionaryStore] per language, keyed by [Language]; the store keeps the same schema, so
 * all ranking / capitalisation logic is reused unchanged per language. Android-only glue; the parsing
 * itself is the pure, unit-tested [DictionaryAssetParser]. If a language's source is missing the store is
 * simply left empty.
 * 
 * D-178: [BUNDLED_DICTIONARY_VERSION] tracks the bundled asset content, separately from the store's own
 * schema ({@code SqliteDictionaryStore}'s {@code DATABASE_VERSION}). Bumping it forces exactly one
 * [SqliteDictionaryStore.resetBundledWords] + reseed per store on the next load, without touching the
 * learned overlay, the blacklist, or the pending-blacklist marks - this release bumps it for the first
 * time, to flush out words (like "aks", D-172/D-177) that a pre-D-177 build had learned straight into the
 * bundled table, back before [SqliteDictionaryStore.learn] had a separate table of its own to write to,
 * and that would otherwise sit there forever, indistinguishable from a real dictionary entry.
 */
object DictionaryLoader {
    
    /**
     * D-280: the only language whose dictionary ships inside the APK itself - every other language (German
     * and Greek included, both bundled through D-279) is now an optional, user-installed language pack (see
     * the language-contribution guide), kept out of the APK to keep its size down for users who only need
     * one or two languages. [loadStores] always includes this language, so onboarding/G-01 never start with
     * a genuinely empty dictionary even before the user installs anything.
     */
    val BUNDLED_LANGUAGES = listOf(Language.ENGLISH)
    
    /**
     * D-178: bump to force a one-time reseed of the bundled tables on every existing install's next load.
     * D-232: bumped again - German gained 24 missing irregular/ablaut-verb conjugated forms (D-230's
     * "darfst"-class split regression) plus 14 IT/programming terms; English gained 5 IT/programming terms
     * German was missing (D-228's "Docker"-class regression, plus terms the user expects to type often).
     * D-578: bumped again - the english-dictionary-quality plan's bundled-EN data rounds (D-567 the
     * D-106 veto blockers mut/Dur/muts removed, D-568 the function-word flexion sweep incl. ands,
     * D-569 the DE<->EN veto-victim sweep, D-570 the proper-name sweep, D-571 the contractions,
     * D-573 the confusables heal, D-574 the noun-only re-tagging, D-576 the above-threshold
     * leakage sweep + Turkey) shipped as pure asset changes; without this bump no existing
     * install would ever see them (the D-473-followup deployment-gap lesson, bundled-data shape).
     * D-581: bumped again - the markup-artefact sweep (nbsp 23,034/rank 75, nbsps, GT/Lt/Reg,
     * ndash/mdash/thinsp/deg(s)/middot(s)/apos removed; jpg/de/HTTP/HTTPS kept but lowered to
     * <= 200, OTHER) plus the matching bigram rows; without the bump no existing install would
     * see it (D-578's shape).
     * D-584: bumped again - the EN bigram hygiene refresh (3,135 orphan rows out incl. the
     * non-alpha class and the gt-remnants; Greece re-added to the EN dict as the one chat-real
     * D-570 casualty, PROPER_NOUN 1,722) - `v5 · Q21` on the built-in row now.
     * D-591: bumped again - the EN colloquial register floors (M11/D-591, Q12's EN round: 14
     * lifts + 11 adds with documented floors - gonna/wanna/ok/okay/really-class up, the
     * btw/idk/fyi/y'all-class abbreviation surfaces in; gate + colloquial floors) -
     * `v6 · Q26` on the built-in row then. D-592: the M12 booking audit retro-booked Q13 (the
     * D-513 phase E hints delta on the bundled asset) - `v6 · Q27` on the built-in row now.
     *
     * D-598: public since the language-pack rows show the bundled English dictionary's content
     * version alongside its quality indicator (`v4 · Q<en>` on the built-in row) - English has no
     * pack, so this counter is its only content-version number, and the user call (2026-11-28,
     * device round) asked for both values to be visible on the built-in row like on every pack row.
     * Bump discipline unchanged: every EN-asset change forces this bump AND the bundled reseed in
     * the same commit (M8 pin).
     * D-616: bumped again - the English Ledger Catch-Up's five rounds ride together in this one
     * reseed (the plan's rounds ran bump-parked by user call, and the concluding reseed was
     * taken out of the park at the last chip, 2026-12-03): D-616.1 the plain-NOUN purge
     * (Q18/en, 7,582 retags), D-616.3 the lemma-link repair (Q03/en, 15 R / 42 U / 504 K),
     * D-616.4 the lemma-column structural repair (Q06/en, verified no-op), D-616.5 the paradigm
     * completion (Q04/en, 76 genuine forms minted from the calibrated D-422 ratios; the Q07/en
     * intake closed as the documented `n`) - en's ledger sum lands at its structural ceiling,
     * `v7 · Q42` on the built-in row now.
     * D-688: bumped again - English got its word families (`forms.tsv`), calibrated frequencies and lost its German leftovers.
     * D-696: bumped again - English got common words it lacked ("tonight", "oops").
     * D-708: bumped again - English lost 72 words of page code ("colspan", "mathbf").
     */
    const val BUNDLED_DICTIONARY_VERSION = 10
    
    /**
     * D-186: bump to force a one-time [SqliteDictionaryStore.purgeBundledDuplicatesFromLearned] on every
     * existing install's next load - flushes bundled words ("die", "du", "immer", ...) that a pre-D-186
     * build wrote into the learned overlay on every single reinforcement, flooding the Learned Words
     * editor with plain vocabulary instead of just what was actually taught.
     */
    private const val LEARNED_CLEANUP_VERSION = 1
    
    /**
     * D-327: bump to force a one-time [SqliteDictionaryStore.purgeBigram] on every existing install's next
     * load - flushes a specific bundled bigram row that should never have shipped ("mein" -> "kampf", a
     * Wikipedia-corpus extraction artefact, not anything a user typed). Runs across every language store but
     * is a harmless no-op for any store that never held the row. Removable in a future version once every
     * existing install has run it once (the recorded meta row then simply stays behind, harmless).
     */
    private const val BIGRAM_CLEANUP_VERSION = 1
    
    /**
     * D-505: how many parsed entries one [SqliteDictionaryStore.bulkImport] transaction carries during
     * [seed]'s streaming import. Large enough to keep the bulk-insert speed (the whole point of
     * bulkImport), small enough that a chunk of entries is a rounding error next to a phone heap even for
     * the largest packs (Russian: a few million rows over ~200 transactions).
     */
    private const val SEED_CHUNK_SIZE = 20_000
    
    private const val TAG = "DictionaryLoader"
    
    /**
     * The SQLite database file backing [language]'s dictionary. Public so the C-05 blacklist editor can
     * open the very store the running keyboard uses for that language.
     * 
     * @param language the dictionary language
     * @return the per-language database file name
     */
    fun databaseName(language: Language): String = "adaptkey_dictionary_${language.code}.db"
    
    // D-310: a per-language subfolder with fixed filenames, mirroring LanguagePackStorage's own layout for
    // an installed pack - see that object's own KDoc for why (a single shared naming/pathing convention
    // regardless of whether a language is bundled or downloaded).
    private fun wordsAsset(language: Language): String = "${language.code}/dict.tsv"
    
    private fun bigramsAsset(language: Language): String = "${language.code}/bigram.tsv"
    
    /**
     * @param context any valid context
     * @return [BUNDLED_LANGUAGES] plus every currently installed language ([InstalledLanguagesStore]), in
     *         that order - the set [loadStores] builds a real store for, and the set
     *         [de.froehlichmedia.adaptkey.AdaptKeyService] seeds its instant bootstrap in-memory stores
     *         from before the real load finishes
     */
    fun activeLanguages(context: Context): List<Language> {
        return (BUNDLED_LANGUAGES + InstalledLanguagesStore.load(context)).distinct()
    }
    
    /**
     * @param context any valid context (the input method service)
     * @return a store for each of [activeLanguages], each seeded from its source when first created; a
     *         bundled language is additionally reseeded whenever [BUNDLED_DICTIONARY_VERSION] is bumped
     *         past what the store already holds. D-334: an installed language is reseeded (the seeded
     *         tables only, never the learned overlay) whenever [InstalledLanguagesStore.installedVersion]
     *         moves past the version the store last seeded from - the same resetBundledWords + reseed
     *         pattern the bundled path already used, replacing the old deleteDatabase wipe that destroyed
     *         every learned word on every pack update. D-639: either reseed is immediately followed by
     *         [LearnedStockPurge.sweep], cleaning out learned rows the fresh bundle now covers exactly
     *         (the original deleteDatabase's goal, without its collateral damage).
     */
    fun loadStores(context: Context): Map<Language, SqliteDictionaryStore> {
        return activeLanguages(context).associateWith { language ->
            var reseeded = false
            val store = SqliteDictionaryStore(context, databaseName(language))
            if (store.isEmpty()) {
                seed(context, language, store)
                store.setBundledContentVersion(BUNDLED_DICTIONARY_VERSION)
                if (language !in BUNDLED_LANGUAGES) {
                    store.setInstalledPackVersion(InstalledLanguagesStore.installedVersion(context, language))
                    store.setInstalledPackDataLevel(InstalledLanguagesStore.installedDataLevel(context, language))
                }
            } else if (language in BUNDLED_LANGUAGES && store.bundledContentVersion() < BUNDLED_DICTIONARY_VERSION) {
                store.resetBundledWords()
                seed(context, language, store)
                store.setBundledContentVersion(BUNDLED_DICTIONARY_VERSION)
                reseeded = true
            } else if (language !in BUNDLED_LANGUAGES && packIsNewerThanStore(context, language, store)) {
                // D-334: a newer pack was imported (LanguagePackInstaller wrote fresh TSVs and
                // InstalledLanguagesStore recorded the new version). Reseed only the seeded tables - the
                // learned overlay, blacklist, and pending-blacklist marks stay untouched, exactly like the
                // bundled reseed above.
                store.resetBundledWords()
                seed(context, language, store)
                store.setInstalledPackVersion(InstalledLanguagesStore.installedVersion(context, language))
                store.setInstalledPackDataLevel(InstalledLanguagesStore.installedDataLevel(context, language))
                reseeded = true
            }
            // D-639: right after either reseed the fresh bundle may now cover learned rows it did not
            // cover before ("gelernt, dann liefert das Stock-Update das Wort") - those are cleaned out
            // immediately, their pending counts reset, with one X-01 line per sweep. Only the reseed
            // occasions run it: the service's own bundled-casing branch never re-creates the
            // exact-surface class by typing (D-186/D-327), so between reseeds the set only shrinks.
            // A fresh first seed has no learned rows yet - nothing to purge.
            if (reseeded) {
                LearnedStockPurge.sweep(context, store)
            }
            if (store.learnedCleanupVersion() < LEARNED_CLEANUP_VERSION) {
                store.purgeBundledDuplicatesFromLearned()
                store.setLearnedCleanupVersion(LEARNED_CLEANUP_VERSION)
            }
            if (store.bigramCleanupVersion() < BIGRAM_CLEANUP_VERSION) {
                store.purgeBigram("mein", "kampf")
                store.setBigramCleanupVersion(BIGRAM_CLEANUP_VERSION)
            }
            store
        }
    }
    
    /**
     * D-505: seeds by streaming both sources line by line in fixed-size chunks
     * ([SEED_CHUNK_SIZE] entries per [SqliteDictionaryStore.bulkImport] transaction) instead of
     * materialising the whole text and the whole entry list first. The old shape held the two files as
     * UTF-16 strings (roughly twice their byte size) plus complete [List]s of every parsed entry
     * simultaneously - for the Russian pack that is several hundred megabytes against a ~256 MiB app
     * heap, a guaranteed `OutOfMemoryError` on the first load after a successful import. Chunked
     * transactions keep the bulk-insert speed (far above row-by-row autocommit) while the heap cost
     * becomes constant; the seed stays self-healing, since [SqliteDictionaryStore]'s installed-pack
     * version is only recorded after a fully successful seed (see [loadStores]'s D-334 reseed path).
     * The old all-or-nothing guard is kept: bigrams are only imported when at least one word was seen.
     */
    private fun seed(context: Context, language: Language, store: SqliteDictionaryStore) {
        var seededWords = false
        wordsReader(context, language)?.use { reader ->
            DictionaryAssetParser.forEachWordChunk(reader, SEED_CHUNK_SIZE) { chunk ->
                store.bulkImport(chunk, emptyList())
                seededWords = true
            }
        }
        if (!seededWords) {
            return
        }
        bigramsReader(context, language)?.use { reader ->
            DictionaryAssetParser.forEachBigramChunk(reader, SEED_CHUNK_SIZE) { chunk ->
                store.bulkImport(emptyList(), chunk)
            }
        }
        // D-688: optional, and never worth losing the dictionary for - without it, form questions get "no data".
        formsReader(context, language)?.let { reader ->
            try {
                store.importForms(reader, SEED_CHUNK_SIZE)
            } catch (e: IOException) {
                Log.w(TAG, "word forms of ${language.code} not usable: ${e.message}")
            }
        }
    }
    
    /** D-688: a higher data level counts like a newer version, see [LanguagePackDataLevel]. */
    private fun packIsNewerThanStore(context: Context, language: Language, store: SqliteDictionaryStore): Boolean {
        return store.installedPackVersion() < InstalledLanguagesStore.installedVersion(context, language) ||
            store.installedPackDataLevel() < InstalledLanguagesStore.installedDataLevel(context, language)
    }
    
    /** D-688: streaming source for [seed], word-form counterpart of [wordsReader] (optional file). */
    private fun formsReader(context: Context, language: Language): Reader? {
        return if (language in BUNDLED_LANGUAGES) {
            assetReader(context, "${language.code}/forms.tsv")
        } else {
            LanguagePackStorage.formsReader(context, language)
        }
    }
    
    /** D-505: streaming source for [seed] - bundled languages read from their APK asset, packs from disk. */
    private fun wordsReader(context: Context, language: Language): Reader? {
        return if (language in BUNDLED_LANGUAGES) {
            assetReader(context, wordsAsset(language))
        } else {
            LanguagePackStorage.wordsReader(context, language)
        }
    }
    
    /** D-505: streaming source for [seed], bigram counterpart of [wordsReader] (optional file). */
    private fun bigramsReader(context: Context, language: Language): Reader? {
        return if (language in BUNDLED_LANGUAGES) {
            assetReader(context, bigramsAsset(language))
        } else {
            LanguagePackStorage.bigramsReader(context, language)
        }
    }
    
    /** D-505: streaming counterpart of the old whole-asset readAsset - a buffered UTF-8 asset reader. */
    private fun assetReader(context: Context, name: String): Reader? {
        return runCatching {
            context.assets.open(name).bufferedReader(Charsets.UTF_8)
        }.getOrNull()
    }
}
