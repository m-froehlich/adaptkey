// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey

import android.os.Bundle
import android.view.KeyEvent
import android.view.inputmethod.CompletionInfo
import android.view.inputmethod.CorrectionInfo
import android.view.inputmethod.ExtractedText
import android.view.inputmethod.ExtractedTextRequest
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputConnectionWrapper
import android.view.inputmethod.InputContentInfo

/** Editor IPC tallies, read by the timing logs; [mutations] doubles as a write serial for caches. */
class EditorIpcCounter {
    /** Synchronous reads (each one a blocking round-trip to the editor). */
    var reads = 0L
    /** Of [reads]: whole-document `getExtractedText` calls. */
    var fullExtracts = 0L
    /** Text/selection writes sent to the editor. */
    var mutations = 0L
}
    
/**
 * Transparent pass-through that tallies the service's editor traffic into [counter]. Every call is
 * delegated unchanged; only counters are touched. `getSurroundingText` is not overridden (API 31 type
 * in its signature) - its single caller counts it itself.
 */
class CountingInputConnection(
    val target: InputConnection,
    private val counter: EditorIpcCounter
) : InputConnectionWrapper(target, false) {
    
    override fun getTextBeforeCursor(n: Int, flags: Int): CharSequence? {
        counter.reads++
        return super.getTextBeforeCursor(n, flags)
    }
    
    override fun getTextAfterCursor(n: Int, flags: Int): CharSequence? {
        counter.reads++
        return super.getTextAfterCursor(n, flags)
    }
    
    override fun getSelectedText(flags: Int): CharSequence? {
        counter.reads++
        return super.getSelectedText(flags)
    }
    
    override fun getCursorCapsMode(reqModes: Int): Int {
        counter.reads++
        return super.getCursorCapsMode(reqModes)
    }
    
    override fun getExtractedText(request: ExtractedTextRequest?, flags: Int): ExtractedText? {
        counter.reads++
        counter.fullExtracts++
        return super.getExtractedText(request, flags)
    }
    
    override fun setComposingText(text: CharSequence?, newCursorPosition: Int): Boolean {
        counter.mutations++
        return super.setComposingText(text, newCursorPosition)
    }
    
    override fun setComposingRegion(start: Int, end: Int): Boolean {
        counter.mutations++
        return super.setComposingRegion(start, end)
    }
    
    override fun finishComposingText(): Boolean {
        counter.mutations++
        return super.finishComposingText()
    }
    
    override fun commitText(text: CharSequence?, newCursorPosition: Int): Boolean {
        counter.mutations++
        return super.commitText(text, newCursorPosition)
    }
    
    override fun commitCompletion(text: CompletionInfo?): Boolean {
        counter.mutations++
        return super.commitCompletion(text)
    }
    
    override fun commitCorrection(correctionInfo: CorrectionInfo?): Boolean {
        counter.mutations++
        return super.commitCorrection(correctionInfo)
    }
    
    override fun commitContent(inputContentInfo: InputContentInfo, flags: Int, opts: Bundle?): Boolean {
        counter.mutations++
        return super.commitContent(inputContentInfo, flags, opts)
    }
    
    override fun setSelection(start: Int, end: Int): Boolean {
        counter.mutations++
        return super.setSelection(start, end)
    }
    
    override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean {
        counter.mutations++
        return super.deleteSurroundingText(beforeLength, afterLength)
    }
    
    override fun deleteSurroundingTextInCodePoints(beforeLength: Int, afterLength: Int): Boolean {
        counter.mutations++
        return super.deleteSurroundingTextInCodePoints(beforeLength, afterLength)
    }
    
    override fun sendKeyEvent(event: KeyEvent?): Boolean {
        counter.mutations++
        return super.sendKeyEvent(event)
    }
    
    override fun performContextMenuAction(id: Int): Boolean {
        counter.mutations++
        return super.performContextMenuAction(id)
    }
    
    override fun performEditorAction(editorAction: Int): Boolean {
        counter.mutations++
        return super.performEditorAction(editorAction)
    }
}
