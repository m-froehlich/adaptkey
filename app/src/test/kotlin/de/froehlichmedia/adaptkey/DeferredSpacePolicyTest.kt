// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Unit tests for the D-650 deferred A-12 auto-space materialisation decision
 * ([DeferredSpacePolicy.shouldMaterializeSpace]) - the pure guard gate the service's three
 * materialisation sites (the ordinary CHAR branch, the long-press letter path, the emoji commit)
 * share. The pending mark these tests pass is what the service's own `pendingSentenceMark`
 * resolution hands over: the bare mark itself, or the mark underneath a closing quote (D-370) -
 * the quote never reaches the policy.
 *
 * The decision table's pre-D-650 rows (mark null, comma always materialises, the terminator
 * lower-case override, the D-404-followup abbreviation case) are pinned verbatim so the round's
 * new password-field gate provably changes nothing for a normal field.
 */
class DeferredSpacePolicyTest {
    
    // D-650: the password gate - no pending state of any kind ever materialises a space in a
    // password field, whatever the other three inputs say. This is the reported bug's pin: a
    // password typed through a period/comma must never grow a trailing space at the latest when
    // the following character lands (the comma row is the one that unconditionally did, the period
    // rows the ones that did with Shift armed or mid-word positions).
    
    @Test
    fun `password field never materialises the comma's deferred space - the reported bug`() {
        assertFalse(
            DeferredSpacePolicy.shouldMaterializeSpace(
                isPasswordField = true, pendingMark = ',', upperArmed = false, sentenceStart = false
            )
        )
    }
    
    @Test
    fun `password field never materialises a period's deferred space even with shift armed`() {
        assertFalse(
            DeferredSpacePolicy.shouldMaterializeSpace(
                isPasswordField = true, pendingMark = '.', upperArmed = true, sentenceStart = true
            )
        )
    }
    
    @Test
    fun `password field never materialises a period's deferred space even mid-word`() {
        // The mid-word position (sentenceStart false) would have materialised in a normal field -
        // in a password field the answer stays no.
        assertFalse(
            DeferredSpacePolicy.shouldMaterializeSpace(
                isPasswordField = true, pendingMark = '.', upperArmed = false, sentenceStart = false
            )
        )
    }
    
    @Test
    fun `password field never materialises even with a mark under a closing quote`() {
        // D-370: the caller resolves the quote to the mark underneath it - the policy sees only the mark.
        assertFalse(
            DeferredSpacePolicy.shouldMaterializeSpace(
                isPasswordField = true, pendingMark = '!', upperArmed = true, sentenceStart = false
            )
        )
    }
    
    @Test
    fun `password field never materialises even with no pending mark at all`() {
        assertFalse(
            DeferredSpacePolicy.shouldMaterializeSpace(
                isPasswordField = true, pendingMark = null, upperArmed = true, sentenceStart = true
            )
        )
    }
    
    // The pre-D-650 normal-field rows, pinned unchanged - "normales Feld unverändert".
    
    @Test
    fun `no pending mark materialises nothing in a normal field`() {
        assertFalse(
            DeferredSpacePolicy.shouldMaterializeSpace(
                isPasswordField = false, pendingMark = null, upperArmed = true, sentenceStart = true
            )
        )
    }
    
    @Test
    fun `a comma always materialises in a normal field - D-320 parity unchanged`() {
        // A comma never arms a capital, so Caps being off carries no override signal - the space
        // still materialises (the value the D-320 device confirmation fixed in).
        assertTrue(
            DeferredSpacePolicy.shouldMaterializeSpace(
                isPasswordField = false, pendingMark = ',', upperArmed = false, sentenceStart = true
            )
        )
    }
    
    @Test
    fun `a terminator materialises with shift armed in a normal field`() {
        for (mark in listOf('.', '!', '?')) {
            assertTrue(
                DeferredSpacePolicy.shouldMaterializeSpace(
                    isPasswordField = false, pendingMark = mark, upperArmed = true, sentenceStart = true
                ),
                "mark=$mark"
            )
        }
    }
    
    @Test
    fun `a terminator with caps deliberately off at a sentence start suppresses the space - the D-416-followup override`() {
        // Typing straight through a sentence-ending mark with Shift deliberately disarmed continues
        // directly, no separator - the space is suppressed along with the capital.
        for (mark in listOf('.', '!', '?')) {
            assertFalse(
                DeferredSpacePolicy.shouldMaterializeSpace(
                    isPasswordField = false, pendingMark = mark, upperArmed = false, sentenceStart = true
                ),
                "mark=$mark"
            )
        }
    }
    
    @Test
    fun `a terminator with caps off after an abbreviation still materialises - the D-404-followup case`() {
        // "bzgl." / "1.": the position never would have auto-armed a capital, so Caps being off is
        // not a deliberate override here - two genuinely separate tokens still get their separator.
        assertTrue(
            DeferredSpacePolicy.shouldMaterializeSpace(
                isPasswordField = false, pendingMark = '.', upperArmed = false, sentenceStart = false
            )
        )
    }
    
    @Test
    fun `the sentence terminator set stays the pre-D-650 one`() {
        // Lifted verbatim from the service's companion constant this policy replaced - a wider set
        // would silently change the override semantics for marks that never armed a capital.
        assertEquals(".!?", DeferredSpacePolicy.SENTENCE_TERMINATORS)
    }
}
