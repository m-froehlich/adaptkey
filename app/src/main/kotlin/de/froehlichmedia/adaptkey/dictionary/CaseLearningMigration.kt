// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

/**
 * D-646: the learning migration behind the retroactive double-shift case change. A double-tap on
 * Shift (G-05) flips the first character of the current word's case and the user's request was
 * explicit: the learnings have to move with the text - "Unlearn auf dem vorherigen Case und Learn
 * auf dem neuen". The plan (`double-shift-case-round.md`) resolved that wording to three direct
 * store actions, one per store state the flipped token can be in; there is deliberately NO
 * Unlearn+Learn two-step anywhere (that pair would lose the frequency, tags, lemma link and
 * pending context of a learned entry, exactly what the D-293 recase path exists to preserve):
 *
 * 1. **Learned entry present** (the row under the word's fold key carries a casing different from
 *    [newWord]): the D-292/D-293 recase semantics - one atomic whole-row rewrite keeping frequency,
 *    tags and lemma, refreshing `last_touched` - followed by the D-639 `user_edited` stamp. The
 *    stamp is the D-639 stock purge's protection, not decoration: the recast surface differs from
 *    today's bundled entry by construction (a surface equal to the bundled one is the reverse move
 *    below), but a FUTURE pack update can ship exactly that spelling, and the purge matches exact
 *    surfaces. The double-shift decision is explicit user intent, so the row must survive that
 *    sweep - the same stamp the Learned Words editor's own Save applies (the editor pair
 *    `recaseLearnedWord` + `markLearnedUserEdited` is this branch's precedent).
 *
 * 2. **No learned entry, bundled word present** (Nutzer-Call 2026-12-10: "Direkt lernen"): the new
 *    casing is learned as an explicit override (D-264/D-439 territory) in one [DictionaryStore.learn]
 *    write - no D-606 confirmation chip over it. The reasoning was the plan's own recommendation,
 *    accepted by the user: the double-shift is a stronger, more explicit intent than the silent
 *    typing D-606's confirmation was invented for. Consequences of that call, both documented here:
 *    the override is written even when a D-606 casing rejection vetoes this exact surface (the veto
 *    scopes to silent *promotions*; a deliberate hand flip is the later, stronger decision - and
 *    per D-606's own write-first polarity the entry stands until the user removes it); and the
 *    commit's ordinary `learnWord` reinforcement still runs afterwards (the LEARNED branch), so the
 *    override behaves like every established override from here on. The word-level blacklist
 *    (`blacklist`, all surfaces) is the one exception: a word the user permanently rejected is
 *    never re-learned by any path, and a hand flip is not promoted above that decision - the flip
 *    still changes the text, it just learns nothing. The fresh entry seeds at frequency 1 (one
 *    deliberate action, not a counted typing) with no n-gram context of its own (the fold-keyed
 *    bigram/trigram rows the word already carries stay put); the `user_edited` stamp applies here
 *    for the identical future-pack-update protection as branch 1.
 *
 * 3. **Reverse move**: an override is present and the flip returns to the bundled casing - the
 *    override's purpose is gone, so the entry is deleted ([DictionaryStore.forget], the fold key
 *    reaches it from either spelling). Deliberately NO blacklist entry: the blacklist is for
 *    REJECTIONS, not for conscious take-backs - typing the stock casing must keep working as the
 *    ordinary bundled word it always was (and the commit's `learnWord` will take the D-186
 *    bundled-casing skip branch, so nothing is re-learned by typing either).
 *
 * 4. **Neither bundled nor learned** (e.g. a plain character run the store has no evidence for):
 *    nothing is learned - there is no learning base to migrate. The flip still changes the text;
 *    if the word is ever committed, the ordinary typing pipeline owns its learning from scratch.
 *
 * The bigram/trigram tables are NOT touched by any branch - they are fold-keyed (the same wkey
 * for "msci" and "MSCI"), so they keep their counts and `canonicalWordFor` (learned ?: bundled)
 * resolves the new surface on every future read; branch 3's deletion lets them fall back to the
 * bundled surface, exactly the D-639-verified fallback. Pending counts ([PendingLearnStore]) are
 * fold-keyed too and stay untouched. Touch-zone data is per-key and case-foreign by design -
 * deliberately not part of this migration (plan addendum).
 *
 * Ordering: the service queues this through the [DictionaryWriter] (one non-exclusive write
 * transaction per call), so the migration lands in the writer's submission order relative to the
 * commit's own learn/reinforce - the flip's decision read happens on the main thread after
 * `awaitWritesTouching` exactly like `learnWord`'s and the D-606 read's conventions.
 *
 * @param store the active language's SQLite store
 * @param oldWord the token exactly as it stood before the flip (its text in the field)
 * @param newWord the token exactly as it stands after the flip
 * @return what was done, for diagnostics and pins
 */
object CaseLearningMigration {
    
    /** What one [migrate] call did. */
    enum class Outcome {
        
        /** A learned entry was recased to the new casing, `user_edited` stamped (D-639 protection). */
        RECASED,
        
        /** A bundled word's deliberate new casing was learned as an explicit override (Nutzer-Call: direkt). */
        OVERRIDE_LEARNED,
        
        /** The reverse move: the override was deleted, no blacklist entry (a take-back, not a rejection). */
        OVERRIDE_DELETED,
        
        /** Nothing to migrate: neither bundled nor learned, or the row already carries the new casing. */
        NOTHING
    }
    
    /**
     * Runs the migration for one completed flip. Pure store decision + writes - the service owns
     * the writer ordering around it.
     */
    fun migrate(store: SqliteDictionaryStore, oldWord: String, newWord: String): Outcome {
        // Fold-keyed reads: both spellings resolve the same rows (the wkey folds the case away).
        val learned = store.learnedCasingOf(oldWord)
        if (oldWord == newWord || learned == newWord) {
            // Branch 4's degenerate half and the "row already carries the new casing" case (e.g. the
            // committed text was capitalised, the learned entry already spells it exactly this way):
            // nothing to write - a recase to the same surface would only churn `last_touched`.
            return Outcome.NOTHING
        }
        val bundled = store.bundledCasingOf(oldWord)
        return when {
            learned != null && bundled != null && newWord == bundled -> {
                // Branch 3: the reverse move. The learned row's casing differs from the bundled one
                // (the branch guard above excludes `learned == newWord`), which is precisely what
                // makes it a casing override of that bundled word - D-264/D-439's deliberately
                // different spelling. Returning to the stock casing deletes it outright.
                store.forget(oldWord)
                Outcome.OVERRIDE_DELETED
            }
            
            learned != null -> {
                // Branch 1: the learned entry recases atomically (frequency, tags, lemma carried;
                // `last_touched` refreshed) and the D-639 stamp goes on - the editor Save's pair.
                store.recaseLearnedWord(oldWord, newWord)
                store.markLearnedUserEdited(newWord)
                Outcome.RECASED
            }
            
            bundled != null && !store.isBlacklisted(oldWord) -> {
                // Branch 2: the deliberate override, learned directly (Nutzer-Call 2026-12-10).
                // No n-gram context of its own - the word's existing fold-keyed rows stay put and
                // the commit's own learnWord reinforcement records fresh context if one applies.
                store.learn(newWord, previousWord = null, previousPreviousWord = null, seedFrequency = 1L)
                store.markLearnedUserEdited(newWord)
                Outcome.OVERRIDE_LEARNED
            }
            
            else -> Outcome.NOTHING
        }
    }
}
