// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import android.content.Context
import androidx.core.content.edit

/**
 * D-710: remembers which downloads were opened in the browser, so that the button of a language pack or of the mini-LLM can offer
 * importing the file as the next step. It outlives the app, which Android may well end while the browser is in front.
 */
internal object BrowserDownloads {
    
    private const val PREFS = "browser_downloads"
    
    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    
    /**
     * @param context any valid context
     * @param url the address that was opened; a new version of a file has another one
     */
    fun add(context: Context, url: String) = prefs(context).edit { putBoolean(url, true) }
    
    /**
     * Forgets a download, because its file was imported or what it brought is removed.
     *
     * @param context any valid context
     * @param url its address
     */
    fun remove(context: Context, url: String) = prefs(context).edit { remove(url) }
    
    /**
     * @param context any valid context
     * @param url an address
     *
     * @return whether it was opened and its file is still to be imported
     */
    fun contains(context: Context, url: String): Boolean = prefs(context).contains(url)
}
