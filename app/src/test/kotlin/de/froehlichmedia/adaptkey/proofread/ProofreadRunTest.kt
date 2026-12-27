// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.proofread

import de.froehlichmedia.adaptkey.capitalisation.Abbreviations
import de.froehlichmedia.adaptkey.prediction.llama.FormScores
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** D-673: a run over a text with a made-up model; background and main thread are lists of tasks. */
class ProofreadRunTest {
    
    private val told = ArrayList<String>()
    private val main = ArrayDeque<() -> Unit>()
    private var aborted = 0
    private val listener = object : ProofreadRun.Listener {
        
        override fun onSentence(number: Int, total: Int) {
            told.add("$number/$total")
        }
        
        override fun onFindings(findings: List<ProofreadFinding>) {
            told.add(findings.joinToString { it.correction })
        }
        
        override fun onEnd(end: ProofreadRun.End, skipped: Int) {
            told.add("$end $skipped")
        }
    }
    private val language = checkNotNull(ProofreadLanguage.parse("opening\tText.\nset\tdas dass"))
    
    private fun checker(answer: (String) -> FormScores?) = ProofreadChecker(
        "Ich hoffe das er kommt. Wir hoffen das auch. Gut.", language, Abbreviations.GERMAN, ProofreadAlternatives(ProofreadMeasurementTest.STORE, language)
    ) { _, sentence, variants -> answer(sentence) ?: FormScores.Scored(variants.map { if (it.word == "dass") 9f else -9f }) }
    
    private fun run(checker: ProofreadChecker?) = ProofreadRun({ checker }, { it() }, { main.add(it) }, { aborted++ }, listener)
    
    private fun drain() {
        while (main.isNotEmpty()) {
            main.removeFirst()()
        }
    }
    
    @Test
    fun `a whole run`() {
        run(checker { null }).start()
        drain()
        assertEquals(listOf("1/3", "dass", "2/3", "dass", "3/3", "DONE 0"), told)
    }
    
    @Test
    fun `a late sentence is counted and a lost model ends the run`() {
        run(checker { if (it.startsWith("Wir")) FormScores.Late else null }).start()
        drain()
        assertEquals("DONE 1", told.last())
        told.clear()
        run(checker { FormScores.Unavailable }).start()
        drain()
        assertEquals(listOf("1/3", "FAILED 0"), told)
        told.clear()
        run(null).start()
        drain()
        assertEquals(listOf("FAILED 0"), told)
    }
    
    @Test
    fun `nothing is told after the cancellation`() {
        val run = run(checker { null })
        run.start()
        main.removeFirst()()
        run.cancel()
        drain()
        assertEquals(listOf("1/3"), told)
        assertEquals(1, aborted)
    }
}
