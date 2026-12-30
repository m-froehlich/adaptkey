// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.language.Language
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Robolectric pins on the D-663 import state restoration: the language a pack row's Import button was
 * tapped for must survive the activity recreation that a process death (or the system tearing the
 * activity down, e.g. "Don't keep activities") inflicts while the SAF picker sits in the foreground.
 * The old code lost `pendingImportEntry`, so the recreated instance's picker callback silently dropped
 * the freshly-picked archive - the reported "picker closes without anything happening" (GitHub issue
 * #40, reproducible on a low-RAM device whose cached-process killer eats AdaptKey while the picker is
 * up). The recreation here is Robolectric's own saveInstanceState -> buildActivity(Class, Intent,
 * Bundle) round trip; the framework's result redelivery is simulated through the registry's public
 * dispatchResult with the request code captured from the original launch - the same routing the real
 * onActivityResult path takes.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ImportStateRestorationRoboTest {

    /** The pending import language code rides the saved instance state. */
    @Test
    fun pendingImportLanguageSurvivesSaveInstanceState() {
        val controller = Robolectric.buildActivity(LanguagePacksActivity::class.java).setup()
        romanianMenu(controller.get()).choose(controller.get().getString(R.string.d679_import_file))

        val outState = Bundle()
        controller.saveInstanceState(outState)
        val savedStrings = outState.keySet().mapNotNull { outState.getString(it) }
        assertTrue(Language.ROMANIAN.code in savedStrings)
    }

    /**
     * The full reported flow: tap Import, die while the picker is foreground, recreate from the saved
     * state, the user picks the archive - and the import actually starts on the recreated instance
     * (its busy state disables every button, exactly what the old code never reached).
     */
    @Test
    fun recreatedActivityStartsTheImportWhenThePickerResultArrives() {
        val first = Robolectric.buildActivity(LanguagePacksActivity::class.java).setup()
        romanianMenu(first.get()).choose(first.get().getString(R.string.d679_import_file))
        val started = checkNotNull(shadowOf(first.get()).peekNextStartedActivityForResult())
        val requestCode = started.requestCode
        val outState = Bundle()
        first.saveInstanceState(outState)
        first.destroy()

        val second = Robolectric.buildActivity(LanguagePacksActivity::class.java, Intent())
            .setup(outState)
        second.get().activityResultRegistry.dispatchResult(
            requestCode,
            Activity.RESULT_OK,
            Intent().apply { data = Uri.parse("content://downloads/document/1") },
        )
        // The restored entry let the callback start the import: the recreated instance is busy
        // (every button disabled - the first observable step of the import the old code never reached).
        assertFalse(romanianMenu(second.get()).isEnabled)
    }

    /**
     * The guard itself stays pinned: a RESULT_OK picker result arriving at an instance recreated
     * WITHOUT saved state is still a documented no-op - with nothing to attribute the archive to, the
     * import must not start and the buttons must not get stuck disabled.
     */
    @Test
    fun recreatedWithoutSavedStateThePickerResultStaysANoOp() {
        val first = Robolectric.buildActivity(LanguagePacksActivity::class.java).setup()
        romanianMenu(first.get()).choose(first.get().getString(R.string.d679_import_file))
        val started = checkNotNull(shadowOf(first.get()).peekNextStartedActivityForResult())
        val requestCode = started.requestCode
        first.destroy()

        val second = Robolectric.buildActivity(LanguagePacksActivity::class.java, Intent(), null).setup()
        second.get().activityResultRegistry.dispatchResult(
            requestCode,
            Activity.RESULT_OK,
            Intent().apply { data = Uri.parse("content://downloads/document/1") },
        )
        assertTrue(romanianMenu(second.get()).isEnabled)
    }

    /** The Romanian pack row's menu, located by the heading's endonym so the pinned language code is exact. */
    private fun romanianMenu(activity: LanguagePacksActivity): Button = packRow(activity, Language.ROMANIAN).menuButton()!!
}
