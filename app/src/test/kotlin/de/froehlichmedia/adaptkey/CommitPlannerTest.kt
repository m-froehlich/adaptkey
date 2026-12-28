// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey

import de.froehlichmedia.adaptkey.dictionary.AutoSplitMode
import de.froehlichmedia.adaptkey.dictionary.BlacklistCategory
import de.froehlichmedia.adaptkey.dictionary.DictionaryStore
import de.froehlichmedia.adaptkey.dictionary.DictionarySuggestionProvider
import de.froehlichmedia.adaptkey.dictionary.InMemoryDictionaryStore
import de.froehlichmedia.adaptkey.dictionary.TokenRepair
import de.froehlichmedia.adaptkey.dictionary.WordEntry
import de.froehlichmedia.adaptkey.language.ForeignWordLevel
import de.froehlichmedia.adaptkey.language.Language
import de.froehlichmedia.adaptkey.suggestion.Umlaut
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The background commit plan must decide exactly what the synchronous chain in `finalizeAndCommit`
 * decides for the same inputs, and its key must tell apart every input that can change that decision.
 */
class CommitPlannerTest {
    
    private val german = InMemoryDictionaryStore()
    private val english = InMemoryDictionaryStore()
    private val germanProvider = DictionarySuggestionProvider(german, diacriticFolding = Umlaut)
    private val englishProvider = DictionarySuggestionProvider(english)
    private val providers = mapOf(Language.GERMAN to germanProvider, Language.ENGLISH to englishProvider)
    private val stores = mapOf<Language, DictionaryStore>(Language.GERMAN to german, Language.ENGLISH to english)
    private val repair = TokenRepair(german, diacriticFolding = Umlaut)
    private var now = 0L
    private val clock = { now }
    
    private fun snapshot(
        previousWord: String? = null,
        autocorrectEnabled: Boolean = true,
        autoSplitMode: AutoSplitMode = AutoSplitMode.AUTOMATIC,
        ambiguous: Set<Int> = emptySet(),
        contextSuppresses: Boolean = false,
        provider: DictionarySuggestionProvider = germanProvider,
        stores: Map<Language, DictionaryStore> = this.stores,
        textBefore: String = "",
        taps: Map<String, Double> = emptyMap(),
        tokenLanguage: Language = Language.GERMAN,
        foreignWords: ForeignWordLevel = ForeignWordLevel.DEFAULT
    ) = PipelineSnapshot(
        tokenLanguage, Language.GERMAN, contextSuppresses, provider, german, repair, providers, stores,
        previousWord, null, autocorrectEnabled, autoSplitMode, autoCapitalisation = true, spaceAmbiguousIndices = ambiguous,
        tapAlternatives = taps, textBefore = textBefore, foreignWords = foreignWords
    )
    
    /** The synchronous chain's steps, in finalizeAndCommit's order, without the raw-coordinate fallback. */
    private fun synchronousChain(snapshot: PipelineSnapshot, typed: String): List<Any?> {
        val known = CommitPlanner.knownElsewhere(typed, snapshot.store, snapshot.providers, snapshot.activeLanguage)
        val suppress = CommitPlanner.suppressAutocorrect(
            snapshot.contextSuppressesAutocorrect, known, snapshot.autocorrectEnabled, revertConfirmed = false
        )
        val diacritic = CommitPlanner.diacriticWord(
            typed, snapshot.previousWord, snapshot.activeLanguage, snapshot.autocorrectEnabled, false, snapshot.providers
        )
        val best = CommitPlanner.bestCorrection(typed, snapshot.previousWord, snapshot.provider, diacritic, suppress)
        val split = if (CommitPlanner.splitAllowed(diacritic, best?.word, null, suppress, snapshot.autoSplitMode)) {
            CommitPlanner.split(typed, snapshot.spaceAmbiguousIndices, snapshot.previousWord, snapshot.tokenRepair)
        } else {
            null
        }
        val corrected = diacritic ?: best?.word ?: typed
        return listOf(
            known, diacritic, best, split, corrected, snapshot.provider.isKnownWord(corrected),
            snapshot.provider.competingLowercaseWord(corrected)
        )
    }
    
    private fun planFields(plan: CommitPlan): List<Any?> = listOf(
        plan.knownElsewhere, plan.diacriticWord, plan.bestCorrection, plan.split, plan.expectedCorrected,
        plan.tier1KnewExpected, plan.competitorForExpected
    )
    
    @Test
    fun `an edit-distance correction is planned exactly as the synchronous chain decides`() {
        german.putWord(WordEntry("das", 1000L))
        german.putWord(WordEntry("dass", 50L))
        val snapshot = snapshot()
        val plan = CommitPlanner.plan(snapshot, "dasy", clock)
        assertNotNull(plan)
        assertEquals("dass", plan!!.bestCorrection?.word)
        assertFalse(plan.splitComputed)
        assertEquals(synchronousChain(snapshot, "dasy"), planFields(plan))
    }
    
    @Test
    fun `a diacritic restoration wins and skips the correction search`() {
        german.putWord(WordEntry("für", 158_762L))
        val snapshot = snapshot()
        val plan = CommitPlanner.plan(snapshot, "fur", clock)!!
        assertEquals("für", plan.diacriticWord)
        assertNull(plan.bestCorrection)
        assertEquals("für", plan.expectedCorrected)
        assertEquals(synchronousChain(snapshot, "fur"), planFields(plan))
    }
    
    @Test
    fun `D-684 without protection a foreign word is corrected as if its language were not installed`() {
        german.putWord(WordEntry("wird", 5000L))
        english.putWord(WordEntry("word", 5000L))
        val alone = CommitPlanner.plan(snapshot(stores = mapOf(Language.GERMAN to german), foreignWords = ForeignWordLevel.CORRECT), "word", clock)!!
        val plan = CommitPlanner.plan(snapshot(foreignWords = ForeignWordLevel.CORRECT), "word", clock)!!
        assertFalse(plan.knownElsewhere)
        assertNull(plan.nearMiss)
        assertEquals("wird", plan.bestCorrection?.word)
        assertEquals(planFields(alone), planFields(plan))
    }
    
    @Test
    fun `D-684 suggesting foreign words decides like accepting them, and no level uses another one's plan`() {
        german.putWord(WordEntry("wird", 5000L))
        english.putWord(WordEntry("word", 5000L))
        val plans = ForeignWordLevel.entries.associateWith { CommitPlanner.plan(snapshot(foreignWords = it), "word", clock)!! }
        assertEquals(planFields(plans.getValue(ForeignWordLevel.ACCEPT)), planFields(plans.getValue(ForeignWordLevel.SUGGEST)))
        assertTrue(plans.getValue(ForeignWordLevel.SUGGEST).knownElsewhere)
        assertEquals(3, plans.values.map { it.key }.distinct().size)
    }
    
    @Test
    fun `an established word of another language vetoes the correction`() {
        german.putWord(WordEntry("wird", 5000L))
        english.putWord(WordEntry("word", 5000L))
        val snapshot = snapshot()
        val plan = CommitPlanner.plan(snapshot, "word", clock)!!
        assertTrue(plan.knownElsewhere)
        assertNull(plan.bestCorrection)
        assertFalse(plan.splitComputed)
        assertEquals(synchronousChain(snapshot, "word"), planFields(plan))
        // Blacklisted in the token language's own store: the shield is waived (D-164).
        german.blacklist("word", BlacklistCategory.BUNDLED)
        assertFalse(CommitPlanner.plan(snapshot, "word", clock)!!.knownElsewhere)
    }
    
    /** Plans [typed] with "bitte" and "das" as frequent German words and "bite", "day", "good" and "nice" as English ones. */
    private fun nearMissPlan(typed: String, textBefore: String = "", taps: Map<String, Double> = emptyMap(), snapshot: PipelineSnapshot = snapshot(textBefore = textBefore, taps = taps)): CommitPlan {
        listOf("bitte" to 15_000L, "das" to 250_000L, "ich" to 300_000L, "nice" to 2500L).forEach { (word, frequency) -> german.putWord(WordEntry(word, frequency)) }
        listOf("bite" to 450L, "day" to 11_920L, "good" to 9000L, "nice" to 900L).forEach { (word, frequency) -> english.putWord(WordEntry(word, frequency)) }
        return CommitPlanner.plan(snapshot, typed, clock)!!
    }
    
    @Test
    fun `D-687 - a foreign word one slip away from a common one is corrected and still known as foreign`() {
        val plan = nearMissPlan("bite")
        assertEquals(listOf("bitte", "bitte"), listOf(plan.bestCorrection?.word, plan.expectedCorrected))
        assertTrue(plan.knownElsewhere, "learning asks this question")
        assertFalse(plan.splitComputed)
    }
    
    @Test
    fun `D-687 - a neighbouring key is corrected with evidence from the tap only`() {
        assertNull(nearMissPlan("day").bestCorrection)
        assertEquals("das", nearMissPlan("day", taps = mapOf("das" to -0.5)).bestCorrection?.word)
    }
    
    @Test
    fun `D-687 - the last telling word of the sentence protects a foreign word`() {
        assertNull(nearMissPlan("bite", "ich good ").bestCorrection)
        assertNull(nearMissPlan("bite", "ich good nice ").bestCorrection, "both languages know nice")
        assertEquals("bitte", nearMissPlan("bite", "good ich ").bestCorrection?.word)
        assertEquals("bitte", nearMissPlan("bite", "good. ").bestCorrection?.word)
    }
    
    @Test
    fun `D-687 - nothing is decided where nothing may be corrected`() {
        assertNull(nearMissPlan("BITE").nearMiss)
        assertNull(nearMissPlan("bite", snapshot = snapshot(autocorrectEnabled = false)).nearMiss)
        assertNull(nearMissPlan("bite", snapshot = snapshot(contextSuppresses = true)).nearMiss)
        assertNull(nearMissPlan("bite", snapshot = snapshot(tokenLanguage = Language.ENGLISH)).nearMiss)
        german.putWord(WordEntry("bite", 1L))
        assertNull(nearMissPlan("bite").nearMiss, "a word German knows itself")
    }
    
    @Test
    fun `the split is computed only when nothing safer corrected and the mode is automatic`() {
        listOf("und", "das").forEach { german.putWord(WordEntry(it, 100_000L)) }
        val ambiguous = setOf(3)
        val automatic = snapshot(ambiguous = ambiguous)
        val plan = CommitPlanner.plan(automatic, "undxdas", clock)!!
        assertTrue(plan.splitComputed)
        assertEquals(synchronousChain(automatic, "undxdas"), planFields(plan))
        assertFalse(CommitPlanner.plan(snapshot(ambiguous = ambiguous, autoSplitMode = AutoSplitMode.CHIP_ONLY), "undxdas", clock)!!.splitComputed)
        assertFalse(CommitPlanner.plan(snapshot(ambiguous = ambiguous, autocorrectEnabled = false), "undxdas", clock)!!.splitComputed)
        assertFalse(CommitPlanner.plan(snapshot(ambiguous = ambiguous, contextSuppresses = true), "undxdas", clock)!!.splitComputed)
    }
    
    @Test
    fun `a raw-coordinate correction would block the split`() {
        assertFalse(CommitPlanner.splitAllowed(null, null, "Haus", false, AutoSplitMode.AUTOMATIC))
        assertTrue(CommitPlanner.splitAllowed(null, null, null, false, AutoSplitMode.AUTOMATIC))
    }
    
    @Test
    fun `the plan records the store generation it read and reports the background time`() {
        german.putWord(WordEntry("das", 1000L))
        val snapshot = snapshot()
        var ticks = 0L
        val plan = CommitPlanner.plan(snapshot, "dasy", { ticks++ * 5 })!!
        assertEquals(snapshot.storeGeneration(), plan.generation)
        assertTrue(plan.totalMs > 0)
        german.learn("dasy", null)
        assertNotEquals(snapshot.storeGeneration(), plan.generation)
    }
    
    @Test
    fun `a store that does not track writes never gets a plan`() {
        val untracked = object : DictionaryStore by InMemoryDictionaryStore() {
            override fun writeGeneration(): Long = DictionaryStore.UNTRACKED_GENERATION
        }
        val snapshot = snapshot(stores = stores + (Language.ENGLISH to untracked))
        assertNull(snapshot.storeGeneration())
        assertNull(CommitPlanner.plan(snapshot, "dasy", clock))
    }
    
    @Test
    fun `a cancelled plan is abandoned`() {
        german.putWord(WordEntry("das", 1000L))
        assertNull(CommitPlanner.plan(snapshot(), "dasy", clock) { true })
    }
    
    @Test
    fun `equal inputs give equal keys`() {
        assertEquals(snapshot(previousWord = "ich").planKey("hab", false), snapshot(previousWord = "ich").planKey("hab", false))
        assertEquals(
            snapshot(previousWord = "ich").planKey("hab", false).hashCode(),
            snapshot(previousWord = "ich").planKey("hab", false).hashCode()
        )
    }
    
    @Test
    fun `every decision input separates the keys`() {
        val base = snapshot(previousWord = "ich").planKey("hab", false)
        assertNotEquals(base, snapshot(previousWord = "ich").planKey("habe", false))
        assertNotEquals(base, snapshot(previousWord = "du").planKey("hab", false))
        assertNotEquals(base, snapshot(previousWord = "ich").planKey("hab", revertConfirmed = true))
        assertNotEquals(base, snapshot(previousWord = "ich", autocorrectEnabled = false).planKey("hab", false))
        assertNotEquals(base, snapshot(previousWord = "ich", autoSplitMode = AutoSplitMode.OFF).planKey("hab", false))
        assertNotEquals(base, snapshot(previousWord = "ich", ambiguous = setOf(1)).planKey("hab", false))
        assertNotEquals(base, snapshot(previousWord = "ich", contextSuppresses = true).planKey("hab", false))
        // A rebuilt provider (e.g. another aggressiveness level) is a different pipeline even if equal in content.
        val rebuilt = DictionarySuggestionProvider(german, diacriticFolding = Umlaut)
        assertNotEquals(base, snapshot(previousWord = "ich", provider = rebuilt).planKey("hab", false))
    }
}
