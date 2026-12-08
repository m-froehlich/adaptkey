// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** BM25F ranking, tokenizer and fuzzy matching of the settings search. */
class SettingsSearchEngineTest {

    private fun doc(
        id: String,
        title: String,
        summary: String = "",
        keywords: String = "",
        entries: String = "",
        breadcrumb: String = ""
    ) = SearchDocument(
        id,
        mapOf(
            SearchField.TITLE to title,
            SearchField.SUMMARY to summary,
            SearchField.KEYWORDS to keywords,
            SearchField.ENTRIES to entries,
            SearchField.BREADCRUMB to breadcrumb
        )
    )

    private val docs = listOf(
        doc("sound", "Key sound", "Plays a short click on every key press, unlike the vibration.", "sound, audio, click", breadcrumb = "Key-press feedback"),
        doc("vibration", "Vibration", "A short buzz on every key press (default: off).", "haptic, buzz, vibrate", breadcrumb = "Key-press feedback"),
        doc("caps_vibration", "Caps Lock confirmation", "A short vibration confirms Caps Lock.", "caps lock, shift", breadcrumb = "Key-press feedback"),
        doc("apostrophe", "Apostrophe key", "Show the apostrophe key on non-English keyboards as well.", "quote, ', punctuation", breadcrumb = "Layout"),
        doc("space_width", "Space bar width", "Narrower reduces accidental spaces.", "spacebar, size", breadcrumb = "Layout"),
        doc("space_below", "Space below number row", "Extra gap under the digits.", "gap, spacing", breadcrumb = "Layout"),
        doc("comma_width", "Comma width", "", "comma, size", breadcrumb = "Layout"),
        doc("volume", "Lautstärke", "Wie laut der Tastenton ist.", breadcrumb = "Rückmeldung"),
        doc("size", "Tastengröße", "Größe der Tasten.", breadcrumb = "Layout"),
        doc("highlight", "Highlight colour", "Colour of the suggestion.", "color, theme", entries = "Green, Blue, Orange", breadcrumb = "Correction & Suggestions"),
        doc("autocorrect", "Autocorrect", "How eagerly corrections apply.", "spelling, typo", entries = "Off, Cautious, Medium, Aggressive", breadcrumb = "Correction & Suggestions")
    )

    private val engine = SettingsSearchEngine(docs)

    private fun ids(query: String) = engine.search(query).map { it.id }

    @Test
    fun `an exact title match beats a summary-only match`() {
        val ranked = ids("vibration")
        assertEquals("vibration", ranked.first())
        assertTrue(ranked.indexOf("vibration") < ranked.indexOf("caps_vibration"))
        assertTrue(ranked.indexOf("vibration") < ranked.indexOf("sound"))
    }

    @Test
    fun `keyword synonyms find their setting`() {
        assertEquals("vibration", ids("haptic").first())
        assertEquals("vibration", ids("buzz").first())
        assertEquals("highlight", ids("theme").first())
    }

    @Test
    fun `the token being typed matches term prefixes`() {
        assertEquals("vibration", ids("vibr").first())
        assertEquals("apostrophe", ids("apos").first())
        assertEquals("autocorrect", ids("autoc").first())
    }

    @Test
    fun `a completed token is not prefix matched`() {
        assertTrue(ids("vibr ").isEmpty())
        // Only the last token may be a prefix.
        assertFalse("vibration" in ids("vibr sound"))
    }

    @Test
    fun `prefix matches rank below exact matches`() {
        val exact = engine.search("vibration ").first { it.id == "vibration" }.score
        val prefix = engine.search("vibratio").first { it.id == "vibration" }.score
        assertEquals(exact * SettingsSearchEngine.PREFIX_FACTOR, prefix, 1e-9)
    }

    @Test
    fun `diacritics and sharp s are folded`() {
        assertEquals("volume", ids("lautstarke").first())
        assertEquals("volume", ids("Lautstärke").first())
        assertEquals("size", ids("grosse").first())
        assertEquals("size", ids("tastengrösse").first())
    }

    @Test
    fun `a single typo in a long token is tolerated with a penalty`() {
        assertEquals("apostrophe", ids("apostrohpe").first()) // transposition
        assertEquals("apostrophe", ids("apostrophy ").first()) // substitution
        assertEquals("autocorrect", ids("autocorect ").first()) // deletion
        val exact = engine.search("apostrophe ").first().score
        val typo = engine.search("apostrohpe ").first().score
        assertTrue(typo < exact)
    }

    @Test
    fun `short tokens get no typo tolerance and two edits are too many`() {
        assertTrue(ids("kye ").isEmpty())
        assertTrue(ids("aopstrohpe ").isEmpty())
    }

    @Test
    fun `a correctly spelled word or a short term gets no typo matches`() {
        val near = SettingsSearchEngine(
            listOf(doc("them", "Show them"), doc("mode", "Mode"), doc("found", "Found"), doc("sound", "Sound"))
        )
        assertTrue(near.search("theme ").isEmpty())
        assertTrue(near.search("model ").isEmpty())
        assertEquals(listOf("sound"), near.search("sound ").map { it.id })
    }

    @Test
    fun `a title hit beats a keyword plus summary hit`() {
        val pair = SettingsSearchEngine(
            listOf(
                doc("max", "Maximum suggestions", "The number of suggestions shown.", "count, number"),
                doc("row", "Number row", "Digits above the letters.", "digits")
            )
        )
        assertEquals("row", pair.search("number").first().id)
    }

    @Test
    fun `separators are no tokens but lone symbols in brackets are`() {
        val symbols = SettingsSearchEngine(
            listOf(doc("combined", "Combined key", "Punctuation on one key (!?#)", breadcrumb = "Layout › Keys"), doc("export", "Export / import"))
        )
        assertTrue(symbols.search("-").isEmpty())
        assertTrue(symbols.search("/").isEmpty())
        assertTrue(symbols.search("›").isEmpty())
        assertEquals(listOf("combined"), symbols.search("#").map { it.id })
        assertEquals(listOf("combined"), symbols.search("?").map { it.id })
    }

    @Test
    fun `documents matching more query tokens rank higher`() {
        val ranked = engine.search("space width")
        assertEquals("space_width", ranked.first().id)
        assertEquals(2, ranked.first().matchedTokens)
        assertTrue(ranked.map { it.id }.containsAll(listOf("space_below", "comma_width")))
    }

    @Test
    fun `list entries are searchable`() {
        assertEquals("autocorrect", ids("aggressive").first())
        assertEquals("highlight", ids("orange").first())
    }

    @Test
    fun `a symbol typed on its own finds its keyword`() {
        assertEquals(listOf("apostrophe"), ids("'"))
    }

    @Test
    fun `ties keep the document order`() {
        val twins = SettingsSearchEngine(listOf(doc("b", "Same title"), doc("a", "Same title"), doc("c", "Same title")))
        assertEquals(listOf("b", "a", "c"), twins.search("title").map { it.id })
    }

    @Test
    fun `blank queries and unknown words find nothing`() {
        assertTrue(ids("").isEmpty())
        assertTrue(ids("   ").isEmpty())
        assertTrue(ids("xylophone ").isEmpty())
    }

    @Test
    fun `the tokenizer lowercases, folds and splits but keeps short tokens and lone symbols`() {
        assertEquals(listOf("e", "g", "a", "b", "123"), SettingsSearchEngine.tokenize("e.g. A-B 123"))
        assertEquals(listOf("strasse", "uber"), SettingsSearchEngine.tokenize("Straße, Über!"))
        assertEquals(listOf("quote", "'", "punctuation"), SettingsSearchEngine.tokenize("quote, ', punctuation"))
        assertEquals(listOf("!", "?", "#", "\uD83D\uDE0A"), SettingsSearchEngine.tokenize("(!?#) (\uD83D\uDE0A)"))
        assertEquals(listOf("a", "b", "c"), SettingsSearchEngine.tokenize("A › B - / & … C"))
    }

    @Test
    fun `one edit means one insertion, deletion, substitution or adjacent swap`() {
        assertTrue(SettingsSearchEngine.withinOneEdit("apostrophe", "apostrohpe"))
        assertTrue(SettingsSearchEngine.withinOneEdit("apostrophe", "apostrophy"))
        assertTrue(SettingsSearchEngine.withinOneEdit("apostrophe", "apostophe"))
        assertTrue(SettingsSearchEngine.withinOneEdit("apostophe", "apostrophe"))
        assertFalse(SettingsSearchEngine.withinOneEdit("apostrophe", "aopstrohpe"))
        assertFalse(SettingsSearchEngine.withinOneEdit("apostrophe", "apostrophes1"))
    }
}
