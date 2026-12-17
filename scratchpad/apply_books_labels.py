# Pull every German D-xxx label citation in AdaptKey-Progress.md to the English
# decoder-table labels. Phase 1 is mechanical (old table label -> new English label),
# phase 2 is an explicit hand-translation map for the divergent slots (the long recent
# stub-head summaries included). German facts (quoted verdicts, typed-word examples,
# the established 'Alt-Belegungs-Reform' proper name) are deliberately kept.
import re
import sys

sys.path.insert(0, "scratchpad")
from translate_topics_labels import M  # old German table label -> new English label

PATH = "doc/books/AdaptKey-Progress.md"
OPEN = re.compile(r"(?<![A-Za-z0-9])(D-\d{1,3}(?:-followup)?(?:/D-\d{1,3}(?:-followup)?)*)\s*([\[(])")
PAIR = {"[": "]", "(": ")"}

# (group, unique prefix of the stripped slot text) -> full English replacement
MANUAL = {
    ("D-567", "EN-Veto-Blocker entfernt"): "EN Veto Blocker Data Fix",
    ("D-568", "EN-Funktionswort-Flexionen gefegt"): "EN Function-Word Flexion Sweep",
    ("D-579", "Catalog-Versäumnis: Dur-Fix unterwegs"): "Catalog Miss: Dur Fix",
    ("D-580", "dur->dir am Gerät: OFFEN"): "dur->dir on device: OPEN",
    ("D-468", "Lemma-Reparatur: 31 Pakete"): "Lemma Repair: 31 Packs, §484",
    ("D-619", "Feature-Tips Rollout: sechs weitere Tips"): "Feature-tips rollout: six more tips + gesture prominence",
    ("D-633/D-634/D-635", "URL-Fragezeichen als linke Ecke"):
        "URL question mark as the slash key's left corner, special-page ? as the primary alt on the ! key, math page auto-only",
    ("D-636", "Alt-Hinweise versteckbar (Ecksymbole)"):
        "Alt hints hideable (corner symbols): draw gate over both corners (right/left hint glyphs, the ± case-change glyph, the D-98 more-alternatives triangle), default ON, popup/long-press/D-614/swipe function untouched",
    ("D-644", "Keyboard-Skins: Classic + Gboard-Stil"):
        "Keyboard skins: classic + Gboard-style system/light/dark, one skin across keyboard/suggestion bar/extra row/emoji panel, key d644_keyboard_skin, topics-list row booked",
    ("D-637", "Long-Press-Verzögerung nach unten erweitern"):
        "Long-press delay extended downward (swipe-conflict check): floor 150 -> 80 ms, slider steps 10 ms unchanged, clamp follows the constant, calibration profiles unchanged",
    ("D-632", "Aufgabe 3 des Chips"): "Task 3 of the chip",
    ("D-638", "Space-Weight-Setting-Schicksal"):
        "Space-weight setting fate: purpose decoded (the space ↔ comma/period weight ratio, L-02), setting removed end to end, space weight pinned as the constant 3.2 (today's default feel), email fixed at 1.8, the URL row follows the constant",
    ("D-639", "Gelernte Wörter beim Wörterbuch-Install/Update"):
        "Learned words purged on dictionary install/update: exact stock coverage is deleted, editor corrections spared via the user_edited flag (`!` marker + popup note in the learned editor), pending reset direct, bigrams/blacklist untouched",
    ("D-640", "Import-Picker mit der frischen Datei oben"):
        "Import picker with the fresh file on top: the Downloads navigation hint (`EXTRA_INITIAL_URI`) removed at both picker sites - the picker opens on its own Recent entry (\"Letzte\"), newest first; a sort extra does not exist in the SDK (verified up to API 35), `deleteIfRecentlyCreated` untouched",
    ("D-642", "Space-Update-Shortcut-Tip"):
        "Space-update shortcut tip: armed at the first visible switch-on of the space update marker (D-593/D-594), teaches the D-595 shortcut - a long-press on space opens the language packs directly on a pending update with the active language highlighted; existing installs arm at the next pending-update display, a discarded arming heals at the next marker refresh",
    ("D-658", "Feature Overview Refresh - die Übersichtsseite"):
        "Feature Overview Refresh - the \"Was AdaptKey alles kann\" overview page catches up: nine new entries (keyboard skins D-644, feature tips D-559..D-566/619..D-628, the space update marker D-593..D-596, pack versions/quality D-597..D-602, the bottom-row emoji key D-555, the instant period/comma alt swipe D-632, password field hygiene D-650, the time completion chips D-657, the mini-AI casus engine D-648/D-654) + five corrected descriptions (f09 layout-follow D-615, f16 Qwen3 + the deactivation note, f26 glide button/digits reveal D-532/D-554, f32 math page auto-only D-635, f34 learned evidence migrates D-646); the full mini-LLM state is deliberately in, although LLM usage runs HARD-OFF per §690 - f16 names the deactivation, the casus entry is phrased conditionally, so re-enabling needs no second catalog round",
    ("D-657", "Time Completion Chips - Uhrzeit-Chips aus bloßen"):
        "Time Completion Chips - clock-time chips from bare digit runs: typing a three-/four-digit number in range (or the dot spelling \"08.25\") surfaces, at the moment of the last keystroke - before ANY delimiter - a tap-only chip that reformats the run into a clock time (\"0825\" -> \"08:25 Uhr\" + bare \"08:25\", \"825\" -> the full 4-chip matrix \"8:25 Uhr\"/\"08:25 Uhr\"/\"8:25\"/\"08:25\", strict range check 0-23/0-59 - \"3516\" stays chipless); the bare chip is universal in every language (it only saves the colon), the suffix chip joins only where timeSuggestionWord occupies a convention (V1: German, D-410 - the second user call 2026-12-17 deliberately overrules the first \"generic, no suffix\" decision); never autocorrect: offered only, the run commits exactly as typed, nothing is learned",
    ("D-656", "Touch-Zone Seed Gaps - der Tippzonen-Seed"):
        "Touch-Zone Seed Gaps - the touch-zone seed covers every key of the likelihood contest: the\r\n  letters-surface function keys (⇧, ⌫, !?#, emoji, ↵) join the seedable geometry (the space bar\r\n  stays out - it resolves geometrically first, D-27), the reference statistics stay computed over\r\n  the CHAR subset (every existing seed byte-identical), the calibration screen pushes the same\r\n  apostrophe mode/typing language as the live keyboard, missing seed stats are retro-filled live\r\n  (existing installs heal without a reset), and the learned variance gets a hard upper ceiling\r\n  at 2x its own prior",
    ("D-655", "Chip Tap Smear Rescue - die Vorschlagsleiste"):
        "Chip Tap Smear Rescue - the suggestion bar adopts the keyboard body's smear philosophy:\r\n  every bar claim (G-04/D-247 trash drag, D-488/D-606 reject, D-144 dismiss) and the native\r\n  horizontal scroll now gate at the 44-dp direction floor (the per-key floor's world, D-631/D-632)\r\n  instead of the system touch slop (~8 dp), and a release below that floor that started on a chip\r\n  synthesizes the acceptance - the bar's releaseTap mirror; the deliberate gestures keep their\r\n  exact arm/confirm thresholds (48/96/110 dp), the documented D-488 tap fallback below the\r\n  reject-arm threshold is repaired, barDown/barClaim/barTap lines (D-631 style, tag AdaptKeyTouch)\r\n  make missed chip taps provable",
    ("D-654", "Qwen3 Casus Engine - das Wortende"):
        "Qwen3 Casus Engine - the word-end moment goes LLM-free (tier-1 owns the bar instantly), the LLM\r\n  becomes the CASUS ENGINE: it receives exactly the delivered candidates (closed world, invents\r\n  nothing) and returns them in the sentence's casus progressively (\"Das ist das Werk des Teufel\" ->\r\n  \"Teufels\"; the empty head = the no-op), the amber marks the DIFF PORTION of the corrected chip,\r\n  the compose completion stays as shipped (gate + casus displacement), the sentence start never\r\n  outputs bigram rows (the D-651 legacy rows are suppressed output-side); the free next-word\r\n  chips are DROPPED",
    ("D-651", "Satzgrenze kappt die n-gram-Kette"):
        "Sentence boundary cuts the n-gram chain: a committed sentence terminator (`.!?`) or a deliberate\r\n  line break clears previousWord/previousPreviousWord, the next sentence's first word never learns\r\n  a bigram/trigram against the previous sentence's last word; the cut question is literally the\r\n  auto-caps arming's own (`sentenceStartBefore` = SentenceBoundary with the D-416 pending space,\r\n  the D-434 abbreviation set, the C-10 comma line), a comma is never a reset (A-02 untouched), an\r\n  abbreviation/enumerator period keeps the chain just as it never arms a capital; two sites -\r\n  `handlePunctuationDelimiter` (before `armShiftForNextWord`, so the bar already draws the cleared\r\n  context) and the Enter-newline branch (`handleEnter`, with a re-render); already-learned rows stay",
    ("D-648", "LLM-Chips Amber: der schmale Herkunfts-Kanal"):
        "LLM chips amber: the narrow origin channel at the tier-3 merge/render seam - `Suggestion` stays origin-free (D-624), a render-only `fromLlm` flag on `DisplayItem`, derived from the pure `Tier3OriginMarking` (LLM-only = the tier-3 surfaces minus the tier-1 window, case-insensitive, agreement stays white), the service holds the set per outcome and clears it at every `lastTier3Result` reset site, `showSuggestions` marks before the casing re-derivation, and the amber colour runs as a new skin semantic `barTier3Text` (#B8860B light / #D4A017 dark, inherited from the Gboard skin) through the PR-30 in-place flow; M0 of the finale, the foundation of the M1 tinting",
    ("D-641", "LLM Casus Next-Word: das Mini-LLM steigt"):
        "LLM casus next-word: the mini-LLM joins next-word production at the word-end moment (M1 wiring - the \"next-word is LLM-free\" foundation finding closed), an instruct prompt with bigram injection in the Tier3FamilyPrompt pattern (the imported model is already the instruct variant), its own 256-character word-end lookback with a sentence-aligned cut, an identity-based replacement for the position read-out (safe against omissions and reordering), its own single-thread executor + its own sequence in the PR-33 order, A-04 blacklist + D-617/D-629 surface resolution via the window-shared resolution, merge through the ordinary SuggestionMerger (agreement = surface identity, boost without bookkeeping; casus variants + own words = LLM-only = amber from M0), acceptance learns the bigram for free over the ordinary commit path, a new TIER3_NEXTWORD tip at the first amber-chip acceptance, a 32-locale string",
    ("D-650", "Passwortfelder-Hygiene"):
        "Password field hygiene: a common `isPasswordField` field concept in `onStartInput` (beside urlMode/emailMode, from the raw input type via `LoginFieldDetector.isPasswordField` - all three password variant families incl. VISIBLE_PASSWORD and number PIN), the whole auto-space line D-262/D-416/D-320 suppressed there (no arming - that was already guarded - and no delayed insertion any more: the three materialisation sites behind the new `DeferredSpacePolicy` gate), pending arming states die explicitly on field change, and the M2 audit over the whole mechanism list - double-shift + the D-646 migration no-op in a password field, the rest confirmed-guarded; the D-150 log exclusion untouched",
    ("D-649", "Tippzonen-Lernen konvergent"):
        "Touch-zone learning convergent instead of fraying: a seed anchor (virtual mass 25 in the update denominator - thins new evidence permanently, deletes never, the initial-set flash is dead), a pull-back force (taps near the seed strike point pull centre and variance excess distance-proportionally toward the seed, gate 0.25 of the half-width, gains 0.08/0.05 - genuine bias outside the gate untouched), a horizontal ceiling everywhere (0.3 like D-397 vertical, derived from the live geometry, the six 0.25 pairs stay), T-06 shows the seed ring + tension line; ANALYSIS-FIRST chip: phase 1 as a plan addendum without code, implementation only after the user's go-ahead (variant C - go)",
    ("D-646", "Doppel-Shift-Case-Migration"):
        "Double-shift case migration: the retroactive case change migrates the learning evidence - a learned entry recases atomically (freq/tags/lemma preserved, the D-639 `user_edited` stamp as stock-purge protection), a bundled word learns the new case directly as a deliberate override (user call, no D-606 chip), the reverse way deletes the override without a blacklist entry, neither writes anything; bigrams/trigrams stay (fold keys, `canonicalWordFor` resolves the new surface), pending counts untouched",
    ("D-647", "Doppel-Shift-Case-Tips"):
        "Double-shift case tips: two once-per-feature tips on the generic FeatureTips channel - tip A (CASE_CHANGE) arms after the first completed retroactive case change and explains the trick in full (the tilt-over, the learning data moving along), tip B (RECLAIM_CASE) arms at the first successful retroactive reclaim and teaches exactly that trick; suppression rule: if the case change was demonstrated directly (tip A fired), tip B never arms - the demonstration replaces the lesson",
    ("D-645", "E-Mail-Komma"):
        "Email comma: `@` carries the comma as a single right corner (a straight long-press release types the recipient separator, no popup — the D-634 form), the dash key stays the full key (tap `-`, long-press release `_`) and shows the plus as its left corner; all four characters visible, each exactly once",
    ("D-632", "Punkt/Komma Sofort-Alt-Popup per Wisch"):
        "Period/comma instant alt popup via swipe: a dedicated OPEN_ALT_POPUP KeyGesture action for the two CHAR keys, a per-key threshold in the generalised 44-dp class, popup via the long-press path incl. D-614, an ALT_SWIPE tip",
    ("D-631", "Backspace-Wortlösch-Wisch (G-02) wirkt nicht"):
        "Backspace word-delete swipe (G-02) does not fire: a dedicated threshold class for DELETE, hold suppression restored from the v1.0.93 regression, a directional stroke ends the repeat",
    ("D-629/D-630/D-643", "Chip-Casing-Fixes"):
        "Chip-casing fixes: the bundle-less branch gap, the acronym restore with plural s, the stock \"Dank\" repair",
    ("D-643", "Nutzer-Entscheid nach Census"): "User decision after the census",
    ("D-559", "Feature-Tips: Erstnutzungs-Hinweise"): "Feature tips: first-use hints in the suggestion bar",
    ("D-535/D-536", "Multi-Touch-Trennung + Glide-Commit"): "Multi-touch separation + glide commit",
    ("D-531/D-532/D-533/D-534", "Seitennavigation + Glide-Runde"): "Page navigation + the glide round",
    ("D-527", "Layout-Runden (Tilde/Währung/Und/Caret)"): "Layout rounds (tilde/currency/ampersand/caret)",
    ("D-351-followup", "Nicht reproduzierbar"): "Not reproducible",
    ("D-606", "Bestätigungs-Chip + case-sensible Blacklist"): "Confirmation chip + case-sensible blacklist",
    ("D-05/D-06", "Tastenton + Haptik"): "Key sound + haptics",
    ("D-280/D-281", "Spracharchitektur"): "Language architecture",
}


def slots(text):
    """(open_match, inner_start, inner_end) for every label slot, nesting-aware."""
    out = []
    for m in OPEN.finditer(text):
        open_ch = m.group(2)
        close_ch = PAIR[open_ch]
        depth, j = 1, m.end()
        while j < len(text) and depth:
            if text[j] == open_ch:
                depth += 1
            elif text[j] == close_ch:
                depth -= 1
            j += 1
        if depth == 0:
            out.append((m, m.end(), j - 1))
    return out


def main():
    text = open(PATH, encoding="utf-8", newline="").read()
    edits = []  # (inner_start, inner_end, replacement)
    seen_manual = set()
    mech = 0
    for m, s, e in slots(text):
        group = m.group(1)
        inner = text[s:e]
        t = inner.strip()
        if t in M:
            edits.append((s, e, M[t]))
            mech += 1
            continue
        for (g, prefix), rep in MANUAL.items():
            if g == group and t.startswith(prefix):
                edits.append((s, e, rep))
                seen_manual.add((g, prefix))
                break
    missing = set(MANUAL) - seen_manual
    if missing:
        raise SystemExit(f"manual keys not matched: {sorted(missing)}")
    # splice right-to-left so offsets stay valid
    for s, e, rep in sorted(edits, key=lambda x: -x[0]):
        text = text[:s] + rep + text[e:]
    with open(PATH, "w", encoding="utf-8", newline="") as f:
        f.write(text)
    print(f"mechanical replacements: {mech}")
    print(f"manual replacements: {len(seen_manual)}")
    print(f"total: {len(edits)}")


if __name__ == "__main__":
    main()
