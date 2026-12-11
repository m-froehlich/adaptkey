// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

/**
 * D-641 M1: a next-word request handed to the tier-3 predictor at the word-end moment (empty
 * composing), distinct from [Tier3Request]'s composing-refine task - the plan's §2a call: Instruct
 * prompt with the known bigram continuations injected as input, so the model casus-adjusts the
 * personal signal AND proposes its own words on top ("wir müssen ja auch in so einem Fall nicht bei
 * zwei oder gar einem Vorschlag halt machen").
 *
 * @property sentence the running context before the cursor, already read with the M1 word-end lookback
 *           budget (256 characters, sentence-aligned cut happens in [Tier3NextWordPrompt]) - the
 *           casus anchors (article/adjective/verb of the current clause) live here
 * @property previousWord the most recently committed word, or null at a fresh start (no request is
 *           ever dispatched then - the bar itself stays empty without a context word)
 * @property knownContinuations the previous word's own tier-1 continuation surfaces (the window's
 *           resolved words, capped by the caller's injection limit), injected so the model can keep
 *           them in the sentence's casus and rank them against its own proposals
 */
data class Tier3NextWordRequest(
    val sentence: String,
    val previousWord: String?,
    val knownContinuations: List<String>
)
