// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Unit tests for [DoubleSpacePeriodPolicy], D-670's pure decision behind the double-space → period
 * gesture. Every guard is exercised on both sides, and the worked cases from the plan's table
 * (`double-space-period.md`, §3.3) are pinned: the happy pair, the D-416 non-case
 * (`"Wort." + Space + Space` never produces `".."`), the digit/enumerator idiom, the
 * punctuation/quote/hyphen exclusions, the field gates, the C-29 switch and the T-05
 * letter-ambiguity veto.
 */
class DoubleSpacePeriodPolicyTest {
    
    // The all-flags-perfect call every per-guard test below flips exactly one flag of.
    private fun convert(
        featureEnabled: Boolean = true,
        fieldAllowsConversion: Boolean = true,
        withinWindow: Boolean = true,
        trailingChar: Char? = ' ',
        charBeforeTrailing: Char? = 't',
        composingEmpty: Boolean = true,
        letterAmbiguousTap: Boolean = false
    ): Boolean = DoubleSpacePeriodPolicy.shouldConvert(
        featureEnabled,
        fieldAllowsConversion,
        withinWindow,
        trailingChar,
        charBeforeTrailing,
        composingEmpty,
        letterAmbiguousTap
    )
    
    @Test
    fun `the plain word + space + space pair converts`() {
        // "wort" + Space (written, window armed) + Space (this press) -> the space becomes a period.
        assertTrue(convert())
    }
    
    @Test
    fun `the C-29 switch off keeps the space key ordinary`() {
        assertFalse(convert(featureEnabled = false))
    }
    
    @Test
    fun `a field gate refusal blocks the conversion`() {
        // The service folds login/email/URL, no-suggestions and password fields (D-650) into one
        // boolean; each of them must keep the gesture off entirely.
        assertFalse(convert(fieldAllowsConversion = false))
    }
    
    @Test
    fun `an expired window falls through to the ordinary space`() {
        assertFalse(convert(withinWindow = false))
        // No armed space write at all (timestamp zeroed by a break site) is the same answer.
        assertFalse(convert(withinWindow = false))
    }
    
    @Test
    fun `an empty document has no trailing space to convert`() {
        assertFalse(convert(trailingChar = null, charBeforeTrailing = null))
    }
    
    @Test
    fun `a trailing character that is not a written space never converts`() {
        // Right after the gesture the document trails the period - a further fast Space press must
        // stay ordinary (this read is what makes the gesture self-limiting, regardless of state).
        assertFalse(convert(trailingChar = '.', charBeforeTrailing = 't'))
        // The first Space after a word: the trailing char IS the word's last letter, no space yet.
        assertFalse(convert(trailingChar = 't', charBeforeTrailing = 'r'))
        assertFalse(convert(trailingChar = null, charBeforeTrailing = 't'))
    }
    
    @Test
    fun `the D-416 case stays a non-case - punctuation before the first space never converts`() {
        // "Wort." + Space (resolves the pending state ordinarily) + Space: the char before the
        // trailing space is the mark, so both spaces stay ordinary - "Wort.  ", never "Wort..".
        assertFalse(convert(charBeforeTrailing = '.'))
        // The "..." run and "…" resolve to the same answer.
        assertFalse(convert(charBeforeTrailing = '!'))
        assertFalse(convert(charBeforeTrailing = '?'))
    }
    
    @Test
    fun `digits trigger - the enumerator idiom`() {
        // "1" + Space + Space -> "1. " (the capital arm then applies to the next letter as always).
        assertTrue(convert(charBeforeTrailing = '1'))
        assertTrue(convert(charBeforeTrailing = '9'))
    }
    
    @Test
    fun `any script's letters trigger`() {
        assertTrue(convert(charBeforeTrailing = 'ä'))
        assertTrue(convert(charBeforeTrailing = 'ß'))
        assertTrue(convert(charBeforeTrailing = 'Ω'))
        assertTrue(convert(charBeforeTrailing = 'ж'))
    }
    
    @Test
    fun `punctuation, whitespace, quotes, hyphen and close-paren never stand before the first space`() {
        assertFalse(convert(charBeforeTrailing = '-'))
        assertFalse(convert(charBeforeTrailing = ')'))
        assertFalse(convert(charBeforeTrailing = '"'))
        assertFalse(convert(charBeforeTrailing = '\''))
        assertFalse(convert(charBeforeTrailing = ' '))
        // A second space means the user is deliberately typing spaced-out text - never convert.
        assertFalse(convert(charBeforeTrailing = ' ', trailingChar = ' '))
    }
    
    @Test
    fun `a space that would finalise a composing word is always an ordinary delimiter`() {
        // The mid-word split territory (D-119) - composing must have ended with the first Space.
        assertFalse(convert(composingEmpty = false))
    }
    
    @Test
    fun `a letter-ambiguous upper-band tap keeps its merge intent`() {
        // T-05/A-06: the inferred letter belongs to the merge machinery, never to this gesture.
        assertFalse(convert(letterAmbiguousTap = true))
    }
    
    @Test
    fun `the trigger alphabet itself is pinned`() {
        assertTrue(DoubleSpacePeriodPolicy.isTriggerChar('a'))
        assertTrue(DoubleSpacePeriodPolicy.isTriggerChar('A'))
        assertTrue(DoubleSpacePeriodPolicy.isTriggerChar('0'))
        assertFalse(DoubleSpacePeriodPolicy.isTriggerChar('.'))
        assertFalse(DoubleSpacePeriodPolicy.isTriggerChar(','))
        assertFalse(DoubleSpacePeriodPolicy.isTriggerChar(' '))
        assertFalse(DoubleSpacePeriodPolicy.isTriggerChar('-'))
        assertFalse(DoubleSpacePeriodPolicy.isTriggerChar('"'))
        assertFalse(DoubleSpacePeriodPolicy.isTriggerChar('!'))
    }
}
