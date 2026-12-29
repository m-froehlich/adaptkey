// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.emoji

import de.froehlichmedia.adaptkey.language.Language
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Unit tests for loading, answering and releasing (D-703); both threads are queues run by hand.
 */
class EmojiSearcherTest {
    
    private val background = ArrayDeque<Runnable>()
    private val main = ArrayDeque<Runnable>()
    private val loads = mutableListOf<Language>()
    private val languages = listOf(Language.GERMAN, Language.ENGLISH)
    
    private val searcher = EmojiSearcher(background::add, main::add, { language ->
        loads += language
        if (language == Language.ENGLISH) EmojiKeywordParser.parse(sequenceOf("S\t1\theart"), language) else null
    }, { _, _ -> emptyList() })
    
    private fun run(queue: ArrayDeque<Runnable>) {
        while (queue.isNotEmpty()) {
            queue.removeFirst().run()
        }
    }
    
    @Test
    fun `terms are loaded once, a language without any included`() {
        val results = mutableListOf<List<String>>()
        searcher.prepare(languages)
        searcher.search("heart", languages, results::add)
        searcher.search("hea", languages, results::add)
        run(background)
        run(main)
        
        assertEquals(languages, loads.distinct())
        assertEquals(1, loads.count { it == Language.ENGLISH })
        assertEquals(1, loads.count { it == Language.GERMAN })
        assertEquals(listOf(listOf("1")), results)
    }
    
    @Test
    fun `a release drops the running search and the terms`() {
        val results = mutableListOf<List<String>>()
        searcher.search("heart", languages, results::add)
        run(background)
        searcher.release()
        run(background)
        run(main)
        assertTrue(results.isEmpty())
        
        searcher.search("heart", languages, results::add)
        run(background)
        run(main)
        assertEquals(listOf(listOf("1")), results)
        assertEquals(2, loads.count { it == Language.ENGLISH })
    }
}
