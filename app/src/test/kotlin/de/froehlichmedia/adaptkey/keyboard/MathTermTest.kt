// SPDX-License-Identifier: GPL-3.0-or-later
// Copyright (C) 2026 Froehlich Media

package de.froehlichmedia.adaptkey.keyboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * D-674: [MathTerm]'s pure half — the boundary walk, the grammar, the formatting and the chip
 * anchor. Pure JUnit per the house convention (D-669/D-670 precedent); the service wiring
 * (arm/render/tap) stays harness-free.
 */
class MathTermTest {

    private val de = ','
    private val us = '.'

    // ---------------------------------------------------------------- boundary + intent

    @Test
    fun `a bare number carries no intent and stays literal`() {
        assertNull(MathTerm.evaluate("Preis: 42=", de))
    }

    @Test
    fun `a term behind a previous equation still walks the trailing run`() {
        // "x=12+34=" — the '=' itself is never part of a term, so the walk stops there.
        assertEquals("46", MathTerm.evaluate("x=12+34=", de)?.formatted)
    }

    @Test
    fun `Blog 100 walks only the digits and carries no intent`() {
        assertNull(MathTerm.evaluate("Blog 100=", de))
    }

    @Test
    fun `a time pattern walks only the trailing digits`() {
        assertNull(MathTerm.evaluate("12:30=", de))
    }

    @Test
    fun `a parenthesised term behind the caret evaluates`() {
        assertEquals("46", MathTerm.evaluate("(12+34)=", de)?.formatted)
    }

    @Test
    fun `parens alone carry no intent`() {
        assertNull(MathTerm.evaluate("(42)=", de))
    }

    @Test
    fun `an unbalanced paren never parses`() {
        assertNull(MathTerm.evaluate("(12+34=", de))
    }

    @Test
    fun `spaces between tokens belong to the term`() {
        assertEquals("46", MathTerm.evaluate("12 + 34=", de)?.formatted)
    }

    @Test
    fun `a whitespace run between the term and the equals is boundary`() {
        assertEquals("46", MathTerm.evaluate("12+34  =", de)?.formatted)
    }

    @Test
    fun `the empty text produces nothing`() {
        assertNull(MathTerm.evaluate("=", de))
        assertNull(MathTerm.evaluate("", de))
    }

    // ---------------------------------------------------------------- the walk's letter runs

    @Test
    fun `degsin segments and defaults to degrees`() {
        assertEquals("0,5", MathTerm.evaluate("degsin30=", de)?.formatted)
    }

    @Test
    fun `sin30deg segments too`() {
        assertEquals("0,5", MathTerm.evaluate("sin30deg=", de)?.formatted)
    }

    @Test
    fun `uppercase function words never segment`() {
        assertNull(MathTerm.evaluate("SIN30=", de))
    }

    @Test
    fun `the capitalised German Rad never segments`() {
        assertNull(MathTerm.evaluate("Rad 30=", de))
    }

    @Test
    fun `blog rejects as a letter run`() {
        assertNull(MathTerm.evaluate("blog100=", de))
    }

    @Test
    fun `radar rejects - rad plus an unknown tail`() {
        assertNull(MathTerm.evaluate("radar 30=", de))
    }

    @Test
    fun `tangent rejects - tan plus an unknown tail`() {
        assertNull(MathTerm.evaluate("tangent 30=", de))
    }

    @Test
    fun `logic rejects - log plus an unknown tail`() {
        assertNull(MathTerm.evaluate("logic 30=", de))
    }

    // ---------------------------------------------------------------- grammar + precedence

    @Test
    fun `minus binds looser than the caret`() {
        assertEquals("-4", MathTerm.evaluate("-2^2=", de)?.formatted)
    }

    @Test
    fun `a negative exponent after the caret parses`() {
        assertEquals("0,125", MathTerm.evaluate("2^-3=", de)?.formatted)
    }

    @Test
    fun `the caret is right-associative`() {
        assertEquals("512", MathTerm.evaluate("2^3^2=", de)?.formatted) // 2^(3^2) = 512, not 64
    }

    @Test
    fun `implicit multiplication with pi`() {
        assertEquals("19,7392088022", MathTerm.evaluate("2π^2=", de)?.formatted)
    }

    @Test
    fun `implicit multiplication with parens`() {
        assertEquals("27", MathTerm.evaluate("3(4+5)=", de)?.formatted)
    }

    @Test
    fun `implicit multiplication with sqrt`() {
        assertEquals("6", MathTerm.evaluate("2√9=", de)?.formatted)
    }

    @Test
    fun `implicit multiplication with a function`() {
        assertEquals("1", MathTerm.evaluate("2sin30=", de)?.formatted)
    }

    @Test
    fun `two bare numbers never multiply implicitly`() {
        assertNull(MathTerm.evaluate("2 3=", de))
    }

    @Test
    fun `sqrt splits at the operator`() {
        assertEquals("7", MathTerm.evaluate("√9+√16=", de)?.formatted)
    }

    @Test
    fun `superscript postfix squares`() {
        assertEquals("25", MathTerm.evaluate("5²=", de)?.formatted)
    }

    @Test
    fun `superscript runs read as one exponent`() {
        assertEquals("1024", MathTerm.evaluate("2¹⁰=", de)?.formatted)
    }

    @Test
    fun `percent is postfix divide by hundred`() {
        assertEquals("0,5", MathTerm.evaluate("50%=", de)?.formatted)
    }

    @Test
    fun `percent inside multiplication keeps the calculator convention`() {
        assertEquals("20", MathTerm.evaluate("200×10%=", de)?.formatted)
    }

    @Test
    fun `degree alone is an annotation and prints the operand`() {
        assertEquals("90", MathTerm.evaluate("90°=", de)?.formatted)
    }

    @Test
    fun `degree converts only inside trig`() {
        assertEquals("1", MathTerm.evaluate("sin90°=", de)?.formatted)
    }

    @Test
    fun `degree converts regardless of the rad mode`() {
        assertEquals("1", MathTerm.evaluate("sin90°rad=", de)?.formatted)
    }

    @Test
    fun `trig defaults to degrees`() {
        assertEquals("0,5", MathTerm.evaluate("sin30=", de)?.formatted)
    }

    @Test
    fun `the rad token wins over the degree default`() {
        assertEquals("-0,988031624093", MathTerm.evaluate("sin30rad=", de)?.formatted)
    }

    @Test
    fun `the last angle token wins`() {
        assertEquals("0,5", MathTerm.evaluate("sin30raddeg=", de)?.formatted)
    }

    @Test
    fun `a rad-mode radian argument passes through unconverted`() {
        assertEquals("1", MathTerm.evaluate("sin(π/2)rad=", de)?.formatted)
    }

    @Test
    fun `log is base ten`() {
        assertEquals("3", MathTerm.evaluate("log1000=", de)?.formatted)
    }

    @Test
    fun `a bare function word has no argument and never parses`() {
        assertNull(MathTerm.evaluate("sin=", de))
    }

    @Test
    fun `both minus forms normalise`() {
        assertEquals("-22", MathTerm.evaluate("12−34=", de)?.formatted)
        assertEquals("-22", MathTerm.evaluate("12-34=", de)?.formatted)
    }

    @Test
    fun `two decimal separators never parse`() {
        assertNull(MathTerm.evaluate("12,5,3=", de))
    }

    @Test
    fun `a division by zero reports the error shape`() {
        assertNull(MathTerm.evaluate("5/0=", de)?.formatted)
        assertEquals("5/0", MathTerm.evaluate("5/0=", de)?.term)
    }

    @Test
    fun `zero over zero reports the error shape`() {
        assertNull(MathTerm.evaluate("0/0=", de)?.formatted)
    }

    @Test
    fun `an overflow reports the error shape`() {
        assertNull(MathTerm.evaluate("2^10000=", de)?.formatted)
    }

    // ---------------------------------------------------------------- locales + formatting

    @Test
    fun `german decimal separator parses and formats`() {
        assertEquals("13,5", MathTerm.evaluate("12,5+1=", de)?.formatted)
    }

    @Test
    fun `us decimal separator parses and formats`() {
        assertEquals("13.5", MathTerm.evaluate("12.5+1=", us)?.formatted)
    }

    // ---------------------------------------------------------------- D-718: numbers cut in two

    @Test
    fun `the other decimal separator inside a number offers nothing`() {
        assertNull(MathTerm.evaluate("12+3.5+2=", de))
        assertNull(MathTerm.evaluate("3.5+2=", de))
        assertNull(MathTerm.evaluate("12+3,5+2=", us))
        assertNull(MathTerm.evaluate("3,5+2=", us))
    }

    @Test
    fun `the own decimal separator in the same terms still evaluates`() {
        assertEquals("17,5", MathTerm.evaluate("12+3,5+2=", de)?.formatted)
        assertEquals("17.5", MathTerm.evaluate("12+3.5+2=", us)?.formatted)
    }

    @Test
    fun `a thousands separator offers nothing`() {
        assertNull(MathTerm.evaluate("1.000+5=", de))
        assertNull(MathTerm.evaluate("1.234,5+1=", de))
        assertNull(MathTerm.evaluate("1,000+5=", us))
        assertNull(MathTerm.evaluate("1,234.5+1=", us))
    }

    @Test
    fun `an apostrophe or a space as grouping offers nothing`() {
        for (group in listOf("'", "\u2019", " ", "\u00a0", "\u202f")) {
            assertNull(MathTerm.evaluate("1${group}250+1=", de))
            assertNull(MathTerm.evaluate("1${group}250+1=", us))
        }
    }

    @Test
    fun `an ascii asterisk or a colon between digits offers nothing`() {
        for (separator in listOf(de, us)) {
            assertNull(MathTerm.evaluate("3*4+5=", separator))
            assertNull(MathTerm.evaluate("10:2+3=", separator))
            assertNull(MathTerm.evaluate("12:30+15=", separator))
        }
    }

    @Test
    fun `spaces around an asterisk or on both sides of a colon change nothing`() {
        assertNull(MathTerm.evaluate("3 * 4+5=", de))
        assertNull(MathTerm.evaluate("3* 4+5=", de))
        assertNull(MathTerm.evaluate("3 *4+5=", de))
        assertNull(MathTerm.evaluate("10 : 2+3=", de))
    }

    @Test
    fun `an asterisk beside a parenthesis or another value offers nothing`() {
        assertNull(MathTerm.evaluate("2*(3+4)=", de))
        assertNull(MathTerm.evaluate("(1+2)*3+4=", de))
        assertNull(MathTerm.evaluate("(1+2) * (3+4)=", de))
        assertNull(MathTerm.evaluate("5²*2+1=", de))
        assertNull(MathTerm.evaluate("50%*200+1=", de))
        assertNull(MathTerm.evaluate("2*√9=", de))
        assertNull(MathTerm.evaluate("3*-4+5=", de))
    }

    @Test
    fun `punctuation of the prose before a term still ends the walk`() {
        assertEquals("7", MathTerm.evaluate("Das sind. 5+2=", de)?.formatted)
        assertEquals("7", MathTerm.evaluate("Es war 2024. 5+2=", de)?.formatted)
        assertEquals("7", MathTerm.evaluate("Ende.5+2=", de)?.formatted)
        assertEquals("7", MathTerm.evaluate("Das sind, 5+2=", us)?.formatted)
        assertEquals("7", MathTerm.evaluate("Teil 3: 5+2=", de)?.formatted)
        assertEquals("7", MathTerm.evaluate("* 5+2=", de)?.formatted)
        assertEquals("7", MathTerm.evaluate("Punkt 3\n* 5+2=", de)?.formatted)
    }

    @Test
    fun `float noise rounds away`() {
        assertEquals("0,3", MathTerm.evaluate("0,1+0,2=", de)?.formatted)
    }

    @Test
    fun `integers print without a fraction`() {
        assertEquals("46", MathTerm.evaluate("12+34=", de)?.formatted)
        assertEquals("1024", MathTerm.evaluate("2^10=", de)?.formatted)
    }

    @Test
    fun `a third prints as twelve significant digits`() {
        assertEquals("0,333333333333", MathTerm.evaluate("1/3=", de)?.formatted)
    }

    @Test
    fun `negatives keep the ascii hyphen`() {
        val formatted = MathTerm.evaluate("12-34=", de)?.formatted
        assertEquals("-22", formatted)
        assertEquals(false, formatted?.contains('−'))
    }

    @Test
    fun `zero prints as zero never negative zero`() {
        assertEquals("0", MathTerm.format(-0.0, de))
        assertEquals("0", MathTerm.format(0.0, de))
    }

    @Test
    fun `pi prints twelve significant digits`() {
        assertEquals("3,14159265359", MathTerm.evaluate("π=", de)?.formatted)
    }

    // ---------------------------------------------------------------- the chip anchor

    @Test
    fun `no whitespace anywhere inserts nothing`() {
        val anchor = MathTerm.anchor("x=12+34=", "12+34")!!
        assertEquals("", anchor.whitespace)
        assertEquals("", anchor.insertionPrefix) // the char before the '=' is the term's own '4'
    }

    @Test
    fun `whitespace before the equals mirrors one space only when nothing sits behind`() {
        val anchor = MathTerm.anchor("12 + 34 =", "12 + 34")!!
        assertEquals("", anchor.whitespace) // nothing typed behind the '=' yet
        assertEquals(" ", anchor.insertionPrefix) // the mirror: whitespace sat directly before it
    }

    @Test
    fun `typed spaces behind the equals are kept and add nothing`() {
        val anchor = MathTerm.anchor("12+34=  ", "12+34")!!
        assertEquals("  ", anchor.whitespace)
        assertEquals("", anchor.insertionPrefix)
    }

    @Test
    fun `a sentence space before the term still mirrors by the equals-adjacent char`() {
        val anchor = MathTerm.anchor("Ende. 12+34=", "12+34")!!
        assertEquals("", anchor.whitespace)
        assertEquals("", anchor.insertionPrefix) // no whitespace directly before the '='
    }

    @Test
    fun `the anchor dies on any non-whitespace behind the equals`() {
        assertNull(MathTerm.anchor("12+34= 5", "12+34"))
    }

    @Test
    fun `the anchor dies when the equals is gone`() {
        assertNull(MathTerm.anchor("12+34", "12+34"))
    }

    @Test
    fun `the anchor dies when the term changed`() {
        assertNull(MathTerm.anchor("12+35=", "12+34"))
    }

    @Test
    fun `the anchor survives whitespace-only backspaces`() {
        assertEquals(" ", MathTerm.anchor("12+34= ", "12+34")?.whitespace)
        assertEquals("", MathTerm.anchor("12+34=", "12+34")?.whitespace)
    }

    // ---------------------------------------------------------------- the learning lockout set

    // ---------------------------------------------------------------- round 1 (device): embedded terms

    @Test
    fun `a sentence behind the term ends the walk - the embedded case`() {
        assertEquals("28", MathTerm.evaluate("Das ist 15 + 13=", de)?.formatted)
    }

    @Test
    fun `a prose word behind the term ends the walk and keeps the collected term`() {
        assertEquals("28", MathTerm.evaluate("x 15 + 13=", de)?.formatted)
    }

    @Test
    fun `a vocabulary word inside prose stays part of the term - accepted edge`() {
        // "tan" is in the grammar's vocabulary, so a sentence containing it walks into the term:
        // the deliberate-vocabulary trade-off, only ever firing behind an explicit '=' tap.
        assertEquals("0,57735026919", MathTerm.evaluate("Das tan 30=", de)?.formatted)
    }

    @Test
    fun `the function token set is exactly the six lowercase words`() {
        assertEquals(setOf("sin", "cos", "tan", "log", "deg", "rad"), MathTerm.FUNCTION_TOKENS)
    }
}
