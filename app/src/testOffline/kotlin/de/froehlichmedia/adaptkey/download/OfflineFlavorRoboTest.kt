// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.download

import android.Manifest
import android.content.pm.PackageManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * The provably-offline guarantee of the default build: its merged manifest requests no INTERNET
 * permission, and no [Downloader] is bound (the networking implementation is not even compiled in).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OfflineFlavorRoboTest {
    
    @Test
    fun `the offline build does not request the INTERNET permission`() {
        val context = RuntimeEnvironment.getApplication()
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        val requested = info.requestedPermissions.orEmpty().toList()
        // Sanity: the manifest was read at all (VIBRATE is declared in the main manifest).
        assertTrue(requested.toString(), Manifest.permission.VIBRATE in requested)
        assertFalse(requested.toString(), Manifest.permission.INTERNET in requested)
        assertFalse(requested.toString(), Manifest.permission.ACCESS_NETWORK_STATE in requested)
    }
    
    @Test
    fun `the offline build has no downloader`() {
        assertNull(DirectDownloads.downloader)
    }
    
    @Test
    fun `the networking implementation is not compiled into the offline build`() {
        val present = runCatching { Class.forName("de.froehlichmedia.adaptkey.download.HttpsDownloader") }.isSuccess
        assertFalse(present)
    }
}
