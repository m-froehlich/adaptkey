// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.content.Context
import android.os.Looper
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ListView
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.dictionary.DictionaryLoader
import de.froehlichmedia.adaptkey.dictionary.PartOfSpeech
import de.froehlichmedia.adaptkey.dictionary.SqliteDictionaryStore
import de.froehlichmedia.adaptkey.dictionary.WordEntry
import de.froehlichmedia.adaptkey.language.Language
import org.junit.Assert.assertEquals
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

/** D-691: the Learned Words editor shows for every word whether and how it is in the stock dictionary. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LearnedWordsActivityRoboTest {
    
    private val context: Context = RuntimeEnvironment.getApplication()
    
    @Before
    fun seed() {
        val store = SqliteDictionaryStore(context, DictionaryLoader.databaseName(Language.ENGLISH))
        store.putWord(WordEntry("same", 5L, setOf(PartOfSpeech.VERB)))
        store.putWord(WordEntry("differs", 5L, setOf(PartOfSpeech.VERB)))
        store.putWord(WordEntry("Case", 5L, setOf(PartOfSpeech.NOUN)))
        listOf("same" to PartOfSpeech.VERB, "differs" to PartOfSpeech.NOUN, "case" to PartOfSpeech.NOUN, "alone" to PartOfSpeech.NOUN)
            .forEach { (word, pos) ->
                store.learn(word, null)
                store.setLearnedCategories(word, setOf(pos))
            }
        store.close()
    }
    
    private fun open(): LearnedWordsActivity = Robolectric.buildActivity(LearnedWordsActivity::class.java).setup().get()
    
    private fun rows(activity: LearnedWordsActivity): List<CharSequence> {
        val adapter = activity.findViewById<ListView>(R.id.learned_words_list).adapter
        return (0 until adapter.count).map { adapter.getItem(it) as CharSequence }
    }
    
    private fun views(view: View): List<View> =
        listOf(view) + ((view as? ViewGroup)?.let { group -> (0 until group.childCount).flatMap { views(group.getChildAt(it)) } } ?: emptyList())
    
    private fun dialogViews(activity: LearnedWordsActivity, word: String): List<View> {
        val list = activity.findViewById<ListView>(R.id.learned_words_list)
        val position = rows(activity).indexOfFirst { it.toString().substringBefore("  ") == word }
        list.performItemClick(null, position, 0L)
        shadowOf(Looper.getMainLooper()).idle()
        return views((ShadowDialog.getLatestDialog() as AlertDialog).window!!.decorView)
    }
    
    private fun markColor(row: CharSequence): Int? =
        (row as? Spanned)?.getSpans(0, row.length, ForegroundColorSpan::class.java)?.singleOrNull()?.foregroundColor
    
    @Test
    fun `the list marks every word in stock, also with other categories or capitals`() {
        val activity = open()
        val rows = rows(activity)
        
        assertEquals(listOf("alone", "case  → Case", "differs  !", "same  ="), rows.map { it.toString() })
        assertNull(markColor(rows[0]))
        assertEquals(activity.getColor(R.color.learned_word_stock_differs), markColor(rows[1]))
        assertEquals(activity.getColor(R.color.learned_word_stock_differs), markColor(rows[2]))
        assertEquals(activity.getColor(R.color.learned_word_stock_same), markColor(rows[3]))
    }
    
    @Test
    fun `in stock first sorts what can be forgotten to the top`() {
        val activity = open()
        
        activity.findViewById<Spinner>(R.id.learned_words_sort_spinner).setSelection(2)
        shadowOf(Looper.getMainLooper()).idle()
        
        assertEquals(listOf("same  =", "differs  !", "case  → Case", "alone"), rows(activity).map { it.toString() })
    }
    
    @Test
    fun `the dialog marks the categories that differ and follows a changed tick`() {
        val activity = open()
        val boxes = dialogViews(activity, "differs").filterIsInstance<CheckBox>()
        val noun = activity.getString(R.string.learned_words_category_noun)
        val verb = activity.getString(R.string.learned_words_category_verb)
        val marked = activity.getColor(R.color.learned_word_stock_differs)
        
        assertEquals(listOf("$noun ≠", "$verb ≠"), boxes.filter { it.currentTextColor == marked }.map { it.text.toString() })
        
        boxes.first { it.text.startsWith(noun) }.isChecked = false
        boxes.first { it.text.startsWith(verb) }.isChecked = true
        
        assertTrue(boxes.none { it.currentTextColor == marked || it.text.endsWith("≠") })
    }
    
    @Test
    fun `the dialog explains each case in colour and stays silent for a word of one's own`() {
        val activity = open()
        val differs = activity.getColor(R.color.learned_word_stock_differs)
        val same = activity.getColor(R.color.learned_word_stock_same)
        val noun = activity.getString(R.string.learned_words_category_noun)
        val verb = activity.getString(R.string.learned_words_category_verb)
        
        fun colorOf(word: String, note: String): Int? =
            dialogViews(activity, word).filterIsInstance<TextView>().firstOrNull { it.text.toString() == note }?.currentTextColor
        
        assertEquals(same, colorOf("same", activity.getString(R.string.learned_words_stock_same_note)))
        assertEquals(differs, colorOf("differs", activity.getString(R.string.learned_words_stock_note, verb)))
        assertEquals(differs, colorOf("case", activity.getString(R.string.learned_words_stock_spelling_note, "Case", noun)))
        val colors = dialogViews(activity, "alone").filterIsInstance<TextView>().map { it.currentTextColor }
        assertTrue(colors.none { it == differs || it == same })
    }
    
    private fun box(views: List<View>, label: Int): CheckBox =
        views.filterIsInstance<CheckBox>().first { it.text.startsWith(context.getString(label)) }
    
    private fun field(views: List<View>): EditText = views.filterIsInstance<EditText>().single()
    
    private fun caseButton(views: List<View>): View =
        views.first { it.contentDescription == context.getString(R.string.learned_words_toggle_case_action) }
    
    @Test
    fun `the first letter follows the ticked categories until a spelling is chosen`() {
        val views = dialogViews(open(), "alone")
        val name = box(views, R.string.learned_words_category_proper_noun)
        
        assertEquals("alone", field(views).text.toString())
        name.isChecked = true
        assertEquals("Alone", field(views).text.toString())
        
        name.isChecked = false
        box(views, R.string.learned_words_category_verb).isChecked = true
        box(views, R.string.learned_words_category_noun).isChecked = false
        assertEquals("alone", field(views).text.toString())
        
        caseButton(views).performClick()
        assertEquals("Alone", field(views).text.toString())
        box(views, R.string.learned_words_category_adjective).isChecked = true
        assertEquals("the chosen spelling stays", "Alone", field(views).text.toString())
    }
    
    @Test
    fun `a spelling typed by the user is not adapted`() {
        val views = dialogViews(open(), "alone")
        
        field(views).setText("aLone")
        field(views).setText("alone")
        box(views, R.string.learned_words_category_proper_noun).isChecked = true
        
        assertEquals("alone", field(views).text.toString())
    }
    
    @Test
    fun `the adapted spelling is saved together with the categories`() {
        val views = dialogViews(open(), "alone")
        
        box(views, R.string.learned_words_category_proper_noun).isChecked = true
        (ShadowDialog.getLatestDialog() as AlertDialog).getButton(AlertDialog.BUTTON_POSITIVE).performClick()
        shadowOf(Looper.getMainLooper()).idle()
        
        val store = SqliteDictionaryStore(context, DictionaryLoader.databaseName(Language.ENGLISH))
        assertEquals("Alone", store.learnedCasingOf("alone"))
        assertEquals(setOf(PartOfSpeech.NOUN, PartOfSpeech.PROPER_NOUN), store.partsOfSpeech("alone"))
        store.close()
    }
}
