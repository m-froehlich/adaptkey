// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.download

import android.Manifest
import android.content.pm.PackageManager
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * The online build requests INTERNET and binds a real [Downloader] - the counterpart of the offline
 * build's own check, proving the manifest inspection actually sees the flavor's merged manifest.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OnlineFlavorRoboTest {
    
    @Test
    fun `the online build requests the INTERNET permission`() {
        val context = RuntimeEnvironment.getApplication()
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        assertTrue(info.requestedPermissions.orEmpty().contains(Manifest.permission.INTERNET))
    }
    
    @Test
    fun `the online build has a downloader`() {
        assertNotNull(DirectDownloads.downloader)
    }
}
