// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.app.AlertDialog
import android.content.DialogInterface
import android.content.Intent
import android.content.res.Configuration
import android.os.Looper
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.View
import android.widget.Button
import android.widget.TextView
import androidx.preference.PreferenceCategory
import androidx.preference.PreferenceFragmentCompat
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.language.ActiveLanguageStore
import de.froehlichmedia.adaptkey.language.Language
import de.froehlichmedia.adaptkey.prediction.LlmStatistics
import de.froehlichmedia.adaptkey.prediction.Tier3ModelFiles
import de.froehlichmedia.adaptkey.prediction.onnx.Tier3ModelStorage
import de.froehlichmedia.adaptkey.prediction.onnx.Tier3RuntimeState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale

/**
 * Robolectric pins on the tier-3 model screen's honest status line (D-641 finding 3): the file state
 * alone is no longer the whole truth - a model whose runtime provider build FAILED reads as failed
 * (with the short error under the status line), an unverified file keeps the plain installed wording,
 * a BUILT provider keeps it too, and no file reads
 * absent. The exact gap finding 2 proved on the device - "Bereit" over a silently dead provider -
 * can never render again.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Tier3ModelStatusRoboTest {

    private fun statusOf(): String {
        val activity = Robolectric.buildActivity(Tier3ModelActivity::class.java).setup().get()
        return activity.findViewById<TextView>(R.id.tier3_status).text.toString()
    }

    private fun installFakeModel() {
        val dir = Tier3ModelStorage.modelDir(RuntimeEnvironment.getApplication())
        dir.mkdirs()
        File(dir, Tier3ModelFiles.MODEL_FILE).writeText("placeholder")
    }

    @Test
    fun saysThatProofreadingNeedsTheModelWhereTheLanguageCanBeProofread() {
        val app = RuntimeEnvironment.getApplication()
        fun hint(intent: Intent? = null) =
            Robolectric.buildActivity(Tier3ModelActivity::class.java, intent).setup().get().findViewById<View>(R.id.tier3_proofread).visibility
        ActiveLanguageStore.save(app, Language.GERMAN, explicit = true)
        assertEquals(View.VISIBLE, hint())
        assertEquals(View.GONE, hint(Tier3ModelActivity.intentFromSettings(app)))
        ActiveLanguageStore.save(app, Language.SERBIAN, explicit = true)
        assertEquals(View.GONE, hint())
    }

    @Test
    fun noModelReadsAbsent() {
        assertEquals(
            RuntimeEnvironment.getApplication().getString(R.string.c06_model_absent),
            statusOf()
        )
    }

    @Test
    fun unverifiedFileKeepsTheInstalledWording() {
        installFakeModel()
        assertEquals(
            RuntimeEnvironment.getApplication().getString(R.string.c06_model_present),
            statusOf()
        )
    }

    @Test
    fun failedBuildReadsFailedWithTheShortError() {
        installFakeModel()
        Tier3RuntimeState.recordBuild(
            RuntimeEnvironment.getApplication(),
            "NoClassDefFoundError: de.froehlichmedia.adaptkey.prediction.onnx.BpeTokenizer"
        )
        val app = RuntimeEnvironment.getApplication()
        assertEquals(
            app.getString(R.string.c06_model_runtime_failed) +
                "\nNoClassDefFoundError: de.froehlichmedia.adaptkey.prediction.onnx.BpeTokenizer",
            statusOf()
        )
    }

    @Test
    fun builtProviderKeepsTheInstalledWording() {
        installFakeModel()
        Tier3RuntimeState.recordBuild(RuntimeEnvironment.getApplication(), null)
        assertEquals(
            RuntimeEnvironment.getApplication().getString(R.string.c06_model_present),
            statusOf()
        )
    }
    
    /** D-701. */
    @Test
    fun removingTheModelIsConfirmedFirst() {
        installFakeModel()
        val app = RuntimeEnvironment.getApplication()
        val activity = Robolectric.buildActivity(Tier3ModelActivity::class.java).setup().get()
        val menu = activity.findViewById<Button>(R.id.tier3_menu)
        menu.choose(app.getString(R.string.d280_remove))
        assertTrue(Tier3ModelStorage.isModelInstalled(app))
        (ShadowDialog.getLatestDialog() as AlertDialog).getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(Tier3ModelStorage.isModelInstalled(app))
        assertFalse(app.getString(R.string.d280_remove) in menu.menuTitles())
    }
    
    /** D-714: the offered model is named without a file, an installed one by its own header. */
    @Test
    fun theModelIsNamedExactly() {
        val app = RuntimeEnvironment.getApplication()
        fun text(activity: Tier3ModelActivity, id: Int) = activity.findViewById<TextView>(id).text.toString()
        val offered = Robolectric.buildActivity(Tier3ModelActivity::class.java).setup().get()
        assertEquals("Qwen3 0.6B Base Q4_K_M · 378 MB", text(offered, R.id.tier3_model))
        assertEquals(app.getString(R.string.d714_model_memory, "0.5"), text(offered, R.id.tier3_memory))
        
        installFakeModel()
        val name = "Other Model"
        val header = ByteBuffer.allocate(100).order(ByteOrder.LITTLE_ENDIAN).put("GGUF".toByteArray()).putInt(3).putLong(0).putLong(1)
            .putLong(12).put("general.name".toByteArray()).putInt(8).putLong(name.length.toLong()).put(name.toByteArray())
        RandomAccessFile(Tier3ModelStorage.modelFile(app), "rw").use {
            it.write(header.array())
            it.setLength(200L * 1024 * 1024)
        }
        val activity = Robolectric.buildActivity(Tier3ModelActivity::class.java).setup().get()
        val end = System.nanoTime() + 10_000_000_000
        while (text(activity, R.id.tier3_model) == "200 MB" && System.nanoTime() < end) {
            Thread.sleep(5)
            shadowOf(Looper.getMainLooper()).idle()
        }
        assertEquals("Other Model · 200 MB", text(activity, R.id.tier3_model))
        assertEquals(app.getString(R.string.d714_model_memory, "0.3"), text(activity, R.id.tier3_memory))
    }
    
    /** D-714: the settings page and the screen for the model never show the introduction one after the other. */
    @Test
    fun theIntroductionIsLeftOutBehindTheSettingsPage() {
        val app = RuntimeEnvironment.getApplication()
        fun intro(controller: ActivityController<Tier3ModelActivity>) = controller.setup().get().findViewById<View>(R.id.tier3_intro).visibility
        assertEquals(View.VISIBLE, intro(Robolectric.buildActivity(Tier3ModelActivity::class.java)))
        assertEquals(View.GONE, intro(Robolectric.buildActivity(Tier3ModelActivity::class.java, Tier3ModelActivity.intentFromSettings(app))))
    }
    
    /** D-714: in the settings, where the statistics stand since then. */
    @Test
    fun statisticsAreShownFromTheFirstCountOn() {
        val app = RuntimeEnvironment.getApplication()
        val controller = Robolectric.buildActivity(SettingsActivity::class.java, SettingsActivity.intentFor(app, SettingsScreens.LLM)).setup()
        val manager = controller.get().supportFragmentManager
        manager.executePendingTransactions()
        val fragment = manager.findFragmentById(R.id.settings_container) as PreferenceFragmentCompat
        val group = fragment.findPreference<PreferenceCategory>("cat_llm_statistics_group")!!
        fun rows() = (0 until group.preferenceCount).map { group.getPreference(it).run { title?.toString() to summary.toString() } }
        assertEquals(listOf(null to app.getString(R.string.d694_stats_none)), rows())
        controller.pause()
        LlmStatistics.of(app).add(
            LlmStatistics.Count.CHIPS to 200L, LlmStatistics.Count.LLM_CHIPS to 25L,
            LlmStatistics.Count.LEARNED_ANSWERS to 1L, LlmStatistics.Count.LLM_ANSWERS to 3L, LlmStatistics.Count.MODEL_MS to 36_000L,
            LlmStatistics.Count.CORRECTIONS to 8L, LlmStatistics.Count.PREVENTED_CORRECTIONS to 2L
        )
        controller.resume()
        assertEquals(
            listOf(
                app.getString(R.string.d694_stats_chips) to "25 / 200 (12.5%)",
                app.getString(R.string.d694_stats_taps) to "0 / 0",
                app.getString(R.string.d694_stats_learned) to "1 / 4 (25%)",
                app.getString(R.string.d694_stats_prevented) to "2 / 8 (25%)",
                app.getString(R.string.d694_stats_battery) to "19 mAh"
            ),
            rows()
        )
    }
    
    @Test
    fun theWordAmberIsAmberInEveryLanguage() {
        val app = RuntimeEnvironment.getApplication()
        val tags = File("src/main/res").listFiles()!!.filter { File(it, "strings.xml").exists() }.map { it.name.removePrefix("values").removePrefix("-").ifEmpty { "en" } }
        assertEquals(33, tags.size)
        for (tag in tags) {
            val context = app.createConfigurationContext(Configuration(app.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) })
            val text = Tier3ModelActivity.details(context) as Spanned
            val span = text.getSpans(0, text.length, ForegroundColorSpan::class.java).single()
            assertEquals(tag, context.getColor(R.color.suggestion_tier3_text), span.foregroundColor)
            assertTrue(tag, text.getSpanEnd(span) - text.getSpanStart(span) in 5..25)
        }
    }
    
    @Test
    fun aPhoneThatIsTooSlowIsNamed() {
        val app = RuntimeEnvironment.getApplication()
        installFakeModel()
        Tier3RuntimeState.recordBuild(app, null)
        Tier3RuntimeState.recordTooSlow(app, true)
        assertEquals(app.getString(R.string.d694_llm_too_slow), statusOf())
        Tier3RuntimeState.recordTooSlow(app, false)
        assertEquals(app.getString(R.string.c06_model_present), statusOf())
    }
}
