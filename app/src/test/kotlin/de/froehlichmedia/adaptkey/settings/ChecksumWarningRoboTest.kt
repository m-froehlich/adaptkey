// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.app.Activity
import android.app.Dialog
import android.content.DialogInterface
import android.content.Intent
import android.net.Uri
import android.os.Looper
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.language.InstalledLanguagesStore
import de.froehlichmedia.adaptkey.language.Language
import de.froehlichmedia.adaptkey.prediction.onnx.Tier3ModelStorage
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** D-680: a picked file with an unexpected checksum is imported only after the user has agreed. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ChecksumWarningRoboTest {
    
    private val model = "GGUF of another quantisation".toByteArray()
    
    private val pack = ByteArrayOutputStream().also { bytes ->
        ZipOutputStream(bytes).use { zip ->
            for ((name, text) in listOf("version.txt" to "1000\nro\n", "dict.tsv" to "casă\t100\tNOUN\n")) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(text.toByteArray())
                zip.closeEntry()
            }
        }
    }.toByteArray()
    
    @Test
    fun aDeclinedPackIsNotInstalled() {
        val activity = pickPack()
        waitForDialog().cancel()
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(Language.ROMANIAN in InstalledLanguagesStore.load(activity))
        assertFalse(activity.cacheDir.resolve("pack-import.zip").exists())
        assertTrue(romanianImportButton(activity).isEnabled)
    }
    
    @Test
    fun aConfirmedPackIsInstalled() {
        val activity = pickPack()
        confirm(waitForDialog())
        waitUntil { romanianImportButton(activity).isEnabled }
        assertTrue(Language.ROMANIAN in InstalledLanguagesStore.load(activity))
        assertEquals(1000, InstalledLanguagesStore.installedVersion(activity, Language.ROMANIAN))
    }
    
    @Test
    fun aDeclinedModelLeavesNothingBehind() {
        val activity = pickModel()
        waitForDialog().cancel()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(emptyList<String>(), Tier3ModelStorage.modelDir(activity).list().orEmpty().toList())
        assertTrue(activity.findViewById<Button>(R.id.tier3_import).isEnabled)
    }
    
    @Test
    fun aConfirmedModelIsInstalled() {
        val activity = pickModel()
        confirm(waitForDialog())
        waitUntil { activity.findViewById<Button>(R.id.tier3_import).isEnabled }
        assertArrayEquals(model, Tier3ModelStorage.modelDir(activity).resolve("model.gguf").readBytes())
    }
    
    @Test
    fun anUnansweredQuestionLeavesNoModelBehind() {
        val controller = Robolectric.buildActivity(Tier3ModelActivity::class.java).setup()
        pick(controller.get(), controller.get().findViewById(R.id.tier3_import), model)
        waitForDialog()
        controller.pause().stop().destroy()
        shadowOf(Looper.getMainLooper()).idle()
        assertEquals(emptyList<String>(), Tier3ModelStorage.modelDir(controller.get()).list().orEmpty().toList())
    }
    
    private fun pickPack(): LanguagePacksActivity {
        val activity = Robolectric.buildActivity(LanguagePacksActivity::class.java).setup().get()
        pick(activity, romanianImportButton(activity), pack)
        return activity
    }
    
    private fun pickModel(): Tier3ModelActivity {
        val activity = Robolectric.buildActivity(Tier3ModelActivity::class.java).setup().get()
        pick(activity, activity.findViewById(R.id.tier3_import), model)
        return activity
    }
    
    private fun pick(activity: AppCompatActivity, button: Button, contents: ByteArray) {
        val uri = Uri.parse("content://downloads/document/1")
        shadowOf(activity.contentResolver).registerInputStreamSupplier(uri) { ByteArrayInputStream(contents) }
        button.performClick()
        val request = checkNotNull(shadowOf(activity).nextStartedActivityForResult)
        activity.activityResultRegistry.dispatchResult(request.requestCode, Activity.RESULT_OK, Intent().setData(uri))
    }
    
    private fun romanianImportButton(activity: Activity): Button {
        val container = activity.findViewById<LinearLayout>(R.id.language_packs_container)
        val row = (0 until container.childCount).map { container.getChildAt(it) as LinearLayout }
            .first { (it.getChildAt(0) as TextView).text.contains(Language.ROMANIAN.endonym) }
        return row.getChildAt(row.childCount - 1) as Button
    }
    
    private fun waitForDialog(): Dialog {
        waitUntil { ShadowDialog.getLatestDialog()?.isShowing == true }
        return ShadowDialog.getLatestDialog()
    }
    
    private fun confirm(dialog: Dialog) {
        val button = when (dialog) {
            is androidx.appcompat.app.AlertDialog -> dialog.getButton(DialogInterface.BUTTON_POSITIVE)
            else -> (dialog as android.app.AlertDialog).getButton(DialogInterface.BUTTON_POSITIVE)
        }
        button.performClick()
        shadowOf(Looper.getMainLooper()).idle()
    }
    
    /** The import runs on a thread of its own. */
    private fun waitUntil(condition: () -> Boolean) {
        val end = System.nanoTime() + 20_000_000_000
        while (!condition()) {
            check(System.nanoTime() < end) { "timeout" }
            Thread.sleep(10)
            shadowOf(Looper.getMainLooper()).idle()
        }
    }
}
