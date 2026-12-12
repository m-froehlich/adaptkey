// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

/**
 * The document-shape guard for the fed tier-3 context (the Qwen3 device rounds 3-4).
 *
 * The device evidence, three rounds of raw= lines plus the desktop reproduction (llama-server
 * /completion, the phone's exact Q4_K_M file, 2026-12-12): a fed context that still spans
 * MULTIPLE line breaks is a glued note/document, and the base model continues documents by
 * repeating their lines - the measured echo ("...Werk des\nDas ist das Werk des\nDas ist das
 * Werk des..." on the device, reproduced on the desktop) and the pattern loop ("Wir haben uns
 * fuer Wir haben uns fuer Wir"). The SAME model on a single-line context continues
 * grammatically, casus-correct: "Das Kabel des" -> a genitive, "Das ist das Werk des" ->
 * " 19. Jahrhunderts", "Der Anstrich eines gruenen" -> " Reissverschlusses". Flattening the
 * breaks to spaces was measured and REFUTED (the glued run-on degenerates into a word loop:
 * " Kabelkabelkabel...") - the fix is the CUT: a window carrying >= 2 line breaks collapses to
 * the CURRENT LINE (the text after the last break). One line break stays untouched - for the
 * next-word task the sentence-aligned cut already feeds the post-wrap line (the wrap IS a
 * boundary there), and for the refine task (plain trailing window, no alignment) the one-break
 * window keeps its glue: the wrap is semantically a space and the sentence above it carries
 * the casus anchors. The next-word and the refine task share this guard (the prime builds its
 * target through the next-word builder, so the prime/dispatch parity holds by construction).
 */
internal object Tier3ContextShape {
    
    /**
     * Collapses a document-like window (>= 2 line breaks) to its current line; a sentence-like
     * window (0 or 1 line break) passes through unchanged. Leading whitespace of the collapsed
     * line is trimmed (a fed context must not start on fed whitespace - the same class as the
     * trailing-space trim); everything else, including the trailing delimiter, is kept.
     */
    fun currentLineWhenDocument(window: String): String {
        var breaks = 0
        for (ch in window) {
            if (ch == '\n') {
                breaks++
            }
        }
        if (breaks < 2) {
            return window
        }
        return window.substring(window.lastIndexOf('\n') + 1).trimStart()
    }
}
