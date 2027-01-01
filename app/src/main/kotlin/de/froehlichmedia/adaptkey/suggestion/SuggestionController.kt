// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.suggestion

/**
 * Applies the suggestion-bar policy from the specification, free of any Android dependency so it
 * can be unit-tested on the JVM:
 * 
 * - S-01: at most [SuggestionConfig.maxSuggestions] entries, sorted by descending score; the most
 *   probable appears at the far left.
 * - S-02: the word exactly as typed is never offered (the only exception is the S-06 verbatim chip).
 * - S-03: while the user is actively typing ([update]), already-visible entries keep their position
 *   and newly appearing candidates are appended at the right; no reordering happens.
 * - S-04: reordering by probability happens only on [resort], which the host calls after the
 *   configured input pause.
 * - S-06: when an autocorrect is pending, a verbatim "keep as typed" chip is pinned at the far left,
 *   exempt from stabilisation, followed by the proposed replacement. D-618: surfacing the verbatim
 *   chip itself is switchable ([SuggestionConfig.showVerbatimChip], default on) - off hides only the
 *   verbatim chip; the replacement preview stays pinned either way.
 */
class SuggestionController(private val config: SuggestionConfig) {
    
    /** The display category of a bar entry. */
    enum class Kind {
        NORMAL,
        VERBATIM,
        
        /** D-36: a direct-paste chip showing (a preview of) the clipboard; tapping it pastes. */
        CLIPBOARD,
        
        /** D-266: a preview of just the clipboard's first line; tapping it commits that line only,
         * directly (not the native paste action [CLIPBOARD] uses, which cannot paste a mere substring). */
        CLIPBOARD_FIRST_LINE,
        
        /** D-266: a preview of the first plausible "code" token found in the clipboard (via
         * [de.froehlichmedia.adaptkey.suggestion.ClipboardExtraction.firstCode]); tapping it commits that
         * token only, directly, exactly like [CLIPBOARD_FIRST_LINE]. */
        CLIPBOARD_FIRST_CODE,
        
        /** D-142: a saved username/email/domain-completion value in a recognised login field; tapping it
         * commits [DisplayItem.word] verbatim (never §6-capitalised) and reinforces it in the credential
         * store, never the ordinary dictionary. Built and pushed directly to the suggestion bar, bypassing
         * this class's own [update]/[displayed] (S-03 position stabilisation is for smoothing prose-typing
         * suggestion flicker; a short, freshly-ranked credential list has no need for it), mirroring how
         * [CLIPBOARD] is already handled. */
        CREDENTIAL,
        
        /** D-247: a "Gelernt: X" confirmation, shown once right after [DisplayItem.word] was just promoted
         * to the learned dictionary (D-37) - purely informational plus a drag target (see
         * `SuggestionBarView`'s own two-zone "Vergessen"/"Verbieten" drag), never committed by a tap. Built
         * and pushed directly to the suggestion bar, pinned ahead of the ordinary predictions, bypassing
         * this class's own [update]/[displayed] the same way [CLIPBOARD]/[CREDENTIAL] already do. */
        LEARNED,
        
        /** B-03/D-289: a previously-learned hyphen-joined compound (e.g. "Trogata-Team") matching the
         * current composing prefix; tapping it commits [DisplayItem.word] verbatim (already correctly
         * cased, exactly as learned - never re-run through the ordinary §6 pipeline, which assumes a
         * single, plain word). Built and pushed directly to the suggestion bar, pinned ahead of every
         * ordinary suggestion (never ranked by score against them - see the design discussion this
         * implements for why), the same "built outside SuggestionController" shape [CREDENTIAL]/[LEARNED]
         * already use. */
        COMPOUND,
        
        /** D-317: a live emoji-search match (L-03) - [DisplayItem.text] and [DisplayItem.word] are both
         * the emoji itself; tapping it commits the emoji and leaves search mode. Built and pushed directly
         * to the suggestion bar from the local search buffer, bypassing this class's own [update]/
         * [displayed] entirely, the same "built outside SuggestionController" shape [CREDENTIAL]/[LEARNED]
         * already use - there is no composing token to rank these against. */
        EMOJI_SEARCH_RESULT,
        
        /** D-318: pinned first, ahead of every [EMOJI_SEARCH_RESULT] - shows the emoji-search query typed
         * so far (D-317's capture buffer has no on-screen representation of its own otherwise, reported as
         * "typing into nothing"). Purely informational, like [LEARNED]; a tap does nothing. */
        EMOJI_SEARCH_QUERY,
        
        /** D-346: a placeholder "…" shown when the bar would otherwise be empty and a deferred/background
         * fuzzy search is still in flight, so the user knows the keyboard is still looking. Purely
         * informational; a tap does nothing. Replaced by real results (or an empty bar) once the search
         * completes. */
        LOADING,
        
        /** D-414-followup: a magnet chip shown when the bar would otherwise be empty and a word genuinely
         * touches the caret (composing empty) that could be reclaimed into composing (D-62) - migrated from
         * the extra row's own dedicated button, which required an extra swipe-up to reach and only ever
         * reflected its own enabled/disabled state, not a true visibility toggle. Tapping it performs the
         * same unconditional, suppression-bypassing, immediate reclaim the button used to. Built and pushed
         * directly to the suggestion bar, the same "built outside SuggestionController" shape [LOADING]/
         * [COMPOUND] already use. */
        RECLAIM,
        
        /** D-488: the blacklist confirmation chip ("❗ Blacklist: X") - the bar's full takeover while a
         * [BlacklistConfirmation] is pending. Tapping it confirms the blacklist; dragging it down into
         * the keyboard area rejects it (never a G-03 dismiss - a down-drag starting on this chip is
         * always the reject, see `SuggestionBarView`); ignoring it (typing on, a field change) rejects
         * too. Nothing is ever written to the blacklist until the tap. Built and pushed directly to the
         * suggestion bar by the service, bypassing this class's own [update]/[displayed] the same way
         * every other pinned special chip does. */
        BLACKLIST_CONFIRM,
        
        /** D-606: the "Groß gelernt: X" confirmation chip - the bar's full takeover while a
         * [LearnedCasingConfirmation] is pending, mirroring [BLACKLIST_CONFIRM]'s slot precedence with
         * the opposite polarity: the learned entry was already written when the chip armed (write-first),
         * so tapping it - or typing past it, or a field change - keeps the entry, and only the drag-down
         * into the keyboard area rejects it (unlearn + casing-scoped veto, never the folded blacklist).
         * Built and pushed directly to the suggestion bar by the service, bypassing this class's own
         * [update]/[displayed] like every pinned special chip. */
        LEARNED_CAPS_CONFIRM,
        
        /** D-404-followup: one casing variant of a §6-rule-5-ambiguous noun (`CapitalisationEngine.
         * isAmbiguousCasing` - "Weg" `NOUN,OTHER`), e.g. "Weg"/"weg". Built and pushed directly to the
         * suggestion bar - never routed through [update]/[displayed]'s own capitalisation-at-render step
         * ([DisplayItem.word] already carries its own deliberately forced casing; re-running it through
         * `capitalise()` would always collapse both variants back to the same, ambiguous-default-lowercase
         * result, since that function derives purely from typing context, never from what a candidate word
         * already carries). Tapping it commits [DisplayItem.word] verbatim, exactly as shown - never
         * re-capitalised, the same "already correctly cased" contract [COMPOUND] uses. */
        AMBIGUOUS_CASE,
        
        /** D-401: the space-bar cursor/selection-control gesture's own short explanation text, shown for as
         * long as the gesture stays armed - purely informational, like [LOADING]; a tap does nothing. Built
         * and pushed directly to the suggestion bar, the same "built outside SuggestionController" shape
         * [LOADING]/[EMOJI_SEARCH_QUERY] already use - there is no composing token to rank it against. */
        CURSOR_CONTROL_HINT,
        
        /** D-401-followup: a green checkmark chip shown alongside [CURSOR_CONTROL_HINT] - an explicit,
         * discoverable way to end the gesture on tap, since the user reported the gesture-only ways to end
         * it (waiting out the lift-grace window, or releasing a Stage 2 drag) were not obvious on their own. */
        CURSOR_CONTROL_DONE,
        
        /** D-516/G-09: the glide stroke's pinned live top candidate, first in the bar for the stroke's
         * duration (the plan's S-01/S-06 alternate-content precedence, pushed directly past
         * [update]/[displayed] like every other takeover). Purely informational: the finger that owns
         * the stroke cannot tap it, and a stale tap after the release must not re-commit anything -
         * the released word's alternates are ordinary [NORMAL] chips. */
        GLIDE_CANDIDATE,
        
        /** D-657: a just-typed digit run (or its dot spelling, "08.25") sitting directly before the
         * caret with no delimiter typed, reformatted into a clock time ("0825" -> "08:25 Uhr"). The
         * suffix variant, shown in the ordinary chip colour - [TIME_COMPLETION_BARE]'s twin. Built and
         * pushed directly to the suggestion bar at the digit-commit gate (the showCursorControlHint
         * shape - the chips are not representable through [update]/[displayed], which only ever render
         * NORMAL/VERBATIM entries), deliberately NOT in the host's stale-bar set: the chips act on
         * committed text, not composing, and the tap re-derives the match before ever touching the
         * document. Tapping it deletes the typed run and commits [DisplayItem.word] verbatim - never
         * re-capitalised (digits have no case), never learned (a time format is not a word). Offer-only
         * by construction: nothing auto-applies, the typed run commits exactly as typed. */
        TIME_COMPLETION,
        
        /** D-657: the suffix-free twin of [TIME_COMPLETION] ("0825" -> bare "08:25") - universal in
         * every language (it only spares the colon), rendered dimmed via the host's kind palette so
         * the two families read as separate groups (the suffix chip first, the bare chip second).
         * Identical tap semantics. */
        TIME_COMPLETION_BARE,
        
        /** D-666: the favorites-delete confirmation chip ("<emoji> · Löschen bestätigen") - the bar's
         * takeover while a favorites-grid long-press has armed one entry's removal (the D-488
         * confirmation shape, wordgetreu the user's own label; one pending entry, never a list).
         * Tapping it removes the entry from the favorites outright - even a seed entry, which
         * returns later as an ordinary count entry if use earns it back. Everything else discards
         * it untouched: every panel tab switch, the panel closing, a field change, any other use
         * of the bar. Built and pushed directly to the suggestion bar by the service, bypassing
         * this class's own [update]/[displayed] like every pinned special chip. Deliberately NOT
         * in the host's stale-bar set: it acts on the favorites store, not on composing text. */
        FAVORITE_DELETE,
        
        /** D-676: pins the clip that was long-pressed in the clipboard history. Like the three below it is built by the service and shown
         * until the panel closes. None of them carries the clip's text in [DisplayItem.word], because taps are logged. */
        CLIP_PIN,
        
        /** D-676: unpins the clip that was long-pressed in the clipboard history. */
        CLIP_UNPIN,
        
        /** D-676: deletes the clip that was long-pressed in the clipboard history. */
        CLIP_DELETE,
        
        /** D-676: confirms that the clipboard history is to be cleared except for the pinned clips. */
        CLIP_CLEAR,
        
        /** D-673: takes back what the proofreading panel has just written into the field. Shown once, until the bar shows anything
         * else; a tap puts the old words back if the text has not changed since. */
        PROOFREAD_UNDO,
        
        /** D-674: the calculator evaluation chip - the one additive chip a committed `=` arms.
         * [DisplayItem.text] shows the insertion preview ("= 46", the whitespace mirrored) or,
         * for a ÷0/∞/NaN term, the localized error message; [DisplayItem.word] carries the
         * formatted result for the tap (empty on the error chip: informational, a tap only
         * dismisses). Built and pushed directly to the suggestion bar by the service, bypassing
         * [update]/[displayed] like every pinned special chip, deliberately NOT in the host's
         * stale-bar set (it acts on committed text, never composing) and re-derived from the
         * live document at every render and every tap ([MathTerm.anchor]) - a stale chip can
         * never commit. The tap inserts the result right after the committed `=`, honoring the
         * whitespace the user typed behind it; nothing is ever withheld (the `=` itself always
         * committed verbatim) and nothing learns. */
        CALC_EVAL,
        
        /** D-559/D-562: the feature-tip takeover chip - the suggestion bar's once-per-feature "look
         * what the app can do" announcement (first entry: the D-559 autocorrect tip), shown after the
         * install's first still-unannounced silent correction. Built by the service from the tip's
         * already-finished text (the onboarding package's ActiveTip carries it) and injected by the
         * ordinary render pipeline as the bar's sole content (the takeover shape [BLACKLIST_CONFIRM]
         * established), never routed through [update]/[displayed] - there is no composing token to
         * rank it against. Purely informational: a tap dismisses the tip and never commits anything
         * (see [word]'s own emptiness). */
        FEATURE_TIP,
        
        /** D-684: a word of the second language, see [SecondLanguageChip]. Inserted by the service, never ranked; a tap commits it as
         * shown and learns nothing. */
        SECOND_LANGUAGE,
        
        /** D-682: the emoji of the word at the caret, see [EmojiChipPlacement]. Inserted by the service, never ranked; a tap replaces an
         * unfinished word and puts the emoji behind a finished one. */
        EMOJI_CHIP,
        
        /** D-677: the text snippet whose shortcut is exactly the word being typed. Inserted by the service in front of everything, never
         * ranked; a tap replaces the word with the text and learns nothing. [DisplayItem.word] stays empty, because taps are logged. */
        SNIPPET
    }
    
    /**
     * A renderable bar entry.
     * 
     * @property text the label to display
     * @property kind whether this is an ordinary suggestion or the verbatim chip (S-06)
     * @property word the word committed when the entry is tapped (the literal typed word for [Kind.VERBATIM])
     * @property pinned D-503: true when this entry came from a pinned n-gram continuation. The host uses
     *           this to exempt the entry from the mid-word casing re-derivation (display and commit both):
     *           [DisplayItem.word] already carries the continuation's canonical casing from
     *           `canonicalWordFor()`, and the typed prefix only *selected* the partner - it says nothing
     *           about its casing (exactly D-440's own "explicitFirstUpper is meaningless for a prediction"
     *           reasoning, extended from the empty-composing case to the pinned one). Purely visual -
     *           click, drag and commit behaviour are exactly [Kind.NORMAL]'s; an amber chip is an
     *           ordinary chip.
     * @property llmDiffStart D-654 M4: the amber diff span's start index in [text]/[word] for the
     *           casus inflection's corrected chips - the common-prefix length of the original window
     *           surface and the LLM-corrected form ("Teufel" -> "Teufels": 6, so the "s" renders
     *           amber while the dict-sourced prefix keeps the ordinary colour), or -1 when no partial
     *           span applies (the refine path's LLM-only words, and a correction with no common
     *           prefix - a full replacement renders all amber, the D-648 whole-chip semantics). A
     *           render-only index beside [fromLlm] - the same D-624 design: [Suggestion] itself stays
     *           origin-free.
     * @property languageLabel D-684: the short label of the word's language, shown small behind it; empty for the active language
     */
    data class DisplayItem(
        val text: String,
        val kind: Kind,
        val word: String,
        val pinned: Boolean = false,
        val fromLlm: Boolean = false,
        val llmDiffStart: Int = -1,
        val languageLabel: String = ""
    )
    
    private var input: String = ""
    private var candidatesByWord: Map<String, Suggestion> = emptyMap()
    private var stableOrder: List<String> = emptyList()
    private var pendingReplacement: String? = null
    
    /**
     * Feeds a fresh keystroke result, preserving the positions of already-visible entries (S-03)
     * and dropping the verbatim duplicate of the input (S-02).
     * 
     * @param input the current composing token
     * @param candidates the raw ranked candidates for [input]
     * @param pendingAutocorrect the replacement an autocorrect would apply on the next delimiter (S-06), or null
     */
    fun update(input: String, candidates: List<Suggestion>, pendingAutocorrect: String?) {
        this.input = input
        this.pendingReplacement = pendingAutocorrect?.takeIf { it != input }
        
        // S-02: never offer the word exactly as typed as an ordinary suggestion.
        val filtered = candidates.filter { it.word != input }
        candidatesByWord = filtered.associateBy { it.word }
        
        // D-503: pinned n-gram continuations always occupy the leading slots, in their given order,
        // exempt from S-03 position stabilisation (they are the bar's most prominent content by
        // definition - newly-matching partners must take the front immediately, not be appended until
        // the S-04 pause). The ordinary candidates keep the existing kept-then-appended stabilisation
        // below, minus the pinned words.
        val pinnedWords = filtered.filter { it.pinned }.map { it.word }
        val pinnedSet = pinnedWords.toHashSet()
        
        // S-03: keep visible entries in place, append newly appearing ones (sorted) at the right.
        val kept = stableOrder.filter { candidatesByWord.containsKey(it) && it !in pinnedSet }
        val keptSet = kept.toHashSet()
        val appended = filtered
            .filter { it.word !in keptSet && it.word !in pinnedSet }
            .sortedByDescending { it.score }
            .map { it.word }
        stableOrder = (pinnedWords + kept + appended).take(config.maxSuggestions)
    }
    
    /**
     * Re-sorts the stabilised entries strictly by descending score (S-01 / S-04). Called by the host
     * after the configured input pause. D-503: pinned continuations stay in the leading slots, in their
     * own score order - the S-04 re-sort must not dissolve the pinning that [update] established.
     */
    fun resort() {
        val (pinned, ordinary) = candidatesByWord.values.partition { it.pinned }
        stableOrder = (pinned.sortedByDescending { it.score }.map { it.word } +
            ordinary.sortedByDescending { it.score }.map { it.word })
            .take(config.maxSuggestions)
    }
    
    /**
     * Drops the pending autocorrect (used when the user keeps the verbatim input), leaving the
     * ordinary suggestions untouched.
     */
    fun declineAutocorrect() {
        pendingReplacement = null
    }
    
    /**
     * D-562: true while the S-06 verbatim "keep as typed" chip is on the bar - the feature-tip
     * takeover yields to it, so the announcement can never rob the user of the keep-as-typed
     * decision. Exactly [displayed]'s own VERBATIM condition (a pending replacement AND
     * [SuggestionConfig.showVerbatimChip]): with the D-618 setting off there is no escape hatch to
     * protect - the user has chosen "never ask", the pinned replacement preview keeps flowing below
     * every takeover as it already does, and the tip does not step aside (the D-618 Progress entry's
     * own "the precedence degrades into nothing" expectation).
     */
    val showsVerbatimChip: Boolean
        get() = pendingReplacement != null && config.showVerbatimChip
    
    /** S-06: the replacement the next delimiter would apply, or null. */
    val pendingAutocorrect: String?
        get() = pendingReplacement
    
    /** Clears all state, e.g. after a token has been committed. */
    fun clear() {
        input = ""
        candidatesByWord = emptyMap()
        stableOrder = emptyList()
        pendingReplacement = null
    }
    
    /**
     * @return the entries to render, left to right: the verbatim chip and its proposed replacement
     *         first when an autocorrect is pending (S-06), then the stabilised suggestions. D-618:
     *         with [SuggestionConfig.showVerbatimChip] off the verbatim chip is skipped but the
     *         replacement is still pinned - the bar keeps showing (and accepting) what the next
     *         delimiter would silently apply, only the "keep as typed" escape hatch goes.
     */
    fun displayed(): List<DisplayItem> {
        val items = ArrayList<DisplayItem>()
        val replacement = pendingReplacement
        if (replacement != null) {
            if (config.showVerbatimChip) {
                items.add(DisplayItem(text = "\"$input\"", kind = Kind.VERBATIM, word = input))
            }
            items.add(DisplayItem(text = replacement, kind = Kind.NORMAL, word = replacement))
        }
        // D-364: compared case-insensitively - the caller pre-capitalises `replacement` (D-111/D-112's own
        // "preview the eventual committed casing, including a case-only change" reason - see
        // AdaptKeyService's own pending-computation KDoc), while stableOrder holds raw, uncapitalised
        // canonical dictionary words throughout, per this class's own "capitalising earlier would break S-02/
        // S-03 identity" design. A case-sensitive comparison here let the very same underlying word slip
        // through as two separate chips - e.g. "text" still sitting in stableOrder was never recognised as
        // the same word as the already-shown, already-capitalised "Text" replacement chip, so both rendered.
        val alreadyShown = items.mapTo(HashSet()) { it.word.lowercase() }
        for (word in stableOrder) {
            if (word.lowercase() !in alreadyShown) {
                items.add(
                    DisplayItem(
                        text = word,
                        kind = Kind.NORMAL,
                        word = word,
                        // D-503: the pinned flag rides through to the renderable entry so the host can
                        // exempt it from the mid-word casing re-derivation (canonical casing wins).
                        // D-723: so does the user's own spelling.
                        pinned = candidatesByWord[word]?.let { it.pinned || it.isSpelled } == true
                    )
                )
            }
        }
        return items
    }
}
