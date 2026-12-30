// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.clipboard

/**
 * D-676: the one place that decides which copied text gets into the clipboard history (V-05). The keyboard may read the clipboard at any
 * time while it is the selected one, also while it is closed, so what must stay out is decided here and not by the platform.
 */
object ClipboardCapturePolicy {
    
    /**
     * What is known about the focused field when the clipboard changes.
     *
     * @property isActive whether a field is focused at all. Without one, [isPassword] and [isIncognito] still describe the field left
     *           last and do not count.
     * @property isPassword whether it is a password field
     * @property isIncognito whether incognito is effective in it, through the field's own flag or the user's switch
     * @property isIncognitoSession whether the user has switched incognito on, which also counts without a field
     */
    data class Field(val isActive: Boolean, val isPassword: Boolean, val isIncognito: Boolean, val isIncognitoSession: Boolean)
    
    /**
     * What is known about the copied clip.
     *
     * @property isText whether it declares a text type
     * @property isReference whether it refers to a file or an intent instead of carrying its text itself
     * @property isSensitive whether the app it was copied in marked it as sensitive
     */
    data class Clip(val isText: Boolean, val isReference: Boolean, val isSensitive: Boolean)
    
    /** Whether the clipboard may be read at all: never while a password field is active. */
    fun mayRead(field: Field): Boolean = !(field.isActive && field.isPassword)
    
    /** Whether a clip copied while [field] is the state of things may be remembered, before anything is known about the clip. */
    fun mayCapture(field: Field): Boolean {
        return mayRead(field) && !field.isIncognitoSession && !(field.isActive && field.isIncognito)
    }
    
    /** Whether [text] of [clip] may be remembered. */
    fun accepts(clip: Clip, text: CharSequence?): Boolean {
        return clip.isText && !clip.isReference && !clip.isSensitive && !text.isNullOrBlank() && text.length <= ClipboardHistory.MAX_LENGTH
    }
}
