// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.content.Context
import android.content.res.Configuration
import de.froehlichmedia.adaptkey.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.Locale

/** The settings search index built from the [SettingsScreens] registry and the keyword resources. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SettingsSearchIndexRoboTest {

    private val context: Context get() = RuntimeEnvironment.getApplication()

    private fun localized(tag: String): Context =
        context.createConfigurationContext(Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) })

    private val index by lazy { SettingsSearchIndex.build(context) }

    private fun top(query: String, index: SettingsSearchIndex = this.index) = index.search(query).first().id

    @Test
    fun `every preference and every screen is indexed once, with a title`() {
        val keys = SettingsScreens.all.flatMap { screen ->
            SettingsScreens.entriesOf(context, screen).filterNot { it.isGroup }.map { it.key }
        }
        val ids = index.items.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertEquals((keys + SettingsScreens.all.map { it.id } + SettingsScreens.WIZARD_KEY).toSet(), ids.toSet())
        assertTrue(index.items.all { it.title.isNotBlank() })
        for (item in index.items.filter { it.preferenceKey != null }) {
            assertEquals(item.preferenceKey, item.id)
            assertEquals(item.screen, SettingsScreens.screenForKey(context, item.id))
        }
    }

    @Test
    fun `keyword lists name only indexed keys`() {
        val ids = index.items.map { it.id }.toSet()
        for (resources in listOf(context.resources, localized("de").resources)) {
            val keys = SettingsSearchIndex.parseKeywords(resources.getStringArray(R.array.settings_search_keywords)).keys
            assertTrue("unknown keys: ${keys - ids}", ids.containsAll(keys))
        }
    }

    @Test
    fun `breadcrumbs name the screen and the enclosing category`() {
        val byId = index.items.associateBy { it.id }
        assertEquals(context.getString(R.string.cat_feedback), byId.getValue("d06_key_haptics").breadcrumb)
        assertEquals(
            context.getString(R.string.settings_screen_backup_diagnostics_title) + SettingsSearchIndex.BREADCRUMB_SEPARATOR +
                context.getString(R.string.cat_backup),
            byId.getValue("d278_backup").breadcrumb
        )
        assertEquals("", byId.getValue(SettingsScreens.LAYOUT.id).breadcrumb)
    }

    @Test
    fun `typical queries find their setting first`() {
        assertEquals("d06_key_haptics", top("vibr"))
        assertEquals("d06_key_haptics", top("haptic"))
        assertEquals("d515_apostrophe_key_mode", top("apostrohpe"))
        assertEquals("d515_apostrophe_key_mode", top("'"))
        assertEquals("d515_apostrophe_key_mode", top("quote"))
        assertEquals("d278_backup", top("export"))
        assertEquals(SettingsScreens.WIZARD_KEY, top("assistant"))
        assertEquals(SettingsScreens.WIZARD_KEY, top("introduction"))
        assertEquals(SettingsScreens.BACKUP_DIAGNOSTICS.id, top("backup"))
        assertEquals("c09_number_row", top("number row"))
        assertEquals("c09_number_row", top("number"))
        // Correct words pull in no typo neighbours (them, mode); separators are no terms.
        assertTrue(index.search("theme ").none { it.id == "d142_credentials" })
        assertTrue(index.search("-").isEmpty())
        assertTrue(index.search("›").isEmpty())
        assertEquals("d353_autocorrect_aggressiveness", top("autocorrect"))
    }

    @Test
    fun `the German index searches German text, German keywords and the English keywords`() {
        val german = SettingsSearchIndex.build(localized("de"))
        assertEquals("d05_key_sound", top("lautstarke", german))
        assertEquals("d05_key_sound", top("Tastenton", german))
        assertEquals("d06_key_haptics", top("haptic", german))
        assertEquals("d515_apostrophe_key_mode", top("Hochkomma", german))
    }

    @Test
    fun `summaries are shortened and free of requirement codes`() {
        val byId = index.items.associateBy { it.id }
        assertEquals("Persistent digit row above the letters.", byId.getValue("c09_number_row").summary)
        assertTrue(index.items.all { it.summary.length <= 111 })
        assertEquals("Short.", SettingsSearchIndex.shorten("Short. Rest"))
        assertEquals("Capitalises nouns (e.g. German nouns).", SettingsSearchIndex.shorten("Capitalises nouns (e.g. German nouns). More text."))
    }

    @Test
    fun `a search over the whole index stays well under 5 ms`() {
        val queries = listOf("vibr", "apostrohpe", "space width", "a", "lautstarke", "swipe down close", "backup", "colour")
        repeat(20) { queries.forEach { index.search(it) } }
        val start = System.nanoTime()
        val rounds = 50
        repeat(rounds) { queries.forEach { index.search(it) } }
        val perQueryMs = (System.nanoTime() - start) / 1e6 / (rounds * queries.size)
        assertTrue("average query took $perQueryMs ms", perQueryMs < 5.0)
    }
}
