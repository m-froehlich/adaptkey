// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.download

/**
 * The offline build's flavor binding: no [Downloader] at all. This build declares no INTERNET permission
 * and compiles in no networking code; the screens only offer the manual browser-download + import path.
 */
object DirectDownloads {
    
    /** Always null in the offline build - direct downloads are not available. */
    val downloader: Downloader? = null
}
