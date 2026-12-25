// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Looper
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.backup.BackupImporter
import de.froehlichmedia.adaptkey.backup.BackupJsonCodec
import de.froehlichmedia.adaptkey.credential.CredentialStore
import de.froehlichmedia.adaptkey.credential.LoginFieldKind
import de.froehlichmedia.adaptkey.dictionary.BlacklistCategory
import de.froehlichmedia.adaptkey.dictionary.BlacklistOrigin
import de.froehlichmedia.adaptkey.dictionary.DictionaryLoader
import de.froehlichmedia.adaptkey.dictionary.SqliteDictionaryStore
import de.froehlichmedia.adaptkey.language.InstalledLanguagesStore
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
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import java.io.ByteArrayOutputStream
import java.io.IOException

/** D-689: removing a language names what is lost with it and offers to save exactly that first. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LanguageRemovalRoboTest {
    
    private val context: Context = RuntimeEnvironment.getApplication()
    private val target = Uri.parse("content://documents/backup.json")
    
    private fun <T> german(block: (SqliteDictionaryStore) -> T): T {
        val store = SqliteDictionaryStore(context, DictionaryLoader.databaseName(Language.GERMAN))
        try {
            return block(store)
        } finally {
            store.close()
        }
    }
    
    @Before
    fun install() {
        InstalledLanguagesStore.add(context, Language.GERMAN)
    }
    
    private fun learn() = german {
        it.learn("Nachbar", "der", "ist")
        it.learn("Nachbars", null)
        it.blacklist("unwort", BlacklistCategory.USER, BlacklistOrigin.GESTURE_G04, 777L)
    }
    
    private fun open(): ActivityController<LanguagePacksActivity> = Robolectric.buildActivity(LanguagePacksActivity::class.java).setup()
    
    private fun awaitDialog(previous: AlertDialog? = null): AlertDialog {
        repeat(200) {
            shadowOf(Looper.getMainLooper()).idle()
            val dialog = ShadowDialog.getLatestDialog() as AlertDialog?
            if (dialog != null && dialog !== previous) {
                return dialog
            }
            Thread.sleep(25)
        }
        throw AssertionError("no dialog")
    }
    
    private fun askToRemove(activity: LanguagePacksActivity): AlertDialog {
        val container = activity.findViewById<LinearLayout>(R.id.language_packs_container)
        val row = (0 until container.childCount).map { container.getChildAt(it) as LinearLayout }
            .first { (it.getChildAt(0) as? TextView)?.text?.contains(Language.GERMAN.endonym) == true }
        (0 until row.childCount).map { row.getChildAt(it) }.filterIsInstance<Button>()
            .first { it.text.toString() == context.getString(R.string.d280_remove) }.performClick()
        return awaitDialog()
    }
    
    private fun message(dialog: AlertDialog): String? =
        dialog.findViewById<TextView>(android.R.id.message)?.text?.toString()?.takeIf { it.isNotEmpty() }
    
    private fun press(dialog: AlertDialog, button: Int) {
        dialog.getButton(button).performClick()
        shadowOf(Looper.getMainLooper()).idle()
    }
    
    private fun isInstalled() = Language.GERMAN in InstalledLanguagesStore.load(context)
    
    @Test
    fun theDialogCountsWhatIsLost() {
        learn()
        val dialog = askToRemove(open().get())
        assertEquals("Also deleted: Learned words (2), Blacklist (1)", message(dialog))
        assertEquals(context.getString(R.string.d689_back_up_first), dialog.getButton(AlertDialog.BUTTON_NEUTRAL).text.toString())
        press(dialog, AlertDialog.BUTTON_POSITIVE)
        assertFalse(isInstalled())
    }
    
    @Test
    fun blacklistEntriesAloneAreNamedToo() {
        german { it.blacklist("unwort", BlacklistCategory.USER, BlacklistOrigin.GESTURE_G04, 777L) }
        assertEquals("Also deleted: Blacklist (1)", message(askToRemove(open().get())))
    }
    
    @Test
    fun withoutPersonalDataTheDialogStaysShort() {
        val dialog = askToRemove(open().get())
        assertNull(message(dialog))
        assertTrue(dialog.getButton(AlertDialog.BUTTON_NEUTRAL).text.isNullOrEmpty())
    }
    
    @Test
    fun theBackupHoldsOneLanguageAndBringsItBackAfterARecreation() {
        learn()
        InstalledLanguagesStore.add(context, Language.FRENCH)
        SettingsStore.prefs(context).edit().putInt(SettingsStore.KEY_MAX_SUGGESTIONS, 6).apply()
        CredentialStore.learn(context, "user@example.com", LoginFieldKind.EMAIL)
        val written = ByteArrayOutputStream()
        shadowOf(context.contentResolver).registerOutputStream(target, written)
        
        val first = open()
        press(askToRemove(first.get()), AlertDialog.BUTTON_NEUTRAL)
        val started = checkNotNull(shadowOf(first.get()).peekNextStartedActivityForResult())
        assertTrue(started.intent.getStringExtra(Intent.EXTRA_TITLE)!!.startsWith("adaptkey-backup-de-"))
        val state = Bundle()
        first.saveInstanceState(state)
        first.destroy()
        ShadowDialog.reset()
        val second = Robolectric.buildActivity(LanguagePacksActivity::class.java, Intent()).setup(state)
        second.get().activityResultRegistry.dispatchResult(started.requestCode, Activity.RESULT_OK, Intent().setData(target))
        
        val again = awaitDialog()
        assertTrue(message(again)!!.startsWith(context.getString(R.string.d278_export_success)))
        assertTrue("saving must not remove anything", isInstalled())
        press(again, AlertDialog.BUTTON_POSITIVE)
        assertFalse(isInstalled())
        
        val bundle = checkNotNull(BackupJsonCodec.decode(written.toString("UTF-8")))
        assertEquals(setOf(Language.GERMAN), bundle.languages.keys)
        InstalledLanguagesStore.add(context, Language.GERMAN)
        german { assertTrue(it.learnedWords().isEmpty()) }
        SettingsStore.prefs(context).edit().putInt(SettingsStore.KEY_MAX_SUGGESTIONS, 5).apply()
        BackupImporter.import(context, bundle)
        
        german {
            assertEquals(setOf("Nachbar", "Nachbars"), it.learnedWords().map { word -> word.word }.toSet())
            assertEquals(1, it.learnedBigramEntries().size)
            assertEquals(1, it.learnedTrigramEntries().size)
            assertEquals(listOf("unwort"), it.userBlacklistEntries().map { entry -> entry.word })
        }
        assertEquals(5, SettingsStore.prefs(context).getInt(SettingsStore.KEY_MAX_SUGGESTIONS, -1))
        assertEquals(1L, CredentialStore.all(context).single().frequency)
    }
    
    @Test
    fun aCancelledOrFailedBackupRemovesNothing() {
        learn()
        shadowOf(context.contentResolver).registerOutputStreamSupplier(target) { throw IOException("full") }
        val activity = open().get()
        val dialog = askToRemove(activity)
        press(dialog, AlertDialog.BUTTON_NEUTRAL)
        val cancelled = checkNotNull(shadowOf(activity).nextStartedActivityForResult)
        activity.activityResultRegistry.dispatchResult(cancelled.requestCode, Activity.RESULT_CANCELED, null)
        assertTrue(isInstalled())
        
        val second = open().get()
        ShadowDialog.reset()
        press(askToRemove(second), AlertDialog.BUTTON_NEUTRAL)
        val failing = checkNotNull(shadowOf(second).nextStartedActivityForResult)
        ShadowDialog.reset()
        second.activityResultRegistry.dispatchResult(failing.requestCode, Activity.RESULT_OK, Intent().setData(target))
        assertTrue(message(awaitDialog())!!.startsWith(context.getString(R.string.d278_export_failed)))
        assertTrue(isInstalled())
        german { assertEquals(2, it.learnedWords().size) }
    }
}
