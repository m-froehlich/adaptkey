// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction

import java.io.File

/**
 * The on-device model layout the tier-3 llama.cpp (GGUF) backend expects, and detection of whether
 * it is present (the qwen3-model-transfer plan, M4).
 *
 * The mini-LLM **weights** ([MODEL_FILE], ~378 MB as the Qwen3-0.6B-Base Q4_K_M GGUF) are far too
 * large to ship in the APK, so they are provided by the user into the app's private storage (the
 * app has no internet permission; the import is browser-download + a system file picker). The
 * GGUF carries the tokenizer itself, so no separate tokenizer file is user-provided for it; the
 * legacy ONNX stack's bundled vocab/merges assets still serve the old backend until its removal
 * round (M5) and are intentionally untouched here. When the GGUF is absent the llama backend
 * reports itself unavailable and the keyboard runs tier-1-only.
 *
 * **The legacy slot file** ([LEGACY_MODEL_FILE], the pre-Qwen3 ONNX graph, ~273 MB for the 360M
 * and ~1.1 GB for the 1.7B) is kept named and removable: the plan's user requirement says those
 * files must never linger once they are no longer usable - the successful GGUF import removes it
 * automatically ([Tier3ModelInstaller.clearLegacy]), and the runtime-removal round's startup
 * reconcile finishes the job for installs that never re-import.
 *
 * Kept over [File] so the presence checks are unit-testable on the JVM with a temporary directory.
 */
object Tier3ModelFiles {
    
    /** The user-provided GGUF model - the only file the llama backend needs, in the private model dir. */
    const val MODEL_FILE = "model.gguf"
    
    /**
     * The legacy ONNX slot file of the pre-Qwen3 stack: no longer loadable by anything once the
     * runtime is removed, so every consumer treats it strictly as removable leftovers.
     */
    const val LEGACY_MODEL_FILE = "model.onnx"
    
    /** The bundled byte-level BPE vocabulary asset base name (under [ASSET_DIR]) - the ONNX stack's, until M5. */
    const val VOCAB_FILE = "vocab.json"
    
    /** The bundled byte-level BPE merges asset base name (under [ASSET_DIR]) - the ONNX stack's, until M5. */
    const val MERGES_FILE = "merges.txt"
    
    /** The assets sub-directory holding the bundled tokenizer files - the ONNX stack's, until M5. */
    const val ASSET_DIR = "tier3"
    
    /** The GGUF format's own magic: every GGUF file starts with these four bytes ("GGUF"). */
    const val GGUF_MAGIC = "GGUF"
    
    /**
     * The pinned import expectation: the mradermacher Q4_K_M conversion of Qwen3-0.6B-Base is
     * exactly 396,704,960 bytes (verified on Hugging Face, sha256
     * 1c728e4fe4abb28cde33b59cd66396e62b2ef755f53db44cdb54e9655b863782). The import sanity uses
     * a deliberately LOOSE floor derived from it (see [SIZE_SANITY_FLOOR_BYTES]) - the pinned
     * value documents WHICH file the download button fetches, it does not reject sibling quants
     * or a legitimately larger import.
     */
    const val EXPECTED_Q4_K_M_BYTES = 396704960L
    
    /**
     * The import size sanity floor: anything below this is certainly not a Qwen3-0.6B GGUF (a
     * truncated download, a text file renamed, a README) and is rejected before the long copy.
     * The floor sits far under the pinned 396,704,960 (and under the smallest sibling quant,
     * IQ4_XS at ~352 MB) so it only ever rejects garbage, never a legitimate model file.
     */
    const val SIZE_SANITY_FLOOR_BYTES = 104857600L
    
    /**
     * @param header the file's first bytes (up to four; fewer only when the file is shorter)
     * @return true when the bytes carry the GGUF magic, so the import may proceed
     */
    fun isGguf(header: ByteArray): Boolean {
        if (header.size < GGUF_MAGIC.length) {
            return false
        }
        for (i in GGUF_MAGIC.indices) {
            if (header[i] != GGUF_MAGIC[i].code.toByte()) {
                return false
            }
        }
        return true
    }
    
    /**
     * @param sizeBytes the picked file's size in bytes (when the picker reports one)
     * @return true when the size passes the sanity floor, so the import may proceed
     */
    fun passesSizeSanity(sizeBytes: Long): Boolean {
        return sizeBytes >= SIZE_SANITY_FLOOR_BYTES
    }
    
    /**
     * @param modelDir the private model directory
     * @return true when the user-provided GGUF model is present, so the backend can be loaded
     */
    fun isComplete(modelDir: File): Boolean {
        return File(modelDir, MODEL_FILE).isFile
    }
    
    /**
     * @param modelDir the private model directory
     * @return true when the legacy ONNX slot file is still present (the migration hint's condition)
     */
    fun isLegacyModelPresent(modelDir: File): Boolean {
        return File(modelDir, LEGACY_MODEL_FILE).isFile
    }
}
