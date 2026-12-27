# -*- coding: utf-8 -*-
# D-669: append the incognito read-gate tests to DictionarySuggestionProviderTest, before the class's final brace.
import io

PATH = r"D:\workspace-ai\adapt-key\app\src\test\kotlin\de\froehlichmedia\adaptkey\dictionary\DictionarySuggestionProviderTest.kt"

BLOCK = u"""
    // ------------------------------------------------------------------
    // D-669: the incognito read gate (bundledOnly) - the bar's answer comes from the bundled
    // dictionary and the bundled bigram tables alone: learned-only candidates are dropped, the
    // learned frequency/bigram/trigram boosts are skipped, and surfaces resolve to the bundled
    // spelling. Local store: the shared store above carries other rounds' fixtures, and these
    // tests need to control exactly which rows are bundled versus learned.
    // ------------------------------------------------------------------

    @Test
    fun `D-669 a learned-only word is never suggested under bundledOnly, but is without it`() {
        val localStore = InMemoryDictionaryStore()
        val localProvider = DictionarySuggestionProvider(localStore, diacriticFolding = Umlaut)
        localStore.putWord(WordEntry("Schaf", 10L))
        // A self-taught word (the D-37 shape): learned rows only, no bundled entry anywhere.
        repeat(3) { localStore.learn("Schatz", null) }

        assertTrue(localProvider.suggestionsFor("scha", null).map { it.word }.contains("Schatz"))
        assertFalse(localProvider.suggestionsFor("scha", null, bundledOnly = true).map { it.word }.contains("Schatz"))
        // The bundled word passes the same gate untouched.
        assertTrue(localProvider.suggestionsFor("scha", null, bundledOnly = true).map { it.word }.contains("Schaf"))
    }

    @Test
    fun `D-669 the learned bigram boost is skipped - a well-established personal pairing cannot flip the bundled ranking`() {
        val localStore = InMemoryDictionaryStore()
        val localProvider = DictionarySuggestionProvider(localStore, diacriticFolding = Umlaut)
        localStore.putWord(WordEntry("Hund", 10L))
        localStore.putWord(WordEntry("Haus", 10L))
        // The D-365 shape rebuilt locally: the learned bigram ("mein" -> "Hund", 50 uses =
        // well-established) outranks the bundled bigram ("mein" -> "Haus", 100) in the ordinary mode...
        localStore.putBigram("mein", "Haus", 100L)
        repeat(50) { localStore.learnContext("Hund", "mein") }
        assertEquals("Hund", localProvider.suggestionsFor("h", "mein").first().word)
        // ...and never under the incognito read gate: the bundled share alone ranks, so the corpus's
        // own 100-use pairing wins again.
        assertEquals("Haus", localProvider.suggestionsFor("h", "mein", bundledOnly = true).first().word)
    }

    @Test
    fun `D-669 next-word predictions answer from the bundled bigram tables only`() {
        val localStore = InMemoryDictionaryStore()
        val localProvider = DictionarySuggestionProvider(localStore, diacriticFolding = Umlaut)
        // A bundled-surface continuation ("der " -> "Hund") and a personal-only one
        // ("Marvin " -> the learned surname) for the same blank-slate moment.
        localStore.putWord(WordEntry("Hund", 50L))
        localStore.putBigram("der", "Hund", 3L)
        repeat(5) { localStore.learn("Fröhlich", "Marvin") }

        val ordinary = localProvider.nextWordSuggestions("Marvin", null).map { it.word }
        assertTrue(ordinary.contains("Fröhlich"), "the learned-only continuation must be offered in the ordinary mode")
        assertTrue(localProvider.nextWordSuggestions("Marvin", null, bundledOnly = true).isEmpty())
        assertTrue(localProvider.nextWordSuggestions("der", null, bundledOnly = true).map { it.word }.contains("Hund"))
    }

    @Test
    fun `D-669 autocorrect never targets a learned-only word under bundledOnly`() {
        val localStore = InMemoryDictionaryStore()
        val localProvider = DictionarySuggestionProvider(localStore, diacriticFolding = Umlaut)
        // The suite's own "kleiben" -> "kleinen" pair, with the correction target learned rather than
        // bundled: a real frequency via 250 reinforcements, so the ordinary mode's confidence bar passes.
        repeat(250) { localStore.learn("kleinen", null) }
        assertEquals("kleinen", localProvider.autocorrectFor("kleiben", null))
        assertNull(localProvider.autocorrectFor("kleiben", null, bundledOnly = true))
    }

    @Test
    fun `D-669 a personal casing override never surfaces in the next-word window`() {
        val localStore = InMemoryDictionaryStore()
        val localProvider = DictionarySuggestionProvider(localStore, diacriticFolding = Umlaut)
        // The D-264 all-caps override shape ("etf" taught as "ETF"): the ordinary window resolves the
        // learned surface; the incognito window falls back to the raw form (no bundled entry to own it).
        localStore.putBigram("die", "etf", 2L)
        localStore.learn("ETF", "die")

        assertEquals("ETF", localProvider.nextWordSuggestions("die", null).single().word)
        assertEquals("etf", localProvider.nextWordSuggestions("die", null, bundledOnly = true).single().word)
        assertEquals("etf", localProvider.resolveSurfaceForNextWord("die", "etf", bundledOnly = true))
    }
}
"""

with io.open(PATH, "r", encoding="utf-8") as f:
    content = f.read()

if "D-669 a learned-only word is never suggested" in content:
    print("ALREADY PRESENT")
else:
    idx = content.rstrip().rfind("\n}")
    if idx < 0:
        raise SystemExit("no closing brace found")
    # content.rstrip() ends right before the class's final "}" (preceded by a newline).
    # The last "}" IS the class closer; insert the block (with its own final "}") in its place.
    stripped = content.rstrip()
    assert stripped.endswith("}"), "unexpected tail"
    body = stripped[: stripped.rfind("\n}") + 1]  # keep everything up to and incl. the last newline before "}"
    new_content = body + BLOCK
    with io.open(PATH, "w", encoding="utf-8", newline="") as f:
        f.write(new_content)
    print("OK - appended 5 tests")
