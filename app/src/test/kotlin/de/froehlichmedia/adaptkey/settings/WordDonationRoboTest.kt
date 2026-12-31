// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Looper
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.dictionary.DictionaryLoader
import de.froehlichmedia.adaptkey.dictionary.LearnedWordEntry
import de.froehlichmedia.adaptkey.dictionary.PartOfSpeech
import de.froehlichmedia.adaptkey.dictionary.SqliteDictionaryStore
import de.froehlichmedia.adaptkey.dictionary.WordEntry
import de.froehlichmedia.adaptkey.language.Language
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import java.io.File

/** D-693: when the Learned Words editor asks for words, what it offers, and that nothing but the user's selection leaves it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WordDonationRoboTest {
    
    private val context: Context = RuntimeEnvironment.getApplication()
    private val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    
    private fun entry(word: String, vararg pos: PartOfSpeech) = LearnedWordEntry(word, 7L, 123L, pos.toSet())
    
    private fun offered(language: Language, vararg entries: LearnedWordEntry, shared: Set<String> = emptySet()): Map<String, Boolean> =
        WordDonation.candidates(entries.toList(), shared, language).associate { it.entry.word to it.ticked }
    
    /** English with [own] words of the user's own and one that is in stock. */
    private fun seed(own: Int, wordForms: Boolean = true) {
        val store = SqliteDictionaryStore(context, DictionaryLoader.databaseName(Language.ENGLISH))
        store.putWord(WordEntry("stock", 5L, setOf(PartOfSpeech.NOUN)))
        if (wordForms) {
            store.importForms("#forms\t1\nB\t\nB\tSG\nP\t+:1\nL\tstock\t0\tN\t\n".reader(), 100)
        }
        store.learn("stock", null)
        repeat(own) { store.learn("own" + ('a' + it / 26) + ('a' + it % 26), null) }
        store.learn("Smith", null)
        store.close()
    }
    
    @Before
    fun setUp() {
        ShadowDialog.reset()
    }
    
    private fun open(): LearnedWordsActivity = Robolectric.buildActivity(LearnedWordsActivity::class.java).setup().get()
    
    private fun mark(activity: LearnedWordsActivity): View = activity.findViewById(R.id.learned_words_donation_button)
    
    private fun press(button: Int) {
        (ShadowDialog.getLatestDialog() as AlertDialog).getButton(button).performClick()
        shadowOf(Looper.getMainLooper()).idle()
    }
    
    @Test
    fun namesNumbersAndSharedWordsAreNotTickedAndAddressesNotOffered() {
        assertEquals(
            mapOf("alt" to false, "Balkonkraftwerk" to true, "Müller" to false, "Ohne" to false, "umbuchen" to true, "x1" to false),
            offered(
                Language.GERMAN,
                entry("umbuchen", PartOfSpeech.VERB), entry("Balkonkraftwerk", PartOfSpeech.NOUN), entry("Ohne"), entry("x1"), entry("alt"),
                entry("Müller", PartOfSpeech.PROPER_NOUN), entry("a@b.de"), entry("http://x"), entry("x"), entry("a".repeat(41)),
                shared = setOf("alt")
            )
        )
        assertEquals(mapOf("Kitchen" to false, "kitchen" to true), offered(Language.ENGLISH, entry("Kitchen", PartOfSpeech.NOUN), entry("kitchen", PartOfSpeech.NOUN)))
    }
    
    @Test
    fun theTextHasNeitherFrequenciesNorDatesAndFitsIntoTheForm() {
        assertEquals("umbuchen NOUN,VERB\npuh", WordDonation.text(listOf(entry("umbuchen", PartOfSpeech.VERB, PartOfSpeech.NOUN), entry("puh"))))
        val many = List(5_000) { entry("wort".repeat(5)) }
        assertTrue(WordDonation.text(WordDonation.fitting(many)).length in 59_900..60_000)
    }
    
    @Test
    fun theFormAddressCarriesNoWords() {
        val address = WordDonation.formAddress(Language.GERMAN, "AdaptKey 1.5.69, de 69")
        assertEquals("github.com", address.host)
        assertEquals("word-donation.yml", address.getQueryParameter("template"))
        assertEquals("Deutsch (de)", address.getQueryParameter("language"))
        assertEquals(setOf("template", "title", "language", "version"), address.queryParameterNames)
    }
    
    @Test
    fun theFormHasTheFieldsTheAddressFillsIn() {
        val form = listOf("../.github", ".github").map { File(it, "ISSUE_TEMPLATE/word-donation.yml") }.first { it.exists() }.readText()
        listOf("language", "words", "version").forEach { assertTrue(form.contains("id: $it\n")) }
    }
    
    @Test
    fun theMarkNeedsEnoughMissingWordsAndARevisedDictionary() {
        // One name is missing as well, but names are not what the app asks for.
        seed(24)
        assertEquals(View.GONE, mark(open()).visibility)
        seed(25)
        assertEquals(View.VISIBLE, mark(open()).visibility)
    }
    
    @Test
    fun anOldDictionaryIsNotAskedAbout() {
        seed(150, wordForms = false)
        assertEquals(View.GONE, mark(open()).visibility)
    }
    
    @Test
    fun onlyTheSelectionIsCopiedAndTheFormOpens() {
        seed(120)
        val activity = open()
        mark(activity).performClick()
        press(AlertDialog.BUTTON_POSITIVE)
        val dialog = ShadowDialog.getLatestDialog() as AlertDialog
        val position = (0 until dialog.listView.count).first { dialog.listView.getItemAtPosition(it) == "ownab" }
        dialog.listView.performItemClick(null, position, 0L)
        press(AlertDialog.BUTTON_POSITIVE)
        
        val lines = clipboard.primaryClip!!.getItemAt(0).text.toString().lines()
        assertEquals(119, lines.size)
        assertFalse(lines.any { it.startsWith("Smith") || it.startsWith("stock") || it.startsWith("ownab") })
        val intent = shadowOf(activity).nextStartedActivity
        assertEquals(Intent.ACTION_VIEW, intent.action)
        assertFalse(intent.dataString!!.contains("own"))
        assertEquals("the words are remembered, so the mark is gone the next time", View.GONE, mark(open()).visibility)
    }
    
    @Test
    fun withoutASelectionNothingCanBeCopied() {
        seed(120)
        mark(open()).performClick()
        press(AlertDialog.BUTTON_POSITIVE)
        press(AlertDialog.BUTTON_NEUTRAL)
        val dialog = ShadowDialog.getLatestDialog() as AlertDialog
        assertTrue(dialog.isShowing)
        assertFalse(dialog.getButton(AlertDialog.BUTTON_POSITIVE).isEnabled)
        assertNull(clipboard.primaryClip)
    }
    
    @Test
    fun laterKeepsTheMarkAndNeverRemovesIt() {
        seed(120)
        val activity = open()
        mark(activity).performClick()
        val message = (ShadowDialog.getLatestDialog() as AlertDialog).findViewById<TextView>(android.R.id.message)
        assertTrue(message!!.text.contains("121"))
        press(AlertDialog.BUTTON_NEGATIVE)
        assertEquals(View.VISIBLE, mark(activity).visibility)
        mark(activity).performClick()
        press(AlertDialog.BUTTON_NEUTRAL)
        assertEquals(View.GONE, mark(activity).visibility)
        assertEquals(View.GONE, mark(open()).visibility)
    }
}
