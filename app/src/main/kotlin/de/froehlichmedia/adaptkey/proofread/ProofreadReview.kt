// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.proofread

import java.util.TreeMap

/**
 * D-673 (Proofread Panel): the text in the panel with its corrections. What it shows is what gets applied: a correction counts until
 * the user rejects it.
 *
 * @property text the text as read from the field
 */
class ProofreadReview(val text: String) {
    
    /** Which of its spellings a word has at the moment. */
    enum class Choice { ORIGINAL, CORRECTION, TYPED }
    
    /**
     * One word of the text.
     *
     * @property start its place in [text]
     * @property correction what the mini-LLM would write, or null if it has found nothing
     * @property typed what the user has typed instead, or null; empty if the word is to be deleted
     */
    data class Word(val start: Int, val original: String, val correction: String?, val typed: String?, val choice: Choice) {
        
        val end: Int
            get() = start + original.length
        
        /** The word as the panel shows it. */
        val shown: String
            get() = when (choice) {
                Choice.ORIGINAL -> original
                Choice.CORRECTION -> correction ?: original
                Choice.TYPED -> typed ?: original
            }
        
        val isChanged: Boolean
            get() = shown != original
    }
    
    /** A piece of the shown text; [word] is null for everything between the marked words. */
    data class Segment(val start: Int, val text: String, val word: Word?)
    
    /** Puts [replacement] in place of the characters from [start] until [end]. */
    data class Change(val start: Int, val end: Int, val replacement: String)
    
    /** The words with a correction or a spelling of the user, also those that stay as they were. */
    private val marked = TreeMap<Int, Word>()
    
    /** The word whose spellings are offered; null before the first correction or tap. */
    var focus: Word? = null
        private set
    
    /** How many words differ from the field. */
    val changeCount: Int
        get() = marked.values.count { it.isChanged }
    
    /**
     * Adds the corrections of a sentence. A word the user has changed meanwhile keeps its spelling.
     *
     * @param findings the corrections
     */
    fun add(findings: List<ProofreadFinding>) {
        for (finding in findings) {
            val word = Word(finding.word.start, finding.word.text, finding.correction, null, Choice.CORRECTION)
            marked.putIfAbsent(word.start, word)
        }
        if (focus == null) {
            focus = marked.values.firstOrNull()
        }
    }
    
    /**
     * Offers the spellings of the word at a place.
     *
     * @param position a place in [text]
     *
     * @return false if there is no word
     */
    fun focusAt(position: Int): Boolean {
        val word = marked.floorEntry(position)?.value?.takeIf { position < it.end }
            ?: wordAt(position)
            ?: return false
        focus = word
        return true
    }
    
    private fun wordAt(position: Int): Word? {
        var start = position.coerceIn(0, text.length)
        while (start > 0 && !text[start - 1].isWhitespace()) {
            start--
        }
        return WORD.findAll(text, start).takeWhile { it.range.first <= position }.firstOrNull { position in it.range }
            ?.let { Word(it.range.first, it.value, null, null, Choice.ORIGINAL) }
    }
    
    /**
     * Goes to the next or previous marked word, at the end back to the other end.
     *
     * @param forward the direction
     */
    fun step(forward: Boolean) {
        val at = focus?.start ?: if (forward) -1 else text.length
        focus = (if (forward) marked.higherEntry(at) ?: marked.firstEntry() else marked.lowerEntry(at) ?: marked.lastEntry())?.value ?: focus
    }
    
    /** Whether there is another marked word to go to. */
    val canStep: Boolean
        get() = marked.keys.any { it != focus?.start }
    
    /**
     * Gives the word in focus one of its spellings.
     *
     * @param choice a spelling the word has
     */
    fun choose(choice: Choice) {
        val word = focus ?: return
        val has = when (choice) {
            Choice.ORIGINAL -> true
            Choice.CORRECTION -> word.correction != null
            Choice.TYPED -> word.typed != null
        }
        if (has) {
            put(word.copy(choice = choice))
        }
    }
    
    /**
     * Gives the word in focus a spelling the user has typed.
     *
     * @param typed the new spelling; blank deletes the word
     */
    fun retype(typed: String) {
        val word = focus ?: return
        val spelling = typed.trim()
        put(
            when (spelling) {
                word.original -> word.copy(typed = null, choice = Choice.ORIGINAL)
                word.correction -> word.copy(typed = null, choice = Choice.CORRECTION)
                else -> word.copy(typed = spelling, choice = Choice.TYPED)
            }
        )
    }
    
    private fun put(word: Word) {
        if (word.correction == null && word.typed == null) {
            marked.remove(word.start)
        } else {
            marked[word.start] = word
        }
        focus = word
    }
    
    /** The words with a correction or a spelling of the user, from front to back. */
    val words: List<Word>
        get() = marked.values.toList()
    
    /** @return the whole text in pieces, the marked words and the one in focus each on its own */
    fun segments(): List<Segment> {
        val words = TreeMap(marked)
        focus?.let { words[it.start] = it }
        val segments = ArrayList<Segment>()
        var at = 0
        for (word in words.values) {
            if (word.start > at) {
                segments.add(Segment(at, text.substring(at, word.start), null))
            }
            segments.add(Segment(word.start, word.original, word))
            at = word.end
        }
        if (at < text.length) {
            segments.add(Segment(at, text.substring(at), null))
        }
        return segments
    }
    
    /** @return what has to change in the field, from front to back and without overlaps */
    fun changes(): List<Change> {
        val changes = ArrayList<Change>()
        for (word in marked.values.filter { it.isChanged }) {
            val last = changes.lastOrNull()?.end ?: 0
            var start = word.start
            var end = word.end
            if (word.shown.isEmpty()) {
                // A deleted word takes one of the two spaces around it along.
                if (end < text.length && text[end] == ' ') {
                    end++
                } else if (start > last && text[start - 1] == ' ') {
                    start--
                }
            }
            changes.add(Change(start, end, word.shown))
        }
        return changes
    }
    
    companion object {
        
        private val WORD = Regex("[\\p{L}\\p{N}]+(?:['’-][\\p{L}\\p{N}]+)*")
        
        /**
         * @param text a text
         * @param changes changes from front to back
         *
         * @return the text after them
         */
        fun applied(text: String, changes: List<Change>): String {
            val result = StringBuilder(text)
            changes.asReversed().forEach { result.replace(it.start, it.end, it.replacement) }
            return result.toString()
        }
        
        /**
         * @param text the text before the changes
         * @param changes changes from front to back
         *
         * @return the changes that lead back from the changed text to [text]
         */
        fun inverse(text: String, changes: List<Change>): List<Change> {
            var shift = 0
            return changes.map { change ->
                val start = change.start + shift
                shift += change.replacement.length - (change.end - change.start)
                Change(start, start + change.replacement.length, text.substring(change.start, change.end))
            }
        }
        
        /**
         * @param position a caret position before the changes
         * @param changes changes from front to back
         *
         * @return the same place after them; behind the new word if the caret was inside a changed one
         */
        fun moved(position: Int, changes: List<Change>): Int {
            var shift = 0
            for (change in changes) {
                if (position >= change.end) {
                    shift += change.replacement.length - (change.end - change.start)
                } else if (position > change.start) {
                    return change.start + shift + change.replacement.length
                }
            }
            return position + shift
        }
    }
}
