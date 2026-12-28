# AdaptKey — Topic List: D-Numbers and Short Labels

Decoder table for the topic numbers that History, Progress and Spec use. Every topic carries its
**short label** here; in chats and documents a topic is therefore always cited as
`D-xxx (Short Label)`, never as a bare number. The third column quotes the original title from the
books (abridged) — Ctrl+F on it leads to the complete passage.

Conventions:

- Every **new** D-number immediately gets a row here with its short label (same commit as the docs
  round). The next free number is stated at the end of the file.
- Rows with ↳ are named follow-up topics (`D-xxx-followup` and friends) that carry a proper name in
  the books.
- D-559–D-566 belong to the `feature-tips.md` plan; its old placeholders D-546–D-553 collided with
  the meanwhile-assigned jetzt rounds (D-546–D-548) and D-554–D-558 and were renumbered to
  D-559 ff. on 2026-11-21.
- Numbers that appear in no book (gaps like D-290) are deliberately not listed here.

## D-001–D-060

| No. | Short Label | Topic (Original Title, Abridged) |
|-----|----------------|--------------------------------|
| D-001 | Long-Press Popup with Alternatives | multi-alternative long-press popup |
| D-002 | Period Key: Punctuation List | Full-Stop Long-Press Punctuation List |
| D-003 | Space Bar Shows the Language | space bar shows the language |
| D-004 | Key Press Feedback (Flash) | space bar (and every special key) flashes on press |
| D-005 | Key Sound (Optional) | optional key sound + haptics (default off) |
| D-006 | Haptic Feedback (Optional) | Optional Haptic Feedback *(configurable, default off)* |
| D-007 | Accelerating Backspace Hold | accelerating backspace-on-hold |
| D-008 | Backspace Shift Reset | Backspace Shift-Restore Refinement (extends the G-05 addendum) |
| D-009 | Raw-Tap Recording (Diagnostic) | raw-tap recording (opt-in diagnostic) |
| D-010 | Backspace at the Entry Start | backspace at start of entry |
| D-011 | Earlier + Fuzzy Suggestions | earlier + fuzzy suggestions |
| D-012 | Fuzzy Umlaut-Aware Corrections | Fuzzy, Umlaut-Aware Correction Candidates |
| D-013 | User Word Training | user word training |
| D-014 | In-Keyboard Long-Press Feedback | in-keyboard long-press feedback |
| D-015 | Caps Lock | Caps Lock |
| D-016 | Pattern-Driven Key Enlargement | pattern-driven key enlargement |
| D-017 | Onboarding USP Text | onboarding USP text |
| D-018 | Emoji Panel Toggle | emoji panel toggle |
| D-019 | Page-Swipe Gesture | G-03 gesture toggles (external PR #11) - RESOLVED (§520, v1.2.79/v1.2.80, adopted 2026-10-26) |
| ↳ D-19/G-03 | Gesture Toggles (External PR #11) | follows the base number |
| D-020 | Larger Gesture Thresholds | Larger Gesture Thresholds |
| D-021 | Key Cell Padding | key cell padding |
| D-022 | Comma Popup: Punctuation Set |  |
| D-023 | Vertical Popup | vertical popup |
| D-024 | Touch-Model Visualisation | touch-model visualisation |
| D-025 | Text Colour Bug | text colour / D-26 mid-word bug |
| D-026 | Mid-Word Editing Bug | text colour / D-26 mid-word bug |
| D-027 | Space-Bar Top Edge (Bug) | space-bar top edge (bug) |
| D-028 | Neighbour + Distance-2 Correction | proximity + distance-2 correction |
| D-029 | Punctuation Eats the Suggestion Space | punctuation eats accepted-suggestion space |
| D-030 | Freeze After Held Backspace | (critical bug) keyboard freeze after held backspace |
| D-031 | Backspace-Hold Tempo | backspace-hold speed |
| D-032 | Long-Press Delay + Setting | long-press delay + setting |
| D-033 | Popup Primary Bottom-Aligned | popup primary bottom-aligned |
| D-034 | Vibration Duration | vibration |
| D-035 | Swipe Thresholds | swipe thresholds |
| D-036 | Paste Chip (Direct Insert) | direct paste |
| D-037 | More Timid Word Learning | (dictionary, `learnWord`) |
| D-038 | Correction Quality (First Char/Umlaut/Cost) | Correction Quality: First-Char, Umlaut-Initial, Cost-Ranked |
| D-039 | Raw-Coordinate Per-Character Correction | Raw-Coordinate Per-Character Correction |
| ↳ D-039-followup | Known Words Stay ("ich"/"och") | the tap is scored again with the same offset caps as at typing time, and strong touch evidence no longer replaces a real word |
| D-040 | Digit in Word Is Kept | digit-in-word |
| D-041 | Digits as Neighbours in Correction | Digits Are Ordinary Neighbour Characters in Correction |
| D-042 | Number-Row Hit Zone Too Tall | Number-Row Hit Zone Too Tall *(bug)* |
| D-043 | Next-Word Prediction | Next-Word Prediction in the Suggestion Bar |
| D-044 | Horizontal Alt Popups, Centred | Alt-Key Popups: Horizontal, Centred, Finger-Below Selection |
| D-045 | Auto-Caps Restore After Punctuation Deletion | Restore Auto-Capitalisation After Deleting a Punctuation at Line Start *(bug)* |
| D-046 | Swipe Length Raised Again | Swipe Length Still Too Short |
| D-047 | Combined Key Without the Emoji Glyph | Combined Key Must Not Show the Emoji Glyph When the Panel Is Off *(bug)* |
| D-048 | Umlaut Words Beat the Split | Umlaut Words Are First-Class; a Fold Match Beats a Split |
| D-049 | Raw-Tap Recording as an Onboarding USP | Raw Touch-Recording as a Headline Onboarding USP |
| D-050 | Suggestion Bar Permanently Visible | Suggestion Bar Stays Permanently Visible |
| D-051 | Period Long-Press Order | Period Long-Press Order Is `! . ?` |
| D-052 | Number Row Full-Height Again | The Number Row Is a Full-Height Key Row Again |
| D-053 | Number Row Long-Presses Too | The Number Row Long-Presses Like Every Other Key |
| D-054 | Single-Alternative Popups Toward the Centre | Single-Alternative Popups Are Nudged Toward the Keyboard Centre |
| D-055 | Row Spacing Settings | Two New Spacing Settings: Below the Number Row and Above the Space Row |
| D-056 | Backspace Hold: Faster Single-Character Phase | Backspace Hold: Single-Character Phase Slightly Faster |
| D-057 | Page-Swipe Width Retune | Page-Swipe Width Retune (Space Bar Gets More) |
| D-058 | Page-Change Animation | Page-Change Animation |
| D-059 | Optional ?123 Key | Optional `?123` Key (Default On) |
| D-060 | Quick Paste Without Effect | Quick Paste Does Nothing (Bug) |

## D-061–D-120

| No. | Short Label | Topic (Original Title, Abridged) |
|-----|----------------|--------------------------------|
| D-061 | Enter in Address Bars | Enter Does Not Submit in Browser Address Bars / Search Fields (Bug) |
| D-062 | Live Suggestions Mid-Word | Mid-Word Editing Produces Live Suggestions |
| D-063 | Umlaut Suggested Before Correction | Missing Umlauts / ß: Suggest-Up-Front, Auto-Correct When Unambiguous |
| D-064 | Chip Drag-Away Gesture (Trash) | Suggestion-Bar Word Cannot Be Dragged to Trash (Bug) |
| D-065 | konnen-to-kannen Correction | `konnen` Auto-Corrects to `kannen` (Bug, HIGH) |
| D-066 | Key Vibration Without Effect | Key Vibration Does Not Fire At All (Bug) |
| D-067 | Word Splitting Too Eager | Word Splitting Fires Too Eagerly; Must Require High Confidence (Bug) |
| D-068 | Calibration: Ask the Typing Style | Rethink Calibration: Ask the Typing Pattern Directly, Refine Only Slowly Over Time (Big Idea, Deferred) |
| D-069 | Split Wins by Being Found First | Word Split Wins Merely By Being Found First, Not By Being the Best Match (Bug) |
| D-070 | Typewriter Key Sound | Key-Press Sound Should Read as a Typewriter, Not a Digital Beep |
| D-071 | Pattern Seeding: Offset Direction | Pattern Seeding Must Also Predefine the Systematic Offset *Direction*, Not Just the Spread |
| D-072 | Number Row Missing From Calibration Seeding | The Number Row Is Missing From Calibration Seeding (Bug) |
| D-073 | Typing Styles Ordered by Prevalence | Reorder the Typing Patterns by Real-World Prevalence; Skip Also Applies a Sensible Default |
| D-074 | Stale Pattern Shown (Bug) | Resolved (Unconfirmed Cause) |
| D-075 | Vibration Follow-Up (D-66) | Key-Press Vibration Still Does Not Fire (Bug, D-66 Follow-Up) |
| D-076 | Page-Slide Backwards/Resize | Page-Slide Animation Runs Backwards and Resizes Mid-Slide (Bug) |
| D-077 | (Recommended) Label Removed | Remove the "(Recommended)" Label From the Two-Thumbs Button |
| D-078 | Duplicate Typing-Style Row Removed | Dead Duplicate "Typing Pattern" Settings Row (Cleanup, Found During D-74 Follow-Up Investigation) |
| D-079 | Typing-Style Rename | Rename "Typing Pattern" to "Typing Style" |
| D-080 | Touch-Zone Intro Under the Camera Cutout | "Show Touch Zones" Intro Text Sits Under the Front-Camera Cutout |
| D-081 | Onboarding Panel: Camera Cutout | The Onboarding Panel Has the Same Cutout Gap |
| D-082 | No Zone Bleed (Confirmed) | Confirmed: No More Bleed |
| D-083 | Key Sound Too Loud/Delayed | Key-Click Sound: Too Loud and Slightly Delayed |
| D-084 | Mid-Word Without Suggestions | Mid-Word Editing (D-62) Produces No Suggestions At All (Bug) |
| D-085 | Key Sound Halved | Key-Click Sound: Halved Again |
| D-086 | Page-Slide: Resize Order | Page-Slide: Resize Before Growing, After Shrinking; Bottom-Aligned Rows |
| D-087 | Mid-Word Correction Inactive (Reopened) | Root-Cause Fixes: Mid-Word Correction |
| D-088 | Feedback on the Accepted Correction | Refined: Sound Sharpened/Louder, Flash Replaced with a Flying Word, Settings Rename |
| D-089 | Feature-Overview Catalog | the in-app feature-overview catalog (`FeatureCatalog`, D-89, Settings → Info & Privacy) refreshed for the first time … |
| ↳ D-89-followup | Feature Catalog Refresh | follows the base number |
| D-090 | Alt Hints P/B/V (π × ÷) | Implemented: New Alt-Key Hints P → π, B → ×, V → ÷ (v0.7.44) |
| D-091 | Swipe Direction Reversed | Implemented: Reversed the D-19 Swipe Direction (v0.7.45) |
| D-092 | Symbol Pages Redesign (Calculator) | addendum, raised by the user while resolving the space-key question |
| D-093 | Symbol Pages Without the 1/2+ABC Button | Symbol Pages Drop `1/2` and `ABC` When the Combined `?123` Key Is Disabled *(implemented, v0.7.42)* |
| D-094 | Slide Direction After D-91 | Implemented: Fixed the Slide-Animation Direction After D-91 (v0.7.52) |
| D-095 | Settings-Shortcut Key (Parked) | Idea, Parked: a Settings-Shortcut Key Somewhere on the Keyboard |
| D-096 | v/b/x/c Alt Hints Reorganised | Implemented: Reorganised the v / b / x / c Alt-Hints (v0.7.48) |
| D-097 | Symbol Space Bar Without the Language Label | Implemented: Symbol Pages' Space Key No Longer Shows the Language Label (v0.7.49) |
| D-098 | Currency Popup + Corner Hint | Implemented: Currency Popup Order + "More Alternatives" Corner Indicator (v0.7.50) |
| D-099 | Greek Popup on the π Key | Implemented: Greek-Letter Popup on the π Key (v0.7.48) |
| D-100 | ABC/`=` Swap | Also: Swapped `ABC` and `=` |
| D-101 | Bracket Keys Stay Separate | Corrected: `(` and `)` Stay Two Separate Keys |
| D-102 | Page-2 Alt Assignments Corrected | Corrected/Extended: Bracket, Currency and Underscore Alts on Page 2 |
| D-103 | Trig Key (Calculator) | / D-104: Trig-Function and Angle-Unit Keys on the Calculator Page |
| D-104 | deg/rad Toggle | / D-104: Trig-Function and Angle-Unit Keys on the Calculator Page |
| D-105 | Superscripts on the Digit Keys | Every Main-Page Digit Key Gets a Superscript Second Alternative |
| D-106 | Language Architecture (Installable Languages) | Stages 1+2 Implemented: English as an Explicit Language, Cross-Dictionary Loanword Protection |
| D-107 | Highlight Semantics Confirmed | Closed: S-05 Highlight Semantics Confirmed as Settled, No Reversal |
| D-108 | Long-Press Tolerates a Smear | Long-Press Popup Now Tolerates a Small In-Key Smear |
| D-109 | Learning With Bounds (T-03) | T-03 Learning Now Has Bounds |
| D-110 | eBay Field: No Auto-Caps | , D-141, D-129 Confirmed Working on Device (No Code Change) |
| D-111 | stelle/Stelle Check | Not a Preview Bug: "stelle"/"Stelle" Is D-115's Exact Mechanism, Confirmed |
| D-112 | Context-Dependent Correction Casing | a correction whose own case must follow the sentence/field context ("Fur" at a sentence start) now |
| D-113 | Ratio Override Only for Cost-1 Typos | §44's Ratio-Override Restricted to Genuine Cost-1 Typos |
| D-114 | No Silent Low-Confidence Corrections | A Low-Confidence Autocorrect Candidate Is Never Silently Applied + the Missing Word Added |
| D-115 | stelle/Stelle: Ranking vs. Data Gap | Two Different Root Causes, Not One: a Ranking Bug vs. a True Data Gap |
| D-116 | Compounds: First Part + Rest (Suggestion) | CONFIRMED WORKING on device |
| D-117 | Multi-Typo Suggestion Beyond the Budget | A Multi-Typo Word Beyond D-28's Budget Still Surfaces as a Suggestion |
| D-118 | Struck Correction (Case) | struck outright |
| D-119 | Space Mid-Word | SPACE Mid-Word Now Inserts a Literal Space Instead of Finalising the Whole Token |
| D-120 | Punctuation at the Caret | Mid-Word Punctuation Now Lands at the Caret, Not Always at the Token's End |

## D-121–D-180

| No. | Short Label | Topic (Original Title, Abridged) |
|-----|----------------|--------------------------------|
| D-121 | handleShift: Caps-Lock Check First | `handleShift()` Now Checks Caps-Lock-Off First and Requires the Caret to Genuinely Be at the Word's End |
| D-122 | A-05 Split (Early Version) | the German feminine-agent-noun suffix `-in` must never be split off by A-05/D-122, mirroring |
| D-123 | Chip Space Survives Punctuation | Suggestion-Bar-Tap's Trailing Space Now Survives the Punctuation Check |
| D-124 | MIME Detection Dropped | Closed (Not a MIME Bug), D-116 Implemented: Unhyphenated-Compound Recognition |
| D-125 | Verb Form Not Corrected to the Base Form | An Unknown Inflected Verb Form Must Not Be Silently "Corrected" to the Dictionary's Base Form |
| D-126 | Mini-AI Enable Toggle | Tier-3 Independent Enable Toggle (the Uninstall Action Already Existed) |
| D-127 | Internal Reference (Consolidated) | internal reference, consolidated here for future sessions |
| D-128 | User-Facing Summary | user-facing summary |
| D-129 | Calculator Minus: Sign Hint | , D-141, D-129 Confirmed Working on Device (No Code Change) |
| D-130 | English Switch + Space-Bar Animation | Sustained-English Real Language Switch + Space-Bar Change Animation |
| D-131 | Raw Coordinates Live While Composing | Raw-Coordinate Correction (D-39) Now Live While Composing |
| D-132 | Row Background Offloaded | and D-137 Follow-Up Fixes: Neither Original Fix Actually Worked |
| D-133 | Bottom Touch Zones: Hard Downward Bound | Bottom-Row Touch Zones: a Hard, Direction-Specific Downward Bound |
| D-134 | Space After Full Stop (Unconfirmed) | SPACE Sometimes Seems to Get Swallowed After a Full Stop (Unconfirmed Pattern) |
| D-135 | Autofill: No Username Suggestion | Struck From the Backlog |
| D-136 | Navigation-Bar Brightness | reworked |
| D-137 | Digits Never Reached the Fix Path | and D-137 Follow-Up Fixes: Neither Original Fix Actually Worked |
| D-138 | Backspace Jerkiness: Per-Keystroke Lookups | Backspace-Hold Jerkiness: Traced (Not Guessed) to This Session's Own Added Per-Keystroke Lookups |
| D-139 | Text Jitter/Scramble Bug | , Second Half: Truth Verification Replaces Positional Equality in `onUpdateSelection` |
| D-140 | Rejected Words Are Unlearned | Implemented: Un-Learn on A-07 Undo (T-03 + Dictionary); D-141: "Uhr" Timing Fixed |
| D-141 | Uhr Suggestion Too Early | , D-141, D-129 Confirmed Working on Device (No Code Change) |
| D-142 | Credentials: Save Immediately + Own List | Follow-Up: Weak-Signal Detection Now Also Covers Email, Not Just Username |
| D-143 | URL Keyboard Layout | Implemented: a Dedicated URL-Mode Bottom Row |
| D-144 | Umlaut Unfold + Popup Dedup | Extend the umlaut/diacritic unfold mechanism (D-144/D-204) to other languages |
| D-145 | Popup Centres the Preselected Cell | Actually Fixed, D-145 Corrected Again: the Popup's Centre Position, Not List Order |
| D-146 | No Double Space on Chip Tap | Applying a Suggestion Mid-Text No Longer Creates a Double Space |
| D-147 | Umlaut-Aware Prefix Completion | Umlaut/ß-Aware Prefix Completion for Suggestions |
| D-148 | A-07: Backspace After Chip (Captured) | withdrawn |
| D-149 | Backspace After Reclaim Deletes Too Much | a D-62 Mid-Word Reclaim's Backspace Could Wipe the Whole Word Instead of One Character; Nine New Backlog Items … |
| D-150 | Log: 1 Minute, Passwords Never | diagnostic log window shortened to 1 minute; password fields never logged, in code and in the Settings text |
| D-151 | Log Viewer Under the Notch | the log viewer's Share/Copy/Clear row was unreachable under the display notch |
| D-152 | Regression: Whole-Word Deletion | (regression) |
| D-153 | Regression: Backspace Jerkiness | (regression) |
| D-154 | uber-to-über at Word End | `uber` should autocorrect to `über` once the word is *finished* (a delimiter typed) - ambiguous |
| D-155 | fur Green as a Correction Target | `fur` colours green (recognised as a correction target, i.e. `shouldHighlightComposing`/S-05 or |
| D-156 | Zone Visualisation as a Setting | a live touch-zone-visualisation toggle in the settings row |
| D-157 | due-die Protection in German | "due" no longer protected from autocorrecting to "die" in German mode |
| D-158 | Email Keyboard Layout | Dedicated Email-Mode Keyboard Layout |
| D-159 | Robust Zone Weighting (Huber) | Robust (Huber-Style) Downweighting for the Touch-Zone Learning Model |
| D-160 | Preview Flash in the Deferred Pass | Implemented: the Expensive Suggestion Fallbacks Are Debounced Off the Hot Path |
| D-161 | WindowInsets Recheck | retune D-161's WindowInsets recheck from a single one-shot check to five checks, 500ms apart |
| D-162 | Suggestion Bar Scrollable | fixed: the suggestion bar could not be scrolled to reach overflowing suggestions |
| D-163 | No Auto-Caps in Email Fields | fixed: no auto-capitalisation inside a recognised email field |
| D-164 | sue-die Both Ways | fixed: "sue" too often replaced a typed "die" and never got corrected back |
| D-165 | Mid-Word Split vs. Deliberate Casing | mid-word split can destroy deliberately-typed capitalisation |
| D-166 | DiecVorschlaege: No Auto-Split | withdrawn |
| D-167 | Case Re-Application (Open) | re-applying case. Not yet fixed - see D-167. |
| D-168 | Umlaut Popups Under Caps Lock | in Caps Lock / Shift, the umlaut alternatives in a key's long-press popup stay lower-case |
| D-169 | Email Field: Extra Row + Flash | entering a recognised email field should also open the settings row and flash the credential |
| D-170 | Email Caret-Backspace @ Jump | Withdrawn; D-170 Fixed (Real Device Log); D-175 Diagnostic Added for Never-Saved Credentials |
| D-171 | ddr-vs-der Suspicion (Raw Model) | /D-176: "ddr" and D-164's Cross-Language Shield Redesigned onto a Real, Data-Driven Blacklist |
| D-172 | aks-to-als Question | why doesn't "aks" autocorrect to "als"? |
| D-173 | Lone Recognised Word: Slot 1? (Design Question) | design question, answered directly: should a lone/near-lone recognised word take suggestion slot 1? |
| D-174 | Diagnostic Log Round (Labelled as D-175) | Closed: a Fast-Tearing-Down `InputConnection` Beat `onFinishInput`'s Own Read of It |
| D-175 | Diagnostic Channel (To Be Removed) | `AdaptKey` channel - to be removed once D-175 is actually closed. Not yet fixed - waiting on the next |
| D-176 | Blacklist Seeding Gap | /D-176: "ddr" and D-164's Cross-Language Shield Redesigned onto a Real, Data-Driven Blacklist |
| D-177 | Repeat Escalation to the Blacklist | Learned Words Moved to a Separate Store; Two-Stage Unlearn-Then-Provisional-Blacklist; a New Learned-Words Editor |
| D-178 | aks Missing (Check) | /D-179: One-Time Bundled-Dictionary Reimport to Flush Pre-D-177 Contamination; Clearer Remove-Confirmation Dialogs |
| D-179 | Remove Dialogs Confirmed | /D-179: One-Time Bundled-Dictionary Reimport to Flush Pre-D-177 Contamination; Clearer Remove-Confirmation Dialogs |
| D-180 | Credentials: Forget per Entry | Saved Credentials Get Their Own Reviewable List; a Shared "Copy" Option on Every Remove Dialog |

## D-181–D-240

| No. | Short Label | Topic (Original Title, Abridged) |
|-----|----------------|--------------------------------|
| D-181 | Side Item Without Code | side item (no code change) |
| D-182 | Learned Flooding: The Real Fix | `reclaimSurroundingWord()` Stops Deleting Text It Only Needs to Recolour |
| D-183 | Chip Space Before the Full Stop | Fixed - a Mid-Word Reclaim Leaves the Real Cursor Inside the Token, Not at Its End |
| D-184 | Flash Highlight Shorter | device feedback (2026-07-19): no visible effect yet |
| D-185 | URL Keyboard Toggleable | /D-181 Device-Confirmed; D-184/D-185 Implemented |
| D-186 | Learned-Overlay Flooding | /D-187/D-188: Learned-Overlay Flooding, Settings-Row Auto-Close, List-Activity Insets |
| D-187 | Extra Row Closed After Every Tap | /D-187/D-188: Learned-Overlay Flooding, Settings-Row Auto-Close, List-Activity Insets |
| D-188 | List Editor Under the Notch | /D-187/D-188: Learned-Overlay Flooding, Settings-Row Auto-Close, List-Activity Insets |
| D-189 | SettingsRow Becomes ExtraRowView | `SettingsRowView` Renamed to `ExtraRowView`; Credential-Mode Reveal + Delayed Flash |
| D-190 | Save-Credentials Flag | "Never Save Credentials" Setting |
| D-191 | Contact Suggestions (Toggle) | Opt-In Contact-Derived Email Suggestions |
| D-192 | Feature Catalog Stale (Catch-Up Fix) | Feature Catalog Refreshed; "Learn More" Hint; D-191 Summary Trimmed |
| D-193 | Vibration Final Diagnostics | Diagnostic Logging for the Still-Never-Working Key Vibration |
| D-194 | Sluggishness: Three Unthrottled Lookups | Typing/Backspace-Hold Sluggishness Traced to Three Unthrottled Per-Keystroke Lookups |
| D-195 | Fourth Idea (Shelved) | ith no behavioural change either way. D-195 (a fourth idea, raised and shelved, not |
| D-196 | Chip Casing Mismatch | suggestion-chip case mismatch |
| D-197 | Gruße-to-Grüße Restoration | "Gruße" never restored to "Grüße"; wrong suggestion "Große" instead |
| D-198 | Email Period: .net Instead of .de | email keyboard's period-key popup pre-selects `.net` instead of the locale's own `.de` |
| D-199 | Autocorrect Reapply (Strategy Proposal) | (strategy proposal, explicitly requested, not implemented): autocorrect silently reapplying a |
| D-200 | B-03 Design Intent (Never Built) | B-03 / D-200 (spec-documented design intent since the original spec, never implemented; revisited with |
| D-201 | Small Fix (D-201) | fixed |
| D-202 | Design Discussion (Not Built) | captured as a design discussion, not implemented |
| D-203 | MIN_SPLIT_BIGRAM Gate Replaced | The MIN_SPLIT_BIGRAM Gate Replaced After a Live Design Discussion |
| D-204 | Umlaut Unfold (Core) | Extend the umlaut/diacritic unfold mechanism (D-144/D-204) to other languages |
| D-205 | Correction-Fuzzy Design Talk | Designed and Implemented: Suggestion-Bar Ranking Now Discounts by Edit Cost |
| D-206 | Data-Driven Design Talk | Designed and Implemented: Archaic-Spelling Relics Blacklisted, Not Purged |
| D-207 | Commit-Time Double Search | the commit-time double search |
| D-208 | Live Fuzzy Scales With Token Length | live per-keystroke fuzzy search scaling with token length |
| D-209 | Kita Bucket-Cap Starvation | the "Kita" bucket-cap starvation, found independently while discussing the felt lag |
| D-210 | A-05 Split Regression (Deferred) | half addressed. D-210 (the A-05 split regression) remains its own, separately deferred item. |
| D-211 | Background Search Cancellable (Polling) | The Expensive Suggestion Search Moves Off the Main Thread Entirely |
| D-212 | SQLite Abort/WAL Discussion | WAL Enabled - D-211 Alone Showed No Improvement, Root-Caused to Connection-Level Locking |
| D-213 | Cancel-on-Restart Mechanics | The Real Dominant Cost Found - trySplit()'s Own Main-Thread Dictionary Reads |
| D-214 | SQLite Refetches in candidateAt | /D-215/D-216: The Real Cost Was O(n×m) Computation, Not Stale Requests - Redundant Queries |
| D-215 | Debounce Reintroduced | /D-215/D-216: The Real Cost Was O(n×m) Computation, Not Stale Requests - Redundant Queries |
| D-216 | Search Cancellation (With D-211) | /D-215/D-216: The Real Cost Was O(n×m) Computation, Not Stale Requests - Redundant Queries |
| D-217 | Diagnostics: Processing/Flash Times | Diagnostics Now Show Actual Processing Time and Actual Flash-Paint Latency, Not Just Typing |
| D-218 | Remaining Cost: Preview Always Ran | The Real Remaining Cost Found - the Impending-Autocorrect/Diacritic Preview Ran Unconditionally |
| D-219 | Device-Confirmed Success (217-219) | the Flash Effect Decoupled from Key Processing and Shortened, at the User's Own Explicit |
| D-220 | Diagnostics: Commit Search | Device-Confirmed, D-221 Fixed: diacriticRestoration() Uncapped Every Bucket, Not Just the Ones |
| D-221 | Synchronous Computation as the Cost Cause | D-221 Sluggishness Investigation Device-Confirmed Closed (No Code Change - Confirmation Only) |
| D-222 | Debug Target Until D-223 | the URL-Mode Protocol and www Keys Merged, Restoring the Space Key to Full Width |
| D-223 | assembleRelease as the Default | `:app:assembleRelease` is now the default build target |
| D-224 | Backup: saveCredentials Flag | the Inverted "Never Save Credentials" Toggle Flipped to a Positively-Phrased "Save Credentials" |
| D-225 | Reclaim-Backspace Design Implemented | `_` is Now Word-Extending and a Token Containing It Is Fully Shielded From |
| D-226 | com/its Split Bug | trySplit() Never Respected suppressAutocorrect/knownInOtherLanguage - "commits" Torn Into |
| D-227 | Non-Noun Cost-1 Rule | the D-114 Frequency Floor Was Cost-Blind - Fixed by Also Consulting Part-of-Speech, not Cost |
| D-228 | Reopened (Pair With D-230) | and D-230 are both reopened |
| D-229 | Device-Confirmed (Pair 228/230) | confirmed working on device |
| D-230 | Reopened (Pair With D-228) | and D-230 are both reopened |
| D-231 | Touch-Zone Family (Period Key) | Enter's Learned Touch Zone Capped Against Drifting Into Backspace, Mirroring D-109/D-133's |
| D-232 | Everyday Dictionary Additions | D-230's "darfst"-Class Regression and D-228's IT-Vocabulary Gap Closed via Dictionary Data, |
| D-233 | Touch-Zone Family (Part) | `m`'s Learned Touch Zone Capped Against Drifting Into Backspace (Horizontal Axis); D-234 |
| D-234 | Autocorrect Master Toggle | user asked for a settings toggle disabling autocorrect generally (default on) - with the S-05 |
| D-235 | Period Zone Too Far Left | Seeded Touch-Zone Spread No Longer Scales Against a Widened Key's Own Size; D-236: T-06 |
| D-236 | T-06 Visualisation Bug Found | while investigating the above, found (via a dedicated Explore pass) that the T-06 visualisation |
| D-237 | Reset Flow Without Effect | `CalibrationActivity` and `TouchModelActivity` Merged Into One Screen; the Reset Action No |
| D-238 | Early Implementation (Reference) | a Position-1 Suggestion Chip Closes D-234's Own Disclosed Gap - A-05 Split/A-06 Merge Now |
| D-239 | onStartInput Twice (Restarting) | a Touch-Calibration Reset From `CalibrationActivity` Never Reliably Reached the Already |
| D-240 | Chip Colour Saturated Green | the S-05 Highlight Colour Moved From a Dark, Muted Tone to a Brighter, More Saturated One |

## D-241–D-300

| No. | Short Label | Topic (Original Title, Abridged) |
|-----|----------------|--------------------------------|
| D-241 | Colour Confirmation (After D-240) | Confirmed the Brighter Green, Settled on a More Subdued Shade; D-242: the S-05 Highlight No |
| D-242 | Slow-"Test" Bug (Exposed by the New Shade) | the brighter colour made a second, pre-existing bug newly obvious - typing "Test" slowly, the |
| D-243 | rawTap Diagnostic Lines | Raw Touch Coordinates Now Feed the X-01 Diagnostic Log; D-244: "Ohren" -> "Ihren" Root-Caused |
| D-244 | Docs Reference Fix | for `## §142` or a `D-244` reference). History.md is explicitly append-only and never rewritten, so nothing |
| D-245 | Editor Batching Precedence | A Mid-Word D-122 Split Chip's Own Trailing Space Silently Escaped D-29's Punctuation-Eating |
| D-246 | Personal Trigram Table (S-07) | S-07 Next-Word Prediction Elevated by a Personal, Self-Growing Trigram Table |
| D-247 | Vergessen-Zone Colour Pair | A "Gelernt: X" Promotion Confirmation With Its Own Two-Zone Drag, Closing the Silent-Learning |
| D-248 | Unlearn via Backspace | Backspacing Back Into a Recently-Learned Word Un-Teaches It |
| D-249 | un-/ent- Never Split Off | Inseparable German Verb/Negation Prefixes Protected From A-05/D-122 Splitting |
| D-250 | Insets Recheck: Five Checks | retune D-161's WindowInsets recheck from a single one-shot check to five checks, 500ms apart |
| D-251 | Reclaim Does Not Reopen the Pipeline (Plan) | a rough, not-yet-refined plan: a word-end reclaim should not reopen the full suggestion/autocorrect |
| D-252 | Regular-Case-Only Protection | "zuversichtlicher" -> "zuversichtlich er" Closed via Comparative/Superlative Recognition, |
| D-253 | Blacklist Relearn Symptom Fix | A Blacklisted Word Could Silently Get Re-Learned by Ordinary Retyping |
| D-254 | Intentional Signal on the Gelernt Mark | The "Gelernt: X" Chip's "Vergessen" Zone No Longer Marks Pending-Blacklist |
| D-255 | Backspace-Hold Cadence Bug | Fixed; D-256/D-257/D-258/D-259 Captured: Five Real Device Logs Triaged |
| D-256 | Composing Mismatch: External Guard | Fixed; D-256/D-257/D-258/D-259 Captured: Five Real Device Logs Triaged |
| D-257 | Composing-Mismatch 257 | Fixed; D-256/D-257/D-258/D-259 Captured: Five Real Device Logs Triaged |
| D-258 | Composing-Mismatch 258 | Fixed; D-256/D-257/D-258/D-259 Captured: Five Real Device Logs Triaged |
| D-259 | Space Touch-Zone Fix | Fixed; D-256/D-257/D-258/D-259 Captured: Five Real Device Logs Triaged |
| D-260 | Space Zone Into the Gesture Inset | The Space Key's Own Touch Zone Now Extends Into the Reclaimable Part of the Gesture Inset |
| D-261 | -in Suffix Never Split Off | the German feminine-agent-noun suffix `-in` must never be split off by A-05/D-122, mirroring |
| D-262 | Auto Space After Punctuation | automatic space insertion after sentence punctuation, with a punctuation-run mode that lets |
| D-263 | Retro-Split Timing Race | a real timing race in the A-05 retroactive-split pipeline |
| D-264 | Learned Casing Overrides | remains open, explicitly deferred at the user's own request |
| D-265 | Undo Window vs. Accidental Enter | A-07's post-commit undo window is destroyed by an accidental Enter (or any keystroke) instead of |
| D-266 | "Erste Zeile"/"Erster Code" Paste Chips | two new clipboard-paste chip kinds, "Erste Zeile" and "Erster Code", alongside V-01's existing |
| D-267 | Clear-Clipboard Into the Bar | The Clear-Clipboard Button Moves From The Extra Row Into The Suggestion Bar |
| D-268 | Split Commits the Umlaut-Restored Form | A-05 Split Now Commits The Umlaut/ß-Restored Spelling, Not The Literal Typed One |
| D-269 | Selection Overrides Undo/Pending Space | A Genuine Selection Now Overrides Every Special Mechanism; D-262's Punctuation-Run Fixed |
| D-270 | Batching Coalesces the Sequence (KDoc) | Three More A-12 Bugs Found From A Real Device Log - §188's Fix Was Incomplete |
| D-271 | Sentence-Start Capital Learned | a sentence-start-capitalised ordinary word was being learned in that capitalised spelling |
| D-272 | natürlich Ranked Behind natürliche | "natürlich" ranked behind "natürliche"/"natürlicher" in suggestions |
| D-273 | Undo Hijacked the Post-Split Backspace | /D-272/D-273: Three More Bugs From The §190 Device Test |
| D-274 | Insets Self-Heal vs. Padding Split | The D-161 Window-Insets Self-Heal Has Permanently Disagreed With D-260's Own Padding Split Since D-260 Shipped, … |
| D-275 | Insets Retry Chain Dies | The D-161 Retry Chain Was Silently Dying On Its First Attempt, Explaining Why The Self-Heal Never Actually Caught … |
| D-276 | suppressNextUndoClear Single-Shot | A-07's Undo Redesigned - Whitespace Consumed Before The Revert Fires, A Fixed Deletion Range Instead Of A Counter, … |
| D-277 | Undo Shape After 276/277 | §195's Caret-Move Guard (suppressNextUndoClear) Broke A-07 Outright - Replaced With Ground-Truth Verification At The … |
| D-278 | Device Migration: Personal State | Export / Import Backup, Designed With The User First Then Built In Full |
| D-279 | Device Confirmation (D-279) | device-confirmed |
| D-280 | Only English Bundled | follow-up - RESOLVED, all four languages now have real, hosted packs |
| ↳ D-280/281-followup | Hosted Packs (4 Languages) | follows the base number |
| D-281 | Installable Packs (Architecture) | device-confirmed |
| D-282 | Popup Reversal at the Edge (Old) | device-confirmed |
| D-283 | Version Bump 0.9.0 | Minor Version Bump To 0.9.0, No Code Change |
| D-284 | ß/ƒ Uppercase Bug | A Key's Static Corner Hint Glyph Now Uppercases Under Shift/Caps Lock Too, Matching The Popup |
| D-285 | ß Without SS, ƒ Stays Lower-Case | D-284 Follow-Up - ß No Longer Shows "SS", And ƒ (Like π) Stays Lower-Case Under Shift |
| D-286 | Split Revert Confirmed (§209) | A-07's Own Revert Silently Broken For Every Ordinary Space-Delimited Commit, Traced From The "wird" Split Report's … |
| D-287 | Language Pipeline Fix (§210) | A-05/A-06/A-10 Silently Checked Every Token Against The English Dictionary Regardless Of The Active Language |
| D-288 | Deliberately Narrow Case Left Open (TODO) | URL-Field Auto-Capitalisation At Field Entry, A Narrower Guard Than Its Own Established Sibling Condition |
| D-289 | End-to-End Confirmed (§214) | B-03 Built - Proactive Hyphen-Compound Completion With Its Own Dedicated Undo |
| D-291 | Hyphen-Compound Threshold | the hyphen-compound promotion threshold is too high |
| D-292 | Learned Editor: Casing Editable | the Learned Words editor's per-entry dialog should allow fixing a casing mistake |
| D-293 | Editing: Learning Fully Off | /D-294: Learned Words Edit Dialog Redesigned Around The Casing Field, Plus A Real Gap It Surfaced |
| D-294 | Layout Redesign Question | /D-294: Learned Words Edit Dialog Redesigned Around The Casing Field, Plus A Real Gap It Surfaced |
| D-295 | Language Selector Default (§217) | Learned Words / Blacklist Language Selector Now Defaults To The Keyboard's Own Active Language |
| D-296 | Learned Editor: Square Buttons | D-295 Confirmed; Learned Words' Copy/Save Buttons Made Square, Not Wide |
| D-297 | Mini-AI Entry Removed | "Mini KI aktivieren" (`d126_tier3_enabled`) removed entirely, folded into a new "Disabled" entry on |
| D-298 | Highlighting Options Reduced | "Highlighting" (`c04_highlight_enabled`) removed entirely, folded into a new "No highlighting" |
| D-299 | Order: The Rest (Mechanical) | the rest, mechanical |
| D-300 | Two Reorder Requests (§219) | Two Further Settings Reorder Requests From §219's Own Round |

## D-301–D-360

| No. | Short Label | Topic (Original Title, Abridged) |
|-----|----------------|--------------------------------|
| D-301 | Never Rewrite Slider Values | C-08 Per-Key Corner-Symbol Override Removed Entirely - Only The Per-Language Default Remains |
| D-302 | Colourful Language Dialog | C-04 Highlight-Colour Preference Now Previews Each Choice As Its Own Text Colour |
| D-303 | Google Keep Retest Confirmed | Confirmed; D-304: Backup Export Now Follows The Settings Screen's Own Order And Never Carries The Diagnostics Toggle |
| D-304 | Export in Display Language | Confirmed; D-304: Backup Export Now Follows The Settings Screen's Own Order And Never Carries The Diagnostics Toggle |
| D-305 | Calibration Flag Not Exported | The Flagged `k01_calibration_offered` TODO From §224 Actioned The Same Way As The Diagnostics Toggle |
| D-306 | Dictionary Tagging Fix | /D-306-followup/D-345: Dictionary Garbage Cleanup - 348 Noise Entries Removed |
| ↳ D-306-followup | Cleanup: Tagged Rows | follows the base number |
| D-307 | Pack Update Mechanism | Language-Pack Update Mechanism |
| D-308 | Update Detection From the Archive | Language-Pack Updates Now Authoritatively Detected From The Archive Itself, Not Just This App's Own Compiled-In Hint |
| D-309 | version.txt Rename | The D-308 Version File Renamed `version.txt`, Dropping The Redundant `<code>` Suffix |
| D-310 | Language Identity Flag | Every Language-Pack File Now Uses A Fixed Name In Its Own Per-Language Folder, Not A `_<code>` Suffix In One Shared … |
| D-311 | Legacy Flat-File Cleanup Removed | D-310's Legacy-Flat-File Cleanup Removed - No Longer Needed |
| D-312 | Rapid Double-Shift Bugs | /D-313: Two Shift-State Bugs - Rapid Double-Tap Losing To G-05, And A Caret Tap Into Existing Text Not Re-Deriving … |
| D-313 | Shift Arm From the Caret Position | /D-313: Two Shift-State Bugs - Rapid Double-Tap Losing To G-05, And A Caret Tap Into Existing Text Not Re-Deriving … |
| D-314 | French AZERTY Typing | RESOLVED (§413 + §415, v1.1.54): D-314's AZERTY geometry now has a real `dictionaries/fr/` |
| D-315 | Version Bump 1.0.0 | Version Bumped To 1.0.0, A Milestone Marker - No Code Change |
| D-316 | Feature Catalog Stale (D-192 Follow-Up) | Confirmed: Feature-Overview Screen Checked On Device |
| D-317 | Emoji Search (SwiftKey Style) | Emoji Search, SwiftKey-Style ("poop" Finds 💩) |
| D-318 | Two Visibility Fixes Confirmed | Confirmed: Framed Action Icons + Query Chip Checked On Device |
| D-319 | Only One Composing Chip Visible | Fixed a Real Regression - Suggestion Bar "Doubled" Whenever Autofill Inline Suggestions Were Left Over From a … |
| D-320 | Comma Arms Auto-Space | Confirmed: Comma Parity and the Digit-Glue Decimal Case Both Checked On Device |
| D-321 | App Icon (Design) | Real App Icon + F-Droid Store-Listing Icon - an "A" Keycap With the T-06 Touch-Zone Visualisation, Replacing the … |
| D-322 | App Icon (Implementation) | Card Size Reverted 66x66 -> 46x46 - Real-Device Evidence Beat the Documented Safe Zone |
| D-323 | Doubled Bar: Row Never Collapsed | The D-319 "Doubled Bar" Bug Had a Second Half - suggestionRow Itself Never Collapsed When Autofill Took Over the Slot |
| D-324 | Clipboard Chip Displacement | /D-325: Root Cause Confirmed From a Real Log (an Unstable Autofill Responder in Signal), Debounced Instead of … |
| D-325 | Autofill Inline Only in Credential Fields | /D-325: Root Cause Confirmed From a Real Log (an Unstable Autofill Responder in Signal), Debounced Instead of … |
| D-326 | Signal Chip Stays (Closure) | Confirmed: Signal's Clipboard Chip Now Stays Put, Closing the D-323..D-326 Suggestion-Bar/Autofill Saga |
| D-327 | Bigram for Bundled Words (Purge) | Bigram/Trigram Context Learning Was Silently Skipped for Every Bundled Word in Canonical Casing; "mein kampf" Bundled … |
| D-328 | Early-Typo Neighbour Escalation | Early Typo Recovery: Neighbour-Substituted Prefix Completion Escalation |
| D-329 | German Pack Rebuilt | German Language Pack Rebuilt and Version-Bumped - D-327's Fix Had Only Reached the Repo Source and the Runtime Purge, … |
| D-330 | deine Register Correction | RESOLVED by §304 (v1.0.57) |
| ↳ D-330-followup | Possessive-Pronoun Audit | follows the base number |
| D-331 | Backspace Unlearn Conflict | Reverted Word Was Immediately Unlearned by the Next Backspace - maybeUnlearnOnBackspaceReturn (D-248) Fired on a Word … |
| D-332 | x as an Unintended Separator | "x" Was Not Treated as a Possible Unintended Separator - Both Over-Space Sets Hardcoded `c v b n m` Only |
| D-333 | Caps-Lock Sentence-Start Window | Double-Tap Shift for Caps Lock Did Not Engage at a Sentence Start (Auto-Capitalisation Active) |
| D-334 | Language Pack Update Safety | Language Pack Update Safety (D-334) |
| D-335 | Backspace-Shift Carry | Backspace-Shift Carry (D-335) |
| D-336 | Extended Letter Popups | Extended Letter Long-Press Popups (D-336) |
| D-337 | Caps-Lock Border Highlight | Caps-Lock Border Highlight (D-337) |
| D-338 | Double-Tap Word-Start Repeated | The double-tap word-start toggle (§264/D-338) worked for the first toggle but not for a repeated one: a |
| D-339 | Double-Tap Repeated (Composing Emptied) | Double-Tap Word Toggle: Repeated Toggle Did Not Work (composing Emptied After First Toggle) |
| D-340 | Backspace Hold: Slide-Off | Backspace Hold — Slide-Off Continuation (D-340) |
| D-341 | à/À on the a Key | Additional Long-Press `à`/`À` on the 'a' Key (D-341) |
| D-342 | German NOUN_OR_VERB Rework | German Dictionary — NOUN_OR_VERB Rework (D-342) |
| D-343 | Caps-Lock Vibration Subtle | Caps Lock Vibration — Direct Vibrator, Subtle Effect (D-343) |
| D-344 | Download Directory Control | (download directory control, spec §30) - RESOLVED, mechanism changed by D-413 (see below) |
| D-345 | Dictionary Noise Scan | (dictionary noise scan, spec §31) - RESOLVED by §301 (v1.0.54); the "Bri" loose end struck |
| D-346 | Fuzzy Loading Indicator | Fuzzy Search Loading Indicator in the Suggestion Bar (D-346) |
| D-347 | Gemini Cursor Nub | Gemini App — Cursor Nub Keeps Disappearing (D-347) |
| D-348 | Double-Tap Backspace Revert | Optional Double-Tap Backspace for Autocorrect Revert (D-348) |
| D-350 | Debounce Empty Composing | The Nub-Drag Corruption Is Fixed - But Reactively Reclaiming Every Intermediate Drag Position Stalls the Gemini … |
| D-351 | D-351 (Closed Again) | CLOSED AGAIN (2026-09-03, no code change - not reproducible) |
| ↳ D-351-followup | Closed Again (Not Reproduced) | follows the base number |
| D-352 | Learned Over Override + Split Three-Way | RESOLVED (§280 v1.0.37, §285 v1.0.41) |
| D-353 | Confidence: Foundations | RESOLVED (§281 v1.0.38, §284 v1.0.40, part of §280 v1.0.37) |
| D-354 | Confidence: Expansion | RESOLVED (§281 v1.0.38) |
| D-355 | User Confirmation (D-355) | RESOLVED (2026-09-01, no code change - user confirmation) |
| D-356 | Umlaut Breaks the Correction Tie | RESOLVED, device-confirmed (§456, v1.2.16) |
| D-357 | Mid-Word + Double-Shift (Fixed Again) | REOPENED then RESOLVED for real, device-confirmed (§449, v1.2.9) |
| D-358 | Revert: One Unhindered Retry | RESOLVED (§289 v1.0.44) |
| D-359 | Revert Arc (With D-358/D-403) | RESOLVED (§289 v1.0.44) |
| D-360 | Declined (D-360) | WON'T FIX (2026-09-04, no code change - discussed and declined) |

## D-361–D-420

| No. | Short Label | Topic (Original Title, Abridged) |
|-----|----------------|--------------------------------|
| D-361 | Sticky-Shift Window (View) | RESOLVED and device-confirmed (§391-§399, v1.1.30-v1.1.38); the retroactive-reinterpretation |
| D-362 | Loading Chip Distinct/Animated | RESOLVED (§338, v1.0.90) |
| D-363 | Auto-Space for Colon/Semicolon | WON'T FIX (2026-08-31, no code change - discussed and declined) |
| D-364 | Doubled Text Chip (Dedup Bug) | RESOLVED (§339, v1.0.91) |
| D-365 | Bigram Fair in Competition | RESOLVED (§340, v1.0.92) |
| D-366 | Bigram Survives Typing | RESOLVED (§340, v1.0.92) |
| D-367 | natu Prefix Ranking | `"natu"` prefix-completion ranking needs several corrections |
| D-368 | Homograph-Tags case-neutral | (case-neutral homograph tagging) - COMPLETE, eight rounds done |
| D-369 | Chip Space Does Not Grow | RESOLVED (§374, v1.1.13) |
| D-370 | Quotes After Punctuation | RESOLVED for the actually-wanted core (§359, v1.0.111); the "more ambitious" half explicitly |
| D-371 | Confidence: Fine-Tuning | RESOLVED (§351, v1.0.103) |
| D-372 | Diagonal Neighbour Counts | RESOLVED (2026-09-01, no code change - already implemented) |
| D-373 | Hyphen Chain: Second Exception | RESOLVED (§356, v1.0.108) |
| D-374 | Resolved by D-416 | RESOLVED by D-416 (§333) |
| D-375 | sollendafur Silent Fix | RESOLVED (2026-08-31, no dedicated fix identified) |
| D-376 | S-12: Speed Chip (km/h) | RESOLVED (§366, v1.1.5) |
| D-377 | A-13: Missed-Backspace Rescue | RESOLVED (§367, v1.1.6) |
| D-378 | Once-Only Guard (Family) | RESOLVED (§357, v1.0.109) |
| D-379 | bzgl. Abbreviation | RESOLVED (§330, v1.0.82) |
| D-380 | Smear Past the Key Edge | RESOLVED and device-confirmed (§403, v1.1.42) |
| D-381 | POS Tag Editable | RESOLVED, device-confirmed (2026-08-31, no code change) |
| D-382 | 2 Key: Apostrophe/Subscript | RESOLVED (§330, v1.0.82) |
| D-383 | Keep List Mode: Caret+Enter | RESOLVED (§389, v1.1.28) |
| D-384 | Declined (D-384) | WON'T FIX (2026-09-01, no code change - discussed and declined) |
| D-385 | Import: Atomic Write | RESOLVED (2026-08-31 decision + §458/v1.2.18 implementation) |
| D-386 | Import Cleanup 60 s | SUPERSEDED BY D-413 (2026-08-31, no version bump - a decision, not new code) |
| ↳ D-386-followup | Is the Imported File the Right One? | follows the base number |
| D-387 | Umlaut Unfold for Other Languages | RESOLVED (§401 architecture + §402 data mechanism, v1.1.40 + v1.1.41) |
| D-388 | Editor Sort Toggle | RESOLVED (§291 v1.0.45) |
| D-389 | Unlearn Flow (C-24) | RESOLVED (§344 v1.0.96 + §345 v1.0.97 + §347 v1.0.99 + §348 v1.0.100 + §349 v1.0.101) |
| ↳ D-389-followup | C-24 Follow-Ups (Never/Durations/Families) | follows the base number |
| D-390 | Capital Tolerance for Abbreviations | WON'T FIX (2026-09-01, no code change - discussed and dropped) |
| D-391 | Cross-Word Fusion | RESOLVED (§454, v1.2.14) |
| D-392 | Capital Fix (Third) | RESOLVED (§353, v1.0.105) |
| D-393 | Play Store: Enter Without Submit | RESOLVED (§390, v1.1.29) |
| D-394 | Calculator Digits Like a Phone | RESOLVED, digit-mirror only (§330, v1.0.82) |
| D-395 | Gesture-Bar Spacing Adjustable | WON'T FIX (2026-09-03, no code change - user's own root-cause correction) |
| D-396 | Haptics Follow the OS Slider | RESOLVED and device-confirmed (§405-§409, v1.1.44-v1.1.48) |
| D-397 | Row Drift Cap | RESOLVED (§453, v1.2.13) |
| D-398 | C-23: Language-Switch Threshold | RESOLVED (§330, v1.0.82) |
| D-399 | C-03: Minimum 3 | RESOLVED (§330, v1.0.82) |
| D-400 | Layout Pinned to the System Language | RESOLVED (§331, v1.0.83) |
| D-401 | Cursor Control Row | RESOLVED, implemented (§460, v1.2.20) |
| D-402 | Dictionary Cleanup Package | /D-345/D-330-followup/D-367 - ALL COMPLETE (§301 v1.0.54 + §302 v1.0.55 + §303 |
| D-403 | Acronym Shield (learnedCasingOf) | RESOLVED (§280 v1.0.37, §289 v1.0.44, §325 v1.0.78) |
| D-404 | Learned Flooding: Three-Tier Plan | is now fully closed, all three tiers (§388 closed tier 2, the last one open) |
| ↳ D-404-followup | Acronym Protection | follows the base number |
| D-405 | Sentence Start Live Only, Never at Commit | Auto-Caps Is A Position Property, Not An Event - Closing D-405's Predicted Live-Arming Gaps (D-406) |
| D-406 | Auto-Caps: A Position Property | Auto-Caps Is A Position Property, Not An Event - Closing D-405's Predicted Live-Arming Gaps (D-406) |
| D-407 | Confidence: Unified | Autocorrect Confidence — A Unified, Graduated Measure Replacing Ad Hoc Gates (D-353/D-354/D-371/D-407) |
| D-408 | Slider Clipping + Split Slider | /D-408/D-409 Device-Confirmed (No Code Change) |
| D-409 | Split Slider Order | /D-408/D-409 Device-Confirmed (No Code Change) |
| D-410 | LanguageRules Interface | / D-410: German compound-forming-particle veto against a false split (A-05) |
| D-411 | Learned Boost (Log + Recency) | Implemented: A Log-Scaled, Recency-Aware Boost For Learned Words' Live Suggestion Ranking |
| D-412 | Lemma Column + Verb Sweep | RESOLVED, fully closed (§305 schema, §306-§315 verb-tagging sweep, §320-§322 lemma |
| D-413 | Download Mechanics (New) | (download directory control, spec §30) - RESOLVED, mechanism changed by D-413 (see below) |
| D-414 | Manual Reclaim Button | RESOLVED (§337, v1.0.89) for the Reclaim half; the Cycle half explicitly shelved, not merely |
| ↳ D-414-followup | Reclaim Chip in the Bar | follows the base number |
| D-415 | Focus Surrender (Declined) | WON'T FIX (device-confirmed, 2026-09-01) |
| D-416 | Auto-Space Delayed | RESOLVED (§333, see History.md for the full account) |
| ↳ D-416-followup | Indicator Deletion + Materialisation Gap | follows the base number |
| D-417 | 2-Key Popup Order | reorder the `2` key's popup - apostrophe ahead of the superscript |
| D-418 | Visual Hint (Open) | OPEN, low priority, not started (2026-09-01) |
| D-419 | Lists Show the Current Value | RESOLVED (§346 v1.0.98 + §349 v1.0.101) |
| ↳ D-419-followup | C-24 Storage Decoupled | follows the base number |
| D-420 | Split at Sentence Start Keeps Its Capital | an A-05 split at a sentence start now keeps its own capital |

## D-421–D-480

| No. | Short Label | Topic (Original Title, Abridged) |
|-----|----------------|--------------------------------|
| D-421 | Reclaim Chip: Keep Bugs |  |
| ↳ D-421-followup | Credential Chip Regression | follows the base number |
| D-422 | English Word Families | English "Wortfamilien" parity project - real POS tags, Wiktionary-sourced inflection forms, lemma-linking, for … |
| D-423 | daß/Strasse Removed | "daß" and the Swiss ss-spelling "Strasse" removed outright from `dict_de.tsv`, never blacklisted |
| D-424 | Greek Word Families | Greek "Wortfamilien" parity project - real POS tags, Wiktionary-sourced inflection forms, lemma-linking, for … |
| D-425 | Greek: Empty POS Rows | the 5,359 empty-POS `dict_el.tsv` rows flagged in §370 fixed, on explicit user request the same day |
| D-426 | Greek Extraction: Markup Bug | a real bug in §370/D-424's own Greek extraction, found via a follow-up "check for markup/noise like the German … |
| D-427 | English: LaTeX Noise | `en/dict.tsv` LaTeX-markup noise cleanup, the same D-402-style follow-up that also surfaced §372/D-426's Greek bug |
| D-428 | V-04 Flash After Clear | the V-04 clipboard-peek button flashed back visible for one render right after its own V-03 clear button emptied the … |
| D-429 | last_touched + Recency | learned bigrams and trigrams now carry their own `last_touched` timestamp, and the recency boost D-411 already gives … |
| D-430 | Save/Forget Swap | the Learned Words editor's per-entry dialog swaps its Save/Forget button roles |
| D-431 | A-13-Gate (hasObviousCandidate) | closed - real device log confirmed the gate fix works, found a genuinely structural (non-bug) limitation, and caught … |
| ↳ D-431-followup | welxmche Diagnostics + Structural Limit | follows the base number |
| D-432 | Gate on the Raw-Coordinate Suggestion | applied D-431's same `hasObviousCandidate()` gate to `rawCoordinateSuggestion` (T-02/D-39's own live preview chip), … |
| D-433 | Mini-AI Explainer Text | (v5) - the last remaining gap: "Mehr erfahren" still sat flush left, not indented with the title/summary column above … |
| ↳ D-433-followup | Mini-AI Row (Five Follow-Ups) | follows the base number |
| D-434 | Abbreviation List Language-Specific | the known-abbreviation list itself is the active language's own - not, as before this fix, always |
| D-435 | Umlaut Mechanics Bug (§401) | enuine bug it was resting on first (D-435, §401): the umlaut/diacritic mechanism |
| D-436 | Variants Stack (Base to Variants) | ack (base letter -> known variants, D-436), loaded exactly like `hints.tsv`/ |
| D-437 | Smear Into the Inter-Key Gap (With D-380) | pressed key's own bounds; D-380/D-437: a smear that *does* leave the key's own bounds (e.g. into the inter |
| D-438 | Bigram Visibility | recording a learned bigram (D-327) is not by itself enough to ever *see* it suggested - the candidate |
| D-439 | Casing Rows Not Migrated | ) stay. Existing rows deliberately NOT migrated (display-only difference; W-01 fixes on demand). |
| D-440 | Both Casings in the Bar | RESOLVED and device-confirmed (2026-09-04, §411 display fix v1.1.50 + §412 commit fix |
| D-441 | French Pack | RESOLVED (§413 + §415, v1.1.54): D-314's AZERTY geometry now has a real `dictionaries/fr/` |
| D-442 | English Confusables Scan | 's own two-item backlog (frequency-correction + noise audit for `en/dict.tsv`, both named-but-not-started in … |
| ↳ D-442-followup | Confusable Side Effects (en) | follows the base number |
| D-443 | Spanish Pack | RESOLVED (§416, v1.1.55): first Spanish `dictionaries/es/` pack, built fully autonomously and |
| D-444 | Spanish POS Source | (§417, v1.1.56): the POS-tagging source above (kaikki.org's Spanish |
| D-445 | Portuguese Pack | a conservative, rule-based Portuguese noun/adjective plural generator, plus a preposition-tagging audit across every … |
| ↳ D-445-followup | pt Plural Generator | follows the base number |
| D-446 | Italian Pack | first Italian language pack, second of the three-language (pt/it/nl) overnight one-shot round - full … |
| D-447 | Dutch Pack | first Dutch language pack, third and final of the pt/it/nl overnight one-shot round - a real, serious calibration bug … |
| D-448 | Polish Pack | first Polish language pack, first of a second two-language (pl/tr) autonomous round, requested only after checking … |
| D-449 | Turkish Pack | Turkish's dotted/dotless İ/I capitalisation, closing the "still-open design question" named at the end of D-449 … |
| ↳ D-449-followup | Turkish İ/I | follows the base number |
| D-450 | 18-Language Round | Cyrillic-vs-Cyrillic auto-detection, closing the Open TODO §441 first flagged |
| ↳ D-450-followup | Language Profiles + Cyrillic Detection | follows the base number |
| D-451 | AltGr Popup Haptics | RESOLVED (§448, v1.2.8) |
| D-452 | Gemini Persistent Performance Problem | RESOLVED, device-confirmed by the user on 2026-09-08 (§477, v1.2.37) - including the long-token |
| ↳ D-452-followup | Performance Problem: Follow-Ups | follows the base number |
| D-453 | Double-Consonant Unfold | RESOLVED (§448, v1.2.8) |
| D-454 | Language-Pack Screen Reworked | RESOLVED (§447, v1.2.7) |
| D-455 | Reclaim Block (Gemini Fields) | RESOLVED, device-confirmed (§450, v1.2.10) |
| D-456 | Unlearn Covers the Casing | CLOSED, device-confirmed working (2026-09-08, no code change) |
| D-457 | Acronym: Canonical Restore | RESOLVED, device-confirmed (§450 + §452 followup, v1.2.10/v1.2.12) |
| D-458 | From Word 2 Without Chips | RESOLVED, device-confirmed (§451, v1.2.11) |
| D-459 | Backspace Pre-Caret Deletion (Observed) | WON'T FIX for now, deliberately deferred (2026-09-07, no code change) |
| D-460 | Chip Disappearance (Race, Closed) | CLOSED, device-confirmed (2026-09-08); no dedicated fix was ever written, so the mechanism |
| D-461 | Auto-Caps Only When Unambiguous | RESOLVED, device-confirmed (§478, v1.2.38; confirmed 2026-09-09) |
| D-462 | Lemma Repair (Conservative) | RESOLVED for the conservative scope (§483, v1.2.43), device-confirmed (2026-09-24); the wider |
| D-463 | Device-Confirmed Point (D-463) | device-confirmed (2026-09-09) |
| D-464 | quality_gate: Noun Marker | RESOLVED (§479, v1.2.39) |
| D-465 | Prefix Lookup Indexed | Prefix Lookup Is Index-Backed (D-465) |
| D-466 | zum-gluck Bogus Row | "zum gluck" autocorrected to "Gluck" instead of "Glück"; root-caused to a single bogus dictionary row, fixed by … |
| D-467 | German Lemma Errors | RESOLVED, device-confirmed (§482, v1.2.42; confirmed 2026-09-17) |
| D-468 | Lemma Repair: 31 Packs | RESOLVED, device-confirmed (§484, v1.2.44; confirmed 2026-09-17) |
| D-469 | Dictionary Bug (Pair With D-470) | device-confirmed (2026-09-12) |
| D-470 | Second Bug (Pair With D-469) | /D-470 - two independently-reported bugs closed in one round. D-469 (dictionary) |
| D-471 | Analysed and Declined | WON'T FIX, analysed and explicitly declined (2026-09-12), not guessed at |
| D-472 | Emoji Return Into the Extra Row | the emoji panel's own "return to keyboard" tab moved into the extra row, replacing the emoji button's own slot with … |
| D-473 | Eight-Symptom Round (dich/dir) | CLOSED IN FULL, all eight reported symptoms device-confirmed fixed (2026-09-17) |
| ↳ D-473-followup | fragt/fragte + the aber Mystery | follows the base number |
| D-474 | Touch-Zone Learning Freezable | Touch-Zone Learning Can Be Frozen (D-474) |
| D-475 | Clean Learning Fix (Open) | OPEN, not started (2026-09-20): the "clean fix" for the touch-zone learning signal - needs its |
| D-476 | Drum-to-drum Tag | FIXED and device-confirmed (§500, v1.2.60; confirmed 2026-09-24): `Drum` was tagged bare `NOUN` in |
| D-477 | Fusion Metric: Word Model | FIXED and device-tested by the user (§498 v1.2.58 + §499 v1.2.59; confirmed 2026-09-20): the A-06/D-391 |
| D-478 | UI Translations (32 Languages) | RESOLVED (§501-§503, 2026-09-20; the recommendation below on (1) was overruled by the user) |
| D-479 | Use the Spurious-Space Position (Idea) | OPEN, idea only, deliberately not started (2026-09-20): use the spurious space's own tap position |
| D-480 | wer Frequency Correction | `wer` was silently autocorrected to `der`; its German frequency raised (German data pack only) |

## D-481–D-540

| No. | Short Label | Topic (Original Title, Abridged) |
|-----|----------------|--------------------------------|
| D-481 | F-Droid-Reproducible APK | release APK made acceptable to F-Droid's reproducible-build pipeline: no Google "Dependency metadata" signing block, … |
| D-482 | R8 Enabled | R8 enabled for the release build at F-Droid maintainer linsui's request (MR 44142, "Enable r8") |
| D-483 | Launcher Label | RESOLVED (§507, v1.2.67; reported 2026-09-28, device-confirmed 2026-09-28): the launcher label "AdaptKey Settings" is … |
| D-484 | Back Arrow (Settings) | RESOLVED (§507, v1.2.67; reported 2026-09-28, device-confirmed 2026-09-28): Settings sub-screens have no visible Back … |
| D-485 | Calibration: OK Button | RESOLVED (§507, v1.2.67; reported 2026-09-28, device-confirmed 2026-09-28): the calibration screen has no OK/Done … |
| D-486 | Space Below the Keyboard | RESOLVED and fully closed (§508 - §510, v1.2.70): the keyboard sat a gesture-bar-height too high on a Chinese phone … |
| ↳ D-486-followup | Dropdown Rejection | follows the base number |
| D-487 | Dropdown Prototype Dropped | WITHDRAWN and closed (2026-09-28, §510; user confirmed the c06 look as final): the inline `DropDownPreference` … |
| D-488 | Blacklist Confirmation Chip | blacklist confirmation chip + per-entry provenance + the no-mark rule for bundled-casing words; the reported "normal … |
| D-489 | Double-Shift Breaker | RESOLVED (§512, v1.2.72): an intervening keystroke on another key (letter/space/delimiter/backspace/ |
| D-490 | Double-Backspace Default | RESOLVED (§536, v1.2.96), device-confirmed 2026-10-31 ("sieht gut aus"): the D-348 double-tap-Backspace revert is the … |
| D-491 | Shift Arm Protects the Manual Press | RESOLVED (§513, v1.2.73), device-confirmed 2026-10-26: a manual Shift press (arm or deliberate |
| D-492 | Paste Form (Span Liveness) | OPEN, reported 2026-10-23, root-caused by code reading (2026-10-23, refined same day with the |
| D-493 | schmeißen Report | RESOLVED (§529, v1.2.92), closed 2026-10-31 without its own code round: the reported "schmeißen" -> "sch Meißen" … |
| D-494 | Foreign Words Not Learned | RESOLVED, device-confirmed (§513, v1.2.73; confirmed 2026-10-26): foreign-dictionary words (English |
| D-495 | Swipe = One Movement | individual taps can never compose into a swipe any more; a swipe is now, by construction, one continuous … |
| D-496 | Review Corrections (Five) | review follow-ups to §513: five corrections to the D-489/D-491/D-494 code, found by a six-track review of the … |
| D-497 | Variants in the Pack Hint | RESOLVED (§518, v1.2.77) |
| ↳ D-497-followup | Variants Rollout (15 Packs) | follows the base number |
| D-498 | Backslash Beside the Slash | RESOLVED (§517, v1.2.76) |
| D-499 | Slash Into the Comma Popup | RESOLVED (§516, v1.2.75) |
| D-500 | C-28 Auto-Caps Toggle | RESOLVED (§537, v1.2.97), device-confirmed 2026-10-31 ("funktioniert wunderbar"): the C-28 "Auto-capitalisation" … |
| D-501 | Dark Theme Follows the System | RESOLVED as simplified (§527, v1.2.90; closed 2026-10-28 - on-device confirmation deliberately waived by the user): a … |
| D-502 | Language Switch Visible | RESOLVED, device-confirmed (§521+§522, v1.2.81/v1.2.82; confirmed 2026-10-26): the G-01 language switch is now … |
| D-503 | n-gram-Pinning | RESOLVED, device-confirmed (§524, v1.2.84; confirmed 2026-10-27): after a function word there is no |
| ↳ D-503-followup | Function Word: No Pinning | follows the base number |
| D-504 | Auto-Split Softened | RESOLVED (§529, v1.2.92), device-confirmed 2026-10-29: auto-split tuning - the A-05 split no longer scales with the … |
| D-505 | Import Streaming | RESOLVED, end-to-end verified (§528, v1.2.91; implemented 2026-10-28, NOT yet device-confirmed): the whole … |
| D-506 | Base Pack Hint | IMPLEMENTED (2026-10-29, same session as D-504's data half; rides the same 1.2.92/588 release; a static text, so … |
| D-507 | Combined Slot Three-State | RESOLVED (§531-§532, v1.2.93), device-confirmed 2026-10-29: the bottom-row combined key's slot becomes one … |
| D-508 | Slow-User Gesture Calibration | RESOLVED (§534, v1.2.94), device-confirmed 2026-10-31: the gesture/long-press calibration for slow users - the … |
| D-509 | Alt Assignment: Corner Model | the Alt-Belegungs-Reform - RESOLVED, device-confirmed (§538; v1.2.98-v1.2.104, versionCode 594-600; closed … |
| D-510 | Alt Assignment: Popup Geometry | (v1.2.99, placement corrected v1.2.103/v1.2.104) - the popup geometry |
| D-511 | Alt Assignment: Number Row | (v1.2.100) - the number row |
| D-512 | Alt Assignment: Letters Page | (v1.2.101) - the letters page |
| D-513 | Alt Assignment: Hint Data + Merge | (v1.2.102) - the hints data |
| D-514 | Alt Assignment: Docs Phase | (rides v1.2.102, docs-only, no bump) |
| D-515 | Apostrophe Opt-In | IMPLEMENTED (§539, v1.2.105), NOT yet device-confirmed: the apostrophe key's opt-in for the non-English layouts … |
| D-516 | Glide Typing (Core) | G-09 glide-typing ("Gesteeneingabe"/Glide-Typing) - R3 (D-518, §542) OPEN as the community-feedback round since … |
| D-517 | Glide R2 (First Full Release) | , R2: glide typing's complete first release - switch, stroke classification, commit path, live preview, pinned chip, … |
| D-518 | Glide R3 (Community Round) | , R3 opened: the user's own verdict hands glide typing to the community; version scheme switches to 1.3.3+; the … |
| D-519 | Tilde in Front (Page 2) | RESOLVED, device-confirmed (§543+§544+§545, v1.3.6; closed 2026-11-12: "Perfekt, so können wir das Thema abhaken"): … |
| D-520 | Currency on d (Dropped) | RESOLVED, device-confirmed (§543+§544+§545, v1.3.6; closed 2026-11-12: "Perfekt, so können wir das Thema abhaken"): … |
| D-521 | & on k | RESOLVED, device-confirmed (§543+§544+§545, v1.3.6; closed 2026-11-12: "Perfekt, so können wir das Thema abhaken"): … |
| D-522 | Caret Slot (Circumflex) | RESOLVED, device-confirmed (§543+§544+§545, v1.3.6; closed 2026-11-12: "Perfekt, so können wir das Thema abhaken"): … |
| D-523 | Currency on the $ Slot | RESOLVED, device-confirmed (§543+§544+§545, v1.3.6; closed 2026-11-12: "Perfekt, so können wir das Thema abhaken"): … |
| D-524 | Apostrophe Corner: Double Quote | RESOLVED, device-confirmed (§543+§544+§545, v1.3.6; closed 2026-11-12: "Perfekt, so können wir das Thema abhaken"): … |
| D-525 | Wide Popups: Interleave (Short) | RESOLVED, device-confirmed (§543+§544+§545, v1.3.6; closed 2026-11-12: "Perfekt, so können wir das Thema abhaken"): … |
| D-526 | Popup Arrangement Confirmed | RESOLVED, device-confirmed (§543+§544+§545, v1.3.6; closed 2026-11-12: "Perfekt, so können wir das Thema abhaken"): … |
| D-527 | Currency Key as a Symbol | RESOLVED, device-confirmed (§543+§544+§545, v1.3.6; closed 2026-11-12: "Perfekt, so können wir das Thema abhaken"): … |
| D-528 | Rescued Parked Press | the rescue (gated parked press) + full drop diagnostics |
| D-529 | Duplicate Pushes Skipped | identical suggestion-bar pushes skipped |
| D-530 | Shared Lookback Read | one shared lookback read for the time/speed-unit triggers |
| D-531 | !?# Cascade (Page Navigation) | /D-533/D-534 - IMPLEMENTED (§547+§548, v1.3.8/608 + v1.3.9/609) - D-531 DEVICE-CONFIRMED (2026-11-13: "die neuen … |
| D-532 | Glide: Icon + Extra-Row Button | (v1.3.9) |
| D-533 | Glide: Commit on Finger Lift | (v1.3.9) |
| D-534 | Glide: Field Debug Logging | (v1.3.9) |
| D-535 | Multi-Touch Separation | IMPLEMENTED (§549, v1.3.10/610) - D-535 IS THE PROVEN MULTI-TOUCH FIX (code-proven, device-side overlap repro … |
| D-536 | Glide Commit to the Word End | the glide commit model, corrected as the user specified |
| D-537 | UPs Recovered + Logged | IMPLEMENTED (§550, v1.3.11/611) - SAFETY NET + OBSERVABILITY (inert under the healthy delivery the D-540 fix … |
| D-538 | Unbuffered Dispatch | IMPLEMENTED (§551, v1.3.12/612) - SAFETY NET, inert under healthy delivery: unbuffered touch dispatch + recovery … |
| D-539 | Degraded-Space Safety Net | IMPLEMENTED (§552, v1.3.13/613) - SAFETY NET, inert under healthy delivery (the D-540/D-543 round confirmed healthy … |
| D-540 | Root Cause: beginPress Return | IMPLEMENTED (§553, v1.3.14/614), DEVICE-CONFIRMED (2026-11-13: "Es geht endlich wieder" - every touch delivered, … |

## D-541–D-600

| No. | Short Label | Topic (Original Title, Abridged) |
|-----|----------------|--------------------------------|
| D-541 | Glide Button Hardened + Haptics | IMPLEMENTED (§554, v1.3.15/615) - DEVICE-CONFIRMED via the extended test log (2026-11-13): the extraRowToggle line … |
| D-542 | Glide: Personal Geometry | the R3 calibration finding from the first real glide log - the claim's passing radius was the gate, and the geometry … |
| D-543 | Settings: Live Sync | IMPLEMENTED (§556, v1.3.18/618) - DEVICE-CONFIRMED (2026-11-13: "das können wir jetzt so abschließen. Das hat … |
| D-544 | Apostrophe = Word Character | IMPLEMENTED (§557, v1.3.19/619) - DEVICE-CONFIRMED (2026-11-18: "Gerätebestätigt. Das hat geklappt."): the dedicated … |
| D-545 | jetzt Frequency + Provider Proximity | IMPLEMENTED (§558, v1.3.20/620) - NOT yet device-confirmed: the German "jetzt" frequency recalibrated for the … |
| D-546 | jetzt Chips: Own Ranked Slot | IMPLEMENTED (§559, v1.3.21/621) - NOT yet device-confirmed: the S-11 dual-casing chips take their candidate's own … |
| D-547 | Learned Entry With a Bundled Reading | IMPLEMENTED (§560, v1.3.22/622) - NOT yet device-confirmed: a freshly learned entry for an already-bundled word is … |
| D-548 | Pinned at the Leading Slot | IMPLEMENTED (§561, v1.3.23/623) - DEVICE-CONFIRMED (2026-11-19: "Ole! Das ist behoben. Jetzt ist es wie gewünscht." - … |
| D-554 | Swipe Up: Number Row + Extra Row | IMPLEMENTED (§562, v1.3.24/624) - NOT yet device-confirmed: the C-09-off letters surface gets its digits back by … |
| D-555 | Bottom-Row Emoji Key | IMPLEMENTED (§563, v1.3.25/625) - DEVICE-CONFIRMED (2026-11-19: "Perfekt. So läuft das. Verhält sich genau richtig." … |
| D-556 | Re-Sort Delay 0 (Key Rename) | IMPLEMENTED (§564, v1.3.26/626) - DEVICE-CONFIRMED (2026-11-19: "Ja, so passt das."): the C-02 re-sort delay defaults … |
| D-557 | A-03: Chips Stay | IMPLEMENTED (§565, v1.3.27/627) - DEVICE-CONFIRMED (2026-11-21): an A-03 foreign verdict no longer empties the suggestion bar … |
| D-558 | Competing Lowercase Gate | IMPLEMENTED (§566, v1.3.28/628) - NOT yet device-confirmed: §6 rule 3 gains a competing- lowercase gate - "dur" no … |
| D-559 | Feature Tip: Trigger | Trigger definition - what counts as auto-correction | ← Plan `feature-tips.md` |
| D-560 | Feature Tip: Mechanism/Catalog | Generic FeatureTips mechanism + catalog | ← Plan `feature-tips.md` |
| D-561 | Feature Tip: Storage | FeatureTipStore persistence | ← Plan `feature-tips.md` |
| D-562 | Feature Tip: Bar Integration | Bar integration - injection into showSuggestions() | ← Plan `feature-tips.md` |
| D-563 | Feature Tip: Lifetime | Tip lifetime (auto-hide after two commits) | ← Plan `feature-tips.md` |
| D-564 | Feature Tip: Chip Design | Chip design (violet, sparkle prefix) | ← Plan `feature-tips.md` |
| D-565 | Feature Tip: Reset Button | Reset button on the feature-overview page | ← Plan `feature-tips.md` |
| D-566 | Feature Tip: Strings (32 Languages) | Tip strings (32 locales) | ← Plan `feature-tips.md` |
| D-567 | EN Veto Blocker Data Fix | the English dictionary's two D-106 veto blockers removed - en/dict.tsv loses `mut`/`Dur`/`muts`, de `Dur` 501 -> 100 (pack 53) | ← Plan `english-dictionary-quality.md` |
| D-568 | EN Function-Word Flexion Sweep | EN function-word flexion artefacts swept - `ands` (292,861, rank 6) and 52 siblings out, top-25 clean | ← Plan `english-dictionary-quality.md` |
| D-569 | DE↔EN Overlap Sweep | EN dictionary loses 346 German-corpus rows (incl. 34 mojibake); D-106 veto victim census 380 -> reviewed 57-word whitelist | ← Plan `english-dictionary-quality.md` |
| D-570 | EN Proper-Name Sweep | EN proper-name sweep - 26,897 rows out (115,846 -> 88,958), persons incl. John 10,247, occupation twins lowercase in | ← Plan `english-dictionary-quality.md` |
| D-571 | EN Contractions | 43 contraction rows enter en/dict.tsv - don't 62,000 ... ma'am 1,000, fixed documented rank list | ← Plan `english-dictionary-quality.md` |
| D-572 | EN Pinning Stopwords | EnglishRules.pinnedContinuationStopwords populated - no Wiktionary-noun pins after the/of/and; v1.3.29/629 | ← Plan `english-dictionary-quality.md` |
| D-573 | EN Confusables Healed | 780 rare sides raised to safe/75, 134 junk pairs sides removed - zero silent-autocorrect confusables left outside the blacklist | ← Plan `english-dictionary-quality.md` |
| D-574 | EN Capitalisation: Re-Tagging | 4,286 NOUN,PROPER_NOUN rows -> NOUN,OTHER (D-441); china/ottoman/sir stay small, 214 always-capital exceptions keep their capital | ← Plan `english-dictionary-quality.md` |
| D-575 | EN-Pipeline + Regression | build_en_dict.py verify + version stamp, quality_gate --lang en, EnglishDictionaryQualityEvaluationTest +7 | ← Plan `english-dictionary-quality.md` |
| D-576 | EN Residue: Leakage + Turkey | above-threshold German leakage swept (108 rows), Turkey re-tagged for the bird reading; Tower/Golden/Bay worry disproven | ← Nachfolge Plan `english-dictionary-quality.md` |
| D-577 | DE: Orphaned Lemma Links | all 479 orphaned lemma links cleared, DE gate passes clean, pack 53 -> 54 | ← Nachfolge Plan `english-dictionary-quality.md` |
| D-578 | EN Reseed Forced | BUNDLED_DICTIONARY_VERSION 2 -> 3 - existing installs finally see the plan's bundled-EN data on update | ← Nachfolge Plan `english-dictionary-quality.md` |
| D-579 | Catalog Miss: Dur Fix | LanguagePackCatalog German 52 -> 54 - "Update verfügbar" hint restored; Dur 100 reaches installs | ← Nachfolge Plan `english-dictionary-quality.md` |
| D-580 | dur->dir Device-Confirmed | device-confirmed: root cause was the un-pushed hosted pack (52); after push + pack-54 import dur->dir fires silently | ← Nachfolge Plan `english-dictionary-quality.md` |
| D-581 | Markup Artefact Sweep (DE+EN) | sweep of markup artefacts and non-typable rows in de/en dictionaries (nbsp rank 21/75, entity fragments, 333 embedded-space rows) + gate denylist | ← Plan `dictionary-quality-next-level.md` |
| D-582 | Golden-Set Harness | German chat golden-set evaluation harness with baseline metrics (chip@1, silent-correction precision/recall) + tuning of the not-yet-device-tuned ranking constants | ← Plan `dictionary-quality-next-level.md` |
| D-583 | German Messaging Register + Contractions | German messaging-register floors (danke/bitte/hallo/tschüss-class) + apostrophe contractions (geht's-class) | ← Plan `dictionary-quality-next-level.md` |
| D-584 | Bigram Revision + EN Refresh | bigram hygiene and chat-context coverage for de (orphans, EN leakage, greeting pairs) + first en bigram refresh | ← Plan `dictionary-quality-next-level.md` |
| D-585 | Register Calibration Procedure | reproducible register-calibration procedure (curated floors or build-time informal-corpus blend) for every language pack | ← Plan `dictionary-quality-next-level.md` |
| D-586 | German Confusables Audit | German QWERTY-confusables ratio audit after the EN D-573 precedent - zero silent pairs outside the curated blacklist | ← Plan `dictionary-quality-next-level.md` |
| D-587 | Veto Residual: Frequency Threshold | residual veto victims (34 whitelisted legitimate EN words) - frequency-scaled D-106 veto decision | ← Plan `dictionary-quality-next-level.md` |
| D-588 | Deployment Pins + Visibility | deployment invariant pins (catalog == version.txt, reseed discipline) + visibility of dictionary rounds | ← Plan `dictionary-quality-next-level.md` |
| D-589 | Verb Tail Decision | unattested verb-form tail decision (5,591 freq-1 VERB rows, D-462 rest) | ← Plan `dictionary-quality-next-level.md` |
| D-590 | Lemma-Family Ranking | optional chip-only lemma-family frequency inheritance for ranking (no autocorrect change, no build-time minting) | ← Plan `dictionary-quality-next-level.md` |
| D-591 | English Colloquial Register | English colloquial/abbreviation register round (gonna/ok/btw/idk-class, y'all) + gate floors | ← Plan `dictionary-quality-next-level.md` |
| D-592 | Blueprint Rollout | roll the German blueprint (gate defaults, register floors, confusables audit) out to the language packs | ← Plan `dictionary-quality-next-level.md` |
| D-593 | Space Update Marker Signal | space-bar update marker signal for the active language - exact `buildRow()` predicate (installed + catalog newer + D-334 suppression) recomputed at the service's label refresh points | ← Plan `space-update-marker.md` |
| D-594 | Amber Space Marker Visual | amber full-fill space key (letters surface only) with a two-line centered label: endonym + localized "Update verfügbar" | ← Plan `space-update-marker.md` |
| D-595 | Space Long-Press Update Shortcut | while an update is pending, space long-press opens LanguagePacksActivity highlighted - D-401 cursor control pauses until installed, regardless of the setting | ← Plan `space-update-marker.md` |
| D-596 | Post-Install Green Flash | one-shot green space-bar fill flash on the next keyboard appearance after a successful pack install | ← Plan `space-update-marker.md` |
| D-597 | Pack Quality Ledger | improvement ledger (`dictionaries/quality_ledger.tsv`) with fixed-weight measure classes, scoring script, retroactive start scores for all packs, catalog `quality` field + sum pins | ← Plan `pack-quality-indicator.md` |
| D-598 | Language Pack Row Display | LanguagePacksActivity rows: endonym + localized display name in parentheses, status line with installed version / update arrow, built-in line for English, right-aligned available version + quality score | ← Plan `pack-quality-indicator.md` |
| D-599 | Pack Row Status Strings (32 Locales) | placeholder rework of the language-pack status strings (installed version, update arrow) across all 32 locale files | ← Plan `pack-quality-indicator.md` |
| D-600 | Core Measure Calibration (Basis Notice) | core measure classes in the quality ledger (behavior-defining corrections); a pack shows the base notice while it misses a de-referenced core measure - dynamic, no score threshold | ← Plan `pack-quality-tier.md` |
| D-601 | Fresh-Install Base-Quality Notice | fresh-install toast for packs with a non-empty catalog coreMissing vector (never for updates, never for de) | ← Plan `pack-quality-tier.md` |
| D-602 | Base-Notice Strings (32 Locales) | d601 fresh-install base notice string + d506 static-text rework (drops the "only German" claim) across all 32 locale files | ← Plan `pack-quality-tier.md` |
| D-603 | Nextword Window wkey Dedup | The next-word window dedups fold-variant duplicates (die/Der, in/In, das/Das) to one slot - the higher-scoring surface wins and keeps its word; chip typing keeps S-02/D-196 | ← Device finding of dictionary-quality-next-level.md |
| D-604 | Minor Version Bump 1.4.12 | minor-version milestone marker closing the dictionary-quality-next-level plan (twelve rounds D-581..D-592 + the D-603 device finding), versionCode 648, no code change |
| D-605 | Alt Assignment Operator Relocation | The Alt-assignment follow-up: `*` becomes f's right corner (the ƒ moves to f's left corner, s's star-left vacated), `+` moves from the retired y/z/w slot to c's LEFT corner, `-` lands on g's and `/` on v's right corner (both redundant to the comma popup, which stays); the stale base-copy f=ƒ drops from every overlay pack (lv's own low-quote keeps its corner) | ← User request (2026-11-29) |
| D-606 | Learned-Caps Confirmation Chip | a capitalized learned override of a bundled non-noun word (D-264/D-439's mid-sentence path) gets its own "Groß gelernt: X" confirmation chip at promotion; the drag-down rejection unlearns the entry and vetoes the exact capitalized surface in a new case-sensitive blacklist_casing table - never the lowercase stock word; backup v3 carries the rejections | ← User request (2026-11-30) |
| D-607 | Pending Learn Expiry | a pending (not-yet-promoted) word count (D-37/W-02) untouched for 7 days expires - hard-wired, no setting - so the next increment starts over at 1 instead of silently completing the threshold months later; every increment stamps its last-touched moment, the D-389 daily sweep piggybacks the storage reclaim, and pre-D-607 counts without a stamp are seeded as freshly touched (an update never voids counts already earned) | ← User request (2026-11-30) |
| D-608 | Installed-Language A-03 Routing | the A-03 classifiers are rebuilt from the installed language packs' own profiles only (an uninstalled language can no longer win the classification and block autocorrect), and the minWords guard moves 2 -> 3 - the typed token itself is the context's second word, so two-word list-item contexts ("Test rin" won ENGLISH/rin->run, "Raum rin" won ROMANIAN/suppressed on the real profiles) stay German | ← User request (2026-11-30) |
| D-609 | First-Key Neighbour Confidence | a cost-1 keyboard-neighbour substitution whose only difference is the very first character earns a bounded +0.10 confidence bonus in forUnknownToken ("ofeffer" -> "Pfeffer", freq 157 NOUN, silently autocorrects at MEDIUM) while D-114's "Virhin" -> "Virgin" (mid-word, no bonus) stays chip-only; the first-char neighbour buckets get a 300 floor so the 217-of-222 "pfeffer" margin (D-209's cap starvation) stops one word from killing the class | ← Plan `first-key-neighbour-confidence.md` (2026-11-30) |
| D-610 | Plain-Noun Noise Purge (de) | the plain capitalized NOUN class becomes clean by construction (the D-504 residue class named by the first-key-neighbour round, ~116k rows, ~25-30% artifacts): every row is either proven real (Wiktionary nomen shield / lemma link / compound shield) or leaves the class - PROPER_NOUN retag for genuine names and brands, evidence-backed drop for junk and EN strays, POS fix for mistags; new ledger row Q18, de pack 62 | ← Plan `plain-noun-noise-purge.md` (2026-11-30) |
| D-611 | Noun Curve Split | CorrectionConfidence splits the noun curve: PROPER_NOUN keeps the 2000 reference (rare proper names like "Virgin" stay protected on every level), plain NOUN relaxes toward the non-noun curve (calibration ladder 400 -> 100 -> 25, where the noun penalty is fully gone) - the penalty survives only where it models real corpus epistemics; gated on the D-610 artifact census (<2%) | ← Plan `plain-noun-noise-purge.md` (2026-11-30) |
| D-612 | Acronym Canonical Restore: Any Casing | the D-457 acronym canonical restore fires for every typed casing of a known all-caps entry, not only the all-lowercase one - "Etf"/"Ter"/"Msci" (mid-sentence via Shift, or at a sentence start via the pre-armed shift) commit as "ETF"/"TER"/"MSCI" instead of half-cased; the A-07/D-348 revert covers the rare deliberate "Nato"-style capitalisation, C-28-off still skips the restore entirely | ← User request (2026-11-30) |
| D-613 | German Name Pair Marcin/Marvin | data-only de dictionary fix: the Polish name "Marcin" (15, bare NOUN, ungebräuchlich in the entire German Sprachraum) leaves the dictionary and the genuinely German-used 90s first name "Marvin" enters at 400 (NOUN,PROPER_NOUN) - the v/c QWERTZ-adjacent typo "Marcin" can no longer block autocorrect and now silently corrects to the bundled "Marvin" (confidence 0.788 >= MEDIUM's 0.75), de pack 62 | ← User request (2026-11-30) |
| D-614 | Alt-Popup Selection Hysteresis | the D-01 multi-alternative long-press popup's selection becomes hysteretic: the finger must penetrate deeper than a user-set threshold (default 12 dp, slider 4-24) past the selected cell's shared boundary before the neighbouring entry is selected - the light smear of a held long-press keeps the release default selected, while a small deliberate move still reaches the neighbour; the way back to the cell just left always needs half the threshold (hard-wired, never a second setting), and the D-520 alternating popup's no-cell sentinel only resolves past the same threshold measured from its anchor cell | ← User request (2026-11-30) |
| D-615 | Explicit-Switch Layout Follow | an explicit language switch takes its own layout along: the G-01 space swipe and the D-502 fresh-install adoption show the new language's own physical layout (QWERTZ -> QWERTY for DE -> EN, QWERTZ -> AZERTY for DE -> FR) whenever the new boolean setting is on (default on), while the automatic switches (the D-130 sustained-language promotion, the removed-language fallback) keep the D-400 pin to the system language; the switch's explicitness is persisted next to the language itself (ActiveLanguageStore), so the distinction survives restarts (pre-D-615 installs read the absent bit as false = the plain D-400 pin); the non-Latin override (Greek/Cyrillic) wins either way | ← User request (2026-11-30) |
| D-616 | English Ledger Catch-Up (en) | the bundled English dictionary's quality-ledger catch-up against the German reference column (de 44 vs en 27): the base-notice exit via Q18 (plain-NOUN purge, en-shaped) and Q07 (usage-driven individual fixes), then the structural rounds Q03 (lemma-link foundation + broken-link repair on the mixed 3/4-column asset) -> Q06 (lemma-column repair) -> Q04 (paradigm completion) to score 43:44 - with the per-class transferable-vs-individual breakdown and the chip checklist | ← Plan `english-ledger-catch-up.md` (2026-12-01) |
| D-617 | Post-Round Regression Sweep | the three device regressions reported against the dictionary rounds, fixed without moving the D-603 chain: (1) de data - "Bosch" (400, NOUN,PROPER_NOUN) in beside Marvin, the fold-equal non-word "Bösch" out (the typed token was unknown, so its ö==o fold neighbour won cost-0), pack 63 -> 64; (2) the next-word window keeps a learned entry's own casing when the continuation is personal-only (no bundled bigram carries prev->word; the D-439 deliberately-typed surface survives the D-603 §597 bundled-casing resolution there, corpus-owned rows keep it); (3) a suggestion-chip tap now resolves the open hyphen-compound chain instead of leaking it into the next committed word ("Trogata-bitte"/"Trogata-Elena" garbage compounds), and the pinned COMPOUND chip no longer duplicates an ordinary candidate already on the bar | ← User request (2026-12-03) |
| D-618 | Verbatim-Chip Setting And Chip-Commit Space | the S-06 verbatim "keep as typed" chip becomes a user setting (default on, key `d618_verbatim_chip` - the switch's own label documents the feature): off hides only the verbatim chip while the pending-replacement preview stays pinned and tappable (D-364 dedupe intact; the chip's tap-learning channel goes with the chip, dictionary learning keeps its other paths), and tapping the verbatim chip now commits like any chip acceptance - the literal typed word plus the context-aware trailing space (suggestionTrailingSpace's guard: none mid-text or before existing whitespace/'-'/space-eating punctuation; D-29 punctuation-eats-space arming, D-123 echo guard, shift arm for the next word; declineAutocorrect/learnWord/closeHyphenChainOnTap unchanged) | ← Plan `verbatim-chip-setting.md` (2026-12-03) |
| D-619 | Tip Clipboard-Chips | once-per-feature tip armed at the FIRST push of the D-36/D-266 clipboard chips (display lands on the next ordinary refresh, never over the chip moment itself) | ← Plan `feature-tips-rollout.md` (2026-12-04) |
| D-620 | Tip Emoji Search | once-per-feature tip armed at the first emoji-search RESULT commit (D-317), not at entering the mode | ← Plan `feature-tips-rollout.md` (2026-12-04) |
| D-621 | Tip Next Word | once-per-feature tip armed at the first NORMAL chip tap with empty composing (the D-43 prediction/time/speedUnit acceptance path) | ← Plan `feature-tips-rollout.md` (2026-12-04) |
| D-622 | Tip Language Switch | once-per-feature tip armed at the first D-130 sustained-language promotion, beside the existing toast; chip text carries the language label and teaches G-01 | ← Plan `feature-tips-rollout.md` (2026-12-04) |
| D-623 | Tip Glide | once-per-feature tip armed at the first successfully resolved glide stroke (finishGlideSession with a pending candidate); opt-in only, never fires when glide is off | ← Plan `feature-tips-rollout.md` (2026-12-04) |
| D-624 | Tip Tier-3-Refine | once-per-feature tip armed at the first non-empty applyTier3Outcome with a real backend (never NoopTier3Provider) - Suggestion stays origin-free, so the trigger is the refine event, not an accepted chip | ← Plan `feature-tips-rollout.md` (2026-12-04) |
| D-625 | Onboarding Step "Gestures" | a new GESTURES onboarding step (between language selection and model import) listing the five everyday gestures (f08/f10/f36/f09/f11) plus a dezent extras line; replayable via the existing onboarding_replay entry | ← Plan `feature-tips-rollout.md` (2026-12-04) |
| D-626 | Gesture-Tip-Queue | sequential gesture-tip reveal for EXISTING installs (one per keyboard session, fixed order page-swipe/word-delete/cursor/language-swipe/dismiss, queue derived from the store's shown-flags at service start) - gestures have no natural first-use event, so they are scheduled instead | ← Plan `feature-tips-rollout.md` (2026-12-04) |
| D-627 | Queue Mechanics | the queue arms its head at the first commit of a new session after a grace window (constant), only when no other tip is active; event tips (D-619..D-624) always outrank it; a missed session slot simply lapses | ← Plan `feature-tips-rollout.md` (2026-12-04) |
| D-628 | Rollout Strings (32 Languages) | ~18 new strings (6 feature chips incl. the language-label placeholder, 5 gesture chips, ~7 onboarding lines) across all 32 locale files via a byte-level CRLF-preserving scratchpad script | ← Plan `feature-tips-rollout.md` (2026-12-04) |

---


## D-629–D-688

| No. | Short Label | Topic (Original Title, Abridged) |
|-----|----------------|--------------------------------|
| D-629 | Next-Word Casing: Bundle-Less Branch Keeps Learned | the caps regression: a continuation whose wkey the bundled dictionary does not know at all ("MSCI"->"World") fell to the raw lowercase wkey because the learnedCasingOf lookup was gated on a bundled entry - the bundle-less branch now consults the learned surface; corpus-owned contexts stay D-617 (the personal-top-precedence stage was dropped in implementation planning: ordinary bundled-word typing records learned bigrams, so it would resurface the §593 Der/Das/In flood; the Dank class is fixed at the stock level by D-643 instead); §597/D-617 pins stay green | ← Plan `chip-casing-fixes.md` (2026-12-07) |
| D-630 | Acronym Casing In Chips | the D-612 acronym canonical restore reaches the chip/preview path ("etfs" surfaces "ETFs", not "Etfs") + all-caps sibling ranking: the exact-length entry outranks strictly longer prefix completions ("ETF" before "ETFs" after "etf") | ← Plan `chip-casing-fixes.md` (2026-12-07) |
| D-631 | Backspace Word-Delete Swipe Broken | G-02 (swipe left on backspace deletes the last word) never fires - analyze the guard chain (110 dp field threshold vs. the per-key space class; the D-07 repeat suppression after the first tick), instrument, fix, keep hold-repeat intact; the existing GESTURE_WORD_DELETE tip becomes honest | ← User request (2026-12-07) |
| D-632 | Period Comma Instant Alt-Swipe | a swipe on the period/comma keys opens their alt popup instantly (per-key threshold, D-614 hysteresis intact), bypassing the page-swipe on exactly these two keys; feature tip armed at the first swipe-opened popup | ← User request (2026-12-07) |
| D-633 | URL Page Question Mark | the URL bottom row gains "?" - options: primary alt on the slash key (recommended), into the period TLD popup, or the D-632 instant-popup pattern; user discussion first | ← Plan `question-mark-and-page-navigation.md` (2026-12-07) |
| D-634 | Special Page Question Mark On Exclamation | the special-characters page's "!" key gets its first alternatives with "?" as the primary (right-corner) alt, mirroring the neighbouring ( ) / popup keys | ← Plan `question-mark-and-page-navigation.md` (2026-12-07) |
| D-635 | Math Page Auto-Only Navigation | the manual math-page paths retire: the D-19 cycle becomes letters <-> special page, the page-2 "?123" button drops, the combined-key symbol jump retires or retargets; the math page stays auto-selected for PHONE/NUMBER/DATETIME fields exactly like URL/email; user discussion first, no setting in round one | ← Plan `question-mark-and-page-navigation.md` (2026-12-07) |
| D-636 | Alt Hint Visibility Setting | a new boolean (default show) hides both corner alt-assignment glyphs while every popup path keeps working untouched; the D-98 more-alternatives triangle stays (user call) | ← User request (2026-12-07) |
| D-637 | Long-Press Delay Floor Extension | the long-press delay range reaches further down (150 ms floor today) for extreme fast typists - only after the swipe-conflict analysis pins the smear-tolerance cancel semantics; calibration profiles untouched | ← User request (2026-12-07) |
| D-638 | Space Weight Setting Fate | the c01_space_weight slider's purpose decoded (it trades space width against the comma/period targets, L-02) and the setting removed - the space weight pins to the 3.2 default, email keeps its own fixed 1.8 | ← User request (2026-12-07) |
| D-639 | Learned Purge On Dictionary Update | after every pack install/update and bundled reseed, learned word rows whose exact surface is now bundled are deleted (casing overrides survive), their pending counts reset, bigram/trigram rows kept (canonicalWordFor falls back to the bundled entry); the D-186 one-time purge generalized | ← User request (2026-12-07) |
| D-640 | Import Picker Recent-First | the pack/model import picker shows the fresh download at the top - the public SDK has NO sort-order extra (android-35 verified), so the fix reconsiders the EXTRA_INITIAL_URI Downloads hint (the Recent view is newest-first); device verification then decision | ← User request (2026-12-07) |
| D-641 | LLM Casus Next-Word | the mini-LLM joins next-word production at the empty-composing moment (today it only refines a composing token): casus-correct continuation chips behind a new battery setting + battery-saver pause, accepted chips learn bigrams, word families fill on the fly, learned lemma links become exportable (backup + stock TSV); design discussion first, then M1-M3 | ← User request (2026-12-07) |
| D-642 | Tip Space Update Shortcut | once-per-feature tip armed at the FIRST display of the space-bar update marker (D-593/D-594), teaching the D-595 long-press-on-space shortcut into LanguagePacksActivity; existing installs arm at their next pending-update display, a rejected arm (another tip active) self-heals at the next marker refresh | ← Plan `space-update-shortcut-tip.md` (2026-12-07) |
| D-643 | Next-Word Stock Casing Repair | the bundled corpus itself never proposes a wrong-cased continuation: de dict.tsv continuation surfaces repaired at the source (fold-key surface/POS - e.g. "vielen"->"Dank", the noun absent from stock entirely; bigram.tsv rows carry fold keys only), POS/context census + review list per the D-616 discipline, de version.txt 64->65 rides the D-334 reseed; composes with D-629 (personal top precedence) and D-639 (stock-equal learned rows cleaned after the update) | ← Plan `chip-casing-fixes.md` (2026-12-07) |

| D-644 | Keyboard Skins | the keyboard's look becomes a setting: classic (today's look) plus Gboard-style palettes (system-following/light/dark), one skin applied across keyboard, suggestion bar, extra row and emoji panel; arrived by merging external GitHub PR 26 (nielstron), stored key aligned to the schema-conform d644_keyboard_skin | ← External PR 26 (merged 2026-12-08) |

| D-645 | Email-Mode Comma Key | the email bottom row's dash key becomes the comma key - multi-recipient To-fields are comma-separated and the row had no comma at all: tap types `,`, its reduced popup `[- _]` keeps dash (straight long-press, same direct commit as today on `@`) and underscore (one slide) at the same key position, the `@` popup stays `[- _ +]`; all six letter geometries share `emailBottomRow` | ← User request (2026-12-10), plan `email-mode-comma.md` |
| D-646 | Double-Shift Case Learning Migration | the retroactive double-shift case change migrates the user's evidence: a learned entry recases atomically (the D-293 recase semantics, user_edited set), a bundled word's deliberate new casing learns as an explicit override (D-264/D-606 territory - direct-learn recommendation, design call open), the reverse move deletes the override; bigram/trigram rows are fold-keyed and stay put (canonicalWordFor resolves the new surface), pending counts are fold-keyed and unaffected | ← User request (2026-12-10), plan `double-shift-case-round.md` |
| D-647 | Double-Shift Case Tips | two once-per-feature tips on the FeatureTips channel: one armed at the first completed retroactive double-shift case change, one at the first retroactive reclaim teaching the case trick - performing the case change directly suppresses the reclaim-teaching tip (the demonstration replaces the lesson) | ← User request (2026-12-10), plan `double-shift-case-round.md` |
| D-648 | LLM Chips Amber | every mini-LLM-sourced chip renders amber so LLM suggestions are visually distinct from dict/learned chips: origin visibility at the tier-3 merge/render seam (narrow channel beside the D-624 origin-free Suggestion design), skin-aware amber colour pair per the D-564 colour-semantic pattern, distanced from the bar's existing orange; merged into the D-641 finale per user decision 2026-12-10 as its own M0 milestone, automatically covers the finale's next-word chips; the D-654 round extends the tint to the DIFF PORTION of a casus-corrected chip | ← Plan `llm-casus-next-word.md` (2026-12-10; the plan removed 2026-12-14, superseded by `llm-casus-engine.md`) |
| D-649 | Touch Zone Learning Rethink | the touch-zone learning stops fraying outward: phase 1 (analysis-first per the user's explicit call, no code) names the ist-behavior (update rule, why off-center hits accumulate outward, existing caps D-109/D-133/D-231/D-233/D-235, Huber D-159) and designs convergent learning (precise central hits pull offset/spread back toward the seed, distance-proportional force, seed-anchored regularization, consistent-bias vs noise distinction) with impact evaluation (healing of frayed installs, genuine-bias protection, calibration/T-06 interplay); action only after the user's approval | ← User request (2026-12-10), plan `touch-zone-learning-rethink.md` |

| D-650 | Password Field Hygiene | password fields get a dedicated field concept (isPasswordField, computed in onStartInput beside url/email mode from the input type incl. visible-password variants): the D-262/D-416/D-320 auto-space-after-punctuation line is fully suppressed there (no arming, no delayed insert, stale arming dies at field entry), and the audit extends the same guard to every text-manipulation/learning/display mechanism - autocorrect preview, chips fed from field contents, reclaim, learnWord/learnContext/reinforce (nothing from a password field ever learns), §6 capitalisation, glide, the D-646 case migration; the D-150 log exclusion stays untouched | ← User request (2026-12-11), plan `password-field-hygiene.md` |
| D-651 | Sentence Boundary Cuts the N-Gram Chain | a committed sentence terminator (`.!?`) or a deliberate line break clears previousWord/previousPreviousWord, so the next sentence's first word never learns a bigram/trigram against the previous sentence's last word (the reported random next-word chips after every full stop): the cut asks exactly the capitalisation arming's own question (sentenceStartBefore - D-416 pending space, D-434 abbreviations, C-10 comma line), a comma is never a reset (A-02 untouched), an abbreviation/enumerator period keeps the chain; already-learned cross-sentence rows are unidentifiable retroactively and stay | ← User request (2026-12-11) |
| D-652 | Qwen3 Model Transfer | the mini-LLM runtime migrates from SmolLM2 ONNX to Qwen3-0.6B-Base GGUF over llama.cpp/JNI (Apache-2.0 verified end to end; no official base GGUF exists - mradermacher conversion, Q4_K_M 396,704,960 bytes ~378 MB, tied embeddings shrink the concept's 430-470 MB estimate), incremental KV-cache across keystrokes with LCP truncation behind the unchanged Tier3Provider seam (merge/amber/gates/crash-guard untouched), the Gemini concept adjusted (AdaptKey's own sentenceAlignedWindow as syncContext source, reclaim-aware invalidation over the real InputConnection text); V1-ONLY scope per the user calls (2026-12-12): ONE model tier (0.6B only - the 1.7B, quantization, the logit-mask prefix completion and the families cloze round all evaluated AFTER the first Qwen3 F-Droid release), own thin JNI over vendored llama.cpp (the delegated call), refine stays raw continuation, family GENERATION parked (predictFamily EMPTY; family LEARNING from real chips keeps harvesting; the user's cloze-elicitation idea - per-member sentence frames forcing the casus form - assessed realistic with POS-specific frames + stem validation), FIM split out into `qwen3-fim-infill.md`; the LLM NEVER worked in any released build (user fact - the whole D-641 round is unreleased), so the SmolLM2/ONNX removal is merciless once Qwen3 is device-accepted (8 classes + assets + the ORT dependency, no bridging) WITH the installed legacy model files cleaned up automatically (delete on GGUF import + startup reconcile - the ~280 MiB / ~1.1 GiB old files never linger); the NDK build enters the F-Droid recipe (M6); the first release after this round is the FIRST ever with a working mini-LLM | ← User request (2026-12-12), plan `qwen3-model-transfer.md` |
| D-653 | Qwen3 FIM Infill | the FIM follow-up (V2 of the Gemini concept), deliberately split out of `qwen3-model-transfer.md` (user call: two plans - V1 ships cleanly, the first post-V1 F-Droid release goes without FIM, then "entspannt" FIM): the FIM tokens DO exist in the Qwen3-0.6B-Base vocab (<|fim_prefix|> 151659, <|fim_middle|> 151660, <|fim_suffix|> 151661, <|fim_pad|> 151662) but the base checkpoint's FIM training is undocumented - the plan OPENS with a device-evidence gate (one debug prompt against the loaded model decides a V2 build or the documented strike), then the strict-trigger mid-sentence insertion mode (right-side sentence text present, cursor pause >= 250 ms, separate FIM cache mode with L2R snapshot restore, LCP append while the suffix stays constant), the AdaptKey seams identical to V1; timed after the first Qwen3 F-Droid release, no deadline | ← User request (2026-12-12), plan `qwen3-fim-infill.md` |
| D-654 | Qwen3 Casus Engine | the mini-LLM pivots from free next-word predictor to the CASUS ENGINE: the word-end moment goes LLM-free (the learned bigrams/trigrams + dictionary own the bar instantly), and the LLM's new job is the CASUS INFLECTION of the delivered chips - it receives exactly the delivered candidates (closed world, invents nothing), returns them in the sentence's casus progressively ("Das ist das Werk des Teufel" -> "Teufels"; the empty head = the no-op), and the amber marks the DIFF PORTION of the corrected chip ("Teufels" -> the "s" amber); the compose-mode completion stays as shipped (the gate + the casus displacement); the sentence start never outputs bigram rows (the D-651 legacy rows suppressed on the output side); the §3.8 after-release parking of the casus feature in `qwen3-model-transfer.md` is DISSOLVED - core to the next release; the free next-word alternatives are dropped completely (the user's verdict: grammatically correct but "fast nie das Wort, das man schreiben wollte") | ← User request (2026-12-14), plan `llm-casus-engine.md` |
| D-655 | Chip Tap Smear Rescue | the suggestion bar's smear deadzone: every bar claim (G-04/D-247 trash drag, D-488/D-606 reject, D-144 dismiss) and the native horizontal scroll gate at the keyboard body's 44 dp direction floor instead of the system touch slop (~21 px), and a release below that floor that started on a chip synthesizes the acceptance (the bar's releaseTap mirror, covering the chip-bounds press-cancel too) - today every 21-115 px smear silently kills the chip tap ("vermeintlich einen Chip angenommen"), the deliberate gestures keep their exact arm/confirm thresholds and the D-488 sub-arm tap-fallback promise is repaired; barDown/barClaim/barTap field lines (D-631 style, tag AdaptKeyTouch) make missed chip taps provable | ← User request (2026-12-14), plan `chip-tap-rescue.md` |
| D-656 | Touch-Zone Seed Gaps | the touch-zone seed finally covers every key the likelihood contest actually runs over: the letters surface's function keys (shift, backspace, !?#, emoji, enter) join the seedable geometry on every layout and pattern - the space bar stays out (it resolves geometrically first, D-27) - and the reference statistics stay computed over the CHAR subset, so every existing key's seed stays byte-identical; comma/period are seeded since D-68 but were losing their D-235-tightened outer edges to these neighbours' bare wide-default Gaussians, which is the concrete finding behind the request; the calibration screen pushes the same apostrophe-key mode/typing language the live keyboard resolves (the apostrophe's seed-snapshot gap on German-pinned devices), missing seed stats are retro-filled on the live view whenever a key shows without one (existing installs heal without a reset, learned keys are never touched), and the learned variance gets a hard upper ceiling at 2x its own prior (seed spread / geometric default) - unbounded upward variance was the one amplifier turning absorbed fringe taps into permanent wide territory; the reported tiny Backspace/apostrophe zones and the neighbour bleed follow from the seed gaps, not from D-649's convergence (which stays untouched) | ← User request (2026-12-17), plan `touch-zone-seed-gaps.md` |
| D-657 | Time Completion Chips | while a bare digit run sits directly before the caret with no delimiter typed, the bar offers tap-only chips that reformat it into a clock time: 4 digits keep the typed form (`0825` -> `08:25 Uhr` + bare `08:25`), 3 digits offer the full {typed, zero-padded} x {suffix, bare} matrix (`825` -> `8:25 Uhr`/`08:25 Uhr`/`8:25`/`08:25`), the dot variant works identically (`08.25`, `8.25`) - strict 0-23h/0-59m range check (`3516`/`2400`/`0875` stay chipless, >=5 digits too), offered at the keystroke that lands the last digit/point and never after a delimiter (digits commit as invisible standalone tokens, so the trigger rides the D-530 shared lookback gate as the third sibling beside D-137/D-376 - no composing-span architecture change, per the user's keep-it-simple call); the bare chip is universal in every language (the pure colon-saver), the suffix chip joins only where a convention exists (V1: German via timeSuggestionWord, D-410 - the user's second 2026-12-17 call supersedes the earlier bare-only V1 verdict), suffix chip first in normal chip colour, bare chip dimmed over the existing per-kind tint (amber stays LLM-reserved, D-648); comma separator deliberately excluded (German decimal noise `12,50`), D-137's ` Uhr` next-word chip after `08:25 ` untouched (disjoint triggers), never autocorrect: offer-only extra chip (D-238 precedent), replacement commit via a dedicated Kind (deleteSurroundingText + commitText, applyMerge/applySplit precedent), A-07 undo armed, nothing learned | ← User request (2026-12-17), plan `time-completion-chips.md` |
| D-658 | Feature Overview Refresh | the "Was AdaptKey alles kann" page's next refresh: nine new catalog entries (keyboard skins D-644, feature tips D-559..D-566/619..D-628, the space update marker D-593..D-596, pack versions + quality D-597..D-602, the bottom-row emoji key D-555, the instant period/comma alt swipe D-632, password field hygiene D-650, the time completion chips D-657, the mini-AI casus engine D-648/D-654) beside five updated descriptions (f09 layout-follow language switch D-615, f16 the Qwen3 runtime + the current deactivation D-652/History §690, f26 glide button + digits reveal D-532/D-554, f32 math page auto-only D-635, f34 learned-evidence migration D-646); the LLM features are deliberately described despite the §690 HARD-OFF - f16 names the deactivation, the casus entry phrases conditionally, so re-enabling needs no second catalog round | ← User request (2026-12-17) |

| D-659 | Reproducible Native Build | libadaptkey_llm.so becomes byte-identical across build machines, so the F-Droid reproducible check passes again (issue #39, licaon_kter: "did you switch to build on Windows?" - the first native-era release carried 4,615 absolute D:/workspace-ai/... source-path strings from llama.cpp's __FILE__-style embeds where the F-Droid build has /home/vagrant/...): -ffile-prefix-map rewrites CMAKE_SOURCE_DIR/CMAKE_BINARY_DIR to relative in every embedded path (debug info included), and the vendored trees' git probes are neutralised (GIT_EXECUTABLE/GIT_EXE cache-forced empty, so llama.cpp's build-info.cmake and ggml's own probe take the no-git path on BOTH sides - ours would have embedded AdaptKey's own commit hash + build count, F-Droid's tarball build falls back to "unknown"/0; LLAMA_BUILD_NUMBER/LLAMA_BUILD_COMMIT pre-set as the explicit belt) - proven with two full builds from two different absolute directories: both APKs byte-identical (16,868,833 bytes, sha256 54ef37f4...), the .so identical in both ABIs | ← User request (2026-12-18) |

| D-660 | Reproducible Native Build II | F-Droid's real buildserver build of 732 (licaon_kter retargeted MR !62852 himself via suggestions and ran the pipeline) differed from our release in exactly two ELF metadata blocks while every code/data byte matched: the .comment clang driver banner (the Windows NDK driver writes a 160-byte host banner the Linux driver does not) and the .note.gnu.build-id digest computed over link-time output that still contained that banner; fix: -Wl,--build-id=none (the note is never emitted) plus a POST_BUILD llvm-objcopy -R .comment with the NDK's own tool (find_program next to CMAKE_C_COMPILER, FATAL_ERROR guard); proven against the server's real 732 bytes - with both sections removed, their .so and ours hash identical (b31c8fef...); the packaged library keeps only .note.android.ident (the r28c NDK id, same on both sides) | ← F-Droid follow-up (2026-12-18) |

| D-661 | Feature Overview Categories | the "Was AdaptKey alles kann" page becomes categorized and ordered by user value instead of feature age: six sections (The idea / Security & control / Correction & spelling / Typing & comfort / Languages / Clipboard & extras) with header lines rendered by FeatureOverviewActivity; the adaptive touch model leads ("Die App heißt AdaptKey"), the D-518 footer note joins as entry f49 ("One page for everything"), f16 moves in front of its own effects (f48 casus chips, f15 next-word prediction), f04's description names the D-348 undo setting (double OR single backspace, per the toggle), f20 becomes "Optional: emails and names from your contacts" (ContactNamesSource carries the names since D-191), f07 reframed around the hideable number row, f17 demoted to a modest "Automatic language switch" (any installed language since D-398 - the old title sounded like full auto-detection); merges: f34 into f13 (one case feature, two gestures), f31 into f14 (one clipboard feature), f43 into f28 (versions/quality as a closing sentence); removals: f05/f06 (standard long-press behaviour, taught by the feature tips in the moment of use) and f41/f42 (app behaviour, not features) - 48 entries become 42, all 32 string files updated | ← User request (2026-12-19) |

| D-663 | Import Survives Picker Process Death | the language a language-pack row's Import button was tapped for rides the saved instance state across the activity recreation that a process death (or "Don't keep activities") inflicts while the SAF picker is foreground - the old code's recreated picker callback silently dropped the RESULT_OK result (GitHub issue #40: "picker closes without anything happening", Motorola E14); the silent no-op for a result with nothing to attribute it to stays, and the tier-3 model screen needs no counterpart (no pending per-row state) |  User request (2026-12-19), GitHub issue #40 |

| D-664 | RGI Emoji Dataset | the emoji dataset is rebuilt from Unicode's official RGI list (emoji-test.txt "latest", 3,963 fully-qualified emoji, code points only - no bundled artwork, so Noto's OFL/Apache never applies and CLDR's Unicode License v3 attribution in CREDITS.md suffices; F-Droid-safe by construction), replacing the 508-entry hand-curated single-codepoint list that lacked all skin tones, keycaps, ZWJ and flag sequences and even older emoji like Nerd Face (2015) and Collision (2010); schema becomes 3-column TSV (category, emoji, ASCII subgroup id) feeding a data-driven subgroup chip row per category tab ("Filtern"), categories restructured 7 -> 9 (SMILEYS_PEOPLE splits into SMILEYS + PEOPLE_BODY, Unicode's Flags group becomes FLAGS, SYMBOLS icon ❤ -> ⭐ because ❤ is upstream in Smileys & Emotion), everything ships without SDK gating (tofu accepted on pre-Android-13, messengers render their own fonts), search keywords extend to CLDR annotationsDerived for full sequence coverage; builder scripts in scratchpad, PEOPLE_BODY's ~2,430-cell first-open cost measured on device with chunked fill as the pinned fallback | User request (2026-12-19), GitHub issue #38 |

| D-665 | Emoji Favorites | a ★ favorites tab beside the MRU recent tab: long-press on any panel grid cell toggles favorite (haptic, skin-palette tint as the badge, never commits), pure `FavoriteEmojis.toggle` (move-to-front, dedupe, cap 64) persisted via a `FavoriteEmojiStore` mirroring RecentEmojiStore (same prefs file, own JSON key), the tab appears only once favorites exist so the feature stays zero-strings; stores exact emoji strings so dataset rebuilds cannot corrupt it; independent of D-664 (works on today's dataset too, either plan can ship first) | User request (2026-12-19), GitHub issue #38 follow-up planning |

| D-666 | Emoji Panel Reorg | the emoji panel is reorganised on the device feedback to D-664/D-665: the recents tab (🕐, the v0.7-era MRU) leaves the app entirely - one personal list, the favorites; the panel opens on favorites, pre-seeded with six (👍 😉 😀 😂 ❤️ 🙏, chosen over the Unicode usage statistics); tabs carry a clear selected frame; favorites V2 is usage-count based, not MRU - entry from 2 uses (W-02 precedence), ranking by count × 0.5^(idleDays/14) (the D-411 half-life family), cap 64, exact-string entries so tone variants stay separate, and the user's own floor rule instead of protected seeds: decay never shrinks the list below n = 6 (the current top-n simply never expire - dynamic protection, no flag), while explicit deletion may go below it; long-press exists only in the favorites grid and only as the removal path via a "Löschen bestätigen" suggestion-bar takeover chip (one new string × 32); the D-664 subgroup chip row is replaced in PEOPLE_BODY by a skin-tone switcher row (✋ + the five tone hands) - the grid shows the 419 deduplicated base emoji (2.430 -> 419, every emoji exactly once), the switcher re-tones cell texts in place (scroll position stable by construction), the chosen tone is remembered device-locally, and commits send the shown variant; PEOPLE_BODY tab icon 👋 (the "smiley with hair" the user saw was the 🧑 icon/All-chip, not a grid entry); search untouched; dataset stays Unicode order | User request (2026-12-20), device feedback to D-664/D-665 |

| D-667 | Feature Overview: Emoji Entry | the “Emoji Panel durchsuchen” entry (f35, Zwischenablage & Extras) becomes the emoji panel's own entry with the real count: the title carries “Nearly 4,000 searchable emoji” (the full RGI dataset, 3,963 entries, covered by the keyword asset - the search claim is exact), and the description details the panel's core features: the complete official set in nine categories, searchable in German AND English by typing a word into the panel; favorites building themselves from use (often-used rise to the front, rarely used fall behind, the top six never expire, a long-press removes after confirmation); the waving-hand tab's skin-tone switcher colouring the whole grid with a remembered choice (the 👋 glyph cited directly - the panel has no category-name strings to quote); one capability, one entry - a D-661-bar wording refresh in place (still 42 entries), the bottom-row emoji key f44 stays its own | User request (2026-12-20), “der Eintrag wird verallgemeinert und beschreibt die Kern-Features des Emoji-Panels” |

| D-668 | Issue #18 Crash-Loop Diagnosis | docs-only post-mortem of GitHub issue #18 ("app crash", misibacsi, 2026-11-01: Nothing Phone 3a, Nothing OS 5.0, Android 17, fresh F-Droid/Droid-ify install of 1.2.87; ~4 s after typing begins the IME process dies, restarts once, dies again; cache clear/stop/reboot useless; host apps Cx File Explorer + Reddit): the loop is the pre-D-505 (Import Streaming) in-memory pack seeding OOM - v1.2.87's seed() held both pack TSVs as whole UTF-16 strings plus complete entry lists and committed through one all-or-nothing bulkImport transaction (v1.2.87 DictionaryLoader.kt:138-153, SqliteDictionaryStore.kt:338-346), so the Hungarian pack (dict.tsv 31.9 MB + bigram.tsv 30.9 MB - import succeeds, seed dies) killed the seeding thread uncaught ~3-6 s into the first keyboard session, the store stayed empty and every restart repeated deterministically (pack/DB in filesDir, so cache clearing cannot touch them); the streaming fix rode v1.2.91 (2026-10-28, one day after 1.2.87) but F-Droid's build delay most likely never delivered it to the reporter; alternatives verified inert from the tag (hu strings placeholder-identical 362/362, resolveDict's English early return + containsKey guard, tier-3 ONNX inert without an imported model + no INTERNET permission, tips not yet existing, Android 17 sdk=37 proven working by issue #20's Pixel 9a log); closed 2026-12-21 after the reporter confirmed "solved some version ago" on 1.4.24 (pack import plausible, unconfirmed; a transient black-on-black Proton Mail font issue parked in the post-mortem as an unproven lead); no code change - doc/analysis/issue-18-crash-loop.md | User report (2026-11-01), GitHub issue #18 |

| D-669 | Incognito Flag Compliance + Manual Incognito Toggle | the platform's IME_FLAG_NO_PERSONALIZED_LEARNING becomes its own field mode in the D-650 (Password Field Hygiene) architecture - decoded from imeOptions (NOT inputType, the platform doc's own "keep NO_SUGGESTIONS apart" line; constant javap-verified 0x1000000 against android-35) in onStartInput beside isPasswordField, consolidated into the derived shield terms (incognitoEffective / learningSuppressed / candidatesBundledOnly / touchLearningAllowed) instead of scattered ifs: a flagged field LEARNS nothing (learnWord/learnWordStrong/reinforceFromTier3 entries, PendingLearnStore, credential capture, the G-04 blacklist/pending-blacklist writes, the D-646 store writes behind a double-shift whose visible flip stays), READS nothing personal (the provider's bundledOnly read gate: learned-only candidates dropped, LearnedFrequencyBoost/LearnedBigramBoost skipped, personal trigram pass skipped, surfaces resolved bundled-only, autocorrect scans bundled candidates only - all per-call params, the continuation memo keyed with the flag), and freezes touch-zone learning write-only (user call 2026-12-21: the wide reading - the learned model still resolves taps; D-474 freeze semantics apply unchanged); deliberately UNCHANGED: suggestions/autocorrect from bundled data, §6, the D-416 auto-space line, D-657 time chips, V-01 clipboard chip, glide inference, the ACTIVE mini-LLM (inference-only, bundled-only chips) and diagnostics X-01 (user call: the log is settings-gated, default off, on-device only); the manual origin rides the NEW extra-row incognito toggle (🕶, slot 2 next to 🔑, control AND indicator of the same mode, pressed on the flag too, one content-description string × 32 locales): the confirmed tap model - session ON persists across fields and pins the row open (the §48 exception; swipe-down suspension both view-side and in dismissKeyboardOrCloseExtraRow), a flagged field auto-presses and auto-opens, tapping a flag-pressed field off sets a per-field override that dies at every field change, the deactivation tap closes the row after a short visible beat (350 ms - the un-pressed button must register before the 180 ms slide-away), the credential toggle cannot override the mode; plan `incognito-flag-compliance.md` | Gap analysis 2026-12-21 (Tier 2, "Incognito flag compliance"), design calls in the planning chat (2026-12-21) |

| D-670 | Double-Space → Period | the classic smart-punctuation gesture (Gboard/SwiftKey muscle memory, grep-verified absent before): a second Space pressed within the shared `doubleTapDelayMs` window (G-05's 200-800 ms slider, already D-348's/D-361's) after a space landed converts that trailing space into a sentence period by becoming a genuine period commit - the service deletes the trailing space and feeds `'.'` through the ordinary `handlePunctuationDelimiter` path - so D-416's pending auto-space arms (the space-key dot lights: the gesture's own visible confirmation), the §6 sentence-start capital arms live (D-405/D-406 untouched), D-651 cuts the n-gram chain, D-370's closing-quote carry applies, and the commit closes the A-07/D-348 revert window on its own (a non-whitespace commit forecloses it, D-265's rule in `finalizeAndCommit`); NO new state kind, no second sentence-end flavour - the post-gesture document is byte-identical to a manually typed period, and cleanup is ONE Backspace (A-12's direct-mark-delete rule, nothing typed since the mark); the first Space behaves exactly as today in every case, and the precondition is read fresh from the document (the D-416 discipline): the char before the caret must genuinely be the written space and the char before it a word character (letter any script, or digit - the "1. " enumerator idiom; D-320's decimal glue untouched, a Space separates there), so punctuation ("…", ")", "-") and a second space never trigger and "Wort." + Space + Space stays "Wort.  " (never ".."); a T-05 letter-ambiguous upper-band Space never converts (A-06 merge intent); the pair breaks like D-489's Shift pair - any other keystroke, a long-press/popup alternative, the D-269 selection consumption, a genuine external caret move (broken in reclaimWordAtCaret's genuine-move branch so our own commit's echo never trips it - in onUpdateSelection it was indistinguishable from that echo and killed every pair, device-log-confirmed round 1) and every field change; a chip/glide acceptance's `suggestionTrailingSpace` arms the window like the Space key does ("gut" + chip + fast Space converts); the conversion disarms `pendingSuggestionSpace` before the pre-delete (the deleted space IS the armed one - D-29's own space-eater must not double-delete); the accepted corner (user call): an autocorrected word followed immediately by the gesture loses the one-gesture A-07 revert (the window closes at the period; manual deletion still works, Gboard has no revert at all); no conversion in URL/email/login fields, no-suggestions fields or password fields (the D-650 field concept; incognito deliberately does NOT gate it - neither learning nor a personal read, D-669 left the auto-space line unchanged); C-29 toggle "double-space makes a period" (default on, the C-20/D-490 precedent) in Key behaviour beside the delay slider whose summary names the new consumer; one tip armed at the first successful conversion (the demonstration is the lesson, D-619/D-647 pattern); no feature-catalog entry (the D-661 editorial bar: standard-keyboard behaviour never earns one); implementation note: the D-416 materialisation sites are NOT window anchors - a materialised space is always followed by composing within the same keystroke, so the composing-empty guard makes them unreachable as a first space; plan `double-space-period.md` | Gap analysis 2026-12-21 (Tier 1, "Double-space → period"), design calls in the planning chat (2026-12-21) |

| D-671 | Try-It-Out Field | DONE 2026-12-27 (1.6.20), confirmed on the phone; since 1.6.21 the field is a large box with the keyboard open at once and the version as a watermark, the footer on 'Einrichten' only (confirmed on the phone 2026-12-28); the SwiftKey pattern as the settings app's entry experience (scope revised 2026-12-22: the field is no longer a header over the old root list - the plan now builds the app's two-tab shell): tab 'Ausprobieren' (the start tab) hosts the try-it-out area at full height - the three-state activation card (1 not enabled → ACTION_INPUT_METHOD_SETTINGS, 2 enabled but not selected → showInputMethodPicker, 3 ready → one-liner + focusable field; without 1+2 the feature is dead, the funnel is the installed-but-never-activated problem turned into an affordance) above a multi-line (max 3) demo field that dogfoods the landed incognito machinery by setting EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING and NOTHING else - no extras key, no own field mode (planning-chat call: consume `incognito-flag-compliance.md` as-is, device-confirmed 1.5.54/739), so from the IME's view it is an ordinary flagged field with the extra row auto-opening and the 🕶 toggle auto-pressing as THE state indicator; deliberately NOT TYPE_TEXT_FLAG_NO_SUGGESTIONS (the own-package D-303 verbatim bypass would kill the demo); the landed per-field override makes it a live both-modes demo (tap the pressed 🕶 → full suggestions incl. learned for exactly this field, tap again → bundled-only); known property, deliberate: incognito-filtered keyboard - learned chips, learned casing and new touch-zone samples absent BY DESIGN (the original touch-learning-exception idea dissolved by that call); tab 'Einrichten' hosts today's root list unchanged (the accordion conversion rides `onboarding-wizard.md`), search stays Einrichten-only, deep links activate the Einrichten tab first, back semantics unchanged; the version footer (versionName + versionCode) sits below BOTH tabs, always visible, deliberately redundant to Info's info_version entry (the version had been displaced into Info, position 8 of 8); no chevron/collapse (the full tab made it obsolete); the start-tab rule 'always Ausprobieren' holds until the wizard plan replaces it; self-contained TryItOutView component; the gesture tips need no code (they fire wherever the user types, the field guarantees the place to try each gesture immediately); D-89 stays explanation-only; corrected against the code 2026-12-27: the card reuses `KeyboardSetup` and its strings and replaces the settings root's setup row, swiping down works in this field although incognito pins the extra row elsewhere, the keyboard's gear button opens 'Einrichten', the keyboard closes and returns with the tab; 4 new strings × 32 locales | ← Chat meeting 2026-12-21 (SwiftKey pattern), design calls in the planning chats 2026-12-21/22 |

| D-672 | Einrichten Accordion + Onboarding Wizard | the settings' new structure and the onboarding married into it - the companion to `try-it-out-field.md`, whose two-tab shell is the hard precondition: the Einrichten tab's root list becomes a classic accordion (the 8 screens' preferences inline as collapsible sections, one open at a time, order = SettingsScreens.all with Kalibrierung already first, internal per-category orders untouched per the D-300 discipline, the screen XMLs stay the single source of truth so search index/defaults/UiLocale tests keep working, sub-screen fragment navigation retires, separate activities keep opening, deep links become 'activate Einrichten → expand section → scroll to key'); on top, the onboarding walkthrough through the REAL settings (no parallel UI - the dogfooding discipline): a slim banner with Weiter/Überspringen/X over four steps in the decided order - 1 Tippmuster (Kalibrierung section), 2 Tippgeschwindigkeit (its section after the minimal re-bundling, the move list bounded by 'only where wizard narrative and everyday logic agree', the zero-move alternative kept open), 3 Sprachwahl (Languages screen), 4 LLM-Verwaltung (the tier-3 model screen); section steps expand inline, activity steps carry the same banner footer in wizard mode (the generalized EXTRA_FROM_ONBOARDING pattern) so 'bestätigt → weitergeleitet' holds on every step type; mode control without any gate: first app open starts the wizard (start-tab rule becomes: keyboard not yet enabled/selected → Ausprobieren with its activation card, else wizard incomplete → Einrichten, otherwise → Ausprobieren), X or a tab switch pauses and the next entry resumes, Überspringen marks seen, all-seen completes and retires the banner, the explicit 'never again' lives at the re-entry; RE-ENTRY always available via the Info screen's onboarding_replay entry re-worded into the Einrichtungs-Assistent (review mode: any step in any order, completion state untouched) - the skip-repair AND the repeatable-testing path; the keyboard-side first-open intro shrinks to ONE residual card while the wizard is incomplete ('Einrichtung in der App fertigstellen' → opens the wizard), and every old intro step has a named home: language → step 3, model import → step 4, typing style → the inline section (the EXTRA_FROM_ONBOARDING/D-485 exit branch retires as dead code), gestures (D-625) → the tip queue (D-626) plus the Ausprobieren cheat-sheet as a named follow-up candidate, replay → the assistant; the wizard step machine is pure and JVM-tested (the IncognitoPolicy split precedent); ~12 new/re-worded strings × 32 locales | ← Destination concept from the planning chats 2026-12-21/22 (entry on Ausprobieren, walkthrough onboarding) |

| D-673 | Proofread Panel | DONE 2026-12-27, revised 2026-12-24/26 (`proofread-panel.md` is authoritative): the mini-LLM no longer writes, it compares alternatives the app supplies (confusion sets, word forms, casing, neighbours of unknown words); findings are suggestions, never pre-accepted; the checking pipeline (package `proofread`, `LlmSession.scoreSentence`) is measured on desktop and phone; the panel is in the app since 1.6.15 and confirmed on the phone with 1.6.17 for German; 26 of 32 languages since 1.6.19; since 1.6.22 a more thorough check (second pass beside a correction, a closer look at the verb behind a personal pronoun, one diagnostic-log line per sentence) and Bosnian as the 27th language (Serbian, Azerbaijani, Estonian, Uzbek and Swahili miss the gate); in the feature overview since 1.6.18; offered in incognito fields without learning. Original plan: the whole-field offline proofread panel (the mini-LLM's next consumer, per the 2026-12-21 gap-analysis row): an Extra-Row button (icon, no string; own slot beside the D-669 row occupants) opens a full-surface review panel "wie im Onboarding" that takes the ENTIRE field text (getExtractedText with offsets as the diff foundation, getTextBefore/AfterCursor fallback, both null -> the panel is simply not offered; password fields excluded via the D-650 field concept, nothing learned from panel content ever - the D-650 principle generalised; ~10k-char cap with a stated truncation) and corrects it SENTENCE-BY-SENTENCE with cascading context (the already-corrected text enters each next sentence's prompt as context while the decode output stays ONE sentence - the context window is not the constraint, decode time is; KV-cache/LCP growth per the D-652 mechanics; context cap ~1,000 chars = an LLM-line measurement); PURE corrections only (the user's F6 call: the 0.6B is overwhelmed by reformulation - no register variants), active keyboard language V1; a determinate progress bar (sentence n/N + cancel) grows between text block and keyboard - the amber words are NOT the progress indicator (a clean text must not feel dead, user call 2026-12-22); review state: every corrected word defaults ACCEPTED (amber at word level in the read-only V1 panel), a focused word drives the suggestion bar as the pair ORIGINAL (black) -> CORRECTION (amber) with both tappable (revert/accept), "next correction" selects the whole word (the editor caret never moves), reset-all local; the apply is DIFF-BASED: only changed stretches return to the field as setSelection+commitText ONE-op batches in one batch edit (the D-383 discipline, original caret restored, reverted words never reach the field), behind a stale-snapshot guard (field change closes the panel without applying; the "text changed" note stays a technical guard only - the panel owns the screen) and a one-shot post-apply undo chip; HARD precondition M0: only AFTER the first Qwen3 release with a live LLM (D-654 device-accepted AND the History §690 HARD-OFF lifted) - NOT a lever to re-open the LLM line; the model/runtime questions (context cap, latency, whether 0.6B suffices - "Vielleicht braucht es doch ein anderes LLM") are owned jointly with the LLM line (`llm-casus-engine.md`), measurements at M2 decide; incognito follows the D-669 stance (the panel offered in flagged fields, inference-only - but the whole-field read beyond the current line is an explicit Phase 0 confirmation); deliberately on file: dictionary-neighbour chips (zero decodes), an on-demand "more suggestions" chip with hard-filtered LLM word alternatives (the user's real-value idea: "wäre das ein echter Mehrwert" if context-sound alternatives ever surface), panel editability, mixed-language detection; Phase 0 (the panel look) is decided at the first device round | ← User request (2026-12-21/22), plan `proofread-panel.md` |

| D-674 | Calculator Evaluation (=) | the bare `=` commits verbatim everywhere AND additionally runs the one evaluation handler: backward term-boundary walk before the caret (SignFlip precedent), recursive-descent parse of the small term grammar (locale decimal separator, + − × ÷ /, ^ right-assoc above unary minus, parentheses, π, √, superscript powers, % postfix ÷100, ° postfix ×π/180, sin/cos/tan/log with deg/rad tokens last-wins and default degrees, lowercase letter-run segmentation so "degsin30" parses while "blog"/"Rad"/"radar" reject), result offered as an ADDITIVE suggestion-bar chip (label mirrors whitespace) whose tap inserts the result after the = respecting typed spaces (whitespace between = and caret → insert nothing extra, else whitespace before the = → one space mirrored, typed spaces never touched); chip survives spaces and whitespace-only backspaces behind the =, dies on non-whitespace input, backspace past =, caret leaving, field change or a fresh = (replacement); ÷0/∞/NaN as error chip (one new string → 32); unparseable terms stay literal without a chip; nothing withholds the =, A-07 never arms, no learning from terms/results and the six function tokens never learn, D-669-flagged fields evaluate normally (no personal read); trigger-only-by-explicit-= means prose ranges ("3-4", "2012-2015") never fire; the 0-left number-row `=` (D-511) carries the feature into prose fields, C-09-off leaves prose without it (documented dependency); D-635 untouched, no setting, no new keys, no tip in round one | ← Plan `calculator-evaluation.md` (2026-12-22) |

| D-675 | Incognito Diagnostics Opt-In | the diagnostics settings page gains an explicit switch (C-30, `d_diag_incognito_logging`, directly under the D-139 log switch, dependent on it, default OFF) that decides whether the `diag()` choke point records lines while an incognito-effective field (platform flag or manual extra-row toggle) is focused - the reviewer-facing inversion of D-669's F3 call ("Wer es braucht, will es auch hier"): with the switch off, an incognito field produces NO log lines at all (the whole line stream, not just content-bearing ones - the D-150 password-exclusion boundary exactly; the D-655/D-631 touch-stream lines sit outside the choke point by their own documented surface-facts rationale, as they always have for password fields); password fields stay excluded unconditionally regardless of the switch; device-local and export-excluded like the log switch itself; the round also swaps the incognito toggle's glyph on the user's device feedback - 🕶 read as "three dots" at the corner of the eye (the ellipsis/pending shape), now 🕵️ (U+1F575+VS16, the complete hat+collar+sunglasses head, one codepoint up in the same block, part of the D-664 RGI set); strings × 32 (title + summary naming the 1-minute in-memory window; the UK summary's unescaped пам'яті apostrophe caught by the resource compiler); SettingsMapperTest +1, hierarchy key/default pins +1 | User request (2026-12-22), F-Droid reviewer-proofing of D-669's diagnostics call |

| D-676 | Clipboard History + Pin | the multi-item clipboard history as a full-surface panel (the emoji-panel family): OPT-IN default OFF (user call - the feature stores personal material, so the P-03/P-04 house style), retention {session-only / 24 h / 7 days} default 24 h, disable clears the store; capture rides the existing clipboard-listener seam through a pure `ClipboardCapturePolicy` - only while the focused IME (Android 10+, deliberately incomplete by construction), text-only via the strict `isTextMimeType`/`coerceToText` path, dedupe move-to-front, <=10k chars per entry, never an `isSensitiveClip()`-flagged clip (the ONE pipeline with V-01, no second heuristic, including its documented pre-13 gap), never while a password field is focused (the D-650 amendment: NO clipboard read there at all - the V-01/V-02 chips suppressed too, a documented behavior change vs `password-field-hygiene.md`), never while a D-669-incognito-effective field is focused (the persistent-write side of D-669's split; the chips stay per D-669's own call); the panel lists one-line previews + relative age, pins on top (cap 6, refusal flash, never expire, survive V-03's system-clipboard wipe), unpinned cap 20 LRU; tap = V-01's native paste for the current clip, commitText for older rows (the V-02 precedent), long-press takeover chips pin/unpin/delete (the D-666 seam), header "Verlauf leeren" wipes unpinned only; V-01/V-02/V-04 untouched (the 5-min freshness stays a bar rule), V-03 clarified unchanged (system clipboard only); entry = one conditional extra-row button (enabled && store non-empty, the URL-toggle precedent) with D-472 return-in-place; Y-01/D-278 exclusion TOTAL - not even pins (the plaintext-JSON sensitivity-class argument; a V2 opt-in stays a noted candidate); one tip armed at the first panel open, the f14 catalog entry gains the wording, ~17 strings x 32 locales; spec §16 gains V-05/V-06 at M4 | ← Gap analysis 2026-12-21 (Tier 2, "Clipboard history (multi-item + pin)"), design calls in the planning chat 2026-12-21/22, plan `clipboard-history-pin.md` |

| D-677 | Text Snippets | user-defined shortcut → expansion ("adr" → the full address), the Tier-2 gap-analysis row: a typed standalone token (letters/digits/underscore, 2-24 chars, case-insensitive fold identity, hyphen excluded per B-01) that just terminated with a delimiter offers a tap-only SNIPPET chip pinned ahead of every ordinary suggestion - the fifth sibling at the D-530 shared-lookback gate beside calc-eval/D-137/D-376/D-657, own SNIPPET_LOOKBACK = 32 (TIME_LOOKBACK = 16 too short for arbitrary shortcuts); the tap replacement-commits the expansion verbatim over the committed token (deleteSurroundingText + commitText, the D-657 shape), trailing space per D-369 (whose §41 enumeration gains the kind), A-07 undo armed (B-03's dedicated exception), nothing learned; NEVER a silent auto-expand (user call 2026-12-22: "1) A Chip only" - the A-01/D-657 tap-only discipline); own global store + own editor screen (user call "2) A") - NOT the learned overlay, which the purge/decay machinery (D-186/D-639/D-607) actively cleans and whose editor is casing-only by design - mirroring CredentialStore's own-file/in-memory-snapshot pattern, 1:1 on the folded key with duplicate = replace-after-confirm, expansion verbatim never §6 (C-10's "no capital the user did not type themselves"), multi-line allowed (nothing composing in the path, so D-383's property 4 holds by construction); no chip in password fields (D-650) or incognito-effective fields (D-669 - personal authored content, unlike the deliberately-kept generic time chips); backup v3 → v4 with a top-level snippets section (the credentials shape), import = upsert; SnippetsActivity follows the LearnedWordsActivity list pattern, entry beside the learned-words row (shell location follows try-it-out-field.md/D-671 + onboarding-wizard.md/D-672); feature tip at the chip's first offer, catalog entry 42 → 43, strings → all 32 files; feature inert until the first snippet exists (D-665 zero-strings); milestones M1 store+editor, M2 trigger+chip+commit, M3 backup+tip+catalog+strings | ← Gap analysis 2026-12-21 (Tier 2, "Text shortcuts / snippets"), design calls in the planning chat 2026-12-21/22, plan `text-snippets.md` |

| D-678 | UserDictionary Import (Open Plan) | migration-aid plan for importing the Android system personal dictionary (`content://user_dictionary/words`, fields word/shortcut/freq/locale) into the W-01 learned stores as a re-runnable one-tap move from other keyboards — the plan documents the verified facts (READ_USER_DICTIONARY "normal" is the only read route and would be the app's first manifest permission ever; no zero-permission path exists; GBoard/vendor keyboard models are private storage and NOT exposed by the provider; the provider carries no POS tags/bigrams/calibrated freq, so it can never replace the bundled corpora — they stay, plan §2) and deliberately parks EVERY design decision open (F1 permission-existence gate incl. the "no permission, topic dies" option, F2 shortcut discard → D-677's snippet-store territory, F3 promoted-vs-pending with the D-607 expiry argument, F4 casing trust vs W-04/D-606 chip, F5 D-639-style dedup + A-04/blacklist_casing skips + the contentious D-494 shield question + max-merge idempotency, F6 minimal noise gate, F7 locale mapping incl. empty-locale→all-packs, F8 settings entry + delta re-import against the D-671/D-672 shell, F9 D-505-style two-pass streaming with D-663 process-death idempotency, F10 read-once vs continuous) after the user went undecided on the permission question (2026-12-21/22) — positions recorded, nothing agreed; no code, no strings | ← Gap analysis (2026-12-21), plan `user-dictionary-import.md` |

| D-679 | Download Bridge | the optional companion piece to the Zero-Internet promise, planned as TWO artifacts: a NEUTRAL open-standard one-way download bridge app, Fetchling (`de.froehlichmedia.fetchling`; not an AdaptKey component - any app may implement the interface, completely open source) plus AdaptKey's integration: pull-only contract (GET-only, https-only, stream response, caller identity Binder-verified), discovery via intent-filter + PackageManager query (the user's broadcast sketch declined for spoofing/timing), no signature check of the bridge (dropped 2026-12-27) - integrity rides the catalog checksum pinning of the SEPARATE bridge-independent plan `catalog-checksum-verification.md` (D-680, executed first), so ANY bridge implementation, even a hostile one, cannot harm AdaptKey data once it lands; the Download/Import duality (D-344/D-413 lineage) collapses into one "Beziehen" button when a bridge is present, the browser+SAF path stays as mandatory fallback; resumable via a start offset; a dismissible card on the pack and model screens points to the bridge; bridge-side: default-inactive (no receivers/WorkManager/alarms), every request confirmed in the bridge itself with a revocable "always allow this app" (replaces the 5-minute window, 2026-12-27), a demo client in the same repo, optional strict mode accepting ONLY parameter-free URLs (closes the comfortable query-string smuggling shape; path/subdomain encoding and the browser delegate channel stay honest limits, §2's two-stage threat model), private-network blacklist; audit pins: bridge URL verbatim from the central download-URL registry (registry consolidation + URL-hygiene source scan ride D-680) | ← User discussion (2026-12-22), plan `one-way-download-bridge.md` (since 2026-12-27 only AdaptKey's integration; the bridge itself is planned in the repo `../fetchling`, plan `fetchling-app.md`) |

| D-680 | Catalog Checksum Verification | SHA-256 pinning for every outbound download, bridge-independent and by the user scheduled for execution FIRST ("definitiv bald"): optional `sha256` column on `LanguagePackCatalog.Entry` (lowercase hex, computed from the HOSTED archive at publish time by a `dictionaries/pack_checksum.py`-style helper, updated in the same commit as the version bumps; ALL current packs are project-hosted so all pin now, future community packs stay unpinnable per the D-308 out-of-band-revision right), streaming hash verification inside the existing import pass (D-505 line - no second read) with a distinct LanguageMismatchException-style error for pinned entries (recommendation: hard reject, F1 open), unpinned = today's behaviour; the Tier-3 model joins the same move - its URL (`Tier3ModelActivity.kt:269`, the only download URL WITH a query parameter, `?download=true`) relocates into the same central download-URL registry with its own checksum, parameter stripped (HF resolve works without it, verified on desktop/device) so the bridge strict mode stays exception-free; plus the user's audit consequence turned machine check: download URLs point to a fixed commit instead of `main`, so that a pack update never breaks the pin of an older app version; the user's point that the catalog is NOT the only URL place (2026-12-27: catalog, Tier3ModelActivity and the D-693 form address) becomes a build-breaking source scan asserting every `https://` string literal lives in the ONE registry file (F2: new `DownloadSources` object vs two-file whitelist) - the mechanical half of `one-way-download-bridge.md`'s Stufe-2 audit; signed pack manifests for community packs stay the long-term restposten | ← User discussion (2026-12-22), plan `catalog-checksum-verification.md` |

| D-681 | Keyboard Height Presets | the Tier-2 gap-analysis height row as the deliberately slim variant B (user call 2026-12-22 after questioning the feature's value): three presets Compact/Normal/Tall = 85/100/115 % - 85 % bounded by the extra row's fixed 44 dp still fitting inside a ~45.9 dp letter row (at 80 % the reveal row would be taller than the rows it opens over), 115 % by the accepted fixed-dp popup/hysteresis quirks; one multiplier consumed at the one height constant - AdaptKeyboardView's rowHeightPx becomes dp(54) x preset.multiplier (the D-301 discipline: only the preset key is stored, never derived px), everything downstream follows for free (onMeasure, the laid-out rects, the seeds per D-656, the T-06 visualisation, D-260's rowHeightPx-fraction extension, the space-update marker's fraction fit, glideKeyGeometry's live-rect centres; the service's cached glideLayout refresh is the one verify item); the touch model deliberately untouched - T-03's zones and caps are fractions of the key's own size (the D-235 principle, the D-109/D-133/D-231/D-233 factors), so a height change rescales every zone implicitly: no re-seed, no recalibration, no data migration; D-508's calibration, D-614's hysteresis dp, D-510's popup geometry, the D-055 spacing sliders and the inter-row gap all stay absolute (the defining slim-scope cut - the dp-consumer migration and a 80-120 % slider are shelved in the plan's section 8 with the re-open triggers: a genuine user request or one-handed mode entering planning); D-only ListPreference key d681_keyboard_height in the Layout category directly above the D-055 spacing sliders (the d486/d507/d555 precedent, D-419, the BottomInsetMode-style tolerant fromKey), the same multiplier in both orientations (no orientation-specific geometry code exists today), live sync rides D-543 via a rows-rebuilding setter (the showEmojiKey pattern), 5 strings x 32 files, ~2 rounds; the motivation section records the honest value discussion: the accuracy framing rejected (taller keys widen nothing and T-03 already adapts vertical bias per user - the real ranked value is screen space reclaim, one-handed reach, landscape proportions, accessibility noise-vs-bias, switcher parity; zero own-tracker demand as of 2026-12-22, HeliBoard's prefs_keyboard_height_scale verified live that day) | ← Gap analysis 2026-12-21 (Tier 2, "Keyboard height / resize setting"), design calls in the planning chat 2026-12-21/22, plan `keyboard-height-presets.md` |

| D-682 | Emoji Chips In The Suggestion Bar | the Tier-2 gap-analysis row ("Grüße" → 😊, Gboard/SwiftKey parity): while a composing token EXACTLY equals (whole word, case-insensitive both ways, never prefix/substring/Umlaut-unfolded, letter-bearing only, never while an autocorrect replacement is pending - the match runs on the typed token, never the replacement) one of D-317's DE+EN keyword terms, the bar appends up to TWO emoji chips after every word chip - lowest bar priority, only in the C-03 restplatz (suppressed at a full bar), never slot 1 (the D-173 question answered "no" for this feature without prejudging its own case), dataset-order ranking without favorites boost (v1), DE+EN simultaneously (S-08's gate is for real words, emoji are language-neutral); suppression cascade: clipboard chips (V-01/V-02 win outright), the credential list, bar takeovers, emoji-search mode, pending autocorrect, password + no-suggestions fields (D-650), setting off - D-669-flagged fields KEEP the chips (the bundled-data stance) but the tap skips the favorites write there (no personal write from a flagged field); tap = an emoji-panel tap relocated: one commitText replaces the composing span natively (NO deleteSurroundingText - unlike D-657, whose digit run was already a committed token), NO trailing space, NO A-07 window, nothing learned ever, favorites V2 recordUse (one personal list with the panel), tone follows the panel's remembered tone via the D-666 FE0F-stripped family key; the inverted word→emoji index (first-wins over dataset order, multi-word phrases skipped - they can never equal a token, tone lines collapse onto the base) is built EAGERLY inside EmojiKeywordIndex so the existing D-317 warm-up thread covers it (721 KB / 3,963 lines / ~100k terms → ~15-25k inverted entries, single-digit ms, zero main-thread cost); C-toggle `d682_emoji_chips` default ON beside the D-618 switch; D-619-pattern tip armed at the first chip push (display lands on a later refresh, D-642 self-heal); deliberately v1-out: prefix/Umlaut matching, favorites-boosted ranking, stopword curation (multi-word phrases can never collide and whole-word hits ARE the feature - the V-02-style stopword valve only if real noise surfaces), catalog entry, backup changes; ~3 strings x 32 locales, one round + device confirmation (S) | ← Gap analysis 2026-12-21 (Tier 2, "Emoji chips in the suggestion bar"), behaviour calls delegated to the agent in the planning chat (2026-12-21/23), plan `emoji-chips-suggestion-bar.md` |

| D-683 | TalkBack Keyboard Announcements | the keyboard announces itself to screen readers — the Tier-2 gap-analysis row ("TalkBack accessibility of the keyboard itself", M): today the three surfaces are opaque nodes (grep-verified 2026-12-21 + re-checked 2026-12-23: no AccessibilityNodeProvider/ExploreByTouchHelper/announceForAccessibility anywhere in main source; AdaptKeyboardView draws all keys on one canvas; contentDescriptions exist only in the settings dialogs, the learned-words list and the D-669 (Incognito Flag Compliance + Manual Incognito Toggle) extra-row buttons); mechanism = an ExploreByTouchHelper virtual view hierarchy on AdaptKeyboardView (row-major key indices from keyRects, the popup's cells exposed while open; the geometric hit deliberately NOT the touch-zone likelihood model — a11y must be deterministic; ACTION_CLICK routed into the existing onKeyListener seam with neutral coordinates, bypassing ambiguity/offset on purpose — a TalkBack activation is deliberate, not statistical; the explorer's hover/click stream never enters the DOWN/UP path, so the a11y path is touch-model-evidence-free by construction) plus plain real-view accessibility where the views are real: the SuggestionBarView TextView chips (incl. the D-682 (Emoji Chips In The Suggestion Bar) emoji chips) with reject/forget/forbid ACCESSIBILITY ACTIONS replacing the drag gestures TalkBack users cannot perform (routed to the existing listener seams; a11y clicks bypass dispatchTouchEvent, so the D-655 (Chip Tap Smear Rescue) machinery never sees them), the EmojiPanelView cells/tabs/tone row described from the D-317 (Emoji Search (SwiftKey Style)) keyword asset lazily per cell (never 3,963 materialized nodes — the D-664 (RGI Emoji Dataset) dataset stays a search-only bulk), 9 new category-name strings (the panel has none today, the D-667 (Feature Overview: Emoji Entry) finding), the ExtraRowView buttons audited (mostly labelled already), one display announcement for the P-06 inline autofill bar; label rule: CHAR/TEXT keys announce their character untranslated, function keys + states get one new a11y_* string set (~35 × 32 locales, UiLocaleConsistencyTest green), Enter stays ONE generic string in v1; backspace: first press announces, auto-repeat silent, v1 a11y deletion is per-double-tap (no synthesized hold-repeat — virtual views carry no reliable UP signal; ACTION_LONG_CLICK arming only if the device round proves it); performance structurally per the D-138 (Backspace Jerkiness: Per-Keystroke Lookups) lesson — the delegate is inert without a connected service and announcements fire only on the a11y activation path that REPLACES touch under exploration, never per keystroke on the hot path; scope edges: full surface coverage (every key of every surface by construction, Shift/Caps state, popups, the whole emoji panel) against fixed non-goals (glide a11y — unreachable under exploration by platform design, documented not worked around (D-516 (Glide Typing (Core))), cursor-control a11y (D-401 (Cursor Control Row)), braille (gap analysis Tier 4 XL), custom explorer gestures, per-action Enter); no settings toggle (inert without a screen reader), no feature tip (D-619 (Tip Clipboard-Chips) ff. untouched), one D-89 (Feature-Overview Catalog) entry; privacy: announcements carry visible-UI content only, add no read/write — incognito fields unchanged (D-669), password fields chipless (D-650 (Password Field Hygiene)), X-01 untouched and labels never logged (D-150 (Log: 1 Minute, Passwords Never), D-675 (Incognito Diagnostics Opt-In) stands); no INTERNET, no permission, no expected new dependency (androidx.customview via appcompat); tests: pure label mapper + Robolectric node-provider suites beside one TalkBack device round (checklist in the plan); size M (2–5 rounds) | ← Gap analysis 2026-12-21 (Tier 2, "TalkBack accessibility of the keyboard itself"), behaviour calls delegated to the agent in the planning chat (2026-12-23: "Ich verlasse mich komplett auf deine Empfehlungen"), plan `talkback-keyboard-announcements.md` |

| D-684 | Multilingual Typing (DE+EN) | amended 2026-12-24: activated by the three-level setting "Fremdsprachige Wörter" (Korrigieren / Akzeptieren = default, today's behaviour / Vorschlagen = the chips described here) instead of the picker's own "Aus"; the Tier-2 gap-analysis row ("Multilingual simultaneous prediction (DE+EN without switching)", Gboard "multilingual typing", SwiftKey up to 5) as the deliberately CHIP-ONLY M variant (user-agreed 2026-12-21/23): exactly ONE pinned second language (picker over the installed packs, feature inert until set, pack removal = dormant) contributes suggestion-bar chips beside the A-03-routed active lexicon whenever it differs from the active language - NEVER an autocorrect target, never a silent correction, never a cross-scale ranking merge (the D-585 register calibration / D-597 quality tiers make normalisation its own project; full fusion would re-open the D-106 veto saga D-157/D-164/D-176/D-587 and stays a documented non-goal); candidates are gated by the TOKEN, not the A-03 verdict (the classifier stays German in exactly the mixed sentences the feature is for, D-557's chips-are-display-only principle): edit cost <= 1 on the D-205/D-227 cost scale, fold-equal dedupe against the visible primary candidates (the D-569 overlap class), the pinned language's OWN bundled frequency floor, one reserved last-position slot in the C-03 restplatz with a neutral dimmed tint + LanguageAbbreviationsLoader badge (D-657's dimmed family, never amber per section 52) outranking the D-682 emoji chips; the tap rides the ordinary word-chip commit machinery verbatim (composing-span commitText, D-369 trailing space, A-07/D-348 revert window, D-617 chain resolution, D-146/D-655); the y/z QWERTZ<->QWERTY muscle-memory swap gets a generic layout-compat pair table (V1 ships exactly one pair) consulted ONLY by the second-language chip/soft-follow lookups - safe by construction since chips never commit silently; C-23/D-130 neutrality: a chip tap neither increments nor resets consecutiveForeignWords (plain typed foreign words keep counting, the D-398 slider and the D-130 promotion untouched), the pin is NOT a switch (D-400/D-615/G-01 untouched); learning is REINFORCEMENT-ONLY into the CHIP language's own store (verified: a chip tap never promotes anything anywhere - the chat's D-494-waiver framing dissolved under verification, the shield stands untouched for plain typing; channels: D-411 frequency/recency, casing confirmation, same-language bigram reinforcement), behind the user's NEW toggle `d684_multilingual_learning` (default on - the flooding concern is structurally impossible since chips never write into the active store, flipping the default is a one-liner if preferred; D-669-effective fields keep the bundled-data chips but skip every write, the D-682 split); bigram = read-only soft-follow (after a pinned-language commit the S-07 pass consults its bundled bigram.tsv for the immediate next word, never a learned cross-language row - the user's "die machen nichts kaputt"); suppression cascade: password fields (D-650), verbatim fields (D-293/D-303), armed takeovers; visibility via badge + one D-619-pattern tip armed at the first chip display, NO space-bar change in V1; one new Languages-section catalog entry (D-661); settings in the Languages section of the D-671/D-672 shell; ~8 strings x 32 locales; spec addenda (A-03 chip-pass note, a new numbered section, the W-01 routing note, two C-rows) only at M3; milestones M1 policy+chip pass + device round A, M2 learning+soft-follow + round B, M3 rollout + round C regression sweep; size M - non-goals: full fusion, multi-pin, pair-symmetric chips, any second-language autocorrect, cross-language writes | Gap analysis 2026-12-21 (Tier 2, "Multilingual simultaneous prediction (DE+EN without switching)"), design calls in the planning chat (2026-12-21 F1-F6 overview, 2026-12-23 all recommendations accepted + the learning-toggle call), plan `multilingual-typing.md` |

| D-685 | Settings Slider Undo & Snap Steps | the settings sliders' accident protection and real snap steps in one plan (user request 2026-12-23: gesture-bar swipes meant for app switching wreck the slider underneath and the previous value is unknown; plus the source-verified androidx finding 1.2.1 that `app:seekBarIncrement` is keyboard/D-Pad-only - touch drags take the raw thumb position, so every declared 10/50/5 step is effectively delta 1, which is why a pure XML fix cannot exist): a process-scoped, never-persisted per-key change history with BURST semantics (user call 2026-12-23: repeated grabs of the same slider within a 30 s window collapse into one entry - undo returns to the burst's START value, never an intermediate; a Standard-reset writes a fresh entry, undo consumes and records nothing), recorded at the one honest seam (OnPreferenceChangeListener on the inflated slider instances, attached by a preference-screen walk - direct SharedPreferences writers like the D-303/D-304 backup import, the D-543 live sync and the D-508 profile's putInt never fire; the import additionally clears the history); the M3 snackbar („%s geändert: %s" + Rückgängig action) fired once per release AND re-shown on resume while the newest entry is < 120 s old and unconsumed (the accident moment: the swipe LEAVES the app - dismiss does not consume), with the user's bottom-slider rule: dynamic bottom padding + cover-check scroll so the changed row is never overlaid and the bottom-most slider stays operable, the flash riding the existing pendingHighlightKey machinery; the long-press PopupMenu at the row anchor (Rückgängig: burst start / Standard: XML default, each item visible only when it differs - defaults captured from the XML android:defaultValue into a registry, the SettingsStore DEF_* constants NOT consulted per the D-301 discipline); snapping via AdaptSeekBarPreference extends SeekBarPreference rebinding the seekbar listener (label live-snapped, persist + thumb snap on release through callChangeListener - one recorded persist per release, today's convention; keyboard increments unchanged, no migration, 17 XML tag swaps, LabeledSeekBarPreference already inherently stepped) with the only step-content change c01_backspace_extra/c01_shift_extra 1→5 as V1 (device check); scope SLIDERS ONLY (user call: switches are their own undo); 5 strings × 32 locales; approved mock `scratchpad/slider-undo-mock.html` (2026-12-23 "Genau so machen wir das"); the question round 2026-12-23 resolved V1 (5er rasters for the c01 extras), V2 (profile apply routed onto the instance path, undoable), V3 (windowed screens - the snackbar sits above the gesture zone by construction, no new inset code), V4 (30 s burst / 120 s re-show confirmed) and the value display (with unit like the mock, the +1 string); size S-M (~2 rounds + device round) | ← User request (2026-12-23), design approved in the planning chat, plan `slider-undo-and-snapping.md` |

| D-686 | Dictation Hand-Off via Enter Long-Press | the gap analysis's Tier-1 voice row WITHOUT breaking the offline promise: the letters pages' enter key carries the 🎙 corner glyph (the generic drawn-hint slot the !?# key already uses on a control key - d636 rides the render gate draw-only; URL/email/symbol/calculator enters stay hint-less by construction, so their long-presses stay dead), and its long-press hands the field to the system's voice input method - the recognition runs in THAT app under its own network permission (Google Voice Typing et al.), AdaptKey itself stays completely offline: no INTERNET, no microphone permission, no recognizer intent or speech API anywhere (sanity-grep pinned in the plan); the arm rides the D-401/D-595 feature-gated-candidate pattern (hasLongPressAction deliberately unaware, candidate = ENTER && flag && hint && live listener - emoji-search capture nulls the listener so its own ENTER long-press schedules nothing); the pure DictationHandoffPolicy decides per press from a fresh enabled-IME snapshot: exactly one enabled voice IME (any subtype with the mode "voice" - the hidden SUBTYPE_MODE_VOICE constant as its stable literal, never public API; per-IME dedup so Google Voice Typing's locale subtypes count once; the ENABLED list, an installed-but-unticked voice IME is as good as absent) -> direct switchInputMethod (the InputMethodService method, minSdk-26-safe; switchToNextInputMethod never - uncontrolled order), two or more -> the system picker, zero -> the explanatory toast and nothing else (the composing word stays composing - finalizeAndCommit runs only on an actual hand-off); the return is the pure system lifecycle with no AdaptKey state, the once-per-install DICTATION tip armed at the RETURN (session flag consumed in onStartInputView's non-restarting path, the D-620 proof-of-value discipline; the toast case arms nothing); D-686-only switch d686_enter_dictation default ON (the d555 shape: no C-number, Store key + DEF + EXPORT order directly after the d555 key, Layout category directly after the d555 row, hierarchy pins, EN+DE search keywords), the effective flag = setting AND NOT password field (the D-650 term - dictated text would land with an external service; incognito-effective fields deliberately do NOT gate, the D-670 reasoning: no learning, no personal read, AdaptKey transfers nothing); 4 strings x 32 locales; implementation notes: finalize only on actual switch, and the "voice" literal for the never-public SUBTYPE_MODE_VOICE constant; identifier re-pinned twice (D-678 -> D-681 -> D-686); DEVICE-CONFIRMED 2026-12-23 (1.5.61, "absolut großartig funktioniert"), Spec §56, History §709, plan in done/ | ← Gap analysis 2026-12-21 (Tier 1, "Voice dictation (mic button)"), design calls in the planning chat (2026-12-21/22), plan `dictation-handoff.md` |

| D-687 | Foreign Near-Miss Words | an English word one slip away from a common German word no longer blocks autocorrect by itself ("bite" for "bitte", "day" for "das"); a missing double consonant is corrected from twice the frequency on, a neighbouring key with tap evidence or from 75 times the frequency on, otherwise only if the mini-LLM sees a clear lead; a clearly foreign word before it keeps the protection; "due" left the shipped blacklist, "sue" and "aks" stay; learning stays shielded | ← Device log and planning chat 2026-12-24, plan `foreign-near-miss-words.md` |

| D-688 | Dictionary Word Forms | word families (lexemes) and inflection patterns with case, number, gender and article type as a second layer next to the `words` table, so that a word plus features yields the right form; delivered as an additional file in the same pack zip (old app versions skip it) with a data level that also detects packs an old app imported incompletely; all 32 languages, German as the pilot, then one session per language, published together; includes link repair, removal of invented forms, hidden capitalisation, vocabulary extension and five new quality-ledger classes; `llm-integration.md` builds on its query | ← Planning chat 2026-12-24, plan `dictionary-word-forms.md` |

| D-689 | Learned-Words Warning On Language Removal | the dialog for removing a language names the number of learned words that would be lost and offers a backup of just that language first | ← Planning chat 2026-12-24, plan `language-removal-learned-words-warning.md` |

| D-690 | Glide Release Pass | the release of a glide stroke evaluates the complete stroke in one definitive background pass instead of taking over the last throttled live result, which could miss the end key and so exclude the right word | ← Found while analysing glide for a later LLM comparison, 2026-12-24 |

| D-691 | Learned-Word Stock Marks | the Learned Words editor marks every word that is also in the stock dictionary, in colour and whatever its categories or capitalisation, and marks the categories that differ from the stock entry | ← User request 2026-12-24, plan `learned-words-stock-marking.md` |

| D-692 | Learned-Word Case Switch | in the edit dialog of the Learned Words editor, the first letter follows the ticked categories, and an "Aa" button switches it | ← User request 2026-12-25, plan `learned-words-stock-marking.md`, section 6 |

| D-693 | Word Donation | the Learned Words editor asks for words the dictionary lacks, once there are 100 of them, and hands the user's selection over to a form on GitHub | ← User request 2026-12-25, plan `word-donation.md` |

| D-694 | LLM Integration | the mini-LLM only chooses among forms the dictionary supplies: it determines the case the next noun needs once per finished word, so that next-word chips and completions appear in the right form, with changed letters in amber; one LLM toggle in the Extra Row and the settings; CPU variants chosen at runtime, fixed threads and a hard time limit; forms of unknown nouns derived from known ones, without the LLM; the user's own learned word sequences answer first and replace the LLM step by step; version 1.6.0, lifts the HARD-OFF | ← Planning chat 2026-12-24, plan `llm-integration.md` |

| D-695 | LLM Choice for Glide and Autocorrect | glide typing looks at all words between the stroke's first and last letter instead of the 2000 most frequent ones; where several have nearly the same shape, the mini-LLM picks the one that fits the sentence, in amber; in autocorrect it keeps a fitting word the dictionary does not know from being replaced | ← M6 of `llm-integration.md`, plan `llm-autocorrect-glide.md` |

| D-696 | Dictionary Gaps | 14,950 everyday German words that were missing and were therefore changed by autocorrect ("drinnen" to "dringen"): uninflected words, participles, and words the frequency limit of D-688 had left out; then the same for 24 other languages, with tools that find and fill such gaps | ← Measurement of D-695, user approval 2026-12-26, journal `AdaptKey-Dictionary.md` |

| D-697 | LLM in Further Languages | the mini-LLM's choice between glide words and its brake for autocorrect also work outside German, each language with its own measured limit: glide typing in 8 more languages, the brake in 25; the case of nouns stays German only, since the bar got worse in the ten languages measured | ← User question "should that not be universal?" 2026-12-26, plan `llm-autocorrect-glide.md` |

| D-698 | Swapped Letters and Close Corrections | swapped letters ("nahc") are repaired like a missing letter, also at the start of a word; among equally close corrections the mini-LLM picks the one that fits the sentence in ten languages; in Polish, Czech, Slovak, Croatian and Serbian the fitting form of a noun is placed before the others while it is typed | ← User decision "take the smaller points along as long as nothing gets worse" 2026-12-26, plan `llm-autocorrect-glide.md` |

**Next free number: D-699.** (Highest assigned: D-698.)
