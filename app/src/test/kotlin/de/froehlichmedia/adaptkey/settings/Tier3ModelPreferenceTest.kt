// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.prediction.onnx.Tier3RuntimeState.ProviderBuild
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The pure pin behind the Mini-LLM row's honest button label (D-641 finding 3): "Bereit" is claimed
 * ONLY over a provider that is actually BUILT - never over a merely-present file (that is the exact
 * gap finding 2 proved on the device: "Bereit" while the runtime build had failed). A failed build
 * reads as failed, an unverified file as installed, no file as the setup call.
 */
class Tier3ModelPreferenceTest {

    @Test
    fun noModelAsksForSetup() {
        assertEquals(R.string.c06_model_pref_setup_now, Tier3ModelPreference.setupLabelFor(false, ProviderBuild.BUILT))
        assertEquals(R.string.c06_model_pref_setup_now, Tier3ModelPreference.setupLabelFor(false, ProviderBuild.FAILED))
    }

    @Test
    fun builtModelSaysReady() {
        assertEquals(R.string.c06_model_pref_ready, Tier3ModelPreference.setupLabelFor(true, ProviderBuild.BUILT))
    }

    @Test
    fun failedBuildSaysStartFailed() {
        assertEquals(R.string.c06_model_pref_runtime_failed, Tier3ModelPreference.setupLabelFor(true, ProviderBuild.FAILED))
    }

    @Test
    fun unverifiedFileSaysInstalledNeverReady() {
        assertEquals(R.string.c06_model_pref_installed, Tier3ModelPreference.setupLabelFor(true, ProviderBuild.UNKNOWN))
    }
}
