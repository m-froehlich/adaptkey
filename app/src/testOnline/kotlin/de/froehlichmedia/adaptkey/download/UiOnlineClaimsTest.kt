// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.download

import android.content.Context
import android.content.res.Configuration
import de.froehlichmedia.adaptkey.R
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.Locale

/**
 * The online build holds the INTERNET permission, so none of its resolved strings may claim otherwise
 * ("no internet permission", "provably offline", ...). Checked for English and German, against the
 * merged resources of this flavor - a new claim added to the main strings without an online override
 * fails here.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UiOnlineClaimsTest {
    
    @Test
    fun `no English string claims the app has no internet permission`() {
        assertNoClaims(Locale.ENGLISH, ENGLISH_CLAIMS)
    }
    
    @Test
    fun `no German string claims the app has no internet permission`() {
        assertNoClaims(Locale.GERMAN, GERMAN_CLAIMS)
    }
    
    private fun assertNoClaims(locale: Locale, claims: List<Regex>) {
        val app = RuntimeEnvironment.getApplication()
        val configuration = Configuration(app.resources.configuration).apply { setLocale(locale) }
        val context: Context = app.createConfigurationContext(configuration)
        // Self-check: the patterns do catch the main source set's own claim (the one string exempted below).
        val known = context.getString(R.string.c06_model_privacy)
        assertTrue("patterns miss the known claim: $known", claims.any { it.containsMatchIn(known) })
        val offending = R.string::class.java.fields
            .filter { it.name !in REPLACED_AT_RUNTIME }
            .mapNotNull { field ->
                val text = context.getString(field.getInt(null))
                if (claims.any { it.containsMatchIn(text) }) "${field.name}: $text" else null
            }
        assertTrue("online build strings claiming no internet access ($locale):\n" + offending.joinToString("\n"), offending.isEmpty())
    }
    
    private companion object {
        
        val ENGLISH_CLAIMS = listOf(
            Regex("no internet", RegexOption.IGNORE_CASE),
            Regex("provably offline", RegexOption.IGNORE_CASE)
        )
        
        val GERMAN_CLAIMS = listOf(
            Regex("keine?n? Internet", RegexOption.IGNORE_CASE),
            Regex("nachweisbar offline", RegexOption.IGNORE_CASE)
        )
        
        /**
         * Strings the online build never shows: the mini-LLM screen swaps its privacy line for
         * `c06_model_privacy_online` at runtime.
         */
        val REPLACED_AT_RUNTIME = setOf("c06_model_privacy")
    }
}
