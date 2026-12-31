// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

import android.text.InputType

/**
 * D-720: what the number page writes into number, phone and date fields. Android's own filters for them take the
 * plain hyphen as the minus sign and silently drop the typographic one ([SymbolLayout.MINUS_SIGN]).
 */
object NumericFieldInput {
    
    private const val HYPHEN_MINUS = '-'
    
    /**
     * @param inputType the field's `inputType`
     *
     * @return whether the field is declared as a number
     */
    fun isNumber(inputType: Int): Boolean = inputType and InputType.TYPE_MASK_CLASS == InputType.TYPE_CLASS_NUMBER
    
    /**
     * Replaces the typographic minus by the hyphen where the field would drop it.
     *
     * @param char the character of the key
     * @param inputType the field's `inputType`
     *
     * @return the character to write
     */
    fun charFor(char: Char, inputType: Int): Char {
        if (char != SymbolLayout.MINUS_SIGN) {
            return char
        }
        return when (inputType and InputType.TYPE_MASK_CLASS) {
            InputType.TYPE_CLASS_NUMBER, InputType.TYPE_CLASS_PHONE, InputType.TYPE_CLASS_DATETIME -> HYPHEN_MINUS
            else -> char
        }
    }
    
    /**
     * The minus the sign flip works with. Only a number has a sign: in a phone number or a date the hyphen is a
     * separator, which the flip must not remove.
     *
     * @param inputType the field's `inputType`
     *
     * @return the minus sign to insert and to remove
     */
    fun signFor(inputType: Int): Char = if (isNumber(inputType)) HYPHEN_MINUS else SymbolLayout.MINUS_SIGN
}
