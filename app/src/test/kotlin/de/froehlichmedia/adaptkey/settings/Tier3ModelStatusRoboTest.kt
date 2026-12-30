// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.app.AlertDialog
import android.content.DialogInterface
import android.content.res.Configuration
import android.os.Looper
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.widget.Button
import android.widget.TextView
import de.froehlichmedia.adaptkey.R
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
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import java.io.File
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
    
    @Test
    fun statisticsAreShownFromTheFirstCountOn() {
        val app = RuntimeEnvironment.getApplication()
        val controller = Robolectric.buildActivity(Tier3ModelActivity::class.java).setup()
        val view = controller.get().findViewById<TextView>(R.id.tier3_statistics)
        assertEquals(app.getString(R.string.d694_stats_none), view.text.toString())
        controller.pause()
        LlmStatistics.of(app).add(
            LlmStatistics.Count.CHIPS to 200L, LlmStatistics.Count.LLM_CHIPS to 25L,
            LlmStatistics.Count.LEARNED_ANSWERS to 1L, LlmStatistics.Count.LLM_ANSWERS to 3L, LlmStatistics.Count.MODEL_MS to 36_000L,
            LlmStatistics.Count.CORRECTIONS to 8L, LlmStatistics.Count.PREVENTED_CORRECTIONS to 2L
        )
        controller.resume()
        assertEquals(
            listOf(
                app.getString(R.string.d694_stats_chips) + ": 25 / 200 (12.5%)",
                app.getString(R.string.d694_stats_taps) + ": 0 / 0",
                app.getString(R.string.d694_stats_learned) + ": 1 / 4 (25%)",
                app.getString(R.string.d694_stats_prevented) + ": 2 / 8 (25%)",
                app.getString(R.string.d694_stats_battery) + ": 19 mAh"
            ),
            view.text.toString().lines()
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
