// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

/**
 * D-641 M1: a next-word request handed to the tier-3 predictor at the word-end moment (empty
 * composing), distinct from [Tier3Request]'s composing-refine task. **D-641 finding 10 (device):**
 * the 360M Instruct model ignores list instructions and echoes the context instead - what it does
 * WELL is plain text continuation ("Der Anstrich eines grünen " -> "Tors.", casus and all), so the
 * request is the raw context and nothing else: no known-continuation injection, no answer protocol.
 * The model's continuation words ARE the candidates; agreement with the window happens in the merge.
 *
 * @property sentence the running context before the cursor, already read with the M1 word-end lookback
 *           budget (256 characters, sentence-aligned cut happens in [Tier3NextWordPrompt]) - the
 *           casus anchors (article/adjective/verb of the current clause) live here, and the trailing
 *           space after the committed word is what the continuation starts from
 * @property previousWord the most recently committed word, or null at a fresh start (no request is
 *           ever dispatched then - the bar itself stays empty without a context word)
 */
data class Tier3NextWordRequest(
    val sentence: String,
    val previousWord: String?
)
