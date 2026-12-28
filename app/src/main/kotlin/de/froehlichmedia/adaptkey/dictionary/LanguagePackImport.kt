// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.dictionary

import android.content.Context
import de.froehlichmedia.adaptkey.dictionary.LanguagePackInstaller.VersionCheck
import de.froehlichmedia.adaptkey.language.ActiveLanguageStore
import de.froehlichmedia.adaptkey.language.InstalledLanguagesStore
import de.froehlichmedia.adaptkey.language.SpaceInstallFlashStore
import java.io.File

/** Applies a language-pack archive and everything that goes with it, wherever the archive comes from: the file picker or a bridge (D-679). */
object LanguagePackImport {
    
    /**
     * @property check whether the archive was installed, and if not, why
     * @property fresh whether the language had not been installed before
     */
    class Outcome(val check: VersionCheck, val fresh: Boolean)
    
    /**
     * @param context any valid context
     * @param archive the archive as a private file
     * @param entry the language it is meant for
     * @return what [run] would do with it
     * @throws java.io.IOException when the archive is unreadable or belongs to another language
     */
    fun check(context: Context, archive: File, entry: LanguagePackCatalog.Entry): VersionCheck {
        val language = entry.language
        val header = LanguagePackInstaller.readHeader(archive, language)
        val installed = language in InstalledLanguagesStore.load(context)
        val installedVersion = if (installed) InstalledLanguagesStore.installedVersion(context, language) else null
        return LanguagePackInstaller.compareVersions(
            header.version, installedVersion, header.dataLevel, InstalledLanguagesStore.installedDataLevel(context, language)
        )
    }
    
    /**
     * Installs the archive if it is newer than what is there. One at a time, on a background thread.
     *
     * @param context any valid context
     * @param archive the archive as a private file, not deleted here
     * @param entry the language it is meant for
     * @return what was done
     * @throws java.io.IOException when the archive is unusable or cannot be written
     */
    @Synchronized
    fun run(context: Context, archive: File, entry: LanguagePackCatalog.Entry): Outcome {
        val language = entry.language
        val alreadyInstalled = language in InstalledLanguagesStore.load(context)
        val check = check(context, archive, entry)
        when (check) {
            VersionCheck.INSTALL -> {
                LanguagePackInstaller.install(archive, LanguagePackStorage.packDir(context), language)
                val header = LanguagePackInstaller.readHeader(archive, language)
                InstalledLanguagesStore.add(context, language, header.version, header.dataLevel)
                // D-596: the keyboard owes one green space-bar confirmation flash now - the
                // resident service consumes the flag at its next field focus (see
                // SpaceInstallFlashStore's own KDoc for why it is a prefs flag, not a service field).
                SpaceInstallFlashStore.markPending(context)
                // D-502: a genuinely fresh install - the language had no pack before this archive
                // was imported - selects the new language in the keyboard right away, so it is
                // actually visible the next time the keyboard opens (the reason a user installs a
                // pack in the first place). An update of an existing pack deliberately does NOT
                // touch the active language: re-importing a newer dictionary must never yank the
                // keyboard out from under whichever language the user is currently typing in.
                // The resident AdaptKeyService picks the persisted switch up via installStores()'s
                // own re-read of ActiveLanguageStore (no keyboard restart needed).
                if (!alreadyInstalled) {
                    // D-615: a fresh install is an EXPLICIT switch (the user deliberately installed
                    // the pack - confirmed as the explicit direction for D-502), so it takes its own
                    // layout with it whenever layoutFollowsExplicitLanguageSwitch is on. The resident
                    // service adopts both halves via installStores()'s own re-read below.
                    ActiveLanguageStore.save(context, language, explicit = true)
                }
            }
            VersionCheck.ALREADY_CURRENT, VersionCheck.OLDER_THAN_INSTALLED -> {
                // D-334: the hosted archive is stale relative to the catalog's claimed version (or,
                // D-386-followup, older than what's installed) - suppress the "update available"
                // hint for this exact catalog version so it does not reappear on every rebuild()
                // until a future app release raises the catalog further.
                InstalledLanguagesStore.suppressCatalogVersion(context, language, entry.version, entry.dataLevel)
            }
        }
        return Outcome(check, fresh = !alreadyInstalled)
    }
}
