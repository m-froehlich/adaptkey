// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

/**
 * The functional category of a key. Char keys carry an actual [Key.char];
 * the remaining values are control keys handled by the service.
 */
enum class KeyCode {
    CHAR,
    SHIFT,
    DELETE,
    ENTER,
    SPACE,
    SYMBOL,
    
    /**
     * L-03: the "ABC" keys on the symbol pages, returning to the letter view (page 1's column key,
     * and - since D-635 - page 2's own back key, which was the `?123` hop on to the number layer
     * before the number layer left the manual chain).
     */
    LETTERS,
    
    /**
     * D-555: the dedicated bottom-row emoji key right of the combined `!?#` key (letters surface
     * only, setting-gated, default on) - a plain tap opens the emoji panel through the same one
     * choke point the extra-row button and the combined key's emoji mode (C-27) already drive.
     * No long-press action, no gestures of its own (everything falls through generically).
     */
    EMOJI,
    
    /**
     * §53 (D-103/D-104): a key whose tap commits a literal multi-character [Key.label] verbatim (e.g. the
     * calculator page's `sin`/`deg` keys) - unlike [CHAR], which is limited to a single [Key.char].
     */
    TEXT
}

/** D-727: the side of the corner pair a popup cell is placed on. */
enum class PopupSide { LEFT, RIGHT }

/**
 * A single immutable key description.
 *
 * @property label the primary glyph drawn on the key
 * @property code the functional category, see [KeyCode]
 * @property char the character emitted for [KeyCode.CHAR] keys, otherwise null
 * @property hint the key's RIGHT corner glyph (L-05 / L-06) - the long-press secondary and, while it is
 *           present, the release-default corner of the D-509 corner model. During the Alt-Belegungs-Reform
 *           migration (D-509..D-512) this legacy property stays exactly what it always was; every existing
 *           key is still right-corner-only.
 * @property leftHint D-509: the key's LEFT corner glyph - the second half of the corner pair, drawn at the
 *           key's left edge and committed on long-press release only where no right corner exists (see
 *           [defaultCornerHint]). null on every key until the reform's data phases fill it.
 * @property alternatives the ordered secondary alternatives shown in the D-01 long-press popup (most
 *           common first, which is pre-selected); a size of two or more triggers the popup, otherwise
 *           the single default corner glyph is applied immediately on long-press
 * @property alternatingPopup D-520: the popup is the currency key's alternating arrangement - the
 *           anchor cell (the first entry past the key's own left corner, if any) is kept centred
 *           directly over the host key with the remaining cells alternating left/right around it,
 *           and NO cell is pre-selected: the key's own release default ([defaultCornerHint], or -
 *           corner-less - the key's own symbol) is deliberately not among the cells, so a straight
 *           long-press release commits it, while a slide commits whichever cell the finger
 *           reached. Only the special-characters page's currency key sets this.
 * @property extraSides D-727: the popup cells of a dual-corner key that keep to one side of the corner pair instead of
 *           alternating; they move to the other side only where theirs has no room
 * @property specialStyling D-527: whether the key wears the special function-key styling (the muted
 *           background every non-[KeyCode.CHAR] key gets - Shift, ABC, the calculator's sin/deg, the
 *           URL/email keys). The special-characters page's currency key is a §53 [KeyCode.TEXT] key
 *           but an ordinary symbol key in role, so it opts out and paints like any character key.
 * @property weight relative horizontal weight within its row; drives the configurable key proportions (L-02 / L-04, C-01)
 * @property idSuffix D-716: tells a key apart from another one with the same character on the same page, see [BLOCK_SUFFIX] and
 *           [RIGHT_SUFFIX]; empty for every other key
 */
data class Key(
    val label: String,
    val code: KeyCode,
    val char: Char? = null,
    val hint: String? = null,
    val leftHint: String? = null,
    val alternatives: List<String> = emptyList(),
    val alternatingPopup: Boolean = false,
    val extraSides: Map<String, PopupSide> = emptyMap(),
    val specialStyling: Boolean = true,
    val weight: Float = 1f,
    val idSuffix: String = ""
) {
    
    /** D-716: whether the key belongs to the number block of a wide keyboard. */
    val isBlockKey: Boolean
        get() = idSuffix == BLOCK_SUFFIX
    
    /**
     * D-509 corner model: the glyph a plain long-press release commits - the RIGHT corner ([hint]) when
     * the key carries one, otherwise the LEFT corner ([leftHint]) - one rule for every layout: the right
     * corner is always the default, a lone left corner becomes it by fallback. null when the key has no
     * corner at all. Behaviour-identical today (every existing key is right-corner-only); the reform's
     * later phases (D-511/D-512) are what first puts a left-only key on a layout.
     */
    val defaultCornerHint: String?
        get() = hint ?: leftHint
    
    /**
     * Stable identifier used to key the personal offset model (T-03). Char keys are keyed by their
     * character, [TEXT] keys by their (unique-per-layout) label, control keys by their [KeyCode] name.
     * Unique within a single layout.
     */
    val id: String
        get() = when {
            code == KeyCode.CHAR && char != null -> "c:$char"
            code == KeyCode.TEXT -> "t:$label"
            else -> code.name
        } + idSuffix
    
    companion object {
        
        /** The keys of the number block. */
        const val BLOCK_SUFFIX = "@block"
        
        /** The space bar of the right half. */
        const val RIGHT_SUFFIX = "@right"
    }
}
