// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.capitalisation

import de.froehlichmedia.adaptkey.dictionary.InMemoryDictionaryStore
import de.froehlichmedia.adaptkey.dictionary.PartOfSpeech
import de.froehlichmedia.adaptkey.dictionary.WordEntry
import de.froehlichmedia.adaptkey.language.Language
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * Unit tests for the capitalisation hierarchy (§6).
 */
class CapitalisationEngineTest {
    
    private val store = InMemoryDictionaryStore().apply {
        putWord(WordEntry("Haus", 10L, setOf(PartOfSpeech.NOUN)))
        putWord(WordEntry("morgen", 10L, setOf(PartOfSpeech.NOUN, PartOfSpeech.OTHER)))
        putWord(WordEntry("gegenüber", 10L, setOf(PartOfSpeech.NOUN, PartOfSpeech.PREPOSITION)))
        putWord(WordEntry("Berlin", 10L, setOf(PartOfSpeech.PROPER_NOUN)))
        putWord(WordEntry("gehen", 10L, setOf(PartOfSpeech.VERB)))
        // D-558: the real-corpus competitor pairs of the user's report.
        putWord(WordEntry("Dur", 501L, setOf(PartOfSpeech.NOUN)))
        putWord(WordEntry("dir", 12713L, setOf(PartOfSpeech.OTHER)))
        putWord(WordEntry("Mut", 179L, setOf(PartOfSpeech.NOUN)))
        putWord(WordEntry("mit", 233577L, setOf(PartOfSpeech.PREPOSITION)))
    }
    private val engine = CapitalisationEngine(store)
    
    private fun ctx(
        explicit: Boolean = false,
        sentenceStart: Boolean = false,
        caps: CapsMode = CapsMode.NONE,
        afterHyphen: Boolean = false,
        previousHyphenSegment: String? = null,
        previousHyphenSegmentAtSentenceStart: Boolean = false
    ): CapitalisationContext {
        return CapitalisationContext(
            explicit,
            sentenceStart,
            caps,
            afterHyphen,
            previousHyphenSegment,
            previousHyphenSegmentAtSentenceStart
        )
    }
    
    @Test
    fun `pure noun is capitalised mid-sentence`() {
        assertEquals("Haus", engine.capitalise("haus", ctx()))
    }
    
    @Test
    fun `D-692 outside German only names are capitalised`() {
        val english = CapitalisationEngine(store, CasingRulesRegistry.rulesFor(Language.ENGLISH))
        assertEquals("haus", english.capitalise("haus", ctx()))
        assertEquals("Haus", english.capitalise("Haus", ctx(explicit = true)))
        assertEquals("Berlin", english.capitalise("berlin", ctx()))
    }
    
    @Test
    fun `D-558 a noun-only word with a competing lowercase neighbour is not force-capitalised`() {
        // The real report: "dur" (rare noun "Dur") was force-capitalised although the one adjacent-key
        // slip "u"->"i" yields the 25x more frequent "dir". With the competitor reported, rule 3
        // withholds the capital and the word commits exactly as typed.
        assertEquals("dur", engine.capitalise("dur", ctx(), lowercaseCompetitor = "dir"))
        assertEquals("mut", engine.capitalise("mut", ctx(), lowercaseCompetitor = "mit"))
    }
    
    @Test
    fun `D-558 without a competitor the noun-only rule stays intact`() {
        assertEquals("Haus", engine.capitalise("haus", ctx()))
        assertEquals("Dur", engine.capitalise("dur", ctx()))
    }
    
    @Test
    fun `D-558 rule 2 editor mandate still capitalises despite the competitor`() {
        assertEquals("Dur", engine.capitalise("dur", ctx(caps = CapsMode.WORDS), lowercaseCompetitor = "dir"))
    }
    
    @Test
    fun `D-558 rule 1 explicit upper still wins over the competitor gate`() {
        assertEquals("Dur", engine.capitalise("Dur", ctx(explicit = true), lowercaseCompetitor = "dir"))
    }
    
    @Test
    fun `ambiguous noun is left lowercase`() {
        assertEquals("morgen", engine.capitalise("morgen", ctx()))
        assertEquals("gegenüber", engine.capitalise("gegenüber", ctx()))
    }
    
    @Test
    fun `proper noun is capitalised`() {
        assertEquals("Berlin", engine.capitalise("berlin", ctx()))
    }
    
    @Test
    fun `a verb is not capitalised mid-sentence`() {
        assertEquals("gehen", engine.capitalise("gehen", ctx()))
    }
    
    @Test
    fun `an unknown lowercase word stays lowercase`() {
        assertEquals("xyz", engine.capitalise("xyz", ctx()))
    }
    
    @Test
    fun `D-405 sentence start alone no longer capitalises at commit - only live Shift-arming does that now`() {
        assertEquals("gehen", engine.capitalise("gehen", ctx(sentenceStart = true)))
    }
    
    @Test
    fun `explicit uppercase is never lowercased`() {
        // "morgen" is ambiguous and would normally stay lowercase, but the user typed it uppercase.
        assertEquals("Morgen", engine.capitalise("Morgen", ctx(explicit = true)))
    }
    
    @Test
    fun `a non-explicit stray capital is normalised down`() {
        assertEquals("gehen", engine.capitalise("Gehen", ctx()))
    }
    
    @Test
    fun `B-02 lowercases a common noun after a hyphen`() {
        assertEquals("haus", engine.capitalise("Haus", ctx(afterHyphen = true)))
    }
    
    @Test
    fun `B-02 keeps a proper noun capitalised after a hyphen`() {
        assertEquals("Berlin", engine.capitalise("berlin", ctx(afterHyphen = true)))
    }
    
    @Test
    fun `caps mode CHARACTERS upper-cases the whole word`() {
        assertEquals("HAUS", engine.capitalise("haus", ctx(caps = CapsMode.CHARACTERS)))
    }
    
    @Test
    fun `caps mode WORDS capitalises even an ambiguous word`() {
        assertEquals("Morgen", engine.capitalise("morgen", ctx(caps = CapsMode.WORDS)))
    }
    
    @Test
    fun `field-mandated WORDS outranks the after-hyphen rule`() {
        assertEquals("Haus", engine.capitalise("haus", ctx(caps = CapsMode.WORDS, afterHyphen = true)))
    }
    
    @Test
    fun `empty input is returned unchanged`() {
        assertEquals("", engine.capitalise("", ctx(sentenceStart = true)))
    }
    
    @Test
    fun `§6 rule 6 LLM exception lifts an ambiguous noun to upper-case`() {
        assertEquals("Morgen", engine.capitalise("morgen", ctx(), llmForcesUpper = true))
    }
    
    @Test
    fun `§6 rule 6 LLM exception lifts an unknown word to upper-case`() {
        assertEquals("Xyz", engine.capitalise("xyz", ctx(), llmForcesUpper = true))
    }
    
    @Test
    fun `§6 rule 6 LLM exception does not override the B-02 after-hyphen rule`() {
        assertEquals("haus", engine.capitalise("Haus", ctx(afterHyphen = true), llmForcesUpper = true))
    }
    
    @Test
    fun `D-373 not at sentence start - a capitalised previous segment propagates directly - Muenchen-Nord`() {
        // "nord" itself is unknown/not a proper noun - B-02 alone would lowercase it.
        val context = ctx(afterHyphen = true, previousHyphenSegment = "München", previousHyphenSegmentAtSentenceStart = false)
        assertEquals("Nord", engine.capitalise("nord", context))
    }
    
    @Test
    fun `D-373 not at sentence start - a lowercase previous segment does not propagate`() {
        val context = ctx(afterHyphen = true, previousHyphenSegment = "anteil", previousHyphenSegmentAtSentenceStart = false)
        assertEquals("teil", engine.capitalise("Teil", context))
    }
    
    @Test
    fun `D-373 at sentence start - a capitalised non-noun previous segment does not propagate`() {
        // "Schnell" was only capitalised because it opened the sentence, not because of its own grammar -
        // must not drag an unrelated word after the hyphen up with it.
        val context = ctx(afterHyphen = true, previousHyphenSegment = "Schnell", previousHyphenSegmentAtSentenceStart = true)
        assertEquals("gehen", engine.capitalise("Gehen", context))
    }
    
    @Test
    fun `D-373 at sentence start - a genuine proper noun previous segment does propagate`() {
        val context = ctx(afterHyphen = true, previousHyphenSegment = "Berlin", previousHyphenSegmentAtSentenceStart = true)
        assertEquals("Mitte", engine.capitalise("mitte", context))
    }
    
    @Test
    fun `D-373 at sentence start - a genuine pure-noun previous segment does propagate`() {
        val context = ctx(afterHyphen = true, previousHyphenSegment = "Haus", previousHyphenSegmentAtSentenceStart = true)
        assertEquals("Tuer", engine.capitalise("tuer", context))
    }
    
    @Test
    fun `D-373 no previous segment recorded falls back to plain B-02`() {
        assertEquals("teil", engine.capitalise("Teil", ctx(afterHyphen = true)))
    }
    
    @Test
    fun `D-457 a learned all-caps acronym with no noun tag is never mangled to a half-lowercase hybrid`() {
        // Confirmed real bug, traced from a device report: an untagged learned acronym (categoryHint was
        // never set - e.g. the word was first learned at a sentence start, where learnWord() deliberately
        // withholds the NOUN hint) used to come back "lLM" - only the first character touched by
        // lowercaseFirst(), the rest left exactly as learned. Acronym.isAcronym() must veto this entirely.
        val untaggedStore = InMemoryDictionaryStore().apply {
            learn("LLM", null, null)
        }
        val untaggedEngine = CapitalisationEngine(untaggedStore)
        assertEquals("LLM", untaggedEngine.capitalise("LLM", ctx(explicit = false)))
    }
    
    @Test
    fun `D-457 a learned all-caps acronym tagged NOUN was already correct and stays so`() {
        val taggedStore = InMemoryDictionaryStore().apply {
            learn("LLM", null, null, categoryHint = PartOfSpeech.NOUN)
        }
        val taggedEngine = CapitalisationEngine(taggedStore)
        assertEquals("LLM", taggedEngine.capitalise("LLM", ctx(explicit = false)))
    }
    
    @Test
    fun `D-457-followup the full lowercase spelling of a learned acronym resolves to its real casing`() {
        // Confirmed real bug from a device log: typing the whole word "llm" lower-case (not just its
        // prefix) for a learned "LLM" (tagged NOUN) came back "Llm" - isPureNoun correctly decided
        // "uppercase", but uppercaseFirst("llm") can only ever touch the first character, never
        // reconstruct the real multi-capital spelling. store.entryOf() resolves case-insensitively to the
        // real casing, so this is checked directly rather than re-deriving it from the hierarchy at all.
        val store = InMemoryDictionaryStore().apply {
            learn("LLM", null, null, categoryHint = PartOfSpeech.NOUN)
        }
        val engine = CapitalisationEngine(store)
        assertEquals("LLM", engine.capitalise("llm", ctx(explicit = false)))
    }
    
    @Test
    fun `D-612 the first-char-capitalised spelling of a learned acronym resolves to its real casing`() {
        // The user's report: "Etf"/"Ter"/"Msci" showed the "ETF" chip but committed half-cased - the
        // D-457-followup restore was deliberately scoped to all-lowercase typing (rule 1 winning
        // outright), and a sentence start made no difference either, since the pre-armed shift (D-405)
        // lands its capital as an "explicit" first character anyway. D-612 widened the restore to every
        // typed casing by the user's own call: the revert (A-07/D-348) takes a wrongly-applied restore
        // back in one gesture, so the miss class outweighed the rare deliberate "Nato"-style
        // capitalisation of an acronym-shaped entry. The old pin ("Llm" stayed "Llm" under explicit
        // input) is inverted by design.
        val store = InMemoryDictionaryStore().apply {
            learn("LLM", null, null, categoryHint = PartOfSpeech.NOUN)
        }
        val engine = CapitalisationEngine(store)
        assertEquals("LLM", engine.capitalise("Llm", ctx(explicit = true)))
    }
    
    @Test
    fun `D-612 a mixed-case typing of a learned acronym resolves the same way`() {
        // Policy is uniform across case variants: "llm" already restored (D-457-followup), a stray
        // mid-word shift ("LlM") restores identically - the entry's own spelling wins either way.
        val store = InMemoryDictionaryStore().apply {
            learn("LLM", null, null, categoryHint = PartOfSpeech.NOUN)
        }
        val engine = CapitalisationEngine(store)
        assertEquals("LLM", engine.capitalise("LlM", ctx(explicit = true)))
    }
    
    @Test
    fun `D-457-followup an ordinary lowercase word with no acronym-shaped entry is unaffected`() {
        assertEquals("Haus", engine.capitalise("haus", ctx(explicit = false)))
    }
    
    @Test
    fun `D-630 the typed lowercase spelling of a learned plural acronym restores to its real casing`() {
        // The user's report: typing "etfs" surfaced and committed "Etfs" - the D-457/D-612 restore
        // skipped the learned "ETFs" because the plain all-caps check rejected its German +s inflected
        // form. The entry is acronym data like "LLM", only carrying the one lowercase declension
        // ending; the widened isAcronymish check recognises it, and chip preview and commit share the
        // same capitalise() call (D-196 show = commit), so one guard fixes both.
        val store = InMemoryDictionaryStore().apply {
            learn("ETF", null, null, categoryHint = PartOfSpeech.NOUN)
            learn("ETFs", null, null, categoryHint = PartOfSpeech.NOUN)
        }
        val pluralEngine = CapitalisationEngine(store)
        assertEquals("ETFs", pluralEngine.capitalise("etfs", ctx(explicit = false)))
    }
    
    @Test
    fun `D-630 the first-char-capitalised spelling of a learned plural acronym restores the same way`() {
        // The D-612 policy is uniform across typed casings - the §6 noun-shaped "Etfs" (Shift slip,
        // ambiguous-noun default) restores identically to the entry's own spelling.
        val store = InMemoryDictionaryStore().apply {
            learn("ETFs", null, null, categoryHint = PartOfSpeech.NOUN)
        }
        val pluralEngine = CapitalisationEngine(store)
        assertEquals("ETFs", pluralEngine.capitalise("Etfs", ctx(explicit = true)))
    }
    
    @Test
    fun `D-630 an ordinary lowercase word with a +s-shaped non-acronym entry is unaffected`() {
        // The widened check must not start restoring ordinary nouns: "Haus" is a fold-equal entry of
        // "haus", but its shape is no acronym stem.
        assertEquals("Haus", engine.capitalise("haus", ctx(explicit = false)))
    }
    
    /**
     * D-461: the store the proper-noun-ambiguity cases below run against. "Weg" is the real, confirmed
     * regression - D-368 retagged it `NOUN,VERB` precisely so "weg sein" would stop being capitalised, and
     * a later corpus pass added `PROPER_NOUN`, which silently reinstated the force-capitalisation.
     */
    private val properStore = InMemoryDictionaryStore().apply {
        putWord(WordEntry("Weg", 10L, setOf(PartOfSpeech.NOUN, PartOfSpeech.VERB, PartOfSpeech.PROPER_NOUN)))
        putWord(WordEntry("Recht", 10L, setOf(PartOfSpeech.NOUN, PartOfSpeech.PROPER_NOUN, PartOfSpeech.OTHER)))
        putWord(WordEntry("Ben", 10L, setOf(PartOfSpeech.NOUN, PartOfSpeech.PROPER_NOUN)))
        putWord(WordEntry("London", 10L, setOf(PartOfSpeech.PROPER_NOUN)))
    }
    private val properEngine = CapitalisationEngine(properStore)
    
    @Test
    fun `D-461 a proper noun that is also a verb is not force-capitalised`() {
        assertEquals("weg", properEngine.capitalise("weg", ctx()))
    }
    
    @Test
    fun `D-461 a proper noun with any other reading is not force-capitalised`() {
        assertEquals("recht", properEngine.capitalise("recht", ctx()))
    }
    
    @Test
    fun `D-461 a proper noun with no other reading is still capitalised`() {
        assertEquals("Ben", properEngine.capitalise("ben", ctx()))
        assertEquals("London", properEngine.capitalise("london", ctx()))
    }
    
    @Test
    fun `D-461 explicit user input still wins over the noun-only rule`() {
        assertEquals("Weg", properEngine.capitalise("Weg", ctx(explicit = true)))
    }
    
    @Test
    fun `D-461 a noun-only proper noun after a hyphen still capitalises`() {
        assertEquals("Ben", properEngine.capitalise("ben", ctx(afterHyphen = true)))
    }
    
    @Test
    fun `D-461 an ambiguous proper noun after a hyphen does not capitalise`() {
        assertEquals("weg", properEngine.capitalise("weg", ctx(afterHyphen = true)))
    }
    
    @Test
    fun `D-461 B-02 still lowercases an ordinary noun after a hyphen`() {
        // The noun-only rule must never leak into B-02 itself - widening the hyphen branch beyond the
        // proper-noun exception would capitalise the second half of any plain compound ("Haus-tür").
        assertEquals("haus", engine.capitalise("haus", ctx(afterHyphen = true)))
    }
    
    @Test
    fun `D-461 isNounOnly is false for an unknown word`() {
        assertEquals(false, CapitalisationEngine.isNounOnly(emptySet()))
    }
    
    @Test
    fun `D-461 isAmbiguousCasing now covers a proper noun with a second reading`() {
        val ambiguous = setOf(PartOfSpeech.NOUN, PartOfSpeech.VERB, PartOfSpeech.PROPER_NOUN)
        assertEquals(true, CapitalisationEngine.isAmbiguousCasing(ambiguous))
        assertEquals(true, CapitalisationEngine.isAmbiguousCasing(setOf(PartOfSpeech.NOUN, PartOfSpeech.OTHER)))
        assertEquals(false, CapitalisationEngine.isAmbiguousCasing(setOf(PartOfSpeech.NOUN, PartOfSpeech.PROPER_NOUN)))
        assertEquals(false, CapitalisationEngine.isAmbiguousCasing(setOf(PartOfSpeech.PROPER_NOUN)))
    }

    @Test
    fun `D-500 autoCapsEnabled false - noun-only words commit exactly as typed`() {
        assertEquals("haus", engine.capitalise("haus", ctx(), autoCapsEnabled = false))
        assertEquals("berlin", engine.capitalise("berlin", ctx(), autoCapsEnabled = false))
    }

    @Test
    fun `D-500 autoCapsEnabled false - the LLM rule-6 lift does not fire`() {
        assertEquals("Morgen", engine.capitalise("morgen", ctx(), llmForcesUpper = true))
        assertEquals("morgen", engine.capitalise("morgen", ctx(), llmForcesUpper = true, autoCapsEnabled = false))
    }

    @Test
    fun `D-500 autoCapsEnabled false - explicit user input and the editor mandate still win`() {
        // Rule 1 is untouched by the switch, and the WORDS mandate (§6 rule 2) is a protection, not a
        // linguistic force-capitalisation - a name field keeps capitalising under C-28's off state.
        assertEquals("Haus", engine.capitalise("Haus", ctx(explicit = true), autoCapsEnabled = false))
        assertEquals("Haus", engine.capitalise("haus", ctx(caps = CapsMode.WORDS), autoCapsEnabled = false))
    }

    @Test
    fun `D-500 autoCapsEnabled false - the D-457 acronym canonical restore is skipped`() {
        val store = InMemoryDictionaryStore().apply {
            learn("LLM", null, null, categoryHint = PartOfSpeech.NOUN)
        }
        val acronymEngine = CapitalisationEngine(store)
        assertEquals("LLM", acronymEngine.capitalise("llm", ctx(explicit = false)))
        assertEquals("llm", acronymEngine.capitalise("llm", ctx(explicit = false), autoCapsEnabled = false))
        assertEquals("LLM", acronymEngine.capitalise("Llm", ctx(explicit = true)))
        assertEquals("Llm", acronymEngine.capitalise("Llm", ctx(explicit = true), autoCapsEnabled = false))
    }
}
