// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.codemode

import android.content.Context
import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.Executor
import java.util.concurrent.Executors

/**
 * D-729: the apps that always start in code mode, by package name and nothing else. Which apps those are must not leave the device. The
 * file therefore is in [Context.getNoBackupFilesDir], because Android's own backup takes the shared preferences along, and AdaptKey's
 * export does not know it.
 *
 * It is read once. To be used from one thread; only the writing is handed to [writer].
 *
 * @param file where the package names are kept, one per line
 * @param writer runs the file accesses one after the other
 */
class CodeModeAppStore(private val file: File, private val writer: Executor) {
    
    private var apps: Set<String> = read()
    
    val size: Int
        get() = apps.size
    
    fun contains(packageName: String?): Boolean = packageName in apps
    
    fun add(packageName: String) = change(apps + packageName)
    
    fun remove(packageName: String) = change(apps - packageName)
    
    fun clear() = change(emptySet())
    
    private fun change(next: Set<String>) {
        if (next == apps) {
            return
        }
        apps = next
        writer.execute {
            val temporary = File(file.path + ".new")
            if (next.isEmpty()) {
                file.delete()
                temporary.delete()
            } else {
                // The old file stays until the new one is complete.
                runCatching {
                    FileOutputStream(temporary).use { stream ->
                        stream.write(next.joinToString("\n").toByteArray())
                        stream.fd.sync()
                    }
                    Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
                }
            }
        }
    }
    
    /** An unreadable file counts as empty. */
    private fun read(): Set<String> = runCatching { file.readLines().filterTo(LinkedHashSet()) { it.isNotBlank() } }.getOrDefault(emptySet())
    
    companion object {
        
        private const val FILE_NAME = "code_mode_apps.txt"
        
        private val sharedWriter: Executor by lazy { Executors.newSingleThreadExecutor() }
        private var shared: Pair<Context, CodeModeAppStore>? = null
        
        fun file(context: Context): File = File(context.noBackupFilesDir, FILE_NAME)
        
        /** The one store of the running app, so that the keyboard notices at once what the settings forget. */
        @Synchronized
        fun of(context: Context): CodeModeAppStore {
            val app = context.applicationContext
            shared?.let { (owner, store) ->
                if (owner === app) {
                    return store
                }
            }
            return CodeModeAppStore(file(app), sharedWriter).also { shared = app to it }
        }
    }
}
