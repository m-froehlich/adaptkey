// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.content.Context
import android.net.Uri
import de.froehlichmedia.adaptkey.capitalisation.CasingRulesRegistry
import de.froehlichmedia.adaptkey.dictionary.LearnedWordEntry
import de.froehlichmedia.adaptkey.dictionary.PartOfSpeech
import de.froehlichmedia.adaptkey.language.Language
import java.text.Collator
import java.util.Locale

/**
 * D-693: sharing learned words that the stock dictionary lacks. The app has no internet permission: it copies the user's selection
 * and opens the project's form in the browser, where the user pastes it. The words never appear in the link.
 */
object WordDonation {
    
    /** From this many words on that are missing in the dictionary and not shared yet, the Learned Words editor asks for them. */
    const val MIN_WORDS = 100
    
    /** GitHub cuts an issue at 65,536 characters; the rest of the form needs some of them. */
    private const val MAX_CHARS = 60_000
    private const val MAX_WORD_LENGTH = 40
    private const val FORM_URL = "https://github.com/m-froehlich/adaptkey/issues/new"
    private const val PREFS = "word_donation"
    private const val KEY_DECLINED = "declined"
    private const val KEY_SHARED_PREFIX = "shared_"
    
    /**
     * One word of the selection.
     *
     * @property ticked whether it is selected at first
     */
    data class Candidate(val entry: LearnedWordEntry, val ticked: Boolean)
    
    /**
     * What can be offered for sharing. Anything that looks like an address or a login is left out altogether; what may be a name or
     * a number of the user's own is offered, but not ticked.
     *
     * @param missing the learned words that are not in stock, base forms only
     * @param shared the lower-cased words shared before; offered again, but not ticked
     * @param language the language of the words
     *
     * @return the candidates in alphabetical order, so that the order tells nothing about when they were learned
     */
    fun candidates(missing: List<LearnedWordEntry>, shared: Set<String>, language: Language): List<Candidate> {
        val collator = Collator.getInstance(Locale(language.code))
        return missing
            .filter { entry -> entry.word.length in 2..MAX_WORD_LENGTH && entry.word.all { it.isLetterOrDigit() || it in "-'’ʻʼ." } }
            .sortedWith(compareBy(collator) { it.word })
            .map { Candidate(it, !mayBePrivate(it, language) && it.word.lowercase() !in shared) }
    }
    
    private fun mayBePrivate(entry: LearnedWordEntry, language: Language): Boolean {
        val capitalNeedsNoReason = CasingRulesRegistry.rulesFor(language).capitalisesNouns && PartOfSpeech.NOUN in entry.partsOfSpeech
        return PartOfSpeech.PROPER_NOUN in entry.partsOfSpeech || entry.word.any { it.isDigit() } ||
            entry.word.first().isUpperCase() && !capitalNeedsNoReason
    }
    
    /**
     * @param candidates the result of [candidates]
     * @param shared the lower-cased words shared before
     *
     * @return whether there are enough new words to ask for them
     */
    fun isWorthAsking(candidates: List<Candidate>, shared: Set<String>): Boolean =
        candidates.count { it.entry.word.lowercase() !in shared } >= MIN_WORDS
    
    /**
     * @param entries the selected words
     *
     * @return the words that fit into the form; all of them unless there are thousands
     */
    fun fitting(entries: List<LearnedWordEntry>): List<LearnedWordEntry> {
        var length = 0
        return entries.takeWhile { entry ->
            length += line(entry).length + 1
            length <= MAX_CHARS
        }
    }
    
    /**
     * @param entries the selected words
     *
     * @return one line per word with its categories, without frequencies or dates
     */
    fun text(entries: List<LearnedWordEntry>): String = entries.joinToString("\n") { line(it) }
    
    private fun line(entry: LearnedWordEntry): String {
        val categories = entry.partsOfSpeech.sortedBy { it.ordinal }.joinToString(",")
        return if (categories.isEmpty()) entry.word else "${entry.word} $categories"
    }
    
    /**
     * @param language the language of the words
     * @param version the versions of app and dictionary, for the form's version field
     *
     * @return the address of the form with everything filled in but the words
     */
    fun formAddress(language: Language, version: String): Uri {
        val name = "${language.endonym} (${language.code})"
        return Uri.parse(FORM_URL).buildUpon()
            .appendQueryParameter("template", "word-donation.yml")
            .appendQueryParameter("title", "Words for $name")
            .appendQueryParameter("language", name)
            .appendQueryParameter("version", version)
            .build()
    }
    
    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    
    /** @return whether the user does not want to be asked any more */
    fun isDeclined(context: Context): Boolean = prefs(context).getBoolean(KEY_DECLINED, false)
    
    fun decline(context: Context) = prefs(context).edit().putBoolean(KEY_DECLINED, true).apply()
    
    /** @return the lower-cased words of [language] the user has copied for the form before; they never leave the device from here */
    fun shared(context: Context, language: Language): Set<String> =
        prefs(context).getStringSet(KEY_SHARED_PREFIX + language.code, null).orEmpty()
    
    fun addShared(context: Context, language: Language, entries: List<LearnedWordEntry>) {
        val all = shared(context, language) + entries.map { it.word.lowercase() }
        prefs(context).edit().putStringSet(KEY_SHARED_PREFIX + language.code, all).apply()
    }
}
