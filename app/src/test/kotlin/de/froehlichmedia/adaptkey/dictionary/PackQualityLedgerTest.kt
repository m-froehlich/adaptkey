// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import de.froehlichmedia.adaptkey.language.Language
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import java.io.File

/**
 * D-597: pins every [LanguagePackCatalog.Entry.quality] to exactly the column sum of its language
 * in the repo's `dictionaries/quality_ledger.tsv` (the append-only improvement ledger; see that
 * file's header comment for the rules and `dictionaries/quality_score.py` for the standalone
 * checker). This is the mechanical half of the monotonicity guarantee: a ledger booking that never
 * reached the catalog, a catalog field that drifted from its ledger, or a hand-edited score all
 * fail here in the same commit - the two can only move together.
 *
 * The bundled English dictionary is pinned too: its score lives in the ledger's `en` column and in
 * [LanguagePackCatalog.BUNDLED_ENGLISH_QUALITY] (shown on the packs screen's built-in row since
 * D-598's device feedback), so an EN booking that forgets the constant fails here like a missed
 * catalog bump would.
 *
 * Not pinned here: the ledger's internal structure (unique ids, positive weights, x/- cells) -
 * that is `quality_score.py --check`'s job at data-round time, not a unit test's.
 */
class PackQualityLedgerTest {
    
    /** Same candidate resolution as [BundledDictionaryDataTest] - the repo tree may be absent. */
    private fun findLedger(): File? = listOf(
        "../dictionaries/quality_ledger.tsv",
        "dictionaries/quality_ledger.tsv"
    ).map { File(it) }.firstOrNull { it.exists() }
    
    @Test
    fun `D-597 every catalog entry's quality equals its ledger column sum`() {
        val ledger = findLedger()
        assumeTrue(ledger != null, "repo tree without dictionaries/ - ledger pin not runnable")
        
        val languages = mutableListOf<String>()
        val weightById = mutableMapOf<String, Int>()
        val applied = mutableMapOf<String, MutableSet<String>>() // language code -> class ids
        ledger!!.readLines().forEach { raw ->
            if (raw.isBlank() || raw.startsWith("#")) return@forEach
            val fields = raw.split("\t")
            if (languages.isEmpty()) {
                // Header row: "id weight core title source doc" + the language columns.
                check(fields[0] == "id") { "unexpected first row: $raw" }
                languages.addAll(fields.drop(6))
                return@forEach
            }
            val id = fields[0]
            weightById[id] = fields[1].toInt()
            fields.drop(6).forEachIndexed { index, cell ->
                if (cell == "x") {
                    applied.getOrPut(languages[index]) { mutableSetOf() }.add(id)
                }
            }
        }
        
        // Every packed language must have its own ledger column - a catalog entry without one is
        // an unbookable pack, which the ledger's own --check also refuses.
        LanguagePackCatalog.ENTRIES.forEach { entry ->
            assertTrue(
                entry.language.code in languages,
                "${entry.language} (${entry.language.code}) has no ledger column"
            )
        }
        
        LanguagePackCatalog.ENTRIES.forEach { entry ->
            val booked = applied[entry.language.code].orEmpty()
            val expected = booked.sumOf { weightById.getValue(it) }
            assertEquals(
                expected,
                entry.quality,
                "${entry.language}: catalog quality ${entry.quality} != ledger sum $expected " +
                    "(booked: $booked) - book the ledger first, then bump catalog version AND quality"
            )
            assertTrue(entry.quality > 0, "${entry.language} has a non-positive quality")
        }
    }
    
    @Test
    fun `D-709 the maintenance stages follow from the counted rounds`() {
        val ledger = findLedger()
        assumeTrue(ledger != null, "repo tree without dictionaries/ - ledger pin not runnable")
        
        val rows = ledger!!.readLines().filter { it.isNotBlank() && !it.startsWith("#") }.map { it.split("\t") }
        val languages = rows.first().drop(6)
        val rounds = File(ledger.parentFile, "maintenance.tsv").readLines()
            .filter { it.isNotBlank() && !it.startsWith("#") }.drop(1).groupingBy { it.substringBefore('\t') }.eachCount()
        assertTrue(languages.containsAll(rounds.keys), "maintenance.tsv names an unknown language: ${rounds.keys - languages.toSet()}")
        for ((id, needed) in mapOf("Q07" to 1, "Q26" to 5, "Q27" to 15, "Q28" to 40)) {
            val cells = languages.zip(rows.single { it.first() == id }.drop(6)).toMap()
            assertEquals(languages.filter { (rounds[it] ?: 0) >= needed }.toSet(), cells.filterValues { it == "x" }.keys, id)
        }
    }
    
    @Test
    fun `D-598 the bundled English quality constant equals the ledger en column sum`() {
        val ledger = findLedger()
        assumeTrue(ledger != null, "repo tree without dictionaries/ - ledger pin not runnable")
        
        var enIndex = -1
        val applied = mutableSetOf<String>()
        val weightById = mutableMapOf<String, Int>()
        ledger!!.readLines().forEach { raw ->
            if (raw.isBlank() || raw.startsWith("#")) return@forEach
            val fields = raw.split("\t")
            if (fields[0] == "id") {
                enIndex = fields.drop(6).indexOf("en")
                check(enIndex >= 0) { "ledger has no en column" }
                return@forEach
            }
            if (enIndex < 0) return@forEach
            weightById[fields[0]] = fields[1].toInt()
            if (fields.drop(6)[enIndex] == "x") {
                applied.add(fields[0])
            }
        }
        val expected = applied.sumOf { weightById.getValue(it) }
        assertEquals(
            expected,
            LanguagePackCatalog.BUNDLED_ENGLISH_QUALITY,
            "bundled English quality ${LanguagePackCatalog.BUNDLED_ENGLISH_QUALITY} != ledger en sum $expected " +
                "(booked: $applied) - book the ledger first, then bump BUNDLED_ENGLISH_QUALITY in the same commit"
        )
    }
    
    /**
     * D-600: pins every [LanguagePackCatalog.Entry.coreMissing] to exactly the ledger's
     * German-reference core derivation - the set of `core` classes (the ledger's typing-behaviour
     * column, plan `doc/plan/pack-quality-tier.md`) that `de` has booked "x" and the entry's own
     * language has neither "x" nor "n". This is the dynamic base-notice calibration: a German data
     * round booking a new core class widens every not-yet-caught-up pack's set (the test breaks,
     * the round nicks the widened sets off), a language's own catch-up round narrows its set back
     * to empty. German's own entry is derived the same way - it comes out empty by construction,
     * because the reference set only contains classes German itself booked; the explicit
     * `coreMissing = emptySet()` on the German entry must match that.
     *
     * English is pinned through its constant ([LanguagePackCatalog.BUNDLED_ENGLISH_CORE_MISSING])
     * like the score above.
     */
    @Test
    fun `D-600 every entry's coreMissing equals the ledger's German-reference core derivation`() {
        val ledger = findLedger()
        assumeTrue(ledger != null, "repo tree without dictionaries/ - ledger pin not runnable")
        
        val languages = mutableListOf<String>()
        val coreById = mutableMapOf<String, Boolean>()
        val applied = mutableMapOf<String, MutableMap<String, String>>() // language -> id -> cell
        ledger!!.readLines().forEach { raw ->
            if (raw.isBlank() || raw.startsWith("#")) return@forEach
            val fields = raw.split("\t")
            if (fields[0] == "id") {
                languages.addAll(fields.drop(6))
                return@forEach
            }
            coreById[fields[0]] = fields[2] == "y"
            fields.drop(6).forEachIndexed { index, cell ->
                applied.getOrPut(languages[index]) { mutableMapOf() }[fields[0]] = cell
            }
        }
        
        fun expectedMissing(code: String): Set<String> =
            coreById.filter { (id, isCore) ->
                isCore &&
                    applied.getValue("de")[id] == "x" &&
                    applied.getValue(code)[id] !in setOf("x", "n")
            }.keys
        
        LanguagePackCatalog.ENTRIES.forEach { entry ->
            val code = entry.language.code
            assertTrue(code in languages, "$code has no ledger column")
            assertEquals(
                expectedMissing(code),
                entry.coreMissing,
                "$code: catalog coreMissing ${entry.coreMissing} != ledger derivation " +
                    "${expectedMissing(code)} - rederive with `dictionaries/quality_score.py` and " +
                    "set the entry's coreMissing explicitly (the DEFAULT only covers a pack missing " +
                    "the whole reference)"
            )
        }
        assertEquals(
            expectedMissing("en"),
            LanguagePackCatalog.BUNDLED_ENGLISH_CORE_MISSING,
            "bundled English coreMissing ${LanguagePackCatalog.BUNDLED_ENGLISH_CORE_MISSING} != " +
                "ledger en derivation ${expectedMissing("en")} - bump the constant in the same commit"
        )
    }
}
