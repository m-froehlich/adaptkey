// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

import de.froehlichmedia.adaptkey.dictionary.InMemoryDictionaryStore
import de.froehlichmedia.adaptkey.language.CaseProbe
import de.froehlichmedia.adaptkey.prediction.llama.FormScores
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** D-694: how often the model is asked, and which answers count. Time and threads are played by hand. */
class CasusAssistantTest {
    
    private val asked = ArrayList<String>()
    private var aborts = 0
    private var answers = 0
    private var result: FormScores? = null
    private var time = 0L
    private val timers = ArrayList<Pair<Long, () -> Unit>>()
    private val background = ArrayList<() -> Unit>()
    
    private val engine = CasusEngine.create(CaseProbe(listOf("Tag"), "neu"), InMemoryDictionaryStore().apply {
        importForms(
            ("#forms\t1\nB\t\nB\tNOM;SG\nB\tDAT;PL\nB\tPOS;PRED\nB\tPOS;STR;NOM;MASC;SG\n" +
                "P\t+:1 +en:2\nP\t+:3 +er:4\nL\tTag\t0\tN\tMASC\nL\tneu\t1\tADJ\t\n").reader()
        )
    })
    
    private val assistant = CasusAssistant(
        score = { text, forms, _ -> asked.add("$text ${forms.first()}"); result ?: FormScores.Scored(forms.map { -1f }) },
        abort = { aborts++ },
        inBackground = background::add,
        onMain = { delay, task ->
            val timer = (time + delay) to task
            timers.add(timer);
            { timers.remove(timer) }
        },
        onAnswer = { answers++ }
    )
    
    private fun pass(ms: Long) {
        time += ms
        while (true) {
            val due = timers.filter { it.first <= time }
            if (due.isEmpty()) {
                return
            }
            timers.removeAll(due)
            due.forEach { it.second() }
        }
    }
    
    private fun work() {
        while (background.isNotEmpty()) {
            background.removeAt(0)()
        }
        pass(0)
    }
    
    private fun ask(text: String, restMs: Long = 0) {
        assistant.ask(text, { engine }, restMs, 300)
        pass(0)
    }
    
    @Test
    fun `moving the caret asks nothing until it rests`() {
        for (i in 1..50) {
            ask("Text $i", 300)
            pass(100)
            work()
        }
        assertEquals(emptyList<String>(), asked)
        assertEquals(0, aborts)
        pass(300)
        work()
        assertEquals(listOf("Text 50 Tag"), asked)
        assertNotNull(assistant.answerFor("Text 50"))
        assertEquals(1, answers)
    }
    
    @Test
    fun `typing on in the word neither repeats nor aborts the question`() {
        repeat(5) { ask("mit dem") }
        work()
        repeat(5) { ask("mit dem") }
        work()
        assertEquals(1, asked.size)
        assertEquals(0, aborts)
        assertNotNull(assistant.answerFor("mit dem"))
        assertNull(assistant.answerFor("mit"))
    }
    
    @Test
    fun `a new text aborts the running question, and its answer does not count`() {
        ask("mit")
        ask("mit dem")
        assertEquals(1, aborts)
        work()
        assertEquals(1, answers)
        assertNull(assistant.answerFor("mit"))
        assertNotNull(assistant.answerFor("mit dem"))
    }
    
    @Test
    fun `without scores or without an engine there is no answer`() {
        result = FormScores.Late
        ask("mit dem")
        work()
        assertNull(assistant.answerFor("mit dem"))
        // A late answer is worth one more try, not more.
        repeat(3) {
            ask("mit dem")
            work()
        }
        assertEquals(2, asked.size)
        assistant.ask("ohne", { null }, 0, 300)
        pass(0)
        work()
        assertNull(assistant.answerFor("ohne"))
        assertEquals(0, answers)
        assertEquals(2, asked.size)
    }
    
    @Test
    fun `adjectives are asked about once, and only after the nouns`() {
        assistant.askAdjectives({ engine }, 300)
        ask("ein")
        assistant.askAdjectives({ engine }, 300)
        work()
        assertEquals(listOf("ein Tag"), asked)
        repeat(2) { assistant.askAdjectives({ engine }, 300) }
        work()
        assertEquals(listOf("ein Tag", "ein neuer"), asked)
        assertEquals(2, answers)
    }
    
    @Test
    fun `forgetting withdraws a waiting question and aborts a running one`() {
        ask("mit", 300)
        assistant.forget()
        pass(300)
        work()
        assertEquals(0, aborts)
        ask("mit")
        assistant.forget()
        assertEquals(1, aborts)
        work()
        assertEquals(0, answers)
        assertNull(assistant.answerFor("mit"))
    }
}
