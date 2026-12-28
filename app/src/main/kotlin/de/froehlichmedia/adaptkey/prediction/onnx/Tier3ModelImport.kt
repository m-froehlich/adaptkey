// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction.onnx

import android.content.Context
import android.util.Log
import java.io.File

/** Puts a checked model file into place and does everything that goes with it, wherever it comes from: the file picker or a bridge (D-679). */
object Tier3ModelImport {
    
    /**
     * @param context any valid context
     * @param file the model in the app's private storage; it is moved, not copied, as there may be no room for a second one
     * @return the size of the removed legacy model file in bytes, 0 if there was none
     * @throws java.io.IOException when the file cannot be moved
     */
    fun install(context: Context, file: File): Long {
        val modelDir = Tier3ModelStorage.modelDir(context)
        val bytes = Tier3ModelInstaller.installStaged(modelDir, file)
        // D-641 finding 5: a freshly imported model is the crash guard's own recovery path - the
        // generation history clears, granting one fresh trial regardless of past crashes.
        Tier3RuntimeState.clearGenerationHistory(context)
        // The plan's M4 cleanup: the legacy ONNX slot file leaves with the GGUF's arrival - the
        // runtime cannot load it any more, and it must never linger unused.
        val freedLegacyBytes = Tier3ModelInstaller.clearLegacy(modelDir)
        Log.i("AdaptKeyLlm", "tier3 import: gguf ok bytes=$bytes legacyFreedBytes=$freedLegacyBytes")
        return freedLegacyBytes
    }
}
