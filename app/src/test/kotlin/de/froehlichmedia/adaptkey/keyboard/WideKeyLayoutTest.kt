// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

import de.froehlichmedia.adaptkey.touch.TypingPattern
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.Locale

/** D-716: where the keys of a wide keyboard lie, for every layout and kind of field. */
class WideKeyLayoutTest {
    
    private fun lettersPage(kind: LayoutKind, urlMode: Boolean, emailMode: Boolean, extraKeys: Boolean): List<List<Key>> {
        val proportions = KeyProportions.DEFAULT
        val locale = Locale.GERMANY
        return when (kind) {
            LayoutKind.GREEK -> GreekLayout.rows(proportions, false, urlMode, emailMode, locale, showEmojiKey = extraKeys)
            LayoutKind.SERBIAN_CYRILLIC -> SerbianLayout.rows(proportions, false, urlMode, emailMode, locale, showEmojiKey = extraKeys)
            LayoutKind.RUSSIAN_CYRILLIC -> JcukenLayout.rows(proportions, false, urlMode, emailMode, locale, ukrainian = false, showEmojiKey = extraKeys)
            LayoutKind.UKRAINIAN_CYRILLIC -> JcukenLayout.rows(proportions, false, urlMode, emailMode, locale, ukrainian = true, showEmojiKey = extraKeys)
            LayoutKind.LATIN_AZERTY -> AzertyLayout.rows(proportions, false, emptyMap(), urlMode, emailMode, locale, showApostropheKey = extraKeys, showEmojiKey = extraKeys)
            LayoutKind.LATIN_AZERBAIJANI -> AzerbaijaniLayout.rows(proportions, false, emptyMap(), urlMode, emailMode, locale, showEmojiKey = extraKeys)
            LayoutKind.LATIN_QWERTZ, LayoutKind.LATIN_QWERTY -> KeyboardLayout.rows(
                proportions, false, emptyMap(), kind == LayoutKind.LATIN_QWERTY, urlMode, emailMode, locale, showApostropheKey = extraKeys, showEmojiKey = extraKeys
            )
        }
    }
    
    private fun forEachPage(check: (label: String, kind: LayoutKind, rows: List<List<Key>>) -> Unit) {
        for (kind in LayoutKind.entries) for (mode in listOf("normal", "url", "email")) for (extraKeys in listOf(false, true)) {
            check("$kind $mode $extraKeys", kind, lettersPage(kind, mode == "url", mode == "email", extraKeys))
        }
    }
    
    private fun arrangements(width: Float) = SplitMode.entries.flatMap { mode -> TypingPattern.entries.map { KeyboardArrangement.of(width, it, mode) } }.distinct()
    
    @Test
    fun `every key is there once, with an id of its own`() {
        forEachPage { label, _, page ->
            for (form in listOf(KeyboardForm.NARROW, KeyboardForm.SPLIT)) {
                val keys = WideKeyLayout.rows(page, form).flatten()
                assertEquals(keys.size, keys.map { it.id }.toSet().size, label)
                assertEquals(page.flatten(), keys.filter { it.idSuffix.isEmpty() }, label)
                assertEquals(if (form == KeyboardForm.SPLIT) 2 else 1, keys.count { it.code == KeyCode.SPACE }, label)
                assertEquals("123456789.0,", keys.filter { it.isBlockKey }.joinToString("") { it.label }, label)
            }
        }
    }
    
    @Test
    fun `keys neither overlap nor leave their area`() {
        for (width in listOf(600f, 800f, 915f, 960f, 1280f)) for (arrangement in arrangements(width)) forEachPage { page, kind, rows ->
            for (row in WideKeyLayout.place(WideKeyLayout.rows(rows, arrangement.form), arrangement, kind)) {
                val label = "$width ${arrangement.form} $page ${row.map { it.key.label }}"
                val sorted = row.sortedBy { it.left }
                assertTrue(sorted.first().left >= 4.99f && sorted.last().let { it.left + it.width } <= width - 4.99f, label)
                for ((key, next) in sorted.zipWithNext()) {
                    assertTrue(next.left - key.left - key.width >= 4.99f, "$label at ${key.key.label}")
                }
                // The narrowest is the emoji key, on a phone it is no wider.
                assertTrue(row.all { it.width >= 22f }, "$label ${row.minOf { it.width }}")
                val dead = arrangement.block!!
                for (letter in row.filterNot { it.key.isBlockKey }) {
                    assertTrue(letter.left >= dead.right || letter.left + letter.width <= dead.left, "$label: ${letter.key.label} in the block")
                }
            }
        }
    }
    
    @Test
    fun `the halves together are the rows of the layout`() {
        val arrangement = KeyboardArrangement.of(800f, TypingPattern.TWO_THUMBS, SplitMode.ALWAYS)
        val expected = mapOf(
            LayoutKind.LATIN_QWERTZ to listOf("qwert/zuiop", "asdfg/hjkl", "yxcv/bnm"),
            LayoutKind.LATIN_QWERTY to listOf("qwert/yuiop", "asdfg/hjkl", "zxcv/bnm"),
            LayoutKind.LATIN_AZERTY to listOf("azert/yuiop", "qsdfg/hjklm", "wxcv/bn"),
            LayoutKind.LATIN_AZERBAIJANI to listOf("püşudb/myohxj", "gısarn/əlicğ", "çfvtk/eqzö"),
            LayoutKind.GREEK to listOf("ςερτυ/θιοπ", "ασδφγ/ηξκλ", "ζχψω/βνμ"),
            LayoutKind.SERBIAN_CYRILLIC to listOf("љњертз/уиопшђж", "асдфг/хјклчћ", "џцвб/нм"),
            LayoutKind.RUSSIAN_CYRILLIC to listOf("йцукен/гшщзхъ", "фывап/ролджэ", "ячсми/тьбю"),
            LayoutKind.UKRAINIAN_CYRILLIC to listOf("йцукен/гшщзхї", "фівап/ролджє", "ґячсм/итьбю")
        )
        assertEquals(LayoutKind.entries.toSet(), expected.keys)
        for ((kind, halves) in expected) {
            assertEquals(RowGeometry.rowsFor(kind, false), halves.map { it.replace("/", "") }, "$kind")
            val placed = WideKeyLayout.place(WideKeyLayout.rows(lettersPage(kind, false, false, false), KeyboardForm.SPLIT), arrangement, kind)
            val found = placed.take(3).map { row ->
                val letters = row.filter { it.key.char?.isLetter() == true }
                letters.filter { it.left < 400f }.joinToString("") { it.key.label } + "/" + letters.filter { it.left >= 400f }.joinToString("") { it.key.label }
            }
            assertEquals(halves, found, "$kind")
        }
    }
    
    @Test
    fun `control keys lie on their side and both halves start at the outer edge`() {
        val arrangement = KeyboardArrangement.of(1280f, TypingPattern.TWO_THUMBS, SplitMode.AUTOMATIC)
        val rows = WideKeyLayout.rows(lettersPage(LayoutKind.LATIN_QWERTZ, urlMode = false, emailMode = false, extraKeys = true), KeyboardForm.SPLIT)
        val placed = WideKeyLayout.place(rows, arrangement, LayoutKind.LATIN_QWERTZ)
        val left = placed.flatten().filter { it.left < arrangement.letters.right }.map { it.key.id }
        assertTrue(left.containsAll(listOf("SHIFT", "SYMBOL", "EMOJI", "c:,", "SPACE")))
        assertTrue(left.none { it in listOf("DELETE", "c:'", "c:.", "ENTER", "SPACE@right") })
        for (row in placed) {
            val letters = row.filterNot { it.key.isBlockKey }
            assertEquals(5f, letters.minOf { it.left }, 0.01f)
            assertEquals(1275f, letters.maxOf { it.left + it.width }, 0.01f)
        }
    }
    
    @Test
    fun `the digits of the block stand in straight columns and keep the long press of the number row`() {
        val arrangement = KeyboardArrangement.of(800f, TypingPattern.TWO_THUMBS, SplitMode.AUTOMATIC)
        val rows = WideKeyLayout.rows(lettersPage(LayoutKind.LATIN_QWERTZ, urlMode = false, emailMode = false, extraKeys = false), KeyboardForm.SPLIT)
        val block = WideKeyLayout.place(rows, arrangement, LayoutKind.LATIN_QWERTZ).map { row -> row.filter { it.key.isBlockKey } }
        assertEquals(1, block.map { row -> row.map { it.left } }.distinct().size)
        val five = block[1][1].key
        assertEquals(KeyboardLayout.numberKey('5').alternatives, five.alternatives)
        assertEquals("%", five.hint)
    }
}
