// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.content.Intent
import android.provider.DocumentsContract
import android.widget.Button
import android.widget.LinearLayout
import de.froehlichmedia.adaptkey.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Robolectric pins on the two `ACTION_OPEN_DOCUMENT` import-picker intents (D-640): both launch with the
 * exact same shape - `CATEGORY_OPENABLE`, the catch-all openable MIME type, the write grant
 * [DownloadFileSupport]'s post-import cleanup needs - and carry **no extras at all**: no
 * `EXTRA_INITIAL_URI` navigation hint (removed in D-640 - it landed the picker in Downloads, whose
 * hint-driven entry ignored the folder's own remembered date sort and showed the list alphabetically,
 * burying the just-downloaded file; without it the picker starts on its own Recent root, newest first)
 * and no sort hint (none exists in the public SDK, verified to API 35). A `putExtra` sneaking back onto
 * either intent breaks these pins on purpose.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ImportPickerIntentRoboTest {

    /** The language-packs screen's Import button launches the bare picker intent - no extras. */
    @Test
    fun languagePackImportIntentIsBareOpenDocument() {
        val activity = Robolectric.buildActivity(LanguagePacksActivity::class.java).setup().get()
        firstImportButton(activity).performClick()

        val intent = shadowOf(activity).nextStartedActivity
        assertEquals(Intent.ACTION_OPEN_DOCUMENT, intent.action)
        assertEquals(setOf(Intent.CATEGORY_OPENABLE), intent.categories)
        assertEquals("*/*", intent.type)
        assertTrue(intent.flags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION != 0)
        // The D-640 pin itself: nothing rides along - neither a Downloads navigation hint nor a sort hint.
        assertNull(intent.extras)
        assertFalse(intent.hasExtra(DocumentsContract.EXTRA_INITIAL_URI))
    }

    /** The tier-3 model screen's Import button launches the same bare picker intent - no extras. */
    @Test
    fun tier3ModelImportIntentIsBareOpenDocument() {
        val activity = Robolectric.buildActivity(Tier3ModelActivity::class.java).setup().get()
        activity.findViewById<Button>(R.id.tier3_import).performClick()

        val intent = shadowOf(activity).nextStartedActivity
        assertEquals(Intent.ACTION_OPEN_DOCUMENT, intent.action)
        assertEquals(setOf(Intent.CATEGORY_OPENABLE), intent.categories)
        assertEquals("*/*", intent.type)
        assertTrue(intent.flags and Intent.FLAG_GRANT_WRITE_URI_PERMISSION != 0)
        assertNull(intent.extras)
        assertFalse(intent.hasExtra(DocumentsContract.EXTRA_INITIAL_URI))
    }

    /**
     * The first pack row's Import button ([LanguagePacksActivity.buildRow] always adds it as the row's
     * last child; the built-in English row has none and is skipped by the text match).
     */
    private fun firstImportButton(activity: LanguagePacksActivity): Button {
        val container = activity.findViewById<LinearLayout>(R.id.language_packs_container)
        val importText = activity.getString(R.string.d280_import)
        for (i in 0 until container.childCount) {
            val row = container.getChildAt(i) as LinearLayout
            val last = row.getChildAt(row.childCount - 1)
            if (last is Button && last.text.toString() == importText && last.isEnabled) {
                return last
            }
        }
        fail("no pack row with an enabled Import button found")
        throw IllegalStateException("unreachable")
    }
}
