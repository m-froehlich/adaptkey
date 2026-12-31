// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

import java.util.Locale

/**
 * D-92 / D-100: the two symbol pages. Page 1 is a genuine calculator layout (digit block, arithmetic
 * operators, currency, decimal separator) that D-635 reserves for automatic opening (number/date/phone
 * fields) plus the combined key's kept long-press - its `ABC` key (and, since D-635, page 2's own `ABC`
 * key) is the way back to letters. Page 2 (D-102) is the fallback place to reach digits and their
 * shifted symbols when the main page's number row is hidden (C-09) - plus the handful of other leftover
 * characters and the main page's letter alt-hints, distributed here since there's room.
 * D-100 removed the page-toggle key from both pages entirely, and D-635 completed the retreat: the
 * D-19 swipe toggles letters <-> page 2 only, page 2's `ABC` returns straight to letters, and no key
 * leads on to page 1 any more.
 * Mirrors the alpha layout's row shape (proportions, weights) so the same [KeyProportions] configuration
 * (C-01) applies unchanged.
 */
object SymbolLayout {
    
    // D-101 (corrected): ( and ) stay two separate keys, each with the matching bracket family of its own
    // kind (opening / closing) as its D-01 popup - not merged into one key. §29 follow-up: square brackets
    // before curly braces.
    private val OPEN_BRACKET_ALTERNATIVES = listOf("(", "[", "{", "<")
    private val CLOSE_BRACKET_ALTERNATIVES = listOf(")", "]", "}", ">")
    
    // Page 1 (calculator) row 1: everyday symbols not already reachable via a letter-page long-press hint.
    private const val CALC_ROW1_SYMBOLS = "()°√π~&|"
    
    // Page 1 (calculator): ×'s alt-popup is the asterisk and the German "Malpunkt" middle dot; ÷'s mirrors
    // it with the slash, the D-498 backslash and the colon; ='s offers the arrow, "approximately" and the
    // German "Gleich mit Dach".
    private val MULTIPLY_ALTERNATIVES = listOf("*", "×", "·")
    private val DIVIDE_ALTERNATIVES = listOf("/", "\\", "÷", ":")
    private val EQUALS_ALTERNATIVES = listOf("=", "→", "≈", "≙")
    
    // §53 (D-103/D-104): row 1's two §53 TEXT keys, appended after CALC_ROW1_SYMBOLS - sin's D-01 popup
    // offers the other three trig functions (base included, matching every other multi-alt key's
    // convention); deg's single hint offers rad, mirroring an ordinary single-hint CHAR key (e.g. the 0
    // key's # hint) rather than a stateful toggle - simpler, and lets either unit be reached directly
    // without first cycling through the other.
    private const val TRIG_FUNCTION_LABEL = "sin"
    private val TRIG_FUNCTION_ALTERNATIVES = listOf(TRIG_FUNCTION_LABEL, "cos", "tan", "log")
    private const val ANGLE_UNIT_LABEL = "deg"
    private const val ANGLE_UNIT_HINT = "rad"
    
    // A three-letter label needs more room than row 1's other, single-glyph keys to stay legible - a
    // starting guess, easy to retune once actually seen on a device (mirrors §36/§37's approach).
    private const val FUNCTION_KEY_WEIGHT = 2f
    
    // Page 1: this page's own 2 / 3 keys (not the main number row) carry ² / ³ as a long-press hint.
    private const val SQUARED_HINT = "²"
    private const val CUBED_HINT = "³"
    
    // Page 1's own 0 key carries # as a long-press hint - needed for fields marked as a phone number.
    private const val HASH_HINT = "#"
    
    // D-717: the fixed left corner of page 1's decimal separator key - for Swiss amounts (1'250) and feet (6').
    private const val APOSTROPHE_HINT = "'"
    
    /**
     * §31: the calculator page's minus key (U+2212, not the ASCII hyphen). Exposed so
     * [KeyboardLayout.hasLongPressAction] and [de.froehlichmedia.adaptkey.AdaptKeyService]'s long-press-to-
     * flip-sign handling can recognise this specific key without duplicating the literal.
     */
    const val MINUS_SIGN = '−'
    
    // D-100: the digit block is narrower than before, freeing a right-hand column that runs the full
    // height of the page (backspace / space / currency / optional ABC / enter). Every cell down that
    // column from row 2 (space) to row 5 (enter) shares this weight - since every one of those rows has
    // the same number of other cells (4: three digits/operators + the column cell), a shared weight value
    // gives them all the same pixel width automatically (no per-row weight recalculation needed). Row 1
    // (backspace) is the one exception - it has a different cell count/composition, so it keeps
    // proportions.backspaceWeight (L-04) rather than trying to force-match this column.
    private const val CALC_COLUMN_WEIGHT = 1f
    
    // §36 (retuned, §37): row 5's ABC and decimal-separator cells share this weight, kept deliberately equal
    // - the sum of two *equal* flanking weights always lands the cell between them on the row's own centre,
    // whatever that shared value is, which is what actually centres 0 under 2 (not the specific number
    // chosen here). 0.5f made 0 twice as wide as a normal digit key, which looked oversized; 0.75f gives it
    // a more modest 1.5x width instead.
    private const val ABC_DECIMAL_WEIGHT = 0.75f
    
    // The three digit columns' combined weight per row (1 + 1 + 1, each digit's own default charKey()
    // weight) - row 5 needs this named explicitly since its own three cells no longer split it evenly.
    private const val CALC_DIGIT_COLUMN_WEIGHT = 3f
    
    // §29 follow-up: page 2's leftover characters, plus a handful of additions: ® next to © (the
    // circled C/R pair), Ø ("Durchschnitt", the German shorthand for "average" - also added as an alt on
    // the letters page's o key), and ƒ (the function symbol, also newly added to the letters page's f key).
    // • moved ahead of @ (correction). The underscore that used to live here on its own is gone - now
    // redundant with the "-" key's own _ alt below. The apostrophe that used to live here moved to the
    // letter-hints row (still below); ± moved there too (correction - the plain + stays put, it was never
    // meant to move); the bracket family that used to live here moved to page 1 (D-101).
    // D-519: the tilde leads the row now, replacing the € key - the currency moved to the letters page's
    // d key (D-520, the reform's former $ corner), while ~ keeps its other homes (the number row's
    // 1-left corner, page 1's row 1) and gains this direct-tap one, this page being the guaranteed
    // fallback when the main number row is hidden (C-09).
    private const val CATCHALL_ROW1_SYMBOLS = "~•@©®Øƒ"
    
    // D-102: a fixed digit row, independent of C-09 - the fallback for anyone who has hidden the main
    // page's number row.
    private const val CATCHALL_DIGITS = "1234567890"
    
    // D-102: the main number row's PRE-D-511 shifted symbols (in 1..0 order), directly
    // tappable here rather than hidden behind a long-press - the whole point is restoring easy access to
    // them when the main number row (and its long-press hints) are hidden.
    // D-511 deliberately does NOT reform this page (plan §1/§7.6): nobody reaches the special-characters
    // page to long-press things, its space lets nearly everything sit directly on a key, so the row keeps
    // the old German-QWERTZ symbols verbatim (`&` among them - the one reformed-row symbol only reachable
    // as 7's right-corner release default otherwise).
    // D-523: the `$` in this string is the one exception - its position is the currency key
    // ([currencyKey], the D-520 arrangement: the region's own symbol as the key's identity, the world's
    // ten above it), and the plain `$` itself stays reachable one slide away in that popup (where it is
    // the anchor cell for every non-dollar region) plus on the number row's 4-right-corner.
    private const val CATCHALL_NUMBER_SYMBOLS = "!\"§$%&/()="
    
    // §29 follow-up: the main letter page's remaining alt-hint symbols, distributed here now that there's
    // room. the apostrophe moved in right after #, so it roughly sits under row 3's own " above it; ± moved
    // in at the very end (correction - + was never meant to move, it stays in its original spot). ° moved
    // ahead of + so the arithmetic operators (- + × ÷) aren't split apart (correction), then swapped with
    // - itself (§33) so ° now leads. ^ inserted at position 3 to fill the row out to 10 keys, matching
    // rows 2 and 3's width (correction). / (v's hint, D-96) is still skipped - already covered by
    // CATCHALL_NUMBER_SYMBOLS (7's shifted symbol). π keeps its own Greek-letter popup (D-99) on the
    // letters page rather than being duplicated here. Still a first draft, per the user's own "schauen
    // wir, wie sich das ergibt und sortieren ggf. nochmal um".
    private const val CATCHALL_LETTER_HINTS = "#'^°-+×÷*±"
    
    // D-498: the shifted-symbols row's own `/` key (the slash from the `7` position) carries the backslash
    // as its single direct-commit long-press hint - the special-characters-page placement the request
    // named, next to the slash (page 1's ÷ popup carries it there, order `/ \ ÷ :`).
    private const val BACKSLASH_HINT = "\\"
    
    // D-102 (correction): this page's distributed "-" key (m's hint) gets "_" as its single long-press alt -
    // which is also why the standalone underscore key in row 1 above could be dropped (§29 follow-up).
    private const val UNDERSCORE_HINT = "_"
    
    // D-634: the shifted-symbols row's leading `!` key carries `?` as its primary alt - the user's own
    // placement call, the special-characters page having had no question mark anywhere. The right corner
    // shows the `?` (D-509: a key showing a corner advertises its action through that corner itself),
    // and per the user's pre-acceptance follow-up (2026-12-08) the key's own `!` stays OUT of a popup:
    // the single direct-commit hint shape (like the row's `/`-`\` and `-`-`_` hints) - a long-press
    // commits the `?` directly, no popup and no selection wait on the way to it. D-284's shift-casing
    // is a no-op for these two glyphs.
    private const val QUESTION_MARK_ALT = "?"
    
    /**
     * Builds the symbol/numeric keyboard for [page]. Page 1's `ABC` key and page 2's back key
     * (`ABC` since D-635, the direct return to letters; was `?123`, D-531) are always present in the
     * returned rows, regardless of whether the combined key (D-59) is enabled - their slots must stay
     * reserved (page 1 for the calculator column's proportions, D-100; page 2 so `space` doesn't grow
     * to fill the gap and look oversized). [AdaptKeyboardView] hides them visually and makes them inert
     * when the setting is off, the same way it already treats the disabled combined key.
     * 
     * @param page the symbol page, 1 (calculator) or 2 (special characters, the D-531 re-scoped catch-all)
     * @param proportions the key-proportion configuration (C-01); defaults to [KeyProportions.DEFAULT]
     * @param locale the system locale the calculator page's currency key and decimal/thousands
     *        separators are resolved from ([CalculatorLocale]); defaults to the JVM default locale
     * @return the keyboard as a list of rows, each a list of [Key] from left to right
     * @throws IllegalArgumentException if [page] is not 1 or 2
     */
    fun rows(
        page: Int,
        proportions: KeyProportions = KeyProportions.DEFAULT,
        locale: Locale = Locale.getDefault()
    ): List<List<Key>> {
        requireValidPage(page)
        return if (page == 1) calculatorRows(proportions, locale) else catchAllRows(proportions, locale)
    }
    
    private fun calculatorRows(proportions: KeyProportions, locale: Locale): List<List<Key>> {
        val format = CalculatorLocale.resolve(locale)
        val result = ArrayList<List<Key>>()
        
        // Row 1: symbols, the §53 sin/deg keys, then backspace - the top of the new right-hand column
        // (D-100). No page-toggle key any more.
        result.add(buildList {
            CALC_ROW1_SYMBOLS.forEach { c -> add(calcRow1Key(c)) }
            add(textKey(TRIG_FUNCTION_LABEL, alternatives = TRIG_FUNCTION_ALTERNATIVES, weight = FUNCTION_KEY_WEIGHT))
            add(textKey(ANGLE_UNIT_LABEL, hint = ANGLE_UNIT_HINT, weight = FUNCTION_KEY_WEIGHT))
            add(Key(label = "⌫", code = KeyCode.DELETE, weight = proportions.backspaceWeight))
        })
        
        // Row 2 (D-394: mirrored vertically to the now-converged phone-style digit order - was 7 8 9,
        // the calculator-style order this page originally shipped with): 1 2 3 + | space. Operator column
        // reordered top to bottom: + − × ÷.
        result.add(
            listOf(
                charKey('1'),
                charKey('2', hint = SQUARED_HINT),
                charKey('3', hint = CUBED_HINT),
                charKey('+'),
                Key(label = "space", code = KeyCode.SPACE, char = ' ', weight = CALC_COLUMN_WEIGHT)
            )
        )
        
        // Row 3: 4 5 6 − | currency - already the middle row under both digit-block conventions, so D-394's
        // mirror leaves it untouched.
        result.add(
            listOf(
                charKey('4'),
                charKey('5'),
                charKey('6'),
                charKey(MINUS_SIGN),
                charKey(format.currencyBase, alternatives = format.currencyAlternatives, weight = CALC_COLUMN_WEIGHT)
            )
        )
        
        // Row 4 (D-394: mirrored vertically - was 1 2 3, see row 2 above): 7 8 9 × | = ("=" always visible
        // in the column, ABC tucked into the grid instead, since ABC is the rarer action of the two).
        result.add(
            listOf(
                charKey('7'),
                charKey('8'),
                charKey('9'),
                charKey('×', alternatives = MULTIPLY_ALTERNATIVES),
                charKey('=', alternatives = EQUALS_ALTERNATIVES, weight = CALC_COLUMN_WEIGHT)
            )
        )
        
        // Row 5 (§36): ABC now sits narrow under 1 (D-59/D-93-gated but always emitted here so the row keeps
        // its cell count; AdaptKeyboardView hides it when disabled, drawn as empty space so 0 does not grow
        // to fill the gap) and the decimal separator equally narrow under 3 - both share ABC_DECIMAL_WEIGHT,
        // which is what actually centres 0 under 2 (the sum of two *equal* flanking weights always lands the
        // middle cell's centre on the row's own centre, whatever that shared weight is); 0 (with its # alt
        // for phone-number-style fields) is widened by the weight freed up from both sides to fill the gap
        // between them. ÷ (under the operator column) | enter unaffected.
        result.add(
            listOf(
                Key(label = "ABC", code = KeyCode.LETTERS, weight = ABC_DECIMAL_WEIGHT),
                charKey('0', hint = HASH_HINT, weight = CALC_DIGIT_COLUMN_WEIGHT - 2 * ABC_DECIMAL_WEIGHT),
                decimalSeparatorKey(format),
                charKey('÷', alternatives = DIVIDE_ALTERNATIVES),
                Key(label = "↵", code = KeyCode.ENTER, weight = CALC_COLUMN_WEIGHT)
            )
        )
        
        return result
    }
    
    /**
     * D-717: page 1's decimal separator key. Main character and right corner (the release default) follow the
     * locale, the left corner is always the plain apostrophe. Should the thousands separator be that very
     * apostrophe, the key keeps its single corner instead of showing the same character twice.
     *
     * @param format the resolved separators
     * @return the key for row 5
     */
    internal fun decimalSeparatorKey(format: CalculatorLocale.Format): Key {
        val right = format.thousandsSeparatorHint
        if (right == APOSTROPHE_HINT) {
            return charKey(format.decimalSeparator, hint = right, weight = ABC_DECIMAL_WEIGHT)
        }
        return charKey(
            format.decimalSeparator,
            hint = right,
            leftHint = APOSTROPHE_HINT,
            alternatives = listOf(APOSTROPHE_HINT, right),
            weight = ABC_DECIMAL_WEIGHT
        )
    }
    
    private fun catchAllRows(proportions: KeyProportions, locale: Locale): List<List<Key>> {
        val result = ArrayList<List<Key>>()
        
        // Row 1: leftover symbols (led by the tilde since D-519), then backspace. No page-toggle key (D-100).
        result.add(buildList {
            CATCHALL_ROW1_SYMBOLS.forEach { c -> add(charKey(c)) }
            add(Key(label = "⌫", code = KeyCode.DELETE, weight = proportions.backspaceWeight))
        })
        
        // Row 2 (D-102): the fixed digit row, independent of C-09.
        result.add(CATCHALL_DIGITS.map { c -> charKey(c) })
        
        // Row 3 (D-102): the main number row's shifted symbols, directly tappable. ( and ) also get their
        // bracket-family popups (correction), matching page 1's bracket keys.
        // D-523: the row's own `$` position (the shifted-symbols dollar key) is the currency key now -
        // the D-520 arrangement moved here from the letters page's d key: the key's label IS the system
        // region's currency symbol (a tap commits it, §53-verbatim, so "Fr"/"R$" work too), its
        // long-press popup is exactly the world's ten most relevant currencies minus the primary in the
        // alternating arrangement (the anchor cell directly over the key, the rest left/right in
        // relevance order, no pre-selected cell - a straight release commits the key's own symbol).
        result.add(CATCHALL_NUMBER_SYMBOLS.map { c -> if (c == '$') currencyKey(locale) else catchAllNumberSymbolKey(c) })
        
        // Row 4 (D-102): the main letter page's remaining alt-hint symbols, distributed here. - also gets
        // _ as its alt (correction), redundant with elsewhere by explicit request.
        result.add(CATCHALL_LETTER_HINTS.map { c -> catchAllLetterHintKey(c) })
        
        // Row 5: the page's own back key's slot next to space stays reserved when hidden
        // (D-59/D-100-style, via AdaptKeyboardView) rather than collapsing (D-93's old omit-and-grow) -
        // so space doesn't grow to fill the gap and end up looking oversized when the combined ?123 key
        // is disabled. D-531 made this page's key the `?123` number-layer toggle; D-635 (user decision,
        // 2026-12-08) replaces it with `ABC` - the direct return to the letters page, because the number
        // layer is no longer reachable from here (auto-open and the `!?#` long-press are its only doors,
        // and neither hands back through this page).
        result.add(
            listOf(
                Key(label = "ABC", code = KeyCode.LETTERS, weight = proportions.symbolWeight),
                Key(label = "space", code = KeyCode.SPACE, char = ' ', weight = KeyProportions.SPACE_WEIGHT),
                Key(label = "↵", code = KeyCode.ENTER, weight = proportions.enterWeight)
            )
        )
        
        return result
    }
    
    private fun requireValidPage(page: Int) {
        require(page == 1 || page == 2) { "page must be 1 or 2: $page" }
    }
    
    /**
     * D-101 (corrected): gives `(` / `)` their own bracket-family popup. §29 follow-up: gives `π` its
     * Greek-letter popup too, reusing [KeyboardLayout.PI_ALTERNATIVES] so both π keys stay in sync. Every
     * other row-1 symbol is plain.
     */
    private fun calcRow1Key(c: Char): Key {
        return when (c) {
            '(' -> charKey(c, alternatives = OPEN_BRACKET_ALTERNATIVES)
            ')' -> charKey(c, alternatives = CLOSE_BRACKET_ALTERNATIVES)
            'π' -> charKey(c, alternatives = KeyboardLayout.PI_ALTERNATIVES)
            else -> charKey(c)
        }
    }
    
    /** D-102 (corrected): gives `(` / `)` in the shifted-symbols row their own bracket-family popup too.
     *  D-498: the row's own `/` gains `\` as its single direct-commit hint - the shifted-symbols row is
     *  the one place the slash is a primary key, so this (not a popup cell) is where the backslash lands
     *  next to it. D-634: the row's leading `!` gains `?` as its primary (right-corner) alt - since the
     *  user's pre-acceptance follow-up (2026-12-08) as the single direct-commit hint (no popup: the
     *  key's own `!` has no business as a popup cell next to itself). */
    private fun catchAllNumberSymbolKey(c: Char): Key {
        return when (c) {
            '!' -> charKey(c, hint = QUESTION_MARK_ALT)
            '(' -> charKey(c, alternatives = OPEN_BRACKET_ALTERNATIVES)
            ')' -> charKey(c, alternatives = CLOSE_BRACKET_ALTERNATIVES)
            '/' -> charKey(c, hint = BACKSLASH_HINT)
            else -> charKey(c)
        }
    }
    
    /** D-102 (corrected): gives `-` an `_` alt; the rest of this row stays plain. */
    private fun catchAllLetterHintKey(c: Char): Key {
        return when (c) {
            '-' -> charKey(c, hint = UNDERSCORE_HINT)
            else -> charKey(c)
        }
    }
    
    /**
     * D-523: the special-characters page's currency key at the shifted-symbols row's `$` position - the
     * D-520 arrangement relocated from the letters page's d key. The key's own identity IS the system
     * region's currency symbol: a §53 [KeyCode.TEXT] key whose label commits verbatim on a plain tap
     * (one glyph or two - "Fr"/"R$" work, unlike a [KeyCode.CHAR] key's single char), and whose
     * long-press popup is exactly [CurrencyLocale.popupSymbols] - the world's ten most relevant
     * currencies minus the primary - placed by the alternating arrangement ([Key.alternatingPopup]:
     * the anchor cell directly over the key, the rest left/right in relevance order, no pre-selected
     * cell, a straight release committing the key's own symbol via the view's sentinel fallback).
     * Deliberately no corner hint: the label already shows the primary, and a corner glyph would
     * duplicate it.
     */
    private fun currencyKey(locale: Locale): Key {
        val primary = CurrencyLocale.primarySymbol(locale)
        return Key(
            label = primary,
            code = KeyCode.TEXT,
            alternatives = CurrencyLocale.popupSymbols(primary),
            alternatingPopup = true,
            // D-527: the key is an ordinary symbol key in role - it must not wear the muted
            // function-key styling the §53 TEXT keys otherwise get.
            specialStyling = false
        )
    }
    
    private fun charKey(c: Char, hint: String? = null, leftHint: String? = null, alternatives: List<String> = emptyList(), weight: Float = 1f): Key {
        return Key(label = c.toString(), code = KeyCode.CHAR, char = c, hint = hint, leftHint = leftHint, alternatives = alternatives, weight = weight)
    }
    
    /** §53: a key that commits its own multi-character [label] verbatim on a plain tap ([KeyCode.TEXT]). */
    private fun textKey(label: String, hint: String? = null, alternatives: List<String> = emptyList(), weight: Float = 1f): Key {
        return Key(label = label, code = KeyCode.TEXT, hint = hint, alternatives = alternatives, weight = weight)
    }
}
