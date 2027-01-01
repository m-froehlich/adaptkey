// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

import java.util.Locale

/**
 * QWERTZ key map (L-01).
 * 
 * Each key carries its secondary long-press symbols as corner glyphs (L-05 / L-06) - the D-509 corner
 * model: [Key.hint] is the right corner (the release default, and today still the only one every key
 * carries), [Key.leftHint] the left one. The persistent number row (L-06) uses the German-QWERTZ shifted
 * symbols and letters use the AltGr-style map (L-05 / C-08). The corner glyphs are always populated so
 * the long-press function works even when the corner glyphs are hidden; only the drawing is gated by the
 * view. Key proportions (L-02 narrower space / wider comma & full stop, L-04 wider backspace) are driven
 * by a [KeyProportions] configuration (C-01) rather than hard-coded weights.
 */
object KeyboardLayout {
    
    // D-106 stage 1: German uses QWERTZ (y/z swapped versus the English QWERTY convention); only the
    // position of these two letters differs, everything else (hints, alternatives, weights) is shared.
    private const val THIRD_ROW_LETTERS_QWERTZ = "yxcvbnm"
    private const val THIRD_ROW_LETTERS_QWERTY = "zxcvbnm"
    private const val TOP_ROW_QWERTZ = "qwertzuiop"
    private const val TOP_ROW_QWERTY = "qwertyuiop"
    
    // L-03/D-531: the combined special-characters key - drawn as `!?#` by the view (or the emoji glyph
    // in the D-507 emoji mode); the label here is inert data (the view's labelFor always overrides it).
    // Its long-press goes straight to the number layer (PanelNavigation.onSwitchToSymbols) - since
    // D-635 the one manual route onto that page, the up-swipe having retired with it.
    private const val SYMBOL_KEY_LABEL = "😊"
    private const val SYMBOL_KEY_HINT = "123"
    
    /** D-555: the dedicated bottom-row emoji key's glyph - the same one the extra-row button and the combined key's emoji mode show. */
    const val EMOJI_KEY_LABEL = "😊"
    
    /**
     * D-686: the enter key's dictation corner glyph - the long-press's visible promise (the glyph
     * advertises exactly what the hold delivers: the hand-off to the system's voice input). Rendered
     * through the generic corner-hint branch, the same slot the `!?#` key's [SYMBOL_KEY_HINT] already
     * uses on a control key; a glyph swap on device feedback is the D-675 incognito-glyph precedent.
     */
    const val MIC_HINT = "🎙"
    
    // D-511 (Alt-Belegungs-Reform plan §2.3/§2.4): the reformed number row - every digit carries a RIGHT
    // corner (the US shifted row, each also its digit's release default - "US holy cows stay put" as right
    // corners) and, where the user's assignment table gives one, a LEFT corner: the German-QWERTZ survivors
    // `~ " § =` plus the math singles `+ - /` (§3b's slide-left set). `7` additionally carries the division
    // sign as the row's one MIDDLE glyph (§2.10's accepted ×÷ split: × stays on x, ÷ lives here).
    private val NUMBER_RIGHT_HINTS = mapOf(
        '1' to "!", '2' to "@", '3' to "#", '4' to "$", '5' to "%",
        '6' to "^", '7' to "&", '8' to "*", '9' to "(", '0' to ")"
    )
    
    private val NUMBER_LEFT_HINTS = mapOf(
        '1' to "~", '2' to "\"", '3' to "§", '5' to "+", '6' to "-", '7' to "/", '0' to "="
    )
    
    // D-105: every digit's own superscript form, offered as a second D-01 popup alternative alongside
    // its existing shifted symbol above (so a digit's own D-01 popup can offer ² / ³ etc., not only the
    // calculator page's dedicated 2/3 keys, D-92).
    private val NUMBER_SUPERSCRIPTS = mapOf(
        '1' to "¹", '2' to "²", '3' to "³", '4' to "⁴", '5' to "⁵",
        '6' to "⁶", '7' to "⁷", '8' to "⁸", '9' to "⁹", '0' to "⁰"
    )
    
    /**
     * D-02 / D-22 / D-44 / D-51: the full-stop key's long-press set - the sentence terminators, laid out left
     * to right in the horizontal popup with the full stop centred (`! . ?`). The popup pre-selects the key's
     * own character (the full stop), so a straight-up release still types `.`.
     */
    val PERIOD_ALTERNATIVES = listOf("!", ".", "?")
    
    /**
     * D-22 / D-44: the comma key's long-press set - the clause punctuation plus `/`, laid out left to
     * right in the D-44 horizontal popup (`/ - , : ;  _`). The popup pre-selects the key's own character
     * (the comma) by value, so a straight-up release still types `,`.
     * 
     * D-499: `/` is back, leftmost - re-introducing the redundancy §39 deliberately removed when the
     * slash moved to the `7` key's hint (D-96), per the user's explicit request. Deliberate shared state:
     * the email-mode `@` key's popup was decoupled from this list in the same round (it carried its own
     * address-shaped set; since D-645 that key holds the single [EMAIL_COMMA_ALT] corner and the dash
     * key the [EMAIL_DASH_ALTERNATIVES] straddle). [URL_SLASH_ALTERNATIVES] kept aliasing this list
     * until D-633 - see its own KDoc for why the alias was harmless and why it ended.
     */
    val COMMA_ALTERNATIVES = listOf("/", "-", ",", ":", ";", "_")
    
    /** D-633: the URL-mode `/` key's left-corner glyph - the question mark, the user's own placement
     *  call (2026-12-08): left corner, the right corner keeping the D-98 more-alternatives triangle
     *  (the view's rule fills any free right corner, so a left-only corner key keeps its triangle). */
    const val URL_QUESTION_MARK_ALT = "?"
    
    /**
     * D-144 (was D-143's own first pass, corrected per direct feedback): the URL-mode `/` key's long-press
     * set - originally exactly [COMMA_ALTERNATIVES], unchanged by D-499's `/` re-addition.
     * 
     * D-144's original "no `/` entry" rule was consciously dropped (user decision, 2026-10-26): the URL
     * popup kept aliasing the comma popup, so it showed `/` as its first cell. The redundancy that
     * rule guarded against was harmless because of D-44's own value-based pre-selection - the key's
     * own character `/` is in the list, so a straight-up release still types `/` (the pre-selected cell
     * IS `/`), and the duplicate cell merely shifts the real alternatives one position right.
     * 
     * D-633 (user decision, 2026-12-08): the alias ended - the URL row's `/` key gains the question
     * mark as its left corner ([URL_QUESTION_MARK_ALT]), and the popup opens with the `?` cell so it
     * hangs off the row's LEFT while the pre-selected `/` (value-based, the straight-tap glyph) stays
     * centred over the finger. `?` leads the list for exactly that geometry: the popup grows rightward
     * around the pre-selected cell, so the leading cell is the one that lands left of it.
     */
    val URL_SLASH_ALTERNATIVES = listOf(URL_QUESTION_MARK_ALT) + COMMA_ALTERNATIVES
    
    /**
     * D-222 (was D-143's own separate `https://` key's long-press set before the two keys merged): the
     * URL-mode `www.` key's long-press set - the everyday protocols, `https://` first so it lands as the
     * pre-selected cell (see [AdaptKeyboardView.preSelectedIndexFor]'s own "falls back to index 0" rule -
     * `www.` never appears in this list, so it always takes that fallback).
     */
    val URL_PROTOCOL_ALTERNATIVES = listOf("https://", "http://", "ftp://", "file://")
    
    // D-222 (was D-143's separate protocol + www keys, each its own key): the user rarely needs to type a
    // protocol explicitly on a phone (almost every field defaults to https anyway), so the two keys merged
    // into one - primary label "www.", the protocol only ever reached via its own long-press popup above -
    // freeing the width for a full-size space key again instead of D-143's own drastic shrink, addressing
    // the actually far more common case (typing a search query, not a URL) directly. Mirrors D-158's own
    // "conserve the row's total weight, don't grow it" pattern: the merged key plus space add up to exactly
    // what the old protocol + www + space keys did (2.5 + 1.5 + 1 = 5 = 1.8 + KeyProportions.SPACE_WEIGHT).
    private const val URL_WWW_KEY_WEIGHT = 1.8f
    
    /**
     * D-645: the comma corner - the recipient separator between several addresses in one To-field,
     * the one character the email row never had. The single RIGHT corner of the `@` key: a straight
     * long-press release commits it directly, no popup (the D-634 `!`-key form - the fastest
     * gesture the grammar offers). Deliberately on ONE key only: the round's first shape put it on
     * both email keys and the user pulled the redundancy back ("Das Komma ist jetzt redundant auf
     * At und Minus") - the dash key's left corner went to the plus instead.
     *
     * This supersedes D-499's own call within the @ popup: `,` (with `:` `;`) left that popup as
     * "outright nonsense in an email address" - true inside ONE address, wrong for the field that
     * carries several of them (the user's own correction, 2026-12-10). `:` `;` stay out everywhere.
     */
    const val EMAIL_COMMA_ALT = ","
    
    /**
     * D-645: the dash key's LEFT-corner glyph - the plus sign of plus-addressing
     * (`user+tag@provider.com`, D-158's own rationale for the popup entry it replaces). The
     * semantics the user settled on: the minus key owns the address punctuation (`-` tap,
     * `+`/`_` as its corners), the `@` key the address and its separator.
     */
    const val EMAIL_PLUS_ALT = "+"
    
    /**
     * D-645: the email-mode dash key's long-press popup - the D-526 straddle
     * `[leftCorner, rightCorner]`, every cell a visible corner glyph on the key (the user's call:
     * "alle Zeichen sichtbar"): the plus as the LEFT corner (one slide left, replacing the comma
     * that first lived here and moved to the @ key alone) and the underscore as the RIGHT corner -
     * the release default, so a straight long-press release still commits `_` exactly as before
     * this round. The key's tap stays the minus.
     */
    val EMAIL_DASH_ALTERNATIVES = listOf(EMAIL_PLUS_ALT, "_")
    
    // D-158: the new dash key is funded from the space key's own width, unlike D-143's protocol/www keys
    // (which grew the row overall) - the row's total weight matches the ordinary bottom row's exactly
    // (1.4 + 1.8 = 3.2 = KeyProportions.SPACE_WEIGHT, the pinned space weight), just redistributed between the two keys.
    private const val EMAIL_DASH_KEY_WEIGHT = 1.4f
    private const val EMAIL_SPACE_WEIGHT = 1.8f
    
    /** D-90: the π key's own corner hint. */
    private const val PI_HINT = "π"
    
    /** D-99: the π key's long-press popup - the Greek letters, alongside π itself. Also reused by the
     *  calculator page's own π key ([SymbolLayout]), which carries the identical popup (§29 follow-up). */
    val PI_ALTERNATIVES = listOf(PI_HINT, "α", "β", "γ", "δ", "λ", "ω")
    
    /** The o key's own corner hint (the umlaut). */
    private const val O_HINT = "ö"
    
    /** §29 follow-up: the o key's long-press popup - ö plus Ø, the German shorthand for "Durchschnitt"
     *  (average) - chosen as the most intuitive host since Ø is visually a stylised O. */
    private val O_ALTERNATIVES = listOf(O_HINT, "Ø")
    
    /** D-336: the a key's own corner hint (the umlaut). */
    private const val A_HINT = "ä"
    
    /** D-336/D-341: the a key's long-press popup - ä plus the Nordic æ/å ligatures and the French à. */
    private val A_ALTERNATIVES = listOf(A_HINT, "æ", "å", "à")
    
    /** D-336: the e key's own corner hint (the currency symbol). */
    private const val E_HINT = "€"
    
    /** D-336: the e key's long-press popup - € plus the four common French diacritic variants. */
    private val E_ALTERNATIVES = listOf(E_HINT, "é", "è", "ê", "ë")
    
    /**
     * D-497: separates one letter's long-press variants inside a pack hints value (`e=ę,ė` builds the
     * `e` key a two-cell popup). Kept in sync with LetterHints.VARIANT_SEPARATOR, the data layer's
     * normative definition - a local constant because the dependency must not run keyboard -> settings
     * (it runs the other way: the settings layer already builds on this package).
     */
    const val HINT_VARIANT_SEPARATOR = ','
    
    /**
     * L-05 / C-08: default AltGr-style secondary symbols on selected letters - since D-512 these are the
     * reform's RIGHT corners (the release defaults) of the German base map. Exposed so the settings layer
     * can offer it as the reset baseline and as the fallback whenever a language has no hint set of its
     * own (D-281). The reform's LEFT corners live separately in [BASE_LEFT_CORNERS]. D-605: `f` releases
     * `*` (its ƒ moved to the left corner), `g` carries the redundant `-` and `v` the redundant `/`
     * (both also live in the comma popup), and beyond that `b`/`m` keep no base right corner: `b` stays
     * freed entirely (its `*` lives on the reformed digit row, §2.5), `c` carries no right corner at all
     * (its `+` is the left one, [BASE_LEFT_CORNERS]) and `m`'s `)` is its left corner.
     */
    val DEFAULT_LETTER_HINTS = mapOf(
        'q' to "@", 'e' to E_HINT, 'h' to "#",
        // D-512 §3: the d key's release default moves from ° to $ (° becomes its left corner).
        // D-523: a brief D-520 attempt made this corner the system region's currency slot; reverted -
        // the d key is back to the reform's exact °|$ arrangement, and the currency lives on the
        // special-characters page's own $ key ([SymbolLayout]).
        'd' to "$",
        // D-90: the math-symbol hint on p, alongside the original AltGr-style set above.
        'p' to PI_HINT,
        // D-96: × stays on x (§2.10's accepted ×÷ split - × here, ÷ on the digit row's 7-middle).
        'x' to "×",
        // D-605: * is f's release default - no longer semantically derivable, deliberately
        // frequency-driven; the ƒ (the function symbol) moves to f's LEFT corner in exchange, and
        // the star leaves s's left corner with the same round (s releases its ß directly again).
        'f' to "*",
        // D-521: the ampersand redundant to the number row's 7-right-corner (& stays there as the
        // release default; the k key keeps it reachable when C-09 hides the row). A language pack
        // owning k (pl %, cs %, ...) keeps its own letter as the release default - the universal
        // base symbol appends to its popup instead, per the standing union-merge rule.
        'k' to "&",
        'a' to A_HINT, 'o' to O_HINT, 'u' to "ü", 's' to "ß",
        // D-512 §2.6: ñ is the universal right corner of n on every Latin language (its ( is the left one).
        'n' to "ñ",
        // D-605: minus redundant to the comma popup (which keeps it, as does the digit row's 6-left).
        // A pack owning g (fr œ, tr ğ, lv ģ, uz gʻ) keeps its letter as the release default - the
        // base symbol appends to its popup per the standing union-merge rule.
        'g' to "-",
        // D-605: slash redundant to the comma popup (and the digit row's 7-left), v having been freed
        // since the reform - no overlay pack owns v (az's own data rides replace semantics, §2.12).
        'v' to "/"
    )
    
    /**
     * D-512: the reform's LEFT corners of the Latin letters page - fixed per key (§3): the d key's °
     * (its release default moved to $), the n key's ( beside the universal ñ, the m key's ) (the one
     * corner it has - a lone left corner is the release default, so m commits `)`), and since D-605
     * the f key's ƒ (beside its new * release default - the star left s's corner with the same round)
     * and the c key's + (the former first-third-row-key slot's symbol, now a per-letter corner: on a
     * key with no pack letter - German/English c - the lone left corner is the release default and
     * commits `+` directly, while a pack letter (fr ç, cs č, tr ç, pl ć...) keeps its right corner/
     * release default with the + as the popup's first cell). Scoped to the two Latin geometries
     * ([rows] and [AzertyLayout], which pass it explicitly): the non-Latin layouts receive only the
     * reformed digit row (§2.12), not the letters-page corners.
     */
    val BASE_LEFT_CORNERS = mapOf('d' to "°", 'n' to "(", 'm' to ")", 'f' to "ƒ", 'c' to "+")
    
    /**
     * D-727/D-728: the square, curly and angle brackets in the popups of `n` and `m`, nearest to the round bracket first. They belong to
     * the left corner, so they stay whatever letter a language pack puts on the key.
     */
    private val LEFT_CORNER_EXTRAS = mapOf("(" to listOf("[", "{", "<"), ")" to listOf("]", "}", ">"))
    
    /** D-727: opening brackets extend a popup to the left, closing ones to the right. */
    private val BRACKET_SIDES = mapOf(
        "[" to PopupSide.LEFT, "{" to PopupSide.LEFT, "<" to PopupSide.LEFT,
        "]" to PopupSide.RIGHT, "}" to PopupSide.RIGHT, ">" to PopupSide.RIGHT
    )
    
    /**
     * D-522: the `^` carried as the left corner of the caret slot - the top-row key sitting under the
     * digit row's 6 (the reform's remaining geometry-stable letter slot after D-605 retired the +
     * slot: `z` QWERTZ, `y` QWERTY, `y` AZERTY). Redundant to the number row's 6-right-corner `^` (C-09's
     * hidden-row motivation, the same reasoning as D-521's `&`): the slot adds the LEFT corner, so a
     * language letter owning the right corner (fr â, cs ž, pl ż...) keeps it as the release default,
     * while a key with no right corner (German/English z/y) makes the lone left corner its release
     * default. A slot, not a per-letter assignment - the same screen-stable reasoning §2.8 recorded.
     */
    const val CARET_SLOT_LEFT_CORNER = "^"
    
    /** D-522: the top-row position of the caret slot - directly under the number row's 6. */
    private const val CARET_SLOT_POSITION = 5
    
    /**
     * D-512: the letters page's popup couplings as explicit per-key data (replacing the five hardcoded
     * when-equals branches) - each entry arms on the letter still carrying its DEFAULT right-corner hint,
     * so a pack that reassigns the key keeps its own single-symbol/variant long-press (the D-99 invariant,
     * D-301's no-override lesson). The values are the popup EXTRAS only (the arming hint itself is always
     * part of the assembled list: first on a centred key, last on a dual-corner one).
     */
    private val BASE_HINT_EXTRAS = mapOf(
        'p' to (PI_HINT to PI_ALTERNATIVES.drop(1)),
        'o' to (O_HINT to O_ALTERNATIVES.drop(1)),
        'a' to (A_HINT to A_ALTERNATIVES.drop(1)),
        'e' to (E_HINT to E_ALTERNATIVES.drop(1))
    )
    
    /**
     * Builds the keyboard for the given configuration.
     * 
     * @param proportions the key-proportion configuration (C-01); defaults to [KeyProportions.DEFAULT]
     * @param showNumberRow whether the persistent number row is included (L-06 / C-09); defaults to true
     * @param letterHints the per-letter secondary-symbol map (L-05 / C-08); defaults to [DEFAULT_LETTER_HINTS]
     * @param qwerty D-106 stage 1: true for the English active language (QWERTY, y/z swapped versus
     *        German); false for German (QWERTZ). Only the two letters' screen position differs - hints,
     *        alternatives and every other key are shared between both variants.
     * @param urlMode D-143: true for a recognised URL-entry field - replaces the bottom row's comma/space/
     *        period trio with [urlBottomRow]; defaults to false (the ordinary bottom row).
     * @param emailMode D-158: true for a recognised email-address field - replaces the bottom row's
     *        comma/space/period trio with [emailBottomRow]; defaults to false. Ignored when [urlMode] is
     *        also true (cannot both apply to the same field in practice).
     * @param locale D-143 / D-158: the system locale [urlBottomRow]'s/[emailBottomRow]'s period key
     *        resolves its TLD popup from ([UrlLocale]); only meaningful when [urlMode] or [emailMode] is
     *        true.
     * @param showApostropheKey D-515: whether the dedicated apostrophe key sits right of `l` (§2.2).
     *        Defaults to true - the reform's shape - while the app's own user-facing default keeps the key
     *        on the English-style QWERTY arrangement only (the view resolves the setting per layout kind,
     *        so a German/AZERTY middle row keeps its canonical length unless the switch is on).
     * @param showEmojiKey D-555: whether the dedicated bottom-row emoji key sits right of the combined
     *        `!?#` key. Defaults to false so every pre-D-555 call site (and test) is unchanged; the
     *        runtime value is the resolved setting (default ON, hidden while C-27 puts the emoji mode
     *        in the combined key's own slot), pushed through the view. The key's width is funded from
     *        the L-02 widening via [KeyProportions.fundedBottomRow] - never from the space bar.
     * @param showDictationHint D-686: whether the enter key carries the dictation corner glyph
     *        ([MIC_HINT]). Defaults to false so every pre-D-686 call site (and test) is unchanged; the
     *        runtime value is the resolved setting AND not a password field (D-650 - dictated text
     *        would land with an external service), pushed through the view. URL/email rows, symbol
     *        pages and the calculator keep their hint-less enters by construction, so the glyph can
     *        never appear there.
     * @return the keyboard as a list of rows, each a list of [Key] from left to right
     */
    fun rows(
        proportions: KeyProportions = KeyProportions.DEFAULT,
        showNumberRow: Boolean = true,
        letterHints: Map<Char, String> = DEFAULT_LETTER_HINTS,
        qwerty: Boolean = false,
        urlMode: Boolean = false,
        emailMode: Boolean = false,
        locale: Locale = Locale.getDefault(),
        showApostropheKey: Boolean = true,
        showEmojiKey: Boolean = false,
        showDictationHint: Boolean = false
    ): List<List<Key>> {
        val result = ArrayList<List<Key>>()
        
        if (showNumberRow) {
            // L-06: persistent number row with shifted-symbol hints.
            result.add("1234567890".map { c -> numberKey(c) })
        }
        
        val topRowLetters = if (qwerty) TOP_ROW_QWERTY else TOP_ROW_QWERTZ
        val thirdRowLetters = if (qwerty) THIRD_ROW_LETTERS_QWERTY else THIRD_ROW_LETTERS_QWERTZ
        result.add(
            topRowLetters.mapIndexed { index, c ->
                // D-522: the top-row key under the 6 carries the caret slot's ^ left corner.
                letterKey(c, letterHints, leftCorners = BASE_LEFT_CORNERS, caretSlot = index == CARET_SLOT_POSITION)
            }
        )
        // D-512 §2.2: the dedicated apostrophe key right of `l`; D-524: `"` is its single corner and
        // the long-press release default (a long-press commits the double quote directly).
        // D-515: gated by [showApostropheKey] - default off for the non-English geometries (the reform's
        // letters-page `'` key is an English arrangement; a German/AZERTY middle row keeps its canonical
        // length unless the user opts in), while the English-style QWERTY arrangement always shows it.
        val middleRow = "asdfghjkl".map { c -> letterKey(c, letterHints, leftCorners = BASE_LEFT_CORNERS) }
        result.add(if (showApostropheKey) middleRow + apostropheKey() else middleRow)
        
        // L-04: the backspace surcharge is taken evenly from the third-row letters.
        val thirdRowLetterWeight = proportions.thirdRowLetterWeight(thirdRowLetters.length)
        result.add(buildList {
            add(Key(label = "⇧", code = KeyCode.SHIFT, weight = proportions.shiftWeight))
            thirdRowLetters.forEachIndexed { index, c ->
                // D-605: the first third-row key's `+` slot (§2.8) is retired - the plus lives on the
                // c key's left corner now ([BASE_LEFT_CORNERS]; c sits at the same third-row position
                // in all three Latin geometries anyway), so the row builds like any other.
                add(letterKey(c, letterHints, leftCorners = BASE_LEFT_CORNERS, weight = thirdRowLetterWeight))
            }
            add(Key(label = "⌫", code = KeyCode.DELETE, weight = proportions.backspaceWeight))
        })
        
        result.add(
            if (urlMode) {
                urlBottomRow(proportions, locale)
            } else if (emailMode) {
                emailBottomRow(proportions, locale)
            } else {
                lettersBottomRow(proportions, showEmojiKey, showDictationHint)
            }
        )
        
        return result
    }
    
    /**
     * D-555: the ordinary letters-page bottom row, shared by every letter geometry ([KeyboardLayout],
     * [AzertyLayout], [GreekLayout], [SerbianLayout], [JcukenLayout], [AzerbaijaniLayout] - their
     * blocks were byte-identical before this became the one shared builder, mirroring
     * [urlBottomRow]/[emailBottomRow]). `!?#` (the D-531 combined key), then - while [showEmojiKey]
     * is on - the dedicated emoji key ([emojiKey]), then the L-02 comma/space/period trio and Enter
     * exactly as always.
     *
     * With the emoji key shown, the comma and full-stop weights come from
     * [KeyProportions.fundedBottomRow] (variant A: the keys give up exactly their surplus above the
     * letter width; the space bar is never touched). With it hidden, the weights are the plain,
     * unfunded C-01 values - the pre-D-555 row, byte-identically.
     *
     * @param proportions the key-proportion configuration (C-01)
     * @param showEmojiKey D-555: whether the dedicated emoji key is shown (the resolved setting;
     *        the C-27=Emoji suppression is resolved by the service before this flag is built)
     * @param showDictationHint D-686: whether the enter key carries the dictation corner glyph
     *        ([MIC_HINT]) - the resolved setting AND not a password field, resolved by the service
     *        before this flag is built (the same discipline as [showEmojiKey]'s C-27 resolution)
     * @return the row as a list of [Key] from left to right
     */
    fun lettersBottomRow(proportions: KeyProportions, showEmojiKey: Boolean, showDictationHint: Boolean = false): List<Key> {
        val funded = if (showEmojiKey) proportions.fundedBottomRow() else null
        return buildList {
            // L-03/D-531: combined special-characters key - drawn `!?#`, tap opens the
            // special-characters page (D-507's emoji mode opens the panel instead);
            // long-press / swipe-up goes straight to the number layer.
            add(Key(label = SYMBOL_KEY_LABEL, code = KeyCode.SYMBOL, hint = SYMBOL_KEY_HINT, weight = proportions.symbolWeight))
            if (funded != null) {
                add(emojiKey(funded.emojiWeight))
            }
            // L-02: comma & full stop widened, space narrowed (the weight the D-638 pin fixes).
            // D-22/D-44/D-499: the comma key carries `/ - , : ; _` as its long-press popup.
            add(charKey(',', alternatives = COMMA_ALTERNATIVES, weight = funded?.commaWeight ?: proportions.commaWeight))
            add(Key(label = "space", code = KeyCode.SPACE, char = ' ', weight = KeyProportions.SPACE_WEIGHT))
            // D-02 / D-22: the full-stop key carries the sentence terminators (. ! ?).
            add(charKey('.', alternatives = PERIOD_ALTERNATIVES, weight = funded?.periodWeight ?: proportions.periodWeight))
            add(
                Key(
                    label = "↵",
                    code = KeyCode.ENTER,
                    hint = if (showDictationHint) MIC_HINT else null,
                    weight = proportions.enterWeight
                )
            )
        }
    }
    
    /**
     * D-555: the dedicated bottom-row emoji key. A plain tap opens the emoji panel through the
     * same one choke point as the extra-row button and the combined key's emoji mode; the key
     * carries no corner hints, no alternatives and no popup - a long-press has no action
     * ([KeyboardLayout.hasLongPressAction] lists [KeyCode.EMOJI] nowhere), and every gesture
     * falls through to the generic branches (up = the extra row, horizontal = the D-19 surface
     * swipe, down = dismiss).
     *
     * @param weight the funded weight from [KeyProportions.BOTTOM_ROW_EMOJI_KEY_WEIGHT]
     * @return the key
     */
    fun emojiKey(weight: Float): Key {
        return Key(label = EMOJI_KEY_LABEL, code = KeyCode.EMOJI, weight = weight)
    }
    
    /**
     * D-143/D-222: the URL-mode bottom row, shared by [KeyboardLayout] and [GreekLayout] (URL entry doesn't
     * depend on the active typing alphabet - both show identical URL keys). Replaces the ordinary
     * comma/space/period trio: `/` takes over the comma key's own primary position - since D-633 with
     * the question mark as its left corner (its own long-press popup opening with the `?` cell, see
     * [URL_SLASH_ALTERNATIVES], the right corner keeping the D-98 more-alternatives triangle); a new
     * `www.` key (§53 [KeyCode.TEXT], its alt popup the everyday protocols, D-222) replaces D-143's own
     * separate `https://` key - typing the protocol explicitly is rare enough on a phone that it does not
     * need a key of its own, so the space key keeps its ordinary, full width instead of D-143's own
     * drastic shrink; the full-stop key's alt popup is a locale-resolved TLD list instead of the ordinary
     * sentence terminators (a URL practically never needs `!`/`?`, see [UrlLocale]).
     * 
     * @param proportions the key-proportion configuration (C-01)
     * @param locale the system locale the period key's TLD popup is resolved from ([UrlLocale])
     * @return the row as a list of [Key] from left to right
     */
    fun urlBottomRow(proportions: KeyProportions, locale: Locale): List<Key> {
        return listOf(
            Key(label = SYMBOL_KEY_LABEL, code = KeyCode.SYMBOL, hint = SYMBOL_KEY_HINT, weight = proportions.symbolWeight),
            textKey("www.", alternatives = URL_PROTOCOL_ALTERNATIVES, weight = URL_WWW_KEY_WEIGHT),
            charKey('/', leftHint = URL_QUESTION_MARK_ALT, alternatives = URL_SLASH_ALTERNATIVES, weight = proportions.commaWeight),
            Key(label = "space", code = KeyCode.SPACE, char = ' ', weight = KeyProportions.SPACE_WEIGHT),
            charKey('.', alternatives = UrlLocale.periodAlternatives(locale), weight = proportions.periodWeight),
            Key(label = "↵", code = KeyCode.ENTER, weight = proportions.enterWeight)
        )
    }
    
    /**
     * D-158: the email-mode bottom row, shared by [KeyboardLayout] and [GreekLayout] (email entry doesn't
     * depend on the active typing alphabet, mirroring [urlBottomRow]'s own reasoning). Replaces the
     * ordinary comma/space/period trio: `@` takes over the comma key's own primary position - since
     * D-645 as the single-corner comma key ([EMAIL_COMMA_ALT]: a straight long-press release commits
     * the recipient separator directly, no popup, the D-634 `!`-key form); the dash key (`-`, tap and
     * underscore release default unchanged) carries the address punctuation as its D-526 corner pair
     * ([EMAIL_DASH_ALTERNATIVES]: the plus-addressing `+` left, the `_` right), funded by narrowing
     * the now less-needed space key; the full-stop key's alt popup is the locale-resolved TLD list
     * [urlBottomRow] uses, plus an email-only `.net` entry ([UrlLocale.emailPeriodAlternatives] -
     * explicitly not shared with URL mode).
     * 
     * @param proportions the key-proportion configuration (C-01)
     * @param locale the system locale the period key's TLD popup is resolved from ([UrlLocale])
     * @return the row as a list of [Key] from left to right
     */
    fun emailBottomRow(proportions: KeyProportions, locale: Locale): List<Key> {
        return listOf(
            Key(label = SYMBOL_KEY_LABEL, code = KeyCode.SYMBOL, hint = SYMBOL_KEY_HINT, weight = proportions.symbolWeight),
            charKey('@', hint = EMAIL_COMMA_ALT, weight = proportions.commaWeight),
            charKey('-', hint = "_", leftHint = EMAIL_PLUS_ALT, alternatives = EMAIL_DASH_ALTERNATIVES, weight = EMAIL_DASH_KEY_WEIGHT),
            Key(label = "space", code = KeyCode.SPACE, char = ' ', weight = EMAIL_SPACE_WEIGHT),
            charKey('.', alternatives = UrlLocale.emailPeriodAlternatives(locale), weight = proportions.periodWeight),
            Key(label = "↵", code = KeyCode.ENTER, weight = proportions.enterWeight)
        )
    }
    
    /**
     * The symbol a long-press on [key] should emit (L-05 / L-06): a character key's default corner glyph
     * (D-509 corner model - the right corner, falling back to the left one where no right corner exists),
     * or null when the key has no secondary or is a control key.
     * 
     * @param key the pressed key
     * @return the secondary symbol to commit on long-press, or null when there is none
     */
    fun longPressSymbol(key: Key): String? {
        return if (key.code == KeyCode.CHAR) key.defaultCornerHint else null
    }
    
    /**
     * Whether holding [key] past the long-press timeout has an action at all: a character or §53 [TEXT]
     * key's single secondary symbol (L-05 / L-06, see [longPressSymbol]), its multi-alternative popup
     * (D-01, two or more [Key.alternatives]), the combined emoji / ?123 key switching to the numeric/symbol
     * layer (L-03), §31's calculator minus key, which flips the sign of the number before the caret
     * instead of committing text - it carries neither a hint nor alternatives, so it needs its own case here -
     * or the Shift key, whose long-press engages Caps Lock (G-06).
     * 
     * @param key the pressed key
     * @return true when a long-press on this key should be scheduled
     */
    fun hasLongPressAction(key: Key): Boolean {
        return ((key.code == KeyCode.CHAR || key.code == KeyCode.TEXT) && (key.defaultCornerHint != null || key.alternatives.size >= 2)) ||
            key.code == KeyCode.SYMBOL ||
            key.code == KeyCode.SHIFT ||
            (key.code == KeyCode.CHAR && key.char == SymbolLayout.MINUS_SIGN)
    }
    
    /**
     * D-99 / §29 follow-up / D-336 / D-512: builds a letter key from the reform's explicit data - the
     * key's RIGHT corner ([letterHints]'s entry, or the first D-497 variant), its LEFT corner
     * ([leftCorners], the reform's per-key map; overridden by [caretSlot] for the `^` slot), and its
     * popup alternatives assembled from that data ([BASE_HINT_EXTRAS]
     * arming on the default hint, pack variants appending after the left corner, the corners themselves
     * forming a dual-corner key's own straddle popup). A letter with no hint and no left corner carries
     * no popup at all - the freed `b` (§2.5; D-605 also freed the former + slot key again).
     *
     * D-523: a brief D-520 attempt routed the system region's currency through this builder as the d
     * key's corner slot; reverted - the d key is the reform's exact °|$ again, and the currency key
     * (same region resolution, same alternating popup) lives on the special-characters page's own `$`
     * position, built by [SymbolLayout] directly.
     *
     * D-497: a hint value carrying [HINT_VARIANT_SEPARATOR]-separated variants (`e=ę,ė` from a
     * language pack's own `hints.tsv`) is a multi-cell popup the same way the data-driven cases above
     * work: first variant = right corner = the popup's first cell on a centred key (which D-44's
     * fallback then pre-selects - the base letter is deliberately not among the variants). On a
     * dual-corner key the variants become the popup's extras between the two corners (D-513's data
     * shape for the s-owning languages). A single-variant value keeps the direct-commit hint behaviour.
     * 
     * D-512: the former five hardcoded hint-equality couplings (`p`=π→Greek letters, `o`=ö→Ø, `a`=ä→æ å à,
     * `e`=€→é è ê ë, `n`=+→ñ) are [BASE_HINT_EXTRAS] now - armed by the same default-hint equality, so a
     * pack that reassigns a key keeps its own long-press (the D-99 invariant); `n`'s old coupling is gone
     * outright (ñ is its right corner now, its `+` moved to the digit row).
     * 
     * D-282/D-510: `p` sits at the row's right edge, where a wide popup runs out of room to grow
     * rightward - handled dynamically by [AdaptKeyboardView.openPopup]'s drift-gated clamp;
     * [PI_ALTERNATIVES] is always passed in its natural, un-reversed order (`π` first).
     * 
     * D-314 / D-336: not private - [AzertyLayout] reuses this directly for its own letter rows, rather
     * than duplicating the special-casing; both Latin geometries pass [BASE_LEFT_CORNERS], while the
     * non-Latin layouts' letter pages stay pre-reform (§2.12). Generalised in D-336 from the top-row-only
     * `topRowKey` into a row-agnostic `letterKey` - the popup set never depended on row position, only on
     * the letter and its hint.
     * 
     * @param caretSlot D-522: true for the geometry's top-row key under the number row's 6 (`z`
     *        QWERTZ, `y` QWERTY, `y` AZERTY) - the reform's remaining slot reasoning, with `^` as the
     *        left corner (redundant to the number row's 6-right-corner `^`). The former `+` slot of
     *        D-512 §2.8 (the first third-row key) was retired by D-605 - the plus is a per-letter
     *        left corner of `c` now, so no third-row slot parameter remains.
     */
    fun letterKey(
        c: Char,
        letterHints: Map<Char, String>,
        leftCorners: Map<Char, String> = emptyMap(),
        weight: Float = 1f,
        caretSlot: Boolean = false
    ): Key {
        val variants = letterHints[c]?.split(HINT_VARIANT_SEPARATOR)
        val hint = variants?.first()
        val leftCorner = when {
            caretSlot -> CARET_SLOT_LEFT_CORNER
            else -> leftCorners[c]
        }
        val extras = variants?.takeIf { it.size >= 2 }?.drop(1)
            ?: BASE_HINT_EXTRAS[c]?.takeIf { it.first == hint }?.second
        val cornerExtras = LEFT_CORNER_EXTRAS[leftCorner].orEmpty()
        // The pre-reform data contract (Key's own KDoc): a size of two or more triggers the popup,
        // otherwise the single default corner glyph applies immediately on long-press - so a lone hint
        // (or a lone left corner, which the default-corner rule covers) stays OUT of the alternatives
        // list and only a genuine multi-cell popup carries explicit data.
        val alternatives = when {
            hint == null && leftCorner != null && cornerExtras.isNotEmpty() -> listOf(leftCorner) + cornerExtras
            hint == null || (leftCorner == null && extras == null) -> emptyList()
            leftCorner != null -> buildList {
                add(leftCorner)
                // D-513 follow-up: a pre-reform installed pack's stale corner duplicate (delta d=° under
                // the new $ base, where the merged hint equals the code-side left corner) must not
                // produce the same glyph twice in one row - extras never repeat a corner, and a hint
                // equal to the left corner collapses into it.
                extras?.filter { it != leftCorner }?.let { addAll(it) }
                addAll(cornerExtras)
                if (hint != leftCorner) {
                    add(hint)
                }
            }
            else -> buildList {
                add(hint!!)
                addAll(extras!!)
            }
        }
        return Key(
            label = c.toString(),
            code = KeyCode.CHAR,
            char = c,
            hint = hint,
            leftHint = leftCorner,
            alternatives = alternatives,
            extraSides = if (cornerExtras.isEmpty()) emptyMap() else BRACKET_SIDES,
            weight = weight
        )
    }
    
    /**
     * D-512 §2.2: the dedicated apostrophe key right of `l` (QWERTY/QWERTZ) / right of `m` (AZERTY).
     * D-524: the corners were `" | '` - the apostrophe on both the key and as its own right corner
     * (so a long-press straight release re-committed the apostrophe the key already types: pointless,
     * and the double quote hung a slide away). Now single-cornered: `"` is the right corner and the
     * release default, so a long-press commits the double quote DIRECTLY (the established single-hint
     * behaviour - no popup, no alternatives list).
     */
    fun apostropheKey(): Key = Key(
        label = "'",
        code = KeyCode.CHAR,
        char = '\'',
        hint = "\""
    )
    
    /**
     * D-314: the top-row entry point - a weight-defaulted delegate to [letterKey], kept so [AzertyLayout]'s
     * own top-row call sites read naturally and stay unchanged. D-522: the caret slot passes through.
     */
    fun topRowKey(
        c: Char,
        letterHints: Map<Char, String>,
        leftCorners: Map<Char, String> = emptyMap(),
        caretSlot: Boolean = false
    ): Key =
        letterKey(c, letterHints, leftCorners, caretSlot = caretSlot)
    
    
    private fun charKey(c: Char, hint: String? = null, leftHint: String? = null, alternatives: List<String> = emptyList(), weight: Float = 1f): Key {
        return Key(label = c.toString(), code = KeyCode.CHAR, char = c, hint = hint, leftHint = leftHint, alternatives = alternatives, weight = weight)
    }
    
    /** §53 / D-143: a key that commits its own multi-character [label] verbatim on a plain tap ([KeyCode.TEXT]). */
    private fun textKey(label: String, hint: String? = null, alternatives: List<String> = emptyList(), weight: Float = 1f): Key {
        return Key(label = label, code = KeyCode.TEXT, hint = hint, alternatives = alternatives, weight = weight)
    }
    
    /**
     * D-511: builds a number-row key per the reform's assignment table (plan §2.3) - a RIGHT corner (the
     * US row, the release default) plus, where assigned, a LEFT corner, with the popup as explicit data
     * in the `[leftCorner, extras…, rightCorner]` straddle order (plan §6): the left corner first, the
     * digit's superscript and specials in the middle, the right corner (pre-selected) last.
     *
     * Right-only digits (`4`/`8`/`9`) keep exactly the pre-reform popup shape `[corner, superscript]`
     * (D-105), with the right corner pre-selected by the ordinary index-0 fallback. D-727/D-728: `9` has `<`, `{` and `[` ahead of its corner,
     * `0` has `]`, `}` and `>` behind its superscript.
     *
     * D-382/D-417 kept: `2`'s apostrophe sits ahead of the superscript, its subscript `₂` last
     * (`" ' ² ₂ @`). D-498 kept: `7` still carries the backslash, now with the middle `÷` inserted
     * ahead of it (`/ ÷ \ ⁷ &`). D-282's popup-time handling was replaced by D-510's drift-gated clamp;
     * the data here is always in its natural order.
     *
     * D-314/D-498: not private - every dedicated layout's number row delegates here (their local copies
     * already documented themselves as "identical treatment" to this one), so the six number rows stay
     * byte-identical by construction instead of by six synchronized edits. §2.12: the non-Latin layouts
     * (Greek, Jcuken, Serbian, Azerbaijani) receive the reformed row too - no pinning.
     */
    fun numberKey(c: Char): Key {
        val right = requireNotNull(NUMBER_RIGHT_HINTS[c]) { "no right corner assigned for digit $c" }
        val left = NUMBER_LEFT_HINTS[c]
        val superscript = requireNotNull(NUMBER_SUPERSCRIPTS[c]) { "no superscript assigned for digit $c" }
        val extras = when (c) {
            '2' -> listOf("'", superscript, "₂")
            '7' -> listOf("÷", "\\", superscript)
            '0' -> listOf(superscript, "]", "}", ">")
            else -> listOf(superscript)
        }
        val alternatives = when {
            left != null -> listOf(left) + extras + right
            c == '9' -> listOf("<", "{", "[", right) + extras
            else -> listOf(right) + extras
        }
        return Key(
            label = c.toString(),
            code = KeyCode.CHAR,
            char = c,
            hint = right,
            leftHint = left,
            alternatives = alternatives,
            extraSides = if (c == '0') BRACKET_SIDES else emptyMap()
        )
    }
}
