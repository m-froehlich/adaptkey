// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.download

/**
 * The online build's flavor binding: the HTTPS [Downloader] behind the "Download & install" buttons. This
 * build declares the INTERNET permission (src/online/AndroidManifest.xml) for exactly these downloads.
 */
object DirectDownloads {
    
    /** The direct-download implementation of the online build. */
    val downloader: Downloader? = HttpsDownloader()
}
