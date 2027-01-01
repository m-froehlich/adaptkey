// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ListView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.snippet.SnippetStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

/** D-677: the editor of the text snippets. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SnippetsActivityRoboTest {
    
    private val context get() = RuntimeEnvironment.getApplication()
    
    private fun open(): SnippetsActivity = Robolectric.buildActivity(SnippetsActivity::class.java).setup().get()
    
    private fun dialog() = ShadowDialog.getLatestDialog() as AlertDialog
    
    private fun rows(activity: SnippetsActivity): List<String> {
        val adapter = activity.findViewById<ListView>(R.id.snippets_list).adapter
        return (0 until adapter.count).map { adapter.getItem(it) as String }
    }
    
    private fun fill(dialog: AlertDialog, shortcut: String, expansion: String) {
        dialog.findViewById<EditText>(R.id.snippet_shortcut)!!.setText(shortcut)
        dialog.findViewById<EditText>(R.id.snippet_expansion)!!.setText(expansion)
    }
    
    private fun press(dialog: AlertDialog, button: Int) {
        dialog.getButton(button).performClick()
        shadowOf(Looper.getMainLooper()).idle()
    }
    
    private fun tapRow(activity: SnippetsActivity, position: Int) {
        val list = activity.findViewById<ListView>(R.id.snippets_list)
        list.performItemClick(list, position, position.toLong())
    }
    
    @Test
    fun `a new snippet is saved and listed`() {
        val activity = open()
        assertEquals(View.VISIBLE, activity.findViewById<TextView>(R.id.snippets_empty).visibility)
        activity.findViewById<Button>(R.id.snippets_add).performClick()
        fill(dialog(), "adr", "Main Street 1\nSpringfield")
        press(dialog(), AlertDialog.BUTTON_POSITIVE)
        
        assertEquals("Main Street 1\nSpringfield", SnippetStore.find(context, "adr")?.expansion)
        assertEquals(listOf("adr  →  Main Street 1 ↵ Springfield"), rows(activity))
        assertEquals(View.GONE, activity.findViewById<TextView>(R.id.snippets_empty).visibility)
    }
    
    @Test
    fun `only a valid snippet can be saved`() {
        open().findViewById<Button>(R.id.snippets_add).performClick()
        val save = dialog().getButton(AlertDialog.BUTTON_POSITIVE)
        assertFalse(save.isEnabled)
        fill(dialog(), "2fa", "text")
        assertFalse(save.isEnabled)
        assertNotNull(dialog().findViewById<EditText>(R.id.snippet_shortcut)!!.error)
        fill(dialog(), "fa", "")
        assertFalse(save.isEnabled)
        fill(dialog(), "fa", "text")
        assertTrue(save.isEnabled)
        assertNull(dialog().findViewById<EditText>(R.id.snippet_shortcut)!!.error)
    }
    
    @Test
    fun `another snippet is replaced only after a question`() {
        SnippetStore.put(context, "adr", "home", 1L)
        val activity = open()
        activity.findViewById<Button>(R.id.snippets_add).performClick()
        val editor = dialog()
        fill(editor, "ADR", "office")
        press(editor, AlertDialog.BUTTON_POSITIVE)
        assertEquals("home", SnippetStore.find(context, "adr")?.expansion)
        
        press(dialog(), AlertDialog.BUTTON_POSITIVE)
        assertEquals("office", SnippetStore.find(context, "adr")?.expansion)
        assertEquals(1, SnippetStore.all(context).size)
        assertFalse(editor.isShowing)
    }
    
    @Test
    fun `a snippet can be renamed and deleted`() {
        SnippetStore.put(context, "adr", "home", 1L)
        val activity = open()
        tapRow(activity, 0)
        fill(dialog(), "addr", "home")
        press(dialog(), AlertDialog.BUTTON_POSITIVE)
        assertEquals(listOf("addr  →  home"), rows(activity))
        
        tapRow(activity, 0)
        press(dialog(), AlertDialog.BUTTON_NEUTRAL)
        assertEquals(1, SnippetStore.all(context).size)
        press(dialog(), AlertDialog.BUTTON_POSITIVE)
        assertTrue(SnippetStore.all(context).isEmpty())
    }
    
    @Test
    fun `the search looks into shortcut and text, and the list is sorted`() {
        SnippetStore.put(context, "sig", "Kind regards", 1L)
        SnippetStore.put(context, "adr", "Main Street 1", 1L)
        val activity = open()
        assertEquals(listOf("adr  →  Main Street 1", "sig  →  Kind regards"), rows(activity))
        val search = activity.findViewById<EditText>(R.id.snippets_search)
        search.setText("REGARDS")
        assertEquals(listOf("sig  →  Kind regards"), rows(activity))
        search.setText("nothing")
        assertEquals(activity.getString(R.string.d677_no_match), activity.findViewById<TextView>(R.id.snippets_empty).text.toString())
    }
}
