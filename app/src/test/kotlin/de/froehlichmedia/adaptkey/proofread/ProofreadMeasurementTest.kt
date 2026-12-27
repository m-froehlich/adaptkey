// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.proofread

import de.froehlichmedia.adaptkey.capitalisation.Abbreviations
import de.froehlichmedia.adaptkey.dictionary.DictionaryAssetParser
import de.froehlichmedia.adaptkey.dictionary.DictionaryStore
import de.froehlichmedia.adaptkey.dictionary.InMemoryDictionaryStore
import de.froehlichmedia.adaptkey.prediction.llama.FormScores
import de.froehlichmedia.adaptkey.prediction.llama.LlamaNwpEngine
import de.froehlichmedia.adaptkey.prediction.llama.SentenceVariant
import de.froehlichmedia.adaptkey.suggestion.DataDiacriticFolding
import de.froehlichmedia.adaptkey.suggestion.DiacriticTable
import de.froehlichmedia.adaptkey.suggestion.NoOpDiacriticFolding
import de.froehlichmedia.adaptkey.suggestion.Umlaut
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import java.io.BufferedReader
import java.io.File
import java.io.Writer
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * D-673: measures proofreading on whole texts with the real model; the release gate of `proofread-panel.md`. Runs only if
 * PROOFREAD_HOST names the program `scorer_server` of the measuring project and PROOFREAD_MODEL the model file.
 * PROOFREAD_LANGUAGE names the language, PROOFREAD_HOSTS how many of the programs run at once, PROOFREAD_CACHE a folder that keeps the
 * answers, so that a second run only asks what has changed. PROOFREAD_NAMES is a pattern for the names of the example texts to use.
 * PROOFREAD_DUMP may name a file that receives the questions about the example texts and their answers, for the measuring app.
 *
 * The texts: `proofread/de_texts.txt`, whose first half was used for choosing rules and limits, `proofread/de_texts_2.txt`, written
 * later with names, lists and chat style, and the pairs with and without errors in `doc/examples/texts/de`. In the first two,
 * "# name" starts a text and an error is written as [wrong|right].
 */
class ProofreadMeasurementTest {
    
    /** An error; [right] is null if it cannot be repaired in one place, e.g. a missing word or a comma. */
    private class Mark(val start: Int, val wrong: String, val right: String?) {
        
        /** A space too much or too few. */
        val isSpacing: Boolean
            get() = right != null && (' ' in right || ' ' in wrong)
        
        /** The finding may lie inside: "arriverzi" in "n'arriverzi". */
        fun isFixedBy(finding: ProofreadFinding): Boolean {
            val at = finding.word.start - start
            return at >= 0 && at + finding.word.text.length <= wrong.length && wrong.replaceRange(at, at + finding.word.text.length, finding.correction) == right
        }
    }
    
    private class Text(val set: String, val name: String, val written: String, val clean: String)
    
    private class Outcome(val set: String, val name: String, val words: Int, val marks: List<Mark>, val written: List<ProofreadFinding>, val clean: List<ProofreadFinding>)
    
    /** The answers to earlier questions; a new one is written at once, so that a cancelled run loses nothing. */
    private class Cache(private val file: File?) {
        
        private val answers = ConcurrentHashMap<String, String>()
        
        init {
            file?.takeIf { it.isFile }?.forEachLine { answers[it.substringBefore(BREAK)] = it.substringAfter(BREAK) }
        }
        
        fun answer(question: String, ask: (String) -> String): String = answers[question] ?: ask(question).also { answer ->
            answers[question] = answer
            synchronized(this) { file?.appendText(question + BREAK + answer + "\n") }
        }
        
        private companion object {
            const val BREAK = '\u0001'
        }
    }
    
    private class Host(program: String, model: String, private val cache: Cache) : AutoCloseable {
        
        private val process = ProcessBuilder(program, model, System.getenv("PROOFREAD_THREADS") ?: "2")
            .redirectErrorStream(false).start()
        private val questions: Writer = process.outputStream.writer(Charsets.UTF_8)
        private val answers: BufferedReader = process.inputStream.bufferedReader(Charsets.UTF_8)
        var tokens = 0
            private set
        var millis = 0.0
            private set
        
        /** Every question with its answer. */
        val log = ArrayList<String>()
        
        fun score(before: String, sentence: String, variants: List<SentenceVariant>): FormScores {
            fun bytes(from: Int, to: Int) = sentence.substring(from, to).toByteArray().size
            val places = variants.flatMap { listOf(bytes(0, it.start), bytes(it.start, it.start + it.length), it.word) }
            val question = (listOf(before.replace("\n", "\\n"), sentence, LlamaNwpEngine.HOPELESS, LlamaNwpEngine.BEST) + places).joinToString("\t")
            val answer = cache.answer(question, ::ask).split('\t')
            if (answer.size != variants.size + 2) {
                return FormScores.Failed
            }
            millis += answer[0].toDouble()
            tokens += answer[1].toInt()
            log.add(listOf(
                before.replace("\n", "\\n"), sentence, variants.joinToString("|") { "${it.start},${it.length},${it.word}" },
                answer.drop(2).joinToString("|")
            ).joinToString("\t"))
            return FormScores.Scored(answer.drop(2).map { if (it == "-inf") Float.NEGATIVE_INFINITY else it.toFloat() })
        }
        
        private fun ask(question: String): String {
            questions.write(question + "\n")
            questions.flush()
            return checkNotNull(answers.readLine()) { "the host has ended" }
        }
        
        override fun close() {
            questions.close()
            process.waitFor()
        }
    }
    
    private val code = System.getenv("PROOFREAD_LANGUAGE") ?: "de"
    private val language = checkNotNull(ProofreadLanguage.parse(listOf("src/main/assets/proofread", "src/test/resources/proofread/locked").map { File(it, "$code.tsv") }.first { it.isFile }.readText()))
    private val folder = listOf("src/main/assets/$code", "../dictionaries/$code", "dictionaries/$code").map(::File).first { File(it, "dict.tsv").isFile }
    private val folding = if (code == "de") Umlaut else File(folder, "diacritics.tsv").takeIf { it.isFile }?.let { DataDiacriticFolding(DiacriticTable.parse(it.readText())) } ?: NoOpDiacriticFolding
    private val abbreviations = File(folder, "abbreviations.tsv").takeIf { it.isFile }?.let { Abbreviations.parse(it.readText()) } ?: Abbreviations.GERMAN
    private val alternatives by lazy { ProofreadAlternatives(if (code == "de") STORE else read(folder), language, folding) }
    
    private fun limitOf(source: ProofreadAlternatives.Source): Float = language.limitOf(source) ?: ProofreadChecker.limitFor(source)
    
    /** Also what is a little below its limit, so that other limits can be compared afterwards. */
    private fun check(text: String, host: Host): Pair<List<ProofreadFinding>, Int> {
        val checker = ProofreadChecker(text, language, abbreviations, alternatives, host::score)
        val findings = checker.sentences.flatMap { sentence ->
            when (val result = checker.check(sentence) { checker.limitOf(it) - BELOW }) {
                is ProofreadResult.Checked -> result.findings
                else -> error("no answer for: " + text.substring(sentence.start, sentence.end))
            }
        }
        return findings to checker.sentences.size
    }
    
    private fun marked(file: String, set: (Int, Int) -> String): List<Text> {
        val blocks = File("src/test/resources/proofread/$file").readText().split(Regex("(?m)^# ")).drop(1)
        val mark = Regex("\\[([^|\\]]*)\\|([^\\]]*)]")
        return blocks.mapIndexed { i, block ->
            val body = block.substringAfter('\n').trim()
            Text(set(i, blocks.size), block.substringBefore(' '), mark.replace(body, "$1"), mark.replace(body, "$2"))
        }
    }
    
    /** The files begin with a byte order mark and may have Windows line ends. */
    private fun File.plainText(): String = readText().removePrefix("\uFEFF").replace("\r", "")
    
    private fun pairs(): List<Text> {
        val files = listOf("../doc/examples/texts/$code", "doc/examples/texts/$code").map(::File).firstOrNull { it.isDirectory }?.listFiles().orEmpty()
        val names = Regex(System.getenv("PROOFREAD_NAMES") ?: ".*")
        return files.filter { file -> names.containsMatchIn(file.name) && WITH_ERRORS.any { file.name.endsWith(it) } }.sorted().map { file ->
            val name = WITH_ERRORS.fold(file.name) { name, ending -> name.removeSuffix(ending) }
            Text("examples", name.take(2), file.plainText(), File(file.parentFile, "$name.txt").plainText())
        }
    }
    
    /** The differences between both versions, found by the longest common sequence of words. */
    private fun marks(text: Text): List<Mark> {
        val written = Regex("\\S+").findAll(text.written).toList()
        val clean = Regex("\\S+").findAll(text.clean).map { it.value }.toList()
        val common = Array(written.size + 1) { IntArray(clean.size + 1) }
        for (i in written.indices.reversed()) {
            for (j in clean.indices.reversed()) {
                common[i][j] = if (written[i].value == clean[j]) common[i + 1][j + 1] + 1 else maxOf(common[i + 1][j], common[i][j + 1])
            }
        }
        val marks = ArrayList<Mark>()
        var i = 0
        var j = 0
        while (i < written.size || j < clean.size) {
            if (i < written.size && j < clean.size && written[i].value == clean[j]) {
                i++
                j++
                continue
            }
            val (firstI, firstJ) = i to j
            while ((i < written.size || j < clean.size) && !(i < written.size && j < clean.size && written[i].value == clean[j])) {
                if (j >= clean.size || i < written.size && common[i + 1][j] >= common[i][j + 1]) i++ else j++
            }
            if (i - firstI == j - firstJ) {
                (firstI until i).forEach { at -> marks.add(mark(written[at], clean[firstJ + at - firstI])) }
            } else {
                val at = written.getOrNull(firstI)
                val wrong = written.subList(firstI, i).joinToString(" ") { it.value }
                val right = clean.subList(firstJ, j).joinToString(" ")
                if (setOf(i - firstI, j - firstJ) == setOf(1, 2) && at != null) {
                    marks.add(Mark(at.range.first + at.value.indexOf(word(at.value)), word(wrong), word(right)))
                } else {
                    marks.add(Mark(at?.range?.first ?: text.written.length, "$wrong => $right", null))
                }
            }
        }
        return marks
    }
    
    private fun word(token: String) = token.trim { !it.isLetterOrDigit() }
    
    private fun mark(written: MatchResult, clean: String): Mark {
        val (wrong, right) = word(written.value) to word(clean)
        val isWord = wrong != right && wrong.isNotEmpty() && right.isNotEmpty()
        return if (isWord) Mark(written.range.first + written.value.indexOf(wrong), wrong, right) else Mark(written.range.first, "${written.value} => $clean", null)
    }
    
    @Test
    fun `whole texts`() {
        val program = System.getenv("PROOFREAD_HOST")
        assumeTrue(program != null, "PROOFREAD_HOST is not set")
        val texts = if (code != "de") pairs() else marked("de_texts.txt") { i, size -> if (i < size / 2) "tuning" else "final" } + marked("de_texts_2.txt") { _, _ -> "later" } + pairs()
        // The longest texts first, each to the program that has the least to do.
        val cache = Cache(System.getenv("PROOFREAD_CACHE")?.let { File(it, "$code.txt") })
        val loads = List(System.getenv("PROOFREAD_HOSTS")?.toInt() ?: HOSTS) { ArrayList<Text>() }
        texts.sortedByDescending { it.clean.length }.forEach { text -> loads.minBy { load -> load.sumOf { it.clean.length } }.add(text) }
        val hosts = loads.map { Host(program, System.getenv("PROOFREAD_MODEL"), cache) }
        var sentences = 0
        val questions = ConcurrentHashMap<String, List<String>>()
        val outcomes = loads.indices.toList().parallelStream().map { at ->
            loads[at].map { text ->
                val asked = hosts[at].log.size
                val (inWritten, writtenCount) = check(text.written, hosts[at])
                if (text.set == "examples") {
                    questions[text.name] = hosts[at].log.drop(asked)
                }
                val (inClean, cleanCount) = check(text.clean, hosts[at])
                synchronized(this) { sentences += writtenCount + cleanCount }
                Outcome(text.set, text.name, text.clean.split(Regex("\\s+")).size, marks(text), inWritten, inClean)
            }
        }.toList().flatten().sortedBy { outcome -> texts.indexOfFirst { it.name == outcome.name } }
        hosts.forEach { it.close() }
        System.getenv("PROOFREAD_DUMP")?.let { file ->
            File(file).writeText(questions.toSortedMap().flatMap { (name, lines) -> lines.map { "$name\t$it" } }.joinToString("\n"))
        }
        println("per sentence: ${hosts.sumOf { it.tokens } / sentences} tokens, ${(hosts.sumOf { it.millis } / sentences).toInt()} ms")
        for ((set, part) in outcomes.groupBy { it.set }) {
            listOf(-1.5f, -1f, 0f, 1f).forEach { report(set, part, it) }
            for (source in ProofreadAlternatives.Source.entries) {
                val wrong = part.flatMap { it.clean }.filter { it.source == source }.map { it.lead - limitOf(source) }
                println("$set $source: false alarms ${wrong.count { it >= 0 }}, just below ${wrong.count { it < 0 && it >= -1f }}")
            }
        }
        for (outcome in outcomes) {
            val found = outcome.written.associateBy { it.word.start }
            for (mark in outcome.marks) {
                val finding = found[mark.start] ?: outcome.written.firstOrNull { it.word.start in mark.start until mark.start + mark.wrong.length }
                val verdict = if (mark.right == null) "BEYOND" else if (finding?.let(mark::isFixedBy) == true) "OK" else "MISS"
                println("[${outcome.name}] $verdict ${mark.wrong} -> ${mark.right}: ${show(finding)}")
            }
            outcome.clean.forEach { println("[${outcome.name}] FALSE ${show(it)}") }
            outcome.written.filter { f -> outcome.marks.none { f.word.start in it.start until it.start + maxOf(1, it.wrong.length) } && outcome.clean.none { it.word.text == f.word.text } }
                .forEach { println("[${outcome.name}] EXTRA ${show(it)}") }
        }
    }
    
    private fun show(finding: ProofreadFinding?): String =
        finding?.let { "${it.word.text} > ${it.correction} ${"%.1f".format(Locale.ROOT, it.lead)} ${it.source}" } ?: "-"
    
    private fun report(label: String, outcomes: List<Outcome>, shift: Float) {
        fun List<ProofreadFinding>.shown() = filter { it.lead >= limitOf(it.source) + shift }
        fun fixed(marks: List<Mark>, outcome: Outcome) = outcome.written.shown().count { f -> marks.any { it.isFixedBy(f) } }
        val all = outcomes.flatMap { it.marks }
        val marks = all.count { it.right != null && !it.isSpacing }
        val fixed = outcomes.sumOf { outcome -> fixed(outcome.marks.filter { !it.isSpacing }, outcome) }
        val spaces = outcomes.sumOf { outcome -> fixed(outcome.marks.filter { it.isSpacing }, outcome) }
        val wrong = outcomes.sumOf { it.clean.shown().size }
        val words = outcomes.sumOf { it.words }
        println("$label shift $shift: fixed $fixed/$marks = ${100 * fixed / maxOf(1, marks)} %, spaces $spaces/${all.count { it.isSpacing }}, beyond ${all.count { it.right == null }}, false alarms $wrong in $words words = ${"%.2f".format(Locale.ROOT, 200.0 * wrong / words)} per 200")
    }
    
    companion object {
        
        private val WITH_ERRORS = listOf("-tippfehler.txt", "-typos.txt")
        private const val BELOW = 2f
        private const val HOSTS = 5
        
        /** @param folder a folder with the files of one dictionary */
        fun read(folder: File): DictionaryStore = Buckets(InMemoryDictionaryStore().apply {
            DictionaryAssetParser.parseWords(File(folder, "dict.tsv").readText()).forEach { putWord(it) }
            importForms(File(folder, "forms.tsv").reader())
        })
        
        /** Looks up neighbours by first letter and length like the store on the phone; the whole dictionary would take too long. */
        private class Buckets(private val store: DictionaryStore) : DictionaryStore by store {
            
            private val words = store.allKnownWords().groupBy { it.lowercase()[0] to it.length }
            
            override fun correctionCandidates(token: String, firstChars: Set<Char>): List<String> =
                firstChars.flatMap { first -> (token.length - 1..token.length + 1).flatMap { words[first to it].orEmpty() } }
        }
        
        /** The repository's German dictionary with words and forms. */
        val STORE: DictionaryStore by lazy { read(listOf("../dictionaries/de", "dictionaries/de").map(::File).first { it.isDirectory }) }
    }
}
