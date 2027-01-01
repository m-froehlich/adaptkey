// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

import de.froehlichmedia.adaptkey.settings.LetterHints
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.Locale

/**
 * Unit tests for the QWERTZ key map (L-01) including the number row (L-06), long-press hints
 * (L-05), proportion wiring (L-02 / L-04) and the offset-model key ids.
 */
class KeyboardLayoutTest {
    
    private fun List<Key>.byChar(c: Char): Key {
        return first { it.char == c }
    }
    
    @Test
    fun `default layout has five rows`() {
        assertEquals(5, KeyboardLayout.rows().size)
    }
    
    @Test
    fun `hiding the number row drops the top row`() {
        val rows = KeyboardLayout.rows(showNumberRow = false)
        assertEquals(4, rows.size)
        assertEquals('q', rows.first().first().char)
    }
    
    @Test
    fun `D-511 the number row carries the reform's right corners - the US row as release defaults`() {
        val numberRow = KeyboardLayout.rows()
        
        assertEquals(10, numberRow.first().size)
        assertEquals('1', numberRow.first().first().char)
        assertEquals('0', numberRow.first().last().char)
        assertEquals(
            listOf("!", "@", "#", "$", "%", "^", "&", "*", "(", ")"),
            numberRow.first().map { it.hint }
        )
        // §2.4: each right corner is also its digit's release default (1/4/5 unchanged from the old row).
        assertEquals(numberRow.first().map { it.hint }, numberRow.first().map { it.defaultCornerHint })
    }
    
    @Test
    fun `D-511 the number row's left corners are the German survivors and the math singles`() {
        val numberRow = KeyboardLayout.rows().first()
        
        assertEquals(
            listOf("~", "\"", "§", "+", "-", "/", "="),
            numberRow.mapNotNull { it.leftHint }
        )
        // 4/8/9 are right-corner-only (their releases keep the pre-reform behaviour, §3b).
        assertEquals(listOf('4', '8', '9'), numberRow.filter { it.leftHint == null }.map { it.char })
    }
    
    @Test
    fun `D-511 every dual-corner digit key carries the contract-conforming straddle popup`() {
        val numberRow = KeyboardLayout.rows().first()
        
        numberRow.filter { it.leftHint != null }.forEach { key ->
            assertEquals(key.leftHint, key.alternatives.first())
            assertEquals(key.hint, key.alternatives.last())
            assertTrue(HorizontalLongPressPopup.isDualCornerStraddle(key, key.alternatives))
        }
    }
    
    @Test
    fun `D-511 the 1 key offers tilde and superscript around its exclamation release default`() {
        val numberRow = KeyboardLayout.rows().first()
        
        assertEquals(listOf("~", "¹", "!"), numberRow.byChar('1').alternatives)
        assertTrue(KeyboardLayout.hasLongPressAction(numberRow.byChar('1')))
    }
    
    @Test
    fun `D-511 the 3 key offers section sign and superscript around its hash release default`() {
        val numberRow = KeyboardLayout.rows().first()
        
        assertEquals(listOf("§", "³", "#"), numberRow.byChar('3').alternatives)
    }
    
    @Test
    fun `D-382 D-417 D-511 the 2 key keeps apostrophe ahead of the superscript, subscript last`() {
        val numberRow = KeyboardLayout.rows().first()
        
        assertEquals(listOf("\"", "'", "²", "₂", "@"), numberRow.byChar('2').alternatives)
        assertTrue(KeyboardLayout.hasLongPressAction(numberRow.byChar('2')))
    }
    
    @Test
    fun `D-498 D-511 the 7 key offers slash, middle division sign, backslash and superscript around its ampersand default`() {
        val numberRow = KeyboardLayout.rows().first()
        
        assertEquals(listOf("/", "÷", "\\", "⁷", "&"), numberRow.byChar('7').alternatives)
        // D-605: the v key now carries the slash as its own right corner (redundant to the comma popup
        // and this 7-left cell) - still the direct-commit single-hint contract, no popup.
        val thirdRow = KeyboardLayout.rows()[3]
        assertEquals("/", thirdRow.byChar('v').hint)
        assertTrue(thirdRow.byChar('v').alternatives.isEmpty())
    }
    
    @Test
    fun `D-105 D-511 the 0 key offers equals and superscript around its closing-paren release default`() {
        val numberRow = KeyboardLayout.rows().first()
        
        assertEquals(listOf("=", "⁰", "]", "}", ">", ")"), numberRow.byChar('0').alternatives)
    }
    
    @Test
    fun `D-511 right-only digits keep the pre-reform popup shape with the right corner pre-selected`() {
        val numberRow = KeyboardLayout.rows().first()
        
        assertEquals(listOf("$", "⁴"), numberRow.byChar('4').alternatives)
        assertEquals(listOf("*", "⁸"), numberRow.byChar('8').alternatives)
        assertEquals(listOf("<", "{", "[", "(", "⁹"), numberRow.byChar('9').alternatives)
    }
    
    @Test
    fun `D-497 a pack hints value with comma-separated variants builds a popup, hint first`() {
        val packHints = KeyboardLayout.DEFAULT_LETTER_HINTS + mapOf('e' to "ę,ė", 'u' to "ų,ū")
        val rows = KeyboardLayout.rows(letterHints = packHints)
        
        // the e key (top row): first variant = corner hint = first popup cell; the base letter itself is
        // deliberately NOT among the variants - a plain tap types it, the popup exists for the variants
        val eKey = rows[1].byChar('e')
        assertEquals("ę", eKey.hint)
        assertEquals(listOf("ę", "ė"), eKey.alternatives)
        // the u key (also top row under QWERTZ)
        val uKey = rows[1].byChar('u')
        assertEquals("ų", uKey.hint)
        assertEquals(listOf("ų", "ū"), uKey.alternatives)
        assertTrue(KeyboardLayout.hasLongPressAction(eKey))
        // single-variant values keep the pre-D-497 direct-commit hint behaviour untouched
        val qKey = rows[1].byChar('q')
        assertEquals("@", qKey.hint)
        assertTrue(qKey.alternatives.isEmpty())
    }
    
    @Test
    fun `letters carry the reformed right corners`() {
        val rows = KeyboardLayout.rows()
        
        assertEquals("@", rows[1].byChar('q').hint)
        assertEquals("€", rows[1].byChar('e').hint)
        // D-512 §3: d's release default moved from ° to $ (D-523 reverted the brief D-520 currency-slot
        // attempt - the letters page is back to the reform's exact data).
        assertEquals("$", rows[2].byChar('d').hint)
        assertEquals("#", rows[2].byChar('h').hint)
        // D-521: the ampersand redundant to the number row's 7-right-corner.
        assertEquals("&", rows[2].byChar('k').hint)
        // D-512 §2.6: ñ is n's universal right corner.
        assertEquals("ñ", rows[3].byChar('n').hint)
        // D-90: math-symbol hint on p.
        assertEquals("π", rows[1].byChar('p').hint)
        // D-96/§2.10: × stays on x (÷ moved to the digit row's 7-middle).
        assertEquals("×", rows[3].byChar('x').hint)
        // D-605: * is f's release default (the ƒ moved to f's left corner), minus on g and slash on v
        // ride as the comma popup's redundancies.
        assertEquals("*", rows[2].byChar('f').hint)
        assertEquals("-", rows[2].byChar('g').hint)
        assertEquals("/", rows[3].byChar('v').hint)
    }
    
    @Test
    fun `D-512 D-605 the letters page carries the reform's left corners`() {
        val rows = KeyboardLayout.rows()
        
        assertEquals("°", rows[2].byChar('d').leftHint)
        assertEquals("(", rows[3].byChar('n').leftHint)
        assertEquals(")", rows[3].byChar('m').leftHint)
        // D-605: the ƒ lives on f's left corner now, beside its * release default - the corner pair
        // itself is the straddle popup, the right-corner cell pre-selected.
        assertEquals("ƒ", rows[2].byChar('f').leftHint)
        assertEquals(listOf("ƒ", "*"), rows[2].byChar('f').alternatives)
        assertEquals("*", rows[2].byChar('f').defaultCornerHint)
        assertTrue(HorizontalLongPressPopup.isDualCornerStraddle(rows[2].byChar('f'), rows[2].byChar('f').alternatives))
        // The star left s's corner with the same round: s is right-corner-only again (the direct-commit
        // single-hint contract - a long-press commits the ß straight, no popup).
        assertNull(rows[2].byChar('s').leftHint)
        assertTrue(rows[2].byChar('s').alternatives.isEmpty())
        assertEquals("ß", rows[2].byChar('s').defaultCornerHint)
        // D-605: the + left corner moved onto the c key (the retired first-third-row-key slot).
        assertEquals("+", rows[3].byChar('c').leftHint)
        // c is left-corner-only for the base map (no pack letter): the lone left corner is the release
        // default (no explicit popup data - the single-cell preview is the default-corner fallback, D-54).
        assertNull(rows[3].byChar('c').hint)
        assertTrue(rows[3].byChar('c').alternatives.isEmpty())
        assertEquals("+", rows[3].byChar('c').defaultCornerHint)
        assertEquals("+", KeyboardLayout.longPressSymbol(rows[3].byChar('c')))
        assertTrue(KeyboardLayout.hasLongPressAction(rows[3].byChar('c')))
        // The dual-corner keys carry their corners as the straddle popup data (D-523: the d key is back
        // to the reform's exact °|$ - its currency attempt moved to the special-characters page).
        assertEquals(listOf("°", "$"), rows[2].byChar('d').alternatives)
        assertEquals(listOf("(", "[", "{", "<", "ñ"), rows[3].byChar('n').alternatives)
        // m is left-corner-only: the left corner is the release default, the brackets of D-727 and D-728 follow it.
        assertNull(rows[3].byChar('m').hint)
        assertEquals(listOf(")", "]", "}", ">"), rows[3].byChar('m').alternatives)
        assertEquals(")", rows[3].byChar('m').defaultCornerHint)
        assertTrue(KeyboardLayout.hasLongPressAction(rows[3].byChar('m')))
        // D-605: the former + slot keys are plain corner-less letters again (y under QWERTZ, z under
        // QWERTY - no long-press at all for the base map, like the freed b).
        assertNull(rows[3].byChar('y').hint)
        assertNull(rows[3].byChar('y').leftHint)
        assertTrue(rows[3].byChar('y').alternatives.isEmpty())
        assertFalse(KeyboardLayout.hasLongPressAction(rows[3].byChar('y')))
        assertNull(KeyboardLayout.rows(qwerty = true)[3].byChar('z').leftHint)
        assertFalse(KeyboardLayout.hasLongPressAction(KeyboardLayout.rows(qwerty = true)[3].byChar('z')))
    }
    
    @Test
    fun `D-605 a language letter owning c keeps its right corner beside the plus left corner`() {
        // tr owns c (ç) - the + adds the LEFT corner, the language letter stays the release default,
        // and the corners form the ordinary straddle popup (the D-522 caret-slot rule, per-letter now).
        val cKey = KeyboardLayout.rows(
            letterHints = LetterHints.unionMerge(KeyboardLayout.DEFAULT_LETTER_HINTS, LetterHints.parseDelta("c=ç"))
        )[3].byChar('c')
        
        assertEquals("ç", cKey.hint)
        assertEquals("+", cKey.leftHint)
        assertEquals(listOf("+", "ç"), cKey.alternatives)
        assertEquals("ç", cKey.defaultCornerHint)
        assertTrue(HorizontalLongPressPopup.isDualCornerStraddle(cKey, cKey.alternatives))
        // The same straddle shape for a pack owning the f key's data slot - the delta's own letter as
        // the release default is the D-301 invariant; the code-side ƒ left corner never displaces it.
        val fKey = KeyboardLayout.rows(letterHints = mapOf('f' to "*"))[2].byChar('f')
        assertEquals("*", fKey.hint)
        assertEquals("ƒ", fKey.leftHint)
        assertEquals(listOf("ƒ", "*"), fKey.alternatives)
    }
    
    @Test
    fun `D-513 follow-up a stale pre-reform pack value never duplicates a corner cell`() {
        // An old installed German pack still carries d=° (n=+, m=-, c=÷, ...); merged with the new base
        // that reads "°,$" - and the merged hint (the delta's first variant) EQUALS the code-side left
        // corner. The assembly must collapse the duplicate, never draw the same glyph twice in one row.
        val dKey = KeyboardLayout.rows(letterHints = mapOf('d' to "°,$"))[2].byChar('d')
        assertEquals("°", dKey.hint)
        assertEquals("°", dKey.leftHint)
        assertEquals(listOf("°", "$"), dKey.alternatives)
        // The same collapse for the freed keys: a stale m=- under the reformed ( corner pair.
        val mKey = KeyboardLayout.rows(letterHints = mapOf('m' to "-"))[3].byChar('m')
        assertEquals("-", mKey.hint)
        assertEquals(listOf(")", "]", "}", ">", "-"), mKey.alternatives)
    }
    
    @Test
    fun `D-605 b stays freed entirely - no corners, no popups, no long-press`() {
        val rows = KeyboardLayout.rows()
        
        listOf('b').forEach { c ->
            val key = rows[3].byChar(c)
            assertNull(key.hint, "$c")
            assertNull(key.leftHint, "$c")
            assertTrue(key.alternatives.isEmpty(), "$c")
            assertFalse(KeyboardLayout.hasLongPressAction(key), "$c")
        }
    }
    
    @Test
    fun `D-524 the dedicated apostrophe key sits right of l with the double quote as its single corner`() {
        val middleRow = KeyboardLayout.rows()[2]
        val apostropheKey = middleRow.last()
        
        // Right of l: the row's letters read asdfghjkl followed by the new key.
        assertEquals("asdfghjkl'", middleRow.filter { it.code == KeyCode.CHAR }.joinToString("") { it.char.toString() })
        assertEquals('\'', apostropheKey.char)
        // D-524: the apostrophe was both the key's own char and its right corner (a long-press straight
        // release re-committed what a plain tap already types: pointless). `"` is the release default
        // now, so a long-press commits the double quote DIRECTLY - the single-hint contract, no popup.
        assertNull(apostropheKey.leftHint)
        assertEquals("\"", apostropheKey.hint)
        assertEquals("\"", apostropheKey.defaultCornerHint)
        assertTrue(apostropheKey.alternatives.isEmpty())
        assertEquals("\"", KeyboardLayout.longPressSymbol(apostropheKey))
        assertTrue(KeyboardLayout.hasLongPressAction(apostropheKey))
        assertFalse(HorizontalLongPressPopup.isDualCornerStraddle(apostropheKey, apostropheKey.alternatives))
    }
    
    @Test
    fun `D-515 the apostrophe key is gated by showApostropheKey on the non-English geometries`() {
        // Off (the app's default for non-English layouts): the middle row keeps its canonical length.
        val without = KeyboardLayout.rows(showApostropheKey = false)[2]
        assertEquals("asdfghjkl", without.filter { it.code == KeyCode.CHAR }.joinToString("") { it.char.toString() })
        assertFalse(without.any { it.char == '\'' })
        // On: the reform's shape is back.
        assertEquals(
            KeyboardLayout.rows()[2],
            KeyboardLayout.rows(showApostropheKey = true)[2]
        )
    }
    
    @Test
    fun `D-99 the pi key offers a Greek-letter popup alongside pi itself, in its natural order`() {
        val pKey = KeyboardLayout.rows()[1].byChar('p')
        
        // D-282: p sits at the row's right edge, but the reversal that used to live here (§34) now happens
        // dynamically in AdaptKeyboardView.openPopup() instead - PI_ALTERNATIVES stays in its own natural
        // order (pi first) at the data level.
        assertEquals(KeyboardLayout.PI_ALTERNATIVES, pKey.alternatives)
    }
    
    @Test
    fun `D-99 a reassigned p key loses the Greek-letter popup`() {
        val pKey = KeyboardLayout.rows(letterHints = mapOf('p' to "!"))[1].byChar('p')
        
        assertEquals("!", pKey.hint)
        assertTrue(pKey.alternatives.isEmpty())
    }
    
    @Test
    fun `the o key offers an average-symbol popup alongside its umlaut`() {
        val oKey = KeyboardLayout.rows()[1].byChar('o')
        
        assertEquals(listOf("ö", "Ø"), oKey.alternatives)
    }
    
    @Test
    fun `a reassigned o key loses the average-symbol popup`() {
        val oKey = KeyboardLayout.rows(letterHints = mapOf('o' to "!"))[1].byChar('o')
        
        assertEquals("!", oKey.hint)
        assertTrue(oKey.alternatives.isEmpty())
    }
    
    @Test
    fun `D-336 the a key offers the Nordic ligatures alongside its umlaut`() {
        val aKey = KeyboardLayout.rows()[2].byChar('a')
        
        assertEquals("ä", aKey.hint)
        assertEquals(listOf("ä", "æ", "å", "à"), aKey.alternatives)
    }
    
    @Test
    fun `D-336 the e key offers the French diacritics alongside the euro sign`() {
        val eKey = KeyboardLayout.rows()[1].byChar('e')
        
        assertEquals("€", eKey.hint)
        assertEquals(listOf("€", "é", "è", "ê", "ë"), eKey.alternatives)
    }
    
    @Test
    fun `D-336 D-512 the n key offers the universal tilde-n as its right corner, paren as its left one`() {
        val nKey = KeyboardLayout.rows()[3].byChar('n')
        
        assertEquals("ñ", nKey.hint)
        assertEquals("(", nKey.leftHint)
        assertEquals(listOf("(", "[", "{", "<", "ñ"), nKey.alternatives)
    }
    
    @Test
    fun `D-336 a reassigned a key loses the Nordic popup`() {
        val aKey = KeyboardLayout.rows(letterHints = mapOf('a' to "!"))[2].byChar('a')
        
        assertEquals("!", aKey.hint)
        assertTrue(aKey.alternatives.isEmpty())
    }
    
    @Test
    fun `D-336 a reassigned e key loses the French-diacritic popup`() {
        val eKey = KeyboardLayout.rows(letterHints = mapOf('e' to "!"))[1].byChar('e')
        
        assertEquals("!", eKey.hint)
        assertTrue(eKey.alternatives.isEmpty())
    }
    
    @Test
    fun `D-336 D-512 a reassigned dual-corner key keeps its left corner and gains the pack's own right one`() {
        val nKey = KeyboardLayout.rows(letterHints = mapOf('n' to "!"))[3].byChar('n')
        
        // The pack reassignment arms the right corner (the release default); the reform's left corner is
        // fixed per-key data, so the corners themselves remain the popup.
        assertEquals("!", nKey.hint)
        assertEquals("(", nKey.leftHint)
        assertEquals(listOf("(", "[", "{", "<", "!"), nKey.alternatives)
    }
    
    @Test
    fun `longPressSymbol returns the secondary for character keys and null otherwise`() {
        val rows = KeyboardLayout.rows()
        
        assertEquals("@", KeyboardLayout.longPressSymbol(rows[1].byChar('q')))
        // D-511: the release default is the right corner - 7's is now the ampersand (the slash is its left
        // corner, reachable by slide-left).
        assertEquals("&", KeyboardLayout.longPressSymbol(rows.first().byChar('7')))
        // D-605: g's minus and v's slash are direct-commit right corners; a left-corner-only key (m's
        // paren) falls back to the left corner.
        assertEquals("-", KeyboardLayout.longPressSymbol(rows[2].byChar('g')))
        assertEquals("/", KeyboardLayout.longPressSymbol(rows[3].byChar('v')))
        assertEquals(")", KeyboardLayout.longPressSymbol(rows[3].byChar('m')))
        assertNull(KeyboardLayout.longPressSymbol(rows[3].first()))
    }
    
    @Test
    fun `hasLongPressAction is true for hinted letters, number-row digits and the combined key`() {
        val rows = KeyboardLayout.rows()
        
        assertTrue(KeyboardLayout.hasLongPressAction(rows[1].byChar('q')))
        assertTrue(KeyboardLayout.hasLongPressAction(rows.first().byChar('7')))
        assertTrue(KeyboardLayout.hasLongPressAction(rows.last().first()))
        // D-605: g (minus) and v (slash) gained real long-presses; the former + slot key y lost its
        // lone left corner and is corner-less again.
        assertTrue(KeyboardLayout.hasLongPressAction(rows[2].byChar('g')))
        assertTrue(KeyboardLayout.hasLongPressAction(rows[3].byChar('v')))
        assertFalse(KeyboardLayout.hasLongPressAction(rows[3].byChar('y')))
        assertFalse(KeyboardLayout.hasLongPressAction(rows.last()[2]))
    }
    
    @Test
    fun `paragraph 31 hasLongPressAction is true for the calculator minus key despite no hint or alternatives`() {
        val minusKey = SymbolLayout.rows(1)[2].byChar(SymbolLayout.MINUS_SIGN)
        
        assertTrue(minusKey.hint == null && minusKey.alternatives.isEmpty())
        assertTrue(KeyboardLayout.hasLongPressAction(minusKey))
    }
    
    @Test
    fun `paragraph 53 hasLongPressAction is true for both the multi-alternative and single-hint TEXT keys`() {
        val row = SymbolLayout.rows(1)[0]
        val sinKey = row.first { it.code == KeyCode.TEXT && it.label == "sin" }
        val degKey = row.first { it.code == KeyCode.TEXT && it.label == "deg" }
        
        assertTrue(KeyboardLayout.hasLongPressAction(sinKey))
        assertTrue(KeyboardLayout.hasLongPressAction(degKey))
    }
    
    @Test
    fun `the combined key carries a 123 corner hint`() {
        val symbolKey = KeyboardLayout.rows().last().first()
        
        assertEquals(KeyCode.SYMBOL, symbolKey.code)
        assertEquals("123", symbolKey.hint)
    }
    
    @Test
    fun `a custom hint map drives the long-press secondary`() {
        val rows = KeyboardLayout.rows(letterHints = mapOf('q' to "!"))
        
        assertEquals("!", KeyboardLayout.longPressSymbol(rows[1].byChar('q')))
        assertNull(KeyboardLayout.longPressSymbol(rows[1].byChar('e')))
    }
    
    @Test
    fun `third row starts with shift and ends with a widened backspace`() {
        val proportions = KeyProportions()
        val thirdRow = KeyboardLayout.rows(proportions)[3]
        
        assertEquals(KeyCode.SHIFT, thirdRow.first().code)
        assertEquals(KeyCode.DELETE, thirdRow.last().code)
        assertEquals(proportions.backspaceWeight, thirdRow.last().weight, 1e-4f)
        assertEquals(proportions.thirdRowLetterWeight(7), thirdRow.byChar('y').weight, 1e-4f)
    }
    
    @Test
    fun `bottom row hosts symbol comma space full-stop and enter`() {
        val proportions = KeyProportions()
        val bottomRow = KeyboardLayout.rows(proportions).last()
        
        assertEquals(KeyCode.SYMBOL, bottomRow[0].code)
        assertEquals(KeyCode.SPACE, bottomRow[2].code)
        assertEquals(KeyCode.ENTER, bottomRow[4].code)
        assertEquals(proportions.commaWeight, bottomRow.byChar(',').weight, 1e-4f)
        assertEquals(proportions.periodWeight, bottomRow.byChar('.').weight, 1e-4f)
        assertEquals(KeyProportions.SPACE_WEIGHT, bottomRow[2].weight, 1e-4f)
    }
    
    @Test
    fun `custom proportions flow into the layout, the space weight stays pinned`() {
        val bottomRow = KeyboardLayout.rows(KeyProportions(commaWeight = 2f)).last()
        assertEquals(2f, bottomRow.byChar(',').weight, 1e-4f)
        // D-638: no KeyProportions value can move the space key off the pinned constant.
        assertEquals(KeyProportions.SPACE_WEIGHT, bottomRow[2].weight, 1e-4f)
    }
    
    @Test
    fun `D-555 the default bottom row carries no emoji key`() {
        val bottomRow = KeyboardLayout.rows().last()
        
        assertTrue(bottomRow.none { it.code == KeyCode.EMOJI })
        assertEquals(5, bottomRow.size)
    }
    
    @Test
    fun `D-555 the emoji key sits right of the combined key, funded from the L-02 widening`() {
        val proportions = KeyProportions()
        val bottomRow = KeyboardLayout.rows(proportions, showEmojiKey = true).last()
        
        assertEquals(6, bottomRow.size)
        assertEquals(KeyCode.SYMBOL, bottomRow[0].code)
        assertEquals(KeyCode.EMOJI, bottomRow[1].code)
        assertEquals(KeyboardLayout.EMOJI_KEY_LABEL, bottomRow[1].label)
        assertEquals(KeyCode.SPACE, bottomRow[3].code)
        assertEquals(KeyCode.ENTER, bottomRow[5].code)
        
        // No long-press machinery at all: no corners, no alternatives.
        val emojiKey = bottomRow[1]
        assertNull(emojiKey.hint)
        assertNull(emojiKey.leftHint)
        assertTrue(emojiKey.alternatives.isEmpty())
        assertEquals(KeyProportions.BOTTOM_ROW_EMOJI_KEY_WEIGHT, emojiKey.weight, 1e-4f)
        
        // Variant A funding: the defaults give up their surplus above the letter width exactly.
        val funded = proportions.fundedBottomRow()
        assertEquals(funded.commaWeight, bottomRow.byChar(',').weight, 1e-4f)
        assertEquals(funded.periodWeight, bottomRow.byChar('.').weight, 1e-4f)
        assertEquals(1.1f, funded.commaWeight, 1e-4f)
        // The funded row's total weight equals the unfunded one (fully funded at defaults).
        val unfunded = KeyboardLayout.rows(proportions).last()
        assertEquals(
            unfunded.sumOf { it.weight.toDouble() },
            bottomRow.sumOf { it.weight.toDouble() },
            1e-6
        )
    }
    
    @Test
    fun `D-555 url and email modes never carry the emoji key`() {
        assertTrue(
            KeyboardLayout.rows(urlMode = true, locale = Locale.GERMANY, showEmojiKey = true)
                .last().none { it.code == KeyCode.EMOJI }
        )
        assertTrue(
            KeyboardLayout.rows(emailMode = true, locale = Locale.GERMANY, showEmojiKey = true)
                .last().none { it.code == KeyCode.EMOJI }
        )
    }
    
    @Test
    fun `D-686 the default enter key carries no dictation hint`() {
        assertNull(KeyboardLayout.rows().last().last().hint)
    }
    
    @Test
    fun `D-686 showDictationHint puts the mic glyph on the enter key and changes nothing else`() {
        val without = KeyboardLayout.rows(proportions = KeyProportions(), showEmojiKey = true, showDictationHint = true).last()
        val plain = KeyboardLayout.rows(proportions = KeyProportions(), showEmojiKey = true).last()
        
        // Byte-identical row except the enter key's hint: same size, same codes, same weights.
        assertEquals(plain.size, without.size)
        assertEquals(plain.map { it.code }, without.map { it.code })
        assertEquals(plain.map { it.weight }, without.map { it.weight })
        assertNull(plain.last().hint)
        assertEquals(KeyboardLayout.MIC_HINT, without.last().hint)
        assertEquals(KeyCode.ENTER, without.last().code)
    }
    
    @Test
    fun `D-686 url and email rows never carry the dictation hint`() {
        assertTrue(
            KeyboardLayout.rows(urlMode = true, locale = Locale.GERMANY, showDictationHint = true)
                .last().last().hint == null
        )
        assertTrue(
            KeyboardLayout.rows(emailMode = true, locale = Locale.GERMANY, showDictationHint = true)
                .last().last().hint == null
        )
    }
    
    @Test
    fun `key ids distinguish characters from control keys`() {
        val rows = KeyboardLayout.rows()
        
        assertEquals("c:q", rows[1].byChar('q').id)
        assertEquals("c:,", rows.last().byChar(',').id)
        assertEquals("SPACE", rows.last()[2].id)
        assertEquals("SHIFT", rows[3].first().id)
    }
    
    @Test
    fun `qwertz is the default - z sits in the top row, y leads the third row`() {
        val rows = KeyboardLayout.rows()
        
        assertEquals('z', rows[1][5].char)
        assertEquals('y', rows[3][1].char)
    }
    
    @Test
    fun `qwerty swaps y and z - y sits in the top row, z leads the third row`() {
        val rows = KeyboardLayout.rows(qwerty = true)
        
        assertEquals('y', rows[1][5].char)
        assertEquals('z', rows[3][1].char)
    }
    
    @Test
    fun `qwerty keeps every other row and hint identical to qwertz`() {
        val qwertz = KeyboardLayout.rows()
        val qwerty = KeyboardLayout.rows(qwerty = true)
        
        assertEquals(qwertz[0], qwerty[0]) // number row
        assertEquals(qwertz[2], qwerty[2]) // middle row (asdfghjkl)
        assertEquals(qwertz.last(), qwerty.last()) // bottom row
        assertEquals(qwertz[1].byChar('p').hint, qwerty[1].byChar('p').hint) // π hint follows the char
    }
    
    @Test
    fun `D-222 urlMode replaces the bottom row with the URL row`() {
        val bottomRow = KeyboardLayout.rows(urlMode = true, locale = Locale.GERMANY).last()
        
        assertEquals(6, bottomRow.size)
        assertEquals(KeyCode.SYMBOL, bottomRow[0].code)
        assertEquals(KeyCode.TEXT, bottomRow[1].code)
        assertEquals("www.", bottomRow[1].label)
        assertEquals(KeyCode.CHAR, bottomRow[2].code)
        assertEquals('/', bottomRow[2].char)
        assertEquals(KeyCode.SPACE, bottomRow[3].code)
        assertEquals(KeyCode.CHAR, bottomRow[4].code)
        assertEquals('.', bottomRow[4].char)
        assertEquals(KeyCode.ENTER, bottomRow[5].code)
    }
    
    @Test
    fun `D-143 without urlMode the bottom row is unaffected by the locale parameter`() {
        assertEquals(KeyboardLayout.rows().last(), KeyboardLayout.rows(locale = Locale.US).last())
    }
    
    @Test
    fun `D-633 the URL slash key carries the question mark as its left corner, popup opening with the ? cell`() {
        val bottomRow = KeyboardLayout.rows(urlMode = true).last()
        val slashKey = bottomRow.byChar('/')
        
        // The user's placement call (2026-12-08): `?` as the LEFT corner of the `/` key - the right
        // corner stays free for the D-98 more-alternatives triangle (the view fills any free right
        // corner), the straight tap and its own char stay `/`.
        assertEquals("?", slashKey.leftHint)
        assertNull(slashKey.hint)
        assertEquals('/', slashKey.char)
        // The popup opens with the `?` cell so it hangs off the popup's LEFT edge, while the
        // value-based pre-selection keeps the `/` (index 1) as the straight-release default centred
        // over the finger - and a left-only corner key is not the dual-corner straddle placement.
        assertEquals(listOf("?", "/", "-", ",", ":", ";", "_"), slashKey.alternatives)
        assertTrue(KeyboardLayout.hasLongPressAction(slashKey))
        assertFalse(HorizontalLongPressPopup.isDualCornerStraddle(slashKey, slashKey.alternatives))
    }
    
    @Test
    fun `D-499 D-633 the URL slash popup is decoupled from the comma list, its slash cell kept by explicit decision`() {
        val bottomRow = KeyboardLayout.rows(urlMode = true).last()
        
        // D-633: URL_SLASH_ALTERNATIVES no longer aliases COMMA_ALTERNATIVES - the list opens with the
        // `?` cell (the key's left corner) and keeps the whole comma list behind it, the `/` cell
        // D-499 re-added included. The comma key's own popup stays the untouched shared list.
        assertEquals(listOf("?", "/", "-", ",", ":", ";", "_"), bottomRow.byChar('/').alternatives)
        assertEquals(KeyboardLayout.COMMA_ALTERNATIVES, bottomRow.byChar('/').alternatives.drop(1))
    }
    
    @Test
    fun `D-499 the comma key's popup carries the slash leftmost, comma pre-selected by value`() {
        val bottomRow = KeyboardLayout.rows().last()
        
        assertEquals(listOf("/", "-", ",", ":", ";", "_"), bottomRow.byChar(',').alternatives)
        assertTrue(bottomRow.byChar(',').alternatives.contains(","))
    }
    
    @Test
    fun `D-222 the merged www key's long-press popup offers the everyday protocols, https first`() {
        // D-222: the separate D-143 https:// key merged into this one - typing a bare URL almost always
        // means https anyway, so the protocol only needs to be reachable via the long-press popup, not a key
        // of its own. https:// stays the popup's first entry, so it is the pre-selected cell (see
        // AdaptKeyboardView.preSelectedIndexFor's own "falls back to index 0" rule - "www." never appears in
        // this list itself, so it always takes that fallback).
        val bottomRow = KeyboardLayout.rows(urlMode = true).last()
        val wwwKey = bottomRow.first { it.code == KeyCode.TEXT && it.label == "www." }
        
        assertEquals(listOf("https://", "http://", "ftp://", "file://"), wwwKey.alternatives)
        assertNull(wwwKey.hint)
    }
    
    @Test
    fun `D-143 the period key's popup is locale-resolved TLDs instead of the sentence terminators`() {
        val germanRow = KeyboardLayout.rows(urlMode = true, locale = Locale.GERMANY).last()
        val usRow = KeyboardLayout.rows(urlMode = true, locale = Locale.US).last()
        
        assertEquals(UrlLocale.periodAlternatives(Locale.GERMANY), germanRow.byChar('.').alternatives)
        assertEquals(UrlLocale.periodAlternatives(Locale.US), usRow.byChar('.').alternatives)
    }
    
    @Test
    fun `D-143 urlMode leaves every other row identical to the ordinary layout`() {
        val ordinary = KeyboardLayout.rows()
        val url = KeyboardLayout.rows(urlMode = true)
        
        assertEquals(ordinary[0], url[0]) // number row
        assertEquals(ordinary[1], url[1]) // top row (p / π etc.)
        assertEquals(ordinary[2], url[2]) // middle row
        assertEquals(ordinary[3], url[3]) // third row (shift / backspace)
    }
    
    @Test
    fun `D-158 emailMode replaces the bottom row with the email row`() {
        val bottomRow = KeyboardLayout.rows(emailMode = true, locale = Locale.GERMANY).last()
        
        assertEquals(6, bottomRow.size)
        assertEquals(KeyCode.SYMBOL, bottomRow[0].code)
        assertEquals(KeyCode.CHAR, bottomRow[1].code)
        assertEquals('@', bottomRow[1].char)
        assertEquals(KeyCode.CHAR, bottomRow[2].code)
        assertEquals('-', bottomRow[2].char)
        assertEquals(KeyCode.SPACE, bottomRow[3].code)
        assertEquals(KeyCode.CHAR, bottomRow[4].code)
        assertEquals('.', bottomRow[4].char)
        assertEquals(KeyCode.ENTER, bottomRow[5].code)
    }
    
    @Test
    fun `D-645 the at key carries the comma as its single right corner and commits it directly`() {
        val bottomRow = KeyboardLayout.rows(emailMode = true).last()
        val atKey = bottomRow.byChar('@')
        
        assertEquals(",", atKey.hint)
        assertNull(atKey.leftHint)
        assertTrue(atKey.alternatives.isEmpty())
        // The D-634 !-key form: the single corner is the release default - a straight long-press
        // release commits the recipient separator directly, no popup. The comma deliberately lives
        // on ONE key only (the user's redundancy call: "Das Komma ist jetzt redundant auf At und
        // Minus"); the D-499 clause characters (: ;) stay out everywhere, and the plus moved to the
        // dash key's left corner (EMAIL_DASH_ALTERNATIVES).
        assertEquals(",", KeyboardLayout.longPressSymbol(atKey))
    }
    
    @Test
    fun `D-645 the dash key keeps its minus tap and underscore release default and gains the plus left corner`() {
        val bottomRow = KeyboardLayout.rows(emailMode = true).last()
        val dashKey = bottomRow.byChar('-')
        
        assertEquals('-', dashKey.char)
        assertEquals("_", dashKey.hint)
        assertEquals("+", dashKey.leftHint)
        assertEquals(KeyboardLayout.EMAIL_DASH_ALTERNATIVES, dashKey.alternatives)
        assertEquals(listOf("+", "_"), dashKey.alternatives)
        // D-526: the straight long-press release keeps the right corner (the underscore, exactly the
        // pre-D-645 behaviour); the plus is the left slide. The key's tap stays the minus, and every
        // popup cell is a visible corner glyph (the user's call).
        assertTrue(HorizontalLongPressPopup.isDualCornerStraddle(dashKey, dashKey.alternatives))
    }
    
    @Test
    fun `D-158 the period key's popup is locale-resolved TLDs, plus an email-only net entry`() {
        val emailRow = KeyboardLayout.rows(emailMode = true, locale = Locale.GERMANY).last()
        
        assertEquals(UrlLocale.emailPeriodAlternatives(Locale.GERMANY), emailRow.byChar('.').alternatives)
        assertEquals(listOf(".com", ".de", ".net", ".org"), emailRow.byChar('.').alternatives)
    }
    
    @Test
    fun `D-158 follow-up email's net addition is not shared with urlMode's period popup`() {
        val emailRow = KeyboardLayout.rows(emailMode = true, locale = Locale.GERMANY).last()
        val urlRow = KeyboardLayout.rows(urlMode = true, locale = Locale.GERMANY).last()
        
        assertFalse(urlRow.byChar('.').alternatives.contains(".net"))
        assertTrue(emailRow.byChar('.').alternatives.contains(".net"))
    }
    
    @Test
    fun `D-158 emailMode leaves every other row identical to the ordinary layout`() {
        val ordinary = KeyboardLayout.rows()
        val email = KeyboardLayout.rows(emailMode = true)
        
        assertEquals(ordinary[0], email[0]) // number row
        assertEquals(ordinary[1], email[1]) // top row (p / π etc.)
        assertEquals(ordinary[2], email[2]) // middle row
        assertEquals(ordinary[3], email[3]) // third row (shift / backspace)
    }
    
    @Test
    fun `D-158 urlMode takes priority over emailMode when both are somehow set`() {
        assertEquals(KeyboardLayout.rows(urlMode = true).last(), KeyboardLayout.rows(urlMode = true, emailMode = true).last())
    }
    
    @Test
    fun `D-521 the k key carries the ampersand as its right corner, redundant to the number row`() {
        val rows = KeyboardLayout.rows()
        
        assertEquals("&", rows[2].byChar('k').hint)
        assertEquals("&", rows[2].byChar('k').defaultCornerHint)
        assertNull(rows[2].byChar('k').leftHint)
        // A single corner stays out of the alternatives list (the direct-commit hint contract).
        assertTrue(rows[2].byChar('k').alternatives.isEmpty())
        assertEquals("&", KeyboardLayout.longPressSymbol(rows[2].byChar('k')))
        // The number row's 7 keeps its own ampersand right corner - the redundancy's other half.
        assertEquals("&", rows.first().byChar('7').hint)
    }
    
    @Test
    fun `D-521 a pack owning k keeps its letter as the release default with the ampersand appended`() {
        val kKey = KeyboardLayout.rows(
            letterHints = LetterHints.unionMerge(KeyboardLayout.DEFAULT_LETTER_HINTS, LetterHints.parseDelta("k=%"))
        )[2].byChar('k')
        
        assertEquals("%", kKey.hint)
        assertEquals("%", kKey.defaultCornerHint)
        assertEquals(listOf("%", "&"), kKey.alternatives)
    }
    
    @Test
    fun `D-522 the caret slot sits under the 6 - z on QWERTZ, y on QWERTY, as the left corner`() {
        val qwertz = KeyboardLayout.rows()
        val qwerty = KeyboardLayout.rows(qwerty = true)
        
        // QWERTZ: the top row's 6th key is z; QWERTY: y - the screen-stable slot reasoning §2.8 recorded.
        assertEquals('z', qwertz[1][5].char)
        assertEquals("^", qwertz[1][5].leftHint)
        assertEquals('y', qwerty[1][5].char)
        assertEquals("^", qwerty[1][5].leftHint)
        // German/English have no right corner here, so the lone left corner is the release default.
        assertNull(qwertz[1][5].hint)
        assertEquals("^", qwertz[1][5].defaultCornerHint)
        assertTrue(qwertz[1][5].alternatives.isEmpty())
        assertEquals("^", KeyboardLayout.longPressSymbol(qwertz[1][5]))
        // The number row's 6 keeps its own ^ right corner - the redundancy's other half.
        assertEquals("^", qwertz.first().byChar('6').hint)
    }
    
    @Test
    fun `D-522 a language letter owning the caret slot keeps its right corner beside the caret`() {
        // cs owns z (ž) - the slot adds the left corner, the language letter stays the release default,
        // and the corners form the ordinary straddle popup. (French's y=â equivalent rides the AZERTY
        // geometry, whose own top-row slot test follows below.)
        val zKey = KeyboardLayout.rows(
            letterHints = LetterHints.unionMerge(KeyboardLayout.DEFAULT_LETTER_HINTS, LetterHints.parseDelta("z=ž"))
        )[1].byChar('z')
        
        assertEquals("ž", zKey.hint)
        assertEquals("^", zKey.leftHint)
        assertEquals(listOf("^", "ž"), zKey.alternatives)
        assertTrue(HorizontalLongPressPopup.isDualCornerStraddle(zKey, zKey.alternatives))
        // The slot never lands on a key BASE_LEFT_CORNERS already arms - disjoint by construction.
        assertEquals("^", KeyboardLayout.rows()[1][5].leftHint)
        assertEquals("°", KeyboardLayout.rows()[2].byChar('d').leftHint)
    }
    
    @Test
    fun `D-522 the AZERTY caret slot is its own y under the 6, and its d is the reform's plain dollar`() {
        val rows = AzertyLayout.rows()
        
        // AZERTY's top row reads azertyuiop - position 5 under the 6 is y, the same letter QWERTY has.
        assertEquals('y', rows[1][5].char)
        assertEquals("^", rows[1][5].leftHint)
        assertNull(rows[1][5].hint)
        // D-523: the d key is the reform's plain °|$ on every Latin geometry - the currency attempt
        // moved to the special-characters page (SymbolLayout's own tests cover it there).
        assertEquals("$", rows[2].byChar('d').hint)
        assertEquals("°", rows[2].byChar('d').leftHint)
        assertEquals(listOf("°", "$"), rows[2].byChar('d').alternatives)
        assertFalse(rows[2].byChar('d').alternatingPopup)
    }
}
