// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.proofread

/**
 * D-673 (Proofread Panel): one run over a text, sentence by sentence in the background.
 *
 * @param prepare loads the model and everything the check needs; returns null if that is not possible
 * @param inBackground runs a task on the thread of the mini-LLM
 * @param onMain runs a task on the main thread
 * @param abort withdraws the question the model is working on
 * @param listener is told on the main thread what happens, but nothing any more after [cancel]
 */
class ProofreadRun(
    private val prepare: () -> ProofreadChecker?,
    private val inBackground: (() -> Unit) -> Unit,
    private val onMain: (() -> Unit) -> Unit,
    private val abort: () -> Unit,
    private val listener: Listener
) {
    
    /** How a run ended by itself. */
    enum class End { DONE, FAILED }
    
    interface Listener {
        
        /** The [number]th of [total] sentences is being checked. */
        fun onSentence(number: Int, total: Int)
        
        fun onFindings(findings: List<ProofreadFinding>)
        
        /** @param skipped how many sentences got no answer in time */
        fun onEnd(end: End, skipped: Int)
    }
    
    @Volatile
    private var isCancelled = false
    
    fun start() = inBackground {
        val checker = if (isCancelled) null else prepare()
        if (checker == null) {
            tell { it.onEnd(End.FAILED, 0) }
        } else {
            check(checker)
        }
    }
    
    /** Ends the run at once. Called on the main thread; what has been found stays with the listener. */
    fun cancel() {
        isCancelled = true
        abort()
    }
    
    private fun check(checker: ProofreadChecker) {
        var skipped = 0
        checker.sentences.forEachIndexed { index, sentence ->
            if (isCancelled) {
                return
            }
            tell { it.onSentence(index + 1, checker.sentences.size) }
            when (val result = checker.check(sentence)) {
                is ProofreadResult.Checked -> if (result.findings.isNotEmpty()) tell { it.onFindings(result.findings) }
                ProofreadResult.Skipped -> skipped++
                ProofreadResult.Stopped -> {
                    tell { it.onEnd(End.FAILED, skipped) }
                    return
                }
            }
        }
        tell { it.onEnd(End.DONE, skipped) }
    }
    
    private fun tell(message: (Listener) -> Unit) = onMain {
        if (!isCancelled) {
            message(listener)
        }
    }
}
