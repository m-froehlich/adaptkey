// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.os.Handler
import android.os.SystemClock
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.StructuredName
import android.util.Log
import androidx.core.content.ContextCompat
import java.util.concurrent.ExecutorService

/**
 * Keeps [lexicon] filled with the address book's name tokens while the "Suggest names from contacts"
 * setting is on and `READ_CONTACTS` is granted. The query runs on [executor], the result is swapped in on
 * [handler]'s (main) thread; nothing is persisted. Address-book changes trigger a debounced reload via a
 * [ContentObserver]; disabling (or a missing permission) clears the lexicon.
 *
 * All public methods must be called on [handler]'s thread.
 *
 * @param onLoaded called on the main thread after a new non-empty index is installed
 */
class ContactNamesSource(
    private val context: Context,
    private val handler: Handler,
    private val executor: ExecutorService,
    private val lexicon: ContactNameLexicon,
    private val onLoaded: () -> Unit = {}
) {

    private var enabled = false
    private var generation = 0
    private var observer: ContentObserver? = null
    private val reloadRunnable = Runnable { reload() }

    /**
     * Applies the setting. Turning on (or staying on while the observer could not be registered, e.g.
     * the permission was granted later) loads; turning off clears.
     */
    fun setEnabled(on: Boolean) {
        if (!on) {
            if (enabled) {
                disable()
            }
            return
        }
        if (!enabled || observer == null) {
            enabled = true
            reload()
        }
    }

    /** Unregisters everything; the lexicon is cleared. */
    fun release() {
        disable()
    }

    private fun disable() {
        enabled = false
        generation++
        handler.removeCallbacks(reloadRunnable)
        unregisterObserver()
        lexicon.index = ContactNameIndex.EMPTY
    }

    private fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    private fun reload() {
        if (!enabled) {
            return
        }
        if (!hasPermission()) {
            unregisterObserver()
            lexicon.index = ContactNameIndex.EMPTY
            return
        }
        registerObserver()
        val requested = ++generation
        executor.execute {
            val start = SystemClock.uptimeMillis()
            val tokens = runCatching { queryNameTokens() }.getOrElse { emptyList() }
            val index = ContactNameIndex.of(tokens)
            Log.d(TAG, "contact names loaded: ${index.size} tokens in ${SystemClock.uptimeMillis() - start}ms")
            handler.post {
                if (requested == generation && enabled) {
                    lexicon.index = index
                    if (!index.isEmpty()) {
                        onLoaded()
                    }
                }
            }
        }
    }

    private fun queryNameTokens(): List<String> {
        val projection = arrayOf(
            StructuredName.GIVEN_NAME,
            StructuredName.MIDDLE_NAME,
            StructuredName.FAMILY_NAME,
            StructuredName.DISPLAY_NAME
        )
        return context.contentResolver.query(
            ContactsContract.Data.CONTENT_URI,
            projection,
            "${ContactsContract.Data.MIMETYPE} = ?",
            arrayOf(StructuredName.CONTENT_ITEM_TYPE),
            null
        )?.use { cursor ->
            val fields = sequence {
                while (cursor.moveToNext()) {
                    for (column in projection.indices) {
                        yield(ContactNameField(cursor.getString(column), isNamePart = column == GIVEN_COLUMN || column == FAMILY_COLUMN))
                    }
                }
            }
            ContactNameTokenizer.tokenizeFields(fields, NAME_TOKEN_LIMIT)
        }.orEmpty()
    }

    private fun registerObserver() {
        if (observer != null) {
            return
        }
        val created = object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                handler.removeCallbacks(reloadRunnable)
                handler.postDelayed(reloadRunnable, RELOAD_DEBOUNCE_MS)
            }
        }
        val registered = runCatching {
            context.contentResolver.registerContentObserver(ContactsContract.Contacts.CONTENT_URI, true, created)
        }.isSuccess
        if (registered) {
            observer = created
        }
    }

    private fun unregisterObserver() {
        observer?.let { runCatching { context.contentResolver.unregisterContentObserver(it) } }
        observer = null
    }

    companion object {
        private const val TAG = "AdaptKeyContacts"
        const val NAME_TOKEN_LIMIT = 5000
        private const val GIVEN_COLUMN = 0
        private const val FAMILY_COLUMN = 2
        const val RELOAD_DEBOUNCE_MS = 3000L
    }
}
