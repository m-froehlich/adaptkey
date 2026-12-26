// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.settings

import de.froehlichmedia.adaptkey.R
import de.froehlichmedia.adaptkey.prediction.onnx.Tier3RuntimeState.ProviderBuild
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The pure pin behind the Mini-LLM row's button label (D-641 finding 3, D-694): a failed build reads as failed and no file
 * as the setup call. Otherwise the button names what it opens, without claiming that the model is ready.
 */
class Tier3ModelPreferenceTest {

    @Test
    fun noModelAsksForSetup() {
        assertEquals(R.string.c06_model_pref_setup_now, Tier3ModelPreference.setupLabelFor(false, ProviderBuild.BUILT))
        assertEquals(R.string.c06_model_pref_setup_now, Tier3ModelPreference.setupLabelFor(false, ProviderBuild.FAILED))
    }

    @Test
    fun builtModelNamesWhatTheButtonOpens() {
        assertEquals(R.string.c06_model_pref_open, Tier3ModelPreference.setupLabelFor(true, ProviderBuild.BUILT))
    }

    @Test
    fun failedBuildSaysStartFailed() {
        assertEquals(R.string.c06_model_pref_runtime_failed, Tier3ModelPreference.setupLabelFor(true, ProviderBuild.FAILED))
    }

    @Test
    fun unverifiedFileNamesWhatTheButtonOpens() {
        assertEquals(R.string.c06_model_pref_open, Tier3ModelPreference.setupLabelFor(true, ProviderBuild.UNKNOWN))
    }
}
