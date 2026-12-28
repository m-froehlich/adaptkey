// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.prediction.onnx

import de.froehlichmedia.adaptkey.download.copyWithSha256
import de.froehlichmedia.adaptkey.prediction.Tier3ModelFiles
import java.io.File
import java.io.IOException
import java.io.InputStream

/**
 * Installs (and removes) the user-provided tier-3 model graph in the app's private model directory (§9).
 *
 * The Android layer opens an [InputStream] from the file the user picked (a system file picker / SAF Uri,
 * so no storage permission is needed) and hands it here. The copy goes to a temporary `.part` file first
 * and is only renamed into place on success, so an interrupted import can never leave a half-written file
 * that looks complete to [Tier3ModelFiles.isComplete]. Kept over [File] / [InputStream] so it is
 * unit-testable on the JVM.
 */
object Tier3ModelInstaller {
    
    private const val TEMP_SUFFIX = ".part"
    
    /**
     * Copies [source] into [modelDir] as the model graph, atomically via a temporary file.
     *
     * @param source the model bytes (closed by the caller)
     * @param modelDir the private model directory (created if absent)
     * @return the number of bytes written
     * @throws IOException when the directory cannot be created or the temporary file cannot be renamed
     */
    fun install(source: InputStream, modelDir: File): Long {
        stage(source, modelDir)
        return installStaged(modelDir)
    }
    
    /**
     * D-680: copies [source] into [modelDir] without touching the installed model yet; [installStaged] or [discardStaged] has to
     * follow.
     *
     * @param source the model bytes (closed by the caller)
     * @param modelDir the private model directory (created if absent)
     * @return the SHA-256 of the copied file
     * @throws IOException when the directory cannot be created or the copy fails
     */
    fun stage(source: InputStream, modelDir: File): String {
        if (!modelDir.isDirectory && !modelDir.mkdirs()) {
            throw IOException("cannot create model directory: $modelDir")
        }
        return stagedFile(modelDir).outputStream().use { out -> source.copyWithSha256(out) }
    }
    
    /**
     * Moves the new model into the place of the installed one.
     *
     * @param modelDir the private model directory (created if absent)
     * @param temp the new model, by default the copy made by [stage]
     * @return the size of the model in bytes
     * @throws IOException when the file cannot be renamed
     */
    fun installStaged(modelDir: File, temp: File = stagedFile(modelDir)): Long {
        modelDir.mkdirs()
        val bytes = temp.length()
        val target = File(modelDir, Tier3ModelFiles.MODEL_FILE)
        target.delete()
        if (!temp.renameTo(target)) {
            temp.delete()
            throw IOException("cannot move imported model into place: $target")
        }
        return bytes
    }
    
    /**
     * Deletes the copy made by [stage].
     *
     * @param modelDir the private model directory
     */
    fun discardStaged(modelDir: File) {
        stagedFile(modelDir).delete()
    }
    
    /** @return where [stage] puts its copy */
    fun stagedFile(modelDir: File) = File(modelDir, Tier3ModelFiles.MODEL_FILE + TEMP_SUFFIX)
    
    /**
     * Removes the installed model graph (and any leftover temporary file), disabling the backend.
     *
     * @param modelDir the private model directory
     * @return true when a model graph was present and deleted
     */
    fun clear(modelDir: File): Boolean {
        File(modelDir, Tier3ModelFiles.MODEL_FILE + TEMP_SUFFIX).delete()
        return File(modelDir, Tier3ModelFiles.MODEL_FILE).delete()
    }
    
    /**
     * Removes the legacy ONNX slot file (and any leftover temporary file of its own) - the
     * qwen3-model-transfer plan's M4 cleanup: the successful GGUF import calls this, so the old
     * ~273 MB / ~1.1 GB file never lingers beside the new one (the user's explicit requirement).
     *
     * @param modelDir the private model directory
     * @return the number of bytes freed (0 when nothing legacy was present)
     */
    fun clearLegacy(modelDir: File): Long {
        var freed = 0L
        for (name in arrayOf(Tier3ModelFiles.LEGACY_MODEL_FILE, Tier3ModelFiles.LEGACY_MODEL_FILE + TEMP_SUFFIX)) {
            val file = File(modelDir, name)
            if (file.isFile) {
                val length = file.length()
                if (file.delete()) {
                    freed += length
                }
            }
        }
        return freed
    }
}
