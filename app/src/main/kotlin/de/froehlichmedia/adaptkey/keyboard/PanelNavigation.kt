// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

/**
 * D-507: what the bottom-row combined key's slot carries - three mutually exclusive functions, chosen by
 * one setting (the user's own decision: a single enum instead of two coupled booleans, so the impossible
 * "both at once" state structurally cannot exist and no cross-setting dependency wiring is needed).
 * 
 * D-531: the symbol mode's key is the `!?#` special-characters-page toggle now - the number layer itself
 * is only needed for genuinely numeric input (number/date/phone fields, which open it automatically),
 * so the letters page's own key leads to the special-characters page instead.
 * D-635 (user decisions, 2026-12-08): the special-characters page's own key is its `ABC` return to
 * letters, and the number layer's one manual route is the combined key's long-press (the user kept it
 * deliberately: "kann mal praktisch sein") - the up-swipe retired with the D-19 swipe cycle, which is
 * two-part since D-635 (letters <-> special-characters page).
 *
 * The stored values are `off` / `symbol` / `emoji` - keep them in sync with `arrays.xml`
 * (`d507_combined_key_values`). Declared with "off" first (the standing rule for pick-one settings),
 * default [SYMBOL] (the behaviour every install has always had - nobody sees a change until the setting
 * is touched).
 */
enum class CombinedKeyMode {
    
    /** The key is drawn blank and inert, its slot kept (D-59's original hidden treatment). */
    OFF,
    
    /** The key is the plain `?123` numeric/symbol-layer toggle - the default, and the only mode in which the symbol pages' `ABC` keys exist. */
    SYMBOL,
    
    /** The key opens the emoji panel (the same surface the §48 extra-row button opens; that button stays, deliberately redundant). */
    EMOJI;
    
    companion object {
        
        val DEFAULT = SYMBOL
        
        /**
         * Resolves a stored preference value, tolerating case and unknown/blank input (falls back to
         * [DEFAULT], so a corrupt stored value cannot leave the setting invalid).
         */
        fun fromKey(key: String?): CombinedKeyMode {
            if (key.isNullOrBlank()) {
                return DEFAULT
            }
            return entries.firstOrNull { it.name.equals(key.trim(), ignoreCase = true) } ?: DEFAULT
        }
    }
}

/**
 * Pure transition policy for the combined emoji / special-characters key and its surrounding "back"
 * affordances (L-03). D-531: the page chain is letters -(!?#)-> special-characters page -(?123)->
 * number layer -(ABC)-> letters; the D-19 swipe cycle visited the same pages in the same order, so
 * the gesture was simply the fast-forward of the key path.
 * D-635 (user decisions, 2026-12-08): the number layer left the chain and the cycle - the chain is
 * letters -(!?#)-> special-characters page -(ABC)-> letters, the D-19 swipe is its two-part
 * fast-forward, and the number layer stays reachable only by auto-open and the combined key's
 * long-press (the kept manual shortcut).
 */
object PanelNavigation {
    
    /** D-531: the special-characters page - the combined key's tap destination from the letters page. */
    const val SPECIAL_KEYS_PAGE = 2
    
    /**
     * A tap on the combined key. D-531: from the letters page it opens the special-characters page
     * (the reform's re-scoping: the number layer is reserved for genuinely numeric fields, which
     * open it themselves, so the letters page's own key leads to the special characters instead) -
     * the `[InputSurface.EMOJI]` return value goes through the ordinary [InputSurface] switch, so
     * `AdaptKeyService`'s one [InputSurface] choke point (panel visibility, the D-472 return button,
     * and D-507's extra-row auto-open) handles every entry point identically. From a symbol page the
     * key does not exist (that slot carries the `?123`/`ABC` keys there); the letters fallthrough is
     * defensive only.
     * 
     * [CombinedKeyMode.OFF] never dispatches (the key is hidden then); it falls through to the ordinary
     * toggle purely so the function stays total.
     * 
     * @param current the currently shown surface
     * @param mode what the combined key's slot currently carries
     * @return the surface/page to switch to
     */
    fun onCombinedKeyTap(current: InputSurface, mode: CombinedKeyMode = CombinedKeyMode.SYMBOL): Page {
        if (mode == CombinedKeyMode.EMOJI) {
            return Page(InputSurface.EMOJI, 1)
        }
        return if (current == InputSurface.LETTERS) {
            Page(InputSurface.SYMBOLS, SPECIAL_KEYS_PAGE)
        } else {
            Page(InputSurface.LETTERS, 1)
        }
    }
    
    /**
     * D-635: a long-press on the combined key switches straight to the numeric layer - the number page
     * (the calculator page the reform reserved for genuinely numeric input). The user kept this one
     * manual route onto the number layer deliberately ("kann mal praktisch sein") while the D-19 cycle
     * and the up-swipe let go of the page (2026-12-08): it is now the only way an ordinary field ever
     * shows the number layer on purpose.
     * 
     * @return the [InputSurface.SYMBOLS] page 1
     */
    fun onSwitchToSymbols(): Page = Page(InputSurface.SYMBOLS, 1)
    
    /**
     * A visible surface/page in the D-19 horizontal-swipe cycle. The emoji panel is deliberately not
     * part of the swipe cycle (it is reached by tapping the combined key in its emoji mode, or the
     * extra-row button).
     * 
     * @property surface the input surface to show
     * @property symbolPage the numeric/symbol page (only meaningful when [surface] is [InputSurface.SYMBOLS])
     */
    data class Page(val surface: InputSurface, val symbolPage: Int)
    
    // D-19/D-531: letters -> special-characters page (2), cycled by a full-field horizontal swipe -
    // the same chain the keys build (letters `!?#` -> page 2's `ABC`), so a swipe is simply the
    // fast-forward of the button path. D-635 (user decision): the number layer left the cycle - the
    // swipe now toggles letters <-> special-characters page only, exactly the user's original request
    // ("den Seitenwechsel nur zwischen Haupt- und Special-Page ermöglichen").
    private val SWIPE_CYCLE = listOf(
        Page(InputSurface.LETTERS, 1),
        Page(InputSurface.SYMBOLS, SPECIAL_KEYS_PAGE)
    )
    
    /**
     * The surface/page a D-19 horizontal swipe moves to. A right swipe ([forward] true) advances through
     * [letters → special-characters page] and wraps; a left swipe goes back. The emoji surface is treated
     * as the letter view (its own tap affordance leaves it), so a swipe from emoji lands on the
     * special-characters page. D-635: the number layer is outside the cycle now - a swipe from it
     * follows its own exit affordance: backward returns to letters (its `ABC`'s destination), forward
     * continues on to the special-characters page.
     * 
     * @param current the currently shown surface
     * @param symbolPage the current numeric/symbol page (used only when [current] is [InputSurface.SYMBOLS])
     * @param forward true for a right swipe (next), false for a left swipe (previous)
     * @return the surface/page to switch to
     */
    fun swipePage(current: InputSurface, symbolPage: Int, forward: Boolean): Page {
        // D-635: the auto-opened/long-pressed number layer sits outside the two-part cycle - it is
        // handled explicitly instead of being folded into the letter view (which would send a backward
        // swipe around the wrap to the special page, against the layer's own ABC logic).
        if (current == InputSurface.SYMBOLS && symbolPage != SPECIAL_KEYS_PAGE) {
            return if (forward) Page(InputSurface.SYMBOLS, SPECIAL_KEYS_PAGE) else Page(InputSurface.LETTERS, 1)
        }
        val normalised = if (current == InputSurface.EMOJI) InputSurface.LETTERS else current
        val index = SWIPE_CYCLE.indexOfFirst { it.surface == normalised }.coerceAtLeast(0)
        val size = SWIPE_CYCLE.size
        val next = if (forward) (index + 1) % size else (index - 1 + size) % size
        return SWIPE_CYCLE[next]
    }
}
